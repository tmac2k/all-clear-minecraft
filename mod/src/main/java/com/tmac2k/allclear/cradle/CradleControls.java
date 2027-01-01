package com.tmac2k.allclear.cradle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The lab's own switches: one click on a lever, a valve or a radio, and every lamp that belongs to it changes. A switch
 * has a name ({@code "W2:line"}), is one and the same for every player, and stays as it was left: its state, and which
 * blocks work it and show it, are saved with the world. Rooms only draw them, through
 * {@link com.tmac2k.allclear.cradle.kit.Kit#works} and {@link com.tmac2k.allclear.cradle.kit.Kit#shows}; for anything more than lamps, {@link #when}.
 *
 * <p>What it shows may be anything with two looks: a lamp, a shutter, a clutch's signal (a redstone block and a plain one).
 * A lamp in land that isn't loaded is put right when it loads. A block a player has replaced is theirs: it is forgotten.
 */
public final class CradleControls {
    private CradleControls() {}

    /** What a click does. FLIP: on, off, on. PRESS: on for a second, for bells and whistles. ONCE: on, for good. */
    public enum How { FLIP, PRESS, ONCE }

    /** What happens besides the lamps, when a switch turns. {@code player} is null when nobody clicked. */
    public interface Then {
        void turned(ServerLevel level, BlockPos at, boolean on, @Nullable ServerPlayer player);
    }

    private record Works(String id, How how, String block) {}

    private record Shows(String id, BlockState off, BlockState on) {}

    private static final int PRESSED = 20;
    private static final Map<String, List<Then>> THEN = new HashMap<>();
    private static final Map<String, Then> ROOM = new HashMap<>();

    public static final class Data extends SavedData {
        final Set<String> on = new HashSet<>();
        final Map<BlockPos, Works> works = new HashMap<>();
        final Map<BlockPos, Shows> shows = new HashMap<>();
        /** Not saved: which switch is where, and what still has to be put right. */
        final Map<String, Set<BlockPos>> byId = new HashMap<>();
        final Set<BlockPos> stale = new HashSet<>();
        final Map<String, Integer> pressed = new HashMap<>();

        public static Data get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), "allclear_cradle_switches");
        }

        public static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            var blocks = registries.lookupOrThrow(Registries.BLOCK);
            for (Tag t : tag.getList("On", Tag.TAG_STRING)) d.on.add(t.getAsString());
            for (Tag t : tag.getList("Works", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                NbtUtils.readBlockPos(c, "At").ifPresent(p -> d.works.put(p, new Works(c.getString("Id"), How.valueOf(c.getString("How")), c.getString("Block"))));
            }
            for (Tag t : tag.getList("Shows", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                NbtUtils.readBlockPos(c, "At").ifPresent(p -> d.shows.put(p, new Shows(c.getString("Id"), NbtUtils.readBlockState(blocks, c.getCompound("Off")), NbtUtils.readBlockState(blocks, c.getCompound("On")))));
            }
            d.works.forEach((p, w) -> d.at(w.id).add(p));
            d.shows.forEach((p, s) -> d.at(s.id).add(p));
            // The world may have been saved between the click and the last lamp.
            d.stale.addAll(d.works.keySet());
            d.stale.addAll(d.shows.keySet());
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag o = new ListTag(), w = new ListTag(), s = new ListTag();
            // A pressed bell is not on after a restart.
            for (String id : on) if (!pressed.containsKey(id)) o.add(net.minecraft.nbt.StringTag.valueOf(id));
            works.forEach((p, k) -> {
                CompoundTag c = new CompoundTag();
                c.put("At", NbtUtils.writeBlockPos(p));
                c.putString("Id", k.id);
                c.putString("How", k.how.name());
                c.putString("Block", k.block);
                w.add(c);
            });
            shows.forEach((p, k) -> {
                CompoundTag c = new CompoundTag();
                c.put("At", NbtUtils.writeBlockPos(p));
                c.putString("Id", k.id);
                c.put("Off", NbtUtils.writeBlockState(k.off));
                c.put("On", NbtUtils.writeBlockState(k.on));
                s.add(c);
            });
            tag.put("On", o);
            tag.put("Works", w);
            tag.put("Shows", s);
            return tag;
        }

        Set<BlockPos> at(String id) { return byId.computeIfAbsent(id, k -> new HashSet<>()); }

        void forget(BlockPos p) {
            Works w = works.remove(p);
            Shows s = shows.remove(p);
            if (w != null) at(w.id).remove(p);
            if (s != null) at(s.id).remove(p);
            setDirty();
        }
    }

    public static void register(IEventBus bus) {
        bus.addListener(CradleControls::clicked);
        bus.addListener((ServerTickEvent.Post e) -> { for (ServerLevel l : e.getServer().getAllLevels()) tick(l); });
    }

    // ---------------------------------------------------------------- drawing

    /** The block at {@code p} works a switch from now on. */
    public static void bind(ServerLevel level, BlockPos p, String id, How how) {
        Data d = Data.get(level);
        d.forget(p);
        d.works.put(p.immutable(), new Works(id, how, name(level.getBlockState(p))));
        d.at(id).add(p.immutable());
        d.stale.add(p.immutable());
        d.setDirty();
    }

    /** {@code p} shows one state or the other from now on, beginning with the one that is right. */
    public static void show(ServerLevel level, BlockPos p, String id, BlockState off, BlockState on) {
        Data d = Data.get(level);
        d.forget(p);
        d.shows.put(p.immutable(), new Shows(id, off, on));
        d.at(id).add(p.immutable());
        d.setDirty();
        level.setBlock(p, d.on.contains(id) ? on : off, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
    }

    /** Something else to do when the switch turns. Say it once, at start-up. */
    public static void when(String id, Then then) { THEN.computeIfAbsent(id, k -> new ArrayList<>()).add(then); }

    /** That block is the player's from now on: no switch puts it back. */
    public static void letGo(ServerLevel level, BlockPos p) { Data.get(level).forget(p); }

    /** An answer for a switch that has none to see where it stands: a sound, and a line over the hotbar. */
    public static Then answers(net.minecraft.sounds.SoundEvent sound, float pitch, @Nullable String on, @Nullable String off) {
        return (level, at, turned, player) -> {
            if (!at.equals(BlockPos.ZERO)) level.playSound(null, at, sound, SoundSource.BLOCKS, 1F, turned ? pitch : pitch * 0.8F);
            String say = turned ? on : off;
            if (player != null && say != null) player.displayClientMessage(net.minecraft.network.chat.Component.literal(say), true);
        };
    }

    /** The same for a room's own switch, from its {@link CradleSpec}: one a switch, and a later one takes its place. */
    public static void hears(String id, Then then) { ROOM.put(id, then); }

    // ---------------------------------------------------------------- for the checks

    /** Every switch a hand can turn in a box, in a fixed order. */
    public static List<BlockPos> switches(ServerLevel level, net.minecraft.world.level.levelgen.structure.BoundingBox in) {
        return Data.get(level).works.keySet().stream().filter(in::isInside).sorted().toList();
    }

    public static String idAt(ServerLevel level, BlockPos p) { return Data.get(level).works.get(p).id; }

    public static How howAt(ServerLevel level, BlockPos p) { return Data.get(level).works.get(p).how; }

    /** Somebody besides the lamps listens to it: a bell, a whistle, a machine. */
    public static boolean heard(String id) { return ROOM.containsKey(id) || THEN.containsKey(id); }

    /** What every block that shows a switch looks like now. */
    public static Map<BlockPos, BlockState> shown(ServerLevel level, net.minecraft.world.level.levelgen.structure.BoundingBox in) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        Data.get(level).shows.keySet().stream().filter(in::isInside).forEach(p -> out.put(p, level.getBlockState(p)));
        return out;
    }

    // ---------------------------------------------------------------- turning


    public static boolean on(ServerLevel level, String id) { return Data.get(level).on.contains(id); }

    /** All switches that are on and begin so ({@code "W2:"}). */
    public static List<String> allOn(ServerLevel level, String from) { return Data.get(level).on.stream().filter(s -> s.startsWith(from)).toList(); }

    /** Turns a switch, whoever or whatever did it. */
    public static void turn(ServerLevel level, String id, boolean on, BlockPos at, @Nullable ServerPlayer player) {
        Data d = Data.get(level);
        if (on ? !d.on.add(id) : !d.on.remove(id)) return;
        d.setDirty();
        d.stale.addAll(d.at(id));
        refresh(level, d);
        for (Then t : THEN.getOrDefault(id, List.of())) t.turned(level, at, on, player);
        if (ROOM.containsKey(id)) ROOM.get(id).turned(level, at, on, player);
    }

    private static String name(BlockState s) { return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString(); }

    private static void clicked(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof ServerPlayer player)) return;
        // Bent down with something in hand means "put this here", as everywhere in the game.
        if (player.isSecondaryUseActive() && !e.getItemStack().isEmpty()) return;
        Data d = Data.get(level);
        Works w = d.works.get(e.getPos());
        if (w == null) return;
        if (!name(level.getBlockState(e.getPos())).equals(w.block)) {
            d.forget(e.getPos());
            return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getHand() != InteractionHand.MAIN_HAND) return;
        boolean was = d.on.contains(w.id);
        if (was && w.how != How.FLIP) {
            // It goes nowhere; the player's own game may think the lever moved.
            level.sendBlockUpdated(e.getPos(), level.getBlockState(e.getPos()), level.getBlockState(e.getPos()), Block.UPDATE_CLIENTS);
            return;
        }
        level.playSound(null, e.getPos(), SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.4F, was ? 0.5F : 0.6F);
        if (w.how == How.PRESS) d.pressed.put(w.id, PRESSED);
        turn(level, w.id, !was, e.getPos(), player);
    }

    /** Presses the plate a player stands on, if it works a switch. Every tick, so that it stays down under them. */
    public static void stepped(ServerLevel level, ServerPlayer p) {
        Data d = Data.get(level);
        BlockPos at = p.blockPosition();
        Works w = d.works.get(at);
        if (w == null || p.isSpectator() || !(level.getBlockState(at).getBlock() instanceof net.minecraft.world.level.block.BasePressurePlateBlock)) return;
        d.pressed.put(w.id, PRESSED);
        turn(level, w.id, true, at, p);
    }

    private static void tick(ServerLevel level) {
        Data d = Data.get(level);
        // A plate on the floor is pressed by whoever stands on it, and stays pressed until they step off.
        if (!d.works.isEmpty()) for (ServerPlayer p : level.players()) stepped(level, p);
        if (!d.pressed.isEmpty()) {
            List<String> up = new ArrayList<>();
            d.pressed.replaceAll((id, t) -> t - 1);
            d.pressed.forEach((id, t) -> { if (t <= 0) up.add(id); });
            for (String id : up) {
                d.pressed.remove(id);
                turn(level, id, false, BlockPos.ZERO, null);
            }
        }
        if (!d.stale.isEmpty() && level.getGameTime() % 20 == 0) refresh(level, d);
    }

    /** Puts right every lever and lamp whose land is loaded; the rest wait until it is. */
    private static void refresh(ServerLevel level, Data d) {
        List<BlockPos> gone = new ArrayList<>();
        d.stale.removeIf(p -> {
            if (level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) == null) return false;
            BlockState is = level.getBlockState(p);
            Works w = d.works.get(p);
            Shows s = d.shows.get(p);
            if (w != null) {
                boolean on = d.on.contains(w.id);
                if (!name(is).equals(w.block)) gone.add(p);
                else if (is.hasProperty(BlockStateProperties.POWERED) && is.getValue(BlockStateProperties.POWERED) != on) {
                    level.setBlock(p, is.setValue(BlockStateProperties.POWERED, on), Block.UPDATE_ALL);
                    level.updateNeighborsAt(p, is.getBlock());
                    // A lever's signal goes through the block it hangs on.
                    for (var side : net.minecraft.core.Direction.values()) level.updateNeighborsAt(p.relative(side), is.getBlock());
                }
            }
            if (s != null) {
                BlockState want = d.on.contains(s.id) ? s.on : s.off;
                if (!is.is(s.off.getBlock()) && !is.is(s.on.getBlock())) gone.add(p);
                else if (is != want) level.setBlock(p, want, Block.UPDATE_ALL);
            }
            return true;
        });
        gone.forEach(d::forget);
    }

    /** How many switches, levers and lamps there are: for the checks. */
    public static int[] count(ServerLevel level) {
        Data d = Data.get(level);
        return new int[]{d.byId.size(), d.works.size(), d.shows.size(), d.stale.size()};
    }
}
