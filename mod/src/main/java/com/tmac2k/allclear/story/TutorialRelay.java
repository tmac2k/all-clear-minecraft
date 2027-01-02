package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.RelayBreakerBlock;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.story.Monolith.Vault;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;

import java.util.ArrayList;
import java.util.List;

/**
 * The hex hall's damaged relay (build spec section 8, review r2): the fight's mechanic taught before the fight. On
 * the hall's east wall hangs a small copy of a vault relay: two 5 x 5 frames, a low breaker you can strike and a high
 * one you have to shoot, both open and sparking. A lit conduit runs from each into a sealed locker beside them (the
 * high one down the wall, the low one along the floor); each cut kills its own conduit, and with both dead the
 * locker's door opens on arrows and food: the boss fight's loop in miniature.
 * Facility-local frame (see {@link FacilityHardware#at}): the hall is x -34..5, z 18..33, floor at 0.
 */
public final class TutorialRelay {
    private TutorialRelay() {}

    // The hall's east wall (x 6), z 19..23: clear of the wall terminal at z 26 ({@link FacilityLife#TERMINALS}).
    static final int WALL_X = 6, FACE_X = 5, RELAY_Z = 21;
    /** Breakers: the low one at a vault relay's height, the high one well out of reach. */
    static final int[] LOW = {WALL_X, 3, RELAY_Z}, HIGH = {WALL_X, 12, RELAY_Z};
    /**
     * The locker, by the hall's door across the processional from the relay (the pad's ring and the processional
     * lines at x +-3 from z 21 leave no room on the east side): walls x -8..-4, z 19..23, y 0..3; its door in the east
     * face, looking at the relay.
     */
    static final int LX0 = -8, LX1 = -4, LZ0 = 19, LZ1 = 23, LTOP = 3, DOOR_X = -4;
    static final int[] DOOR_ZS = {20, 21};
    /** The chest inside, facing the door; the floor conduit's row. */
    static final int CHEST_X = -6, CHEST_Z = 21, RUN_Z = 20;

    /** Lockers still sealed, as world boxes: the break guard checks these first. */
    static final List<AABB> SEALED = new ArrayList<>();

    static String key(Vault v) {
        return "hex_relay_open:" + v.origin().asLong();
    }

    /** A part's world position (tests): "low", "high", "door" or "chest". */
    public static BlockPos pos(Vault v, String part) {
        return switch (part) {
            case "low" -> FacilityHardware.at(v, LOW[0], LOW[1], LOW[2]);
            case "high" -> FacilityHardware.at(v, HIGH[0], HIGH[1], HIGH[2]);
            case "door" -> FacilityHardware.at(v, DOOR_X, 0, DOOR_ZS[0]);
            default -> FacilityHardware.at(v, CHEST_X, 0, CHEST_Z);
        };
    }

    static BlockState hex() { return ModBlocks.STEWARD_HEX_PANEL.get().defaultBlockState(); }

    static void set(ServerLevel level, Vault v, int x, int y, int z, BlockState s) {
        FacilityHardware.set(level, v, x, y, z, s);
    }

    /** A strip of light facing {@code d} (a local direction). */
    static BlockState strip(Vault v, String colour, Direction d) {
        return Monolith.strip(colour, d.getAxis().isVertical() ? d : v.rot().rotate(d));
    }

    /** The high relay's conduit: down the wall face from its frame to the low frame's top. */
    static void highConduit(ServerLevel level, Vault v, boolean live) {
        for (int y = LOW[1] + 3; y <= HIGH[1] - 3; y++)
            set(level, v, FACE_X, y, RELAY_Z, live ? strip(v, "cyan", Direction.WEST) : Blocks.AIR.defaultBlockState());
    }

    /**
     * The low relay's conduit: along the floor from under its frame (in the seam where the hall's white floor line
     * runs) and across the hall to the locker's door. Dead, the seam goes back to its white line and the run goes out.
     */
    static void lowConduit(ServerLevel level, Vault v, boolean live) {
        for (int z = RUN_Z; z <= RELAY_Z; z++)
            set(level, v, FACE_X, 0, z, strip(v, live ? "cyan" : "white", Direction.UP));
        for (int x = DOOR_X + 1; x < FACE_X; x++)
            set(level, v, x, 0, RUN_Z, live ? strip(v, "cyan", Direction.UP) : Blocks.AIR.defaultBlockState());
    }

    /** Lays the relay and the locker in, once per Facility (from {@link FacilityHardware#ensure}). Public for tests. */
    public static void install(ServerLevel level, Vault v) {
        frame(level, v, LOW);
        frame(level, v, HIGH);
        // The locker: glossy walls, a hex roof, one lantern over the chest, a hex surround round the door.
        for (int x = LX0; x <= LX1; x++)
            for (int z = LZ0; z <= LZ1; z++)
                for (int y = 0; y <= LTOP; y++) {
                    boolean wall = x == LX0 || x == LX1 || z == LZ0 || z == LZ1 || y == LTOP;
                    boolean surround = x == DOOR_X && z >= DOOR_ZS[0] - 1 && z <= DOOR_ZS[1] + 1 && y <= 2;
                    BlockState s = !wall ? Blocks.AIR.defaultBlockState()
                            : y == LTOP && x == CHEST_X && z == CHEST_Z ? Blocks.SEA_LANTERN.defaultBlockState()
                            : y == LTOP || surround ? hex() : Monolith.gloss();
                    set(level, v, x, y, z, s);
                }
        // The door: 2 wide, 2 high, the lower half sealed panel, the upper half glass, so the loot shows through.
        for (int z : DOOR_ZS) {
            set(level, v, DOOR_X, 0, z, Monolith.gloss());
            set(level, v, DOOR_X, 1, z, Blocks.CYAN_STAINED_GLASS.defaultBlockState());
        }
        BlockPos chest = FacilityHardware.at(v, CHEST_X, 0, CHEST_Z);
        Monolith.put(level, chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, v.rot().rotate(Direction.EAST)), 2);
        if (level.getBlockEntity(chest) instanceof ChestBlockEntity c) {
            c.setItem(11, new ItemStack(Items.ARROW, 32));
            c.setItem(13, new ItemStack(Items.SPECTRAL_ARROW, 12));
            c.setItem(15, new ItemStack(Items.GOLDEN_CARROT, 8));
        }
        highConduit(level, v, true);
        lowConduit(level, v, true);
        seal(v, true);
        AllClear.LOGGER.info("[STORY] the hex hall's damaged relay at {}", FacilityHardware.at(v, LOW[0], LOW[1], LOW[2]));
    }

    /** A vault relay in small: a 5 x 5 frame, hex edge and glossy fill, the breaker open in the middle, its lamp over it. */
    static void frame(ServerLevel level, Vault v, int[] b) {
        for (int dz = -2; dz <= 2; dz++)
            for (int dy = -2; dy <= 2; dy++)
                set(level, v, b[0], b[1] + dy, b[2] + dz, Math.abs(dz) == 2 || Math.abs(dy) == 2 ? hex() : Monolith.gloss());
        set(level, v, b[0], b[1], b[2], ModBlocks.RELAY_BREAKER.get().defaultBlockState().setValue(RelayBreakerBlock.STATE, RelayBreakerBlock.State.OPEN));
        set(level, v, b[0], b[1] + 3, b[2], Blocks.SEA_LANTERN.defaultBlockState());
    }

    /** A cut relay goes dark: its hex edge turns to plain panel and its lamp goes out. */
    static void darken(ServerLevel level, Vault v, int[] b) {
        for (int dz = -2; dz <= 2; dz++)
            for (int dy = -2; dy <= 2; dy++)
                if (Math.abs(dz) == 2 || Math.abs(dy) == 2) set(level, v, b[0], b[1] + dy, b[2] + dz, Monolith.gloss());
        set(level, v, b[0], b[1] + 3, b[2], Monolith.gloss());
    }

    static void seal(Vault v, boolean sealed) {
        AABB box = new AABB(FacilityHardware.at(v, LX0, -1, LZ0).getCenter(), FacilityHardware.at(v, LX1, LTOP, LZ1).getCenter()).inflate(0.5);
        SEALED.removeIf(b -> b.equals(box));
        if (sealed) SEALED.add(box);
    }

    /**
     * Every 3 s from {@link FacilityHardware#ensure} while someone walks the Facility: re-learns a sealed locker after
     * a restart, and the breakers still live spark, so they look like something to hit.
     */
    static void tick(ServerLevel level, Vault v) {
        AllClearState st = AllClearState.get(level);
        if (!st.has("hex_relay:" + v.origin().asLong()) || st.has(key(v))) return;
        seal(v, true);
        Vec3 out = Vec3.atLowerCornerOf(v.rot().rotate(Direction.WEST).getNormal()).scale(0.6);
        for (int[] b : new int[][] {LOW, HIGH}) {
            BlockPos p = FacilityHardware.at(v, b[0], b[1], b[2]);
            if (!level.isLoaded(p) || !level.getBlockState(p).is(ModBlocks.RELAY_BREAKER.get()) || tripped(level, p)) continue;
            Vec3 c = Vec3.atCenterOf(p).add(out);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 8, 0.25, 0.25, 0.25, 0.08);
            if (level.random.nextInt(3) == 0) level.playSound(null, p, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.4F, 1.6F);
        }
    }

    /**
     * A hit on a breaker (from {@link Monolith#strikeBreaker}): true if it was one of the hall's. The high one is out
     * of reach, so it takes an arrow. Both tripped opens the locker.
     */
    public static boolean strike(ServerPlayer player, BlockPos pos, boolean ranged) {
        Vault v = Monolith.locate(player);
        return v != null && strike(player, v, pos);
    }

    /** The same in a known Facility frame (tests). */
    public static boolean strike(ServerPlayer player, Vault v, BlockPos pos) {
        BlockPos low = FacilityHardware.at(v, LOW[0], LOW[1], LOW[2]), high = FacilityHardware.at(v, HIGH[0], HIGH[1], HIGH[2]);
        if (!pos.equals(low) && !pos.equals(high)) return false;
        ServerLevel level = player.serverLevel();
        BlockState s = level.getBlockState(pos);
        if (!s.is(ModBlocks.RELAY_BREAKER.get()) || s.getValue(RelayBreakerBlock.STATE) != RelayBreakerBlock.State.OPEN) return true;
        boolean isLow = pos.equals(low);
        Monolith.put(level, pos, s.setValue(RelayBreakerBlock.STATE, RelayBreakerBlock.State.TRIPPED), 3);
        darken(level, v, isLow ? LOW : HIGH);
        if (isLow) lowConduit(level, v, false); else highConduit(level, v, false);
        level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.2F, 0.6F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, 0.6, 0.6, 0.6, 0.2);
        if (!tripped(level, isLow ? high : low)) {
            Thoughts.think(player, isLow ? "hex_relay_low" : "hex_relay_high");
            return true;
        }
        open(level, v, player);
        return true;
    }

    static boolean tripped(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.is(ModBlocks.RELAY_BREAKER.get()) && s.getValue(RelayBreakerBlock.STATE) == RelayBreakerBlock.State.TRIPPED;
    }

    /** Both cut: the locker's door slides away. */
    static void open(ServerLevel level, Vault v, ServerPlayer player) {
        AllClearState.get(level).firstTime(key(v));
        seal(v, false);
        for (int z : DOOR_ZS) for (int y = 0; y <= 1; y++) set(level, v, DOOR_X, y, z, Blocks.AIR.defaultBlockState());
        BlockPos door = FacilityHardware.at(v, DOOR_X, 0, DOOR_ZS[0]);
        level.playSound(null, door, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1F, 0.7F);
        level.playSound(null, door, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1F, 1.2F);
        Thoughts.think(player, "hex_relay_open");
        if (!AllClearState.get(level).isStewardDestroyed()) Thoughts.say(player, "steward_hex_relay", Thoughts.STEWARD);
    }

    // ------------------------------------------------------------------ the seal

    public static void register(IEventBus bus) {
        bus.addListener(TutorialRelay::onBreak);
        bus.addListener(TutorialRelay::onExplode);
    }

    /** Inside a sealed locker, its floor included (it could be dug into from below: code review). Overworld only. */
    public static boolean sealedAt(net.minecraft.world.level.Level level, BlockPos pos) {
        if (SEALED.isEmpty() || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return false;
        Vec3 c = Vec3.atCenterOf(pos);
        for (AABB b : SEALED) if (b.contains(c)) return true;
        return false;
    }

    private static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (event.getPlayer().isCreative() || !(event.getLevel() instanceof net.minecraft.world.level.Level l) || !sealedAt(l, event.getPos())) return;
        event.setCanceled(true);
        event.getPlayer().displayClientMessage(Component.translatable("message.allclear.hex_relay.sealed").withStyle(ChatFormatting.GRAY), true);
    }

    private static void onExplode(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (!SEALED.isEmpty()) event.getAffectedBlocks().removeIf(p -> sealedAt(event.getLevel(), p));
    }
}
