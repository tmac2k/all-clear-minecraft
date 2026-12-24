package com.tmac2k.allclear.world;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.RadioBlock;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.design.Waypoint;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Fun review backlog 18: the walk from home to STEWARD's facility is about 3,000 blocks on one bearing.
 * Every {@link #SPACING} blocks along the line from the crash site to the facility a toppled STEWARD
 * survey pylon ({@link Waypoint}) lies with its lit mast pointing the way. They are raised into the live
 * world the first time the ground round each spot is loaded, so old worlds get them too (on ground
 * nobody has built on: a spot with a chest, furnace or other block entity near it moves aside, and a
 * spot in water is skipped). Walking up to one gives the facility's bearing and a rough distance, and
 * gives (or re-tunes) a facility compass, named for the distance band: far, closer, near. The compass points at
 * the next pylon on the line until the last is reached, then at the facility. Each pylon has a small supply cache
 * beside its stump. Ground players have lived on (chunk inhabited time) is left alone.
 * {@code /allclear nearest facility} (the chapter 7 quest reward) gives the same compass.
 */
public final class Waypoints {
    /** Blocks between waypoints along the line; none closer than {@link #END_GAP} to the facility. */
    public static final int SPACING = 500, END_GAP = 300;
    /** How close a player comes for a waypoint to count as reached. */
    public static final int REACH = 24;
    /** How far from its spot on the line a waypoint may move to find dry, unbuilt ground. */
    static final int SEARCH = 16;
    /** Bands the facility compass names, by blocks to the facility. */
    public static final int FAR = 1800, CLOSER = 800;
    /** Bit i set: the player has reached waypoint i. Kept through death ({@code StoryEvents.onClone}). */
    public static final String PLAYER_KEY = "allclear_waypoints_reached";
    private static final String COMPASS_TAG = "allclear_bearing";
    /** Ground where players have spent this long (ticks, summed over a chunk) is someone's: no pylon there. */
    public static final long INHABITED_LIMIT = 6000;
    /** Marks a pylon's own supply cache, so it never counts as someone's building. */
    static final String CACHE_TAG = "allclear_pylon_cache";

    private Waypoints() {}

    public static void register(IEventBus bus) {
        bus.addListener(Waypoints::onServerTick);
    }

    // ---------------------------------------------------------------- where

    /** Spots every {@link #SPACING} blocks along the line from {@code from} to {@code to}, short of {@code to} by {@link #END_GAP}. */
    public static List<BlockPos> targets(BlockPos from, BlockPos to) {
        List<BlockPos> out = new ArrayList<>();
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ(), len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1) return out;
        for (int d = SPACING; d <= len - END_GAP; d += SPACING)
            out.add(new BlockPos(from.getX() + (int) Math.round(dx / len * d), 0, from.getZ() + (int) Math.round(dz / len * d)));
        return out;
    }

    /** This world's waypoint spots, from the crash site toward the facility (empty if the anchors aren't known). */
    public static List<BlockPos> targets(long seed) {
        Optional<BlockPos> crash = Anchors.block(seed, Anchors.CRASH_SITE), facility = Anchors.block(seed, Anchors.FACILITY);
        if (crash.isEmpty() || facility.isEmpty()) return List.of();
        return targets(crash.get(), facility.get());
    }

    /** Bearing in degrees clockwise from north, from {@code from} to {@code to}. */
    public static int bearing(BlockPos from, BlockPos to) {
        return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(to.getX() - from.getX(), -(to.getZ() - from.getZ())))), 360);
    }

    public static double flatDistance(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** The distance band a facility compass is named for: far, closer or near. */
    public static String band(double distance) {
        return distance > FAR ? "far" : distance > CLOSER ? "closer" : "near";
    }

    // ---------------------------------------------------------------- ticking

    private static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        long t = event.getServer().getTickCount();
        if (t % 40 == 13) raiseLoaded(level);
        if (t % 20 == 3) for (ServerPlayer p : level.players()) visit(p);
    }

    /** Raises each waypoint not yet placed whose ground is loaded. */
    public static void raiseLoaded(ServerLevel level) {
        List<BlockPos> targets = targets(level.getSeed());
        if (targets.isEmpty()) return;
        Data data = Data.get(level);
        Optional<BlockPos> facility = Anchors.block(level.getSeed(), Anchors.FACILITY);
        for (int i = 0; i < targets.size(); i++) {
            if (data.decided(i)) continue;
            BlockPos p = targets.get(i);
            int r = SEARCH + Waypoint.RADIUS + 8;
            if (!level.hasChunksAt(p.getX() - r, p.getZ() - r, p.getX() + r, p.getZ() + r)) continue;
            BlockPos site = site(level, p);
            if (site != null) raise(level, site, bearing(site, facility.orElse(site.north())));
            data.set(i, site);
            AllClear.LOGGER.info("Facility waypoint {}: {}", i + 1, site == null ? "skipped (water or buildings at " + p + ")" : site);
        }
    }

    /**
     * Draws a toppled pylon at {@code site} (the first free block over the ground), its mast along {@code bearing},
     * and sets its supply cache beside the stump. Called once per waypoint ({@link Data} remembers it).
     */
    public static void raise(ServerLevel level, BlockPos site, int bearing) {
        Builder.buildNow(level, "waypoint", site, Rotation.NONE, site.asLong(), bearing, Waypoint.RADIUS);
        BlockPos cache = cache(level, site, bearing);
        if (cache == null) AllClear.LOGGER.info("Facility waypoint at {}: no room for its cache", site);
    }

    /**
     * A STEWARD survey cache beside the stump, off to one side of the mast: a barrel with food, two flares and the
     * survey team's note. Returns where it went, or null if no cell beside the stump would take it.
     */
    @Nullable
    public static BlockPos cache(ServerLevel level, BlockPos site, int bearing) {
        int facilityBearing = bearing;
        for (int[] o : new int[][] {{90, 2}, {-90, 2}, {90, 3}, {-90, 3}, {180, 2}}) {
            int[] at = Waypoint.along(bearing + o[0], o[1]);
            BlockPos g = ground(level, site.getX() + at[0], site.getZ() + at[1]);
            if (Math.abs(g.getY() - site.getY()) > 2) continue;
            BlockState here = level.getBlockState(g), below = level.getBlockState(g.below());
            if (!(here.isAir() || here.canBeReplaced()) || !level.getFluidState(g).isEmpty() || !below.isFaceSturdy(level, g.below(), net.minecraft.core.Direction.UP))
                continue;
            level.setBlock(g, net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.BarrelBlock.FACING, net.minecraft.core.Direction.UP), net.minecraft.world.level.block.Block.UPDATE_ALL);
            if (!(level.getBlockEntity(g) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel)) return null;
            barrel.getPersistentData().putBoolean(CACHE_TAG, true);
            barrel.setItem(0, new ItemStack(Items.BREAD, 4));
            barrel.setItem(1, new ItemStack(Items.COOKED_COD, 3));
            barrel.setItem(2, new ItemStack(com.tmac2k.allclear.registry.StoryItems.FLARE.get(), 2));
            barrel.setItem(4, surveyNote(facilityBearing));
            barrel.setChanged();
            return g;
        }
        return null;
    }

    /** The survey team's note left in a pylon's cache: STEWARD's voice, dry and exact. */
    static ItemStack surveyNote(int bearing) {
        return Builder.book(
                Component.translatable("book.allclear.survey_note.title").getString(),
                Component.translatable("book.allclear.survey_note.author").getString(),
                Component.translatable("book.allclear.survey_note.1", String.format("%03d", bearing)).getString(),
                Component.translatable("book.allclear.survey_note.2").getString());
    }

    /**
     * The nearest column within {@link #SEARCH} of {@code p} (in 4-block steps) that is dry ground (not a tree),
     * has no block entity within the pylon's reach, and isn't on ground players have lived on; as the first free
     * block over the ground; null if none.
     */
    @Nullable
    public static BlockPos site(ServerLevel level, BlockPos p) {
        if (inhabited(level, p, SEARCH + Waypoint.RADIUS + 2)) return null;
        for (int ring = 0; ring * 4 <= SEARCH; ring++)
            for (int dx = -ring; dx <= ring; dx++)
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    int x = p.getX() + dx * 4, z = p.getZ() + dz * 4;
                    BlockPos g = ground(level, x, z);
                    if (!level.getFluidState(g).isEmpty() || !level.getFluidState(g.below()).isEmpty()) continue;
                    if (level.getBlockState(g.below()).is(BlockTags.LOGS)) continue;   // a tree, not the ground
                    if (builtNear(level, g, Waypoint.RADIUS + 2)) continue;
                    return g;
                }
        return null;
    }

    /**
     * Whether any loaded chunk within {@code r} blocks of {@code p} has had players in it for more than
     * {@link #INHABITED_LIMIT} ticks: a base, a farm, a path someone uses. (Claims from other mods aren't read;
     * inhabited time covers any base a player has spent time at.)
     */
    public static boolean inhabited(ServerLevel level, BlockPos p, int r) {
        for (int cx = (p.getX() - r) >> 4; cx <= (p.getX() + r) >> 4; cx++)
            for (int cz = (p.getZ() - r) >> 4; cz <= (p.getZ() + r) >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk != null && chunk.getInhabitedTime() > INHABITED_LIMIT) return true;
            }
        return false;
    }

    /**
     * The first free block over the ground at a column, looking through plants and leaves but not logs: a tree
     * trunk stops it (the caller skips a column standing on a log), so a pylon never cuts through a tree.
     */
    static BlockPos ground(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), z);
        while (m.getY() > level.getMinBuildHeight()) {
            BlockState below = level.getBlockState(m.below());
            if (below.isAir() || below.canBeReplaced() || below.is(BlockTags.LEAVES)) m.move(0, -1, 0);
            else break;
        }
        // Water counts as in the way: report the surface so the caller sees it.
        int water = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        if (!level.getFluidState(new BlockPos(x, water - 1, z)).isEmpty()) return new BlockPos(x, water - 1, z);
        return m.immutable();
    }

    /**
     * Whether a block entity (a chest, furnace, sign...) stands within {@code r} blocks sideways of {@code p}.
     * A pylon's own cache doesn't count.
     */
    static boolean builtNear(ServerLevel level, BlockPos p, int r) {
        for (int cx = (p.getX() - r) >> 4; cx <= (p.getX() + r) >> 4; cx++)
            for (int cz = (p.getZ() - r) >> 4; cz <= (p.getZ() + r) >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (var e : chunk.getBlockEntities().entrySet()) {
                    BlockPos b = e.getKey();
                    if (Math.abs(b.getX() - p.getX()) > r || Math.abs(b.getZ() - p.getZ()) > r) continue;
                    if (e.getValue().getPersistentData().getBoolean(CACHE_TAG)) continue;
                    return true;
                }
            }
        return false;
    }

    // ---------------------------------------------------------------- reaching one

    /** A player near a waypoint they haven't reached yet: the bearing, the distance band and the compass. */
    public static void visit(ServerPlayer p) {
        if (p.isSpectator() || p.serverLevel().dimension() != ServerLevel.OVERWORLD) return;
        ServerLevel level = p.serverLevel();
        Optional<BlockPos> facility = Anchors.block(level.getSeed(), Anchors.FACILITY);
        if (facility.isEmpty()) return;
        Data data = Data.get(level);
        // The story gate: the masts only read as a trail once chapter 7 sends the player after their crew
        // (the chapter 6 report). Before that, one thought the first time they find one, and nothing else.
        if (!opened(p)) {
            if (com.tmac2k.allclear.story.Thoughts.had(p, "pylon_early")) return;
            for (BlockPos site : data.sites.values())
                if (site != null && flatDistance(site, p.blockPosition()) <= REACH && Math.abs(site.getY() - p.getY()) <= 16) {
                    com.tmac2k.allclear.story.Thoughts.think(p, "pylon_early");
                    return;
                }
            return;
        }
        int reached = p.getPersistentData().getInt(PLAYER_KEY);
        for (var e : data.sites.entrySet()) {
            int i = e.getKey();
            BlockPos site = e.getValue();
            if (site == null || i >= 31 || (reached & (1 << i)) != 0) continue;
            if (flatDistance(site, p.blockPosition()) > REACH || Math.abs(site.getY() - p.getY()) > 16) continue;
            p.getPersistentData().putInt(PLAYER_KEY, reached | (1 << i));
            reach(p, facility.get());
            return;
        }
    }

    /** Chapter 7 is open for this player: they've sent the chapter 6 report, or the world has moved on past it. */
    public static boolean opened(ServerPlayer p) {
        return com.tmac2k.allclear.story.Story.has(p, "report_sent") || AllClearState.get(p.server).getChapter() >= 7;
    }

    /** The start of the walk: the compass, and what a survey pylon is, said before anybody is asked to follow one. */
    public static void sendOff(ServerPlayer p, BlockPos facility) {
        tuneCompass(p, facility);
        p.sendSystemMessage(Component.translatable("message.allclear.waypoint.send_off",
                (int) Math.round(flatDistance(p.blockPosition(), facility) / 100.0) * 100).withStyle(ChatFormatting.AQUA));
    }

    static void reach(ServerPlayer p, BlockPos facility) {
        double d = flatDistance(p.blockPosition(), facility);
        int bearing = bearing(p.blockPosition(), facility);
        int rounded = (int) Math.round(d / 100.0) * 100;
        Component distance = Component.translatable("message.allclear.waypoint." + band(d), rounded);
        p.sendSystemMessage(Component.translatable("message.allclear.waypoint", String.format("%03d", bearing),
                Component.translatable("message.allclear.radio.dir." + RadioBlock.compass(bearing)), distance).withStyle(ChatFormatting.AQUA));
        boolean given = tuneCompass(p, facility);
        p.displayClientMessage(Component.translatable(given ? "message.allclear.waypoint.compass_new" : "message.allclear.waypoint.compass",
                Component.translatable("item.allclear.facility_compass." + band(d))).withStyle(ChatFormatting.GOLD), true);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 1.4F);
    }

    // ---------------------------------------------------------------- the facility compass

    /**
     * Where a player's facility compass points: the next pylon on the line past the furthest one they've reached
     * (its spot on the line if it isn't raised yet; skipped ones are passed over), and once the last is behind
     * them, the facility itself.
     */
    public static BlockPos compassTarget(ServerPlayer p, BlockPos facility) {
        ServerLevel level = p.serverLevel();
        List<BlockPos> targets = targets(level.getSeed());
        int reached = p.getPersistentData().getInt(PLAYER_KEY);
        int furthest = reached == 0 ? -1 : 31 - Integer.numberOfLeadingZeros(reached);
        Data data = Data.get(level);
        for (int i = furthest + 1; i < Math.min(31, targets.size()); i++) {
            if (!data.decided(i)) return targets.get(i).atY(p.getBlockY());
            BlockPos site = data.site(i);
            if (site != null) return site;
        }
        return facility;
    }

    /** A lodestone-style compass pointing at the facility, named for how far off it is from here. */
    public static ItemStack facilityCompass(ServerLevel level, BlockPos facility, String band) {
        return facilityCompass(level, facility, band, facility);
    }

    /** As above, pointing at {@code target} (the next pylon, or the facility). */
    public static ItemStack facilityCompass(ServerLevel level, BlockPos facility, String band, BlockPos target) {
        ItemStack stack = new ItemStack(Items.COMPASS);
        stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(
                Optional.of(net.minecraft.core.GlobalPos.of(level.dimension(), target)), false));
        tune(stack, band, !target.equals(facility));
        CompoundTag tag = new CompoundTag();
        tag.putString(COMPASS_TAG, "facility");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    private static void tune(ItemStack stack, String band, boolean toPylon) {
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.allclear.facility_compass",
                Component.translatable("item.allclear.facility_compass." + band)).withStyle(ChatFormatting.AQUA));
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                Component.translatable("item.allclear.facility_compass.lore." + band).withStyle(ChatFormatting.GRAY),
                Component.translatable("item.allclear.facility_compass.lore." + (toPylon ? "pylon" : "facility")).withStyle(ChatFormatting.DARK_AQUA))));
    }

    public static boolean isFacilityCompass(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return stack.is(Items.COMPASS) && data != null && "facility".equals(data.copyTag().getString(COMPASS_TAG));
    }

    /** The band in a facility compass's name, or null if it isn't one. */
    @Nullable
    public static String bandOf(ItemStack stack) {
        if (!isFacilityCompass(stack)) return null;
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        if (name != null && name.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && t.getArgs().length == 1 && t.getArgs()[0] instanceof Component arg
                && arg.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents a)
            return a.getKey().substring(a.getKey().lastIndexOf('.') + 1);
        return null;
    }

    /**
     * Re-tunes every facility compass the player carries to the band for where they stand, or gives
     * one if they have none. True if a new compass was given.
     */
    public static boolean tuneCompass(ServerPlayer p, BlockPos facility) {
        String band = band(flatDistance(p.blockPosition(), facility));
        BlockPos target = compassTarget(p, facility);
        boolean found = false;
        var inv = p.getInventory();
        for (int s = 0; s < inv.getContainerSize(); s++) {
            ItemStack stack = inv.getItem(s);
            if (!isFacilityCompass(stack)) continue;
            stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(
                    Optional.of(net.minecraft.core.GlobalPos.of(p.serverLevel().dimension(), target)), false));
            tune(stack, band, !target.equals(facility));
            found = true;
        }
        if (found) return false;
        ItemStack stack = facilityCompass(p.serverLevel(), facility, band, target);
        if (!inv.add(stack)) p.drop(stack, false);
        return true;
    }

    // ---------------------------------------------------------------- saved state

    /** Which waypoints have been placed (and where) or skipped, per world: {@code allclear_waypoints.dat}. */
    public static final class Data extends SavedData {
        private static final String NAME = "allclear_waypoints";
        /** Waypoint index to where it stands; a null value means it was skipped. */
        final Map<Integer, BlockPos> sites = new HashMap<>();

        public static Data get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), NAME);
        }

        public boolean decided(int i) {
            return sites.containsKey(i);
        }

        @Nullable
        public BlockPos site(int i) {
            return sites.get(i);
        }

        public void set(int i, @Nullable BlockPos site) {
            sites.put(i, site == null ? null : site.immutable());
            setDirty();
        }

        /** Forgets every waypoint (tests and the dev command). */
        public void clear() {
            sites.clear();
            setDirty();
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            for (Tag t : tag.getList("Sites", Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                d.sites.put(c.getInt("I"), NbtUtils.readBlockPos(c, "Pos").orElse(null));
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (var e : sites.entrySet()) {
                CompoundTag c = new CompoundTag();
                c.putInt("I", e.getKey());
                if (e.getValue() != null) c.put("Pos", NbtUtils.writeBlockPos(e.getValue()));
                list.add(c);
            }
            tag.put("Sites", list);
            return tag;
        }
    }
}
