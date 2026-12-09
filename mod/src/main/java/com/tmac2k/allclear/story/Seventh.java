package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.entity.SeventhEntity;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.world.Waypoints;
import com.tmac2k.allclear.worldgen.Anchors;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Game plan 10.3, the world side of the Seventh (the boss is {@link SeventhEntity}).
 * <ul>
 *   <li><b>The first grave</b>: the oldest grave the Restless dug, just outside the settlement walls. Raised into the
 *       live world the first time the ground there is loaded, so old worlds get it too, on dry natural ground with no
 *       block entity near, no player time spent there (as {@link Waypoints} does), and enough earth over where the room
 *       will go. Pot, rooted earth, a tall worn headstone, and fresh flowers and a candle: they still visit.</li>
 *   <li><b>The hint</b>: settlers mention it (SettlerTalk); once the Concord is forged a thought says where the
 *       Restless's first grave is (or, for someone who has seen them mourn or been in the facility, once they're back
 *       near the settlement: it isn't worth a detour).</li>
 *   <li><b>The way down</b>: once the cure is in reach, standing at the grave, the ground gives: steps cut by hand lead
 *       down to a room under the field with six more graves and the Seventh, mourning. Checked again at that moment
 *       against whatever's been built since: only untouched terrain is ever cut, another way or a ladder shaft if not.</li>
 *   <li><b>The end of it</b>: killed, {@code seventh_down} (and every Restless near anyone stops a while); calmed with
 *       the Concord, {@code seventh_cured}, which stands in for having seen the Restless mourn on the cure ending. Both
 *       add a line to the ending ({@link #afterEnding}) and leave the first grave's candle.</li>
 * </ul>
 * No quest needed: the grave, the thoughts and the settlers' lines are the whole trail.
 */
public final class Seventh {
    private Seventh() {}

    /** How far out from the settlement's centre the grave is looked for (the wall is at 36). */
    static final int[] RINGS = {52, 62, 74};
    /** Steps down from the grave to the room's floor. */
    public static final int DEPTH = 14;
    /** The room's half width (inside is 15 by 15) and inside height. */
    public static final int HALF = 8, HEIGHT = 7;
    /** The steps: two wide, five clear over each (the Seventh is over a block wide and nearly four tall). */
    public static final int STAIR_WIDTH = 2, STAIR_CLEAR = 5;
    /** How close to the grave a player stands for the way to open (or to notice the grave). */
    static final int OPEN_REACH = 6, NOTICE_REACH = 10;
    /** The area the stair and room cover, round the grave: no block entities or lived-on ground in it when choosing. */
    static final int FOOTPRINT = 2 + DEPTH + 2 * HALF + 2;
    /** Earth over the room's roof the site needs. */
    static final int COVER = 3;

    public static void register(IEventBus bus) {
        bus.addListener(Seventh::onServerTick);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        long t = event.getServer().getTickCount();
        if (t % 40 == 21) placeGrave(level);
        if (t % 20 == 7) for (ServerPlayer p : level.players()) visit(p);
    }

    // ---------------------------------------------------------------- the grave

    /** Raises the first grave once, the first time the ground round the settlement is loaded. */
    public static void placeGrave(ServerLevel level) {
        Data data = Data.get(level);
        if (data.decided) return;
        Optional<BlockPos> center = Anchors.block(level.getSeed(), Anchors.SETTLEMENT);
        if (center.isEmpty()) return;
        BlockPos c = center.get();
        // Someone is at the settlement (its middle and wall are loaded); candidates whose ground isn't loaded yet wait.
        if (!level.hasChunksAt(c.getX() - 48, c.getZ() - 48, c.getX() + 48, c.getZ() + 48)) return;
        BlockPos site = site(level, c, true);
        if (site == null && !allLoaded(level, c)) return;   // a better spot may be in ground not loaded yet
        if (site == null) site = site(level, c, false);   // everything round it built on: still somewhere, never on a block entity
        data.decided = true;
        data.grave = site;
        data.setDirty();
        if (site != null) drawGrave(level, site);
        AllClear.LOGGER.info("[STORY] the first grave: {}", site == null ? "no ground for it" : site);
    }

    /** A dry, natural spot on a ring outside the settlement's wall, the rings and the start angle picked from the seed. */
    @Nullable
    static BlockPos site(ServerLevel level, BlockPos center, boolean strict) {
        double start = new java.util.Random(level.getSeed() ^ 0x5E7E17L).nextDouble() * Math.PI * 2;
        for (int ring : RINGS)
            for (int i = 0; i < 16; i++) {
                double a = start + i * Math.PI / 8;
                int x = center.getX() + (int) Math.round(Math.cos(a) * ring), z = center.getZ() + (int) Math.round(Math.sin(a) * ring);
                if (!level.hasChunksAt(x - FOOTPRINT, z - FOOTPRINT, x + FOOTPRINT, z + FOOTPRINT)) continue;
                BlockPos g = ground(level, x, z);
                if (!level.getFluidState(g).isEmpty() || !level.getFluidState(g.below()).isEmpty()) continue;
                if (!natural(level.getBlockState(g.below()))) continue;
                if (blockEntityNear(level, g, strict ? FOOTPRINT : 3)) continue;
                if (strict && Waypoints.inhabited(level, g, 8)) continue;
                Direction dir = Direction.getNearest(g.getX() - center.getX(), 0, g.getZ() - center.getZ());
                if (!covered(level, room(g, dir))) continue;
                return g;
            }
        return null;
    }

    /** Solid earth at least {@link #COVER} blocks over the room's roof everywhere over it, and no water or lava on top. */
    static boolean covered(ServerLevel level, BlockPos room) {
        int roof = room.getY() + HEIGHT;
        for (int a = -HALF; a <= HALF; a++)
            for (int b = -HALF; b <= HALF; b++) {
                int x = room.getX() + a, z = room.getZ() + b;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                if (top < roof + COVER) return false;
                if (!level.getFluidState(new BlockPos(x, top, z)).isEmpty()) return false;
            }
        return true;
    }

    static boolean allLoaded(ServerLevel level, BlockPos c) {
        int r = RINGS[RINGS.length - 1] + FOOTPRINT;
        return level.hasChunksAt(c.getX() - r, c.getZ() - r, c.getX() + r, c.getZ() + r);
    }

    /** Ground nobody built: soil, stone or sand (not the settlement's paving or a road). */
    static boolean natural(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.STONE) || s.is(Blocks.SAND) || s.is(Blocks.SNOW_BLOCK)
                || s.is(Blocks.GRAVEL) || s.is(Blocks.TERRACOTTA) || s.is(Blocks.RED_SAND);
    }

    /** The first free block over the ground at a column, through plants and leaves. */
    static BlockPos ground(ServerLevel level, int x, int z) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        while (m.getY() > level.getMinBuildHeight()) {
            BlockState below = level.getBlockState(m.below());
            if (below.isAir() || below.canBeReplaced() || below.is(BlockTags.LEAVES)) m.move(0, -1, 0);
            else break;
        }
        return m.immutable();
    }

    /** A chest, sign, furnace... within {@code r} blocks sideways: someone's (or something's) building. */
    static boolean blockEntityNear(ServerLevel level, BlockPos p, int r) {
        for (int cx = (p.getX() - r) >> 4; cx <= (p.getX() + r) >> 4; cx++)
            for (int cz = (p.getZ() - r) >> 4; cz <= (p.getZ() + r) >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockPos b : chunk.getBlockEntities().keySet())
                    if (Math.abs(b.getX() - p.getX()) <= r && Math.abs(b.getZ() - p.getZ()) <= r) return true;
            }
        return false;
    }

    /** Sets a block unless a block entity is there (never anyone's chest, never a story block). */
    static void put(ServerLevel level, BlockPos p, BlockState s) {
        if (level.getBlockEntity(p) != null) return;
        level.setBlock(p, s, Block.UPDATE_CLIENTS);
    }

    /** The oldest grave: rooted earth, a pot, a tall worn headstone, flowers and a candle left on it. */
    public static void drawGrave(ServerLevel level, BlockPos g) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos below = g.offset(dx, -1, dz);
            if (natural(level.getBlockState(below))) put(level, below, (dx == 0 && dz == 0 ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT).defaultBlockState());
        }
        put(level, g, Blocks.DECORATED_POT.defaultBlockState());
        put(level, g.north().below(), Blocks.ROOTED_DIRT.defaultBlockState());
        put(level, g.north(), Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
        put(level, g.north().above(), Blocks.MOSSY_STONE_BRICK_WALL.defaultBlockState());
        if (level.getBlockState(g.east()).canBeReplaced()) put(level, g.east(), Blocks.LILY_OF_THE_VALLEY.defaultBlockState());
        if (level.getBlockState(g.west()).canBeReplaced())
            put(level, g.west(), Blocks.WHITE_CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
    }

    @Nullable
    public static BlockPos grave(ServerLevel level) {
        return Data.get(level).grave;
    }

    // ---------------------------------------------------------------- the trail and the way down

    /** The cure is in reach (Concord forged, here or anywhere in the world), or they've been inside the facility. */
    public static boolean ready(ServerPlayer p) {
        return forged(p) || Story.has(p, "facility_entered");
    }

    static boolean forged(ServerPlayer p) {
        return Story.has(p, "forged_concord") || AllClearState.get(p.level()).has("forged_concord");
    }

    /** How near the settlement a player who hasn't forged the Concord has to be for the hint (it isn't worth a detour). */
    static final int HINT_REACH = 300;

    /**
     * When the hint is due: once the Concord is forged; or, for someone who has seen the Restless mourn or been
     * inside the facility, only once they're back near the settlement (the grave is just outside its wall).
     */
    public static boolean hintDue(ServerPlayer p) {
        if (forged(p)) return true;
        if (!Story.has(p, "saw_mourning") && !Story.has(p, "facility_entered")) return false;
        Optional<BlockPos> c = Anchors.block(p.serverLevel().getSeed(), Anchors.SETTLEMENT);
        if (c.isEmpty()) return false;
        double dx = p.getX() - c.get().getX(), dz = p.getZ() - c.get().getZ();
        return dx * dx + dz * dz < (double) HINT_REACH * HINT_REACH;
    }

    static void visit(ServerPlayer p) {
        if (p.isSpectator() || p.serverLevel().dimension() != ServerLevel.OVERWORLD) return;
        ServerLevel level = p.serverLevel();
        Data data = Data.get(level);
        if (data.grave == null) return;
        int chapter = AllClearState.get(level).getChapter();
        if (data.state.isEmpty() && chapter >= 2 && hintDue(p)) Thoughts.think(p, "seventh_hint");
        double d2 = p.distanceToSqr(data.grave.getCenter());
        if (d2 < NOTICE_REACH * NOTICE_REACH && chapter >= 2) { Thoughts.think(p, "seventh_grave"); Story.award(p, "seventh_grave_seen"); }
        if (!data.opened && d2 < OPEN_REACH * OPEN_REACH && ready(p) && level.getGameTime() >= data.nextTry) {
            data.nextTry = level.getGameTime() + 100;
            if (open(level, data.grave)) {
                p.level().playSound(null, data.grave, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.BLOCKS, 1.5F, 0.6F);
                Thoughts.think(p, data.ladder ? "seventh_open_ladder" : "seventh_open");
            }
        }
        if (data.opened && data.room == null) {   // opened before the room was remembered: where the steps led then
            data.dir = away(level, data.grave);
            data.room = room(data.grave, data.dir);
            data.setDirty();
        }
        if (data.opened && data.room != null && p.distanceToSqr(data.room.getCenter()) < 48 * 48) {
            ensureSeventh(level, data);
            if (inRoom(data.room, p.blockPosition())) { Thoughts.think(p, "seventh_room"); Story.award(p, "seventh_room_seen"); }
        }
    }

    /** Inside the room under the grave (between its walls, floor and roof). */
    public static boolean inRoom(BlockPos room, BlockPos at) {
        return Math.abs(at.getX() - room.getX()) < HALF && Math.abs(at.getZ() - room.getZ()) < HALF
                && at.getY() >= room.getY() && at.getY() < room.getY() + HEIGHT;
    }

    /** The way down from the grave: away from the settlement. */
    static Direction away(ServerLevel level, BlockPos grave) {
        BlockPos c = Anchors.block(level.getSeed(), Anchors.SETTLEMENT).orElse(grave.north());
        return Direction.getNearest(grave.getX() - c.getX(), 0, grave.getZ() - c.getZ());
    }

    /** Where the room's floor centre stands (the first free block over its floor) when the steps go {@code dir}. */
    public static BlockPos room(BlockPos grave, Direction dir) {
        return grave.relative(dir, 2 + DEPTH + HALF).below(DEPTH);
    }

    /** Where the room stands when the way down is a ladder shaft beside the grave: the shaft drops in by its near wall. */
    public static BlockPos ladderRoom(BlockPos grave, Direction dir) {
        return grave.relative(dir, 2 + HALF - 1).below(DEPTH);
    }

    /** Step {@code i} (0 at the top) of the way down: the first of its two blocks (the other is clockwise of it). */
    public static BlockPos stepAt(BlockPos grave, Direction dir, int i) {
        return grave.relative(dir, 2 + i).below(1 + i);
    }

    /** The way down chosen at open time: steps going {@code dir}, or a ladder shaft beside the grave. */
    public record Way(Direction dir, boolean ladder, BlockPos room) {}

    /**
     * Picks the way down, checked against the world as it is now (players may have built round the grave since it was
     * raised): steps the preferred way, then the other three; ground nobody has lived on first, then any whose every
     * block is untouched terrain (so nothing built is cut either way: lived-on time spreads across every chunk round a
     * base, the settlement's included, so on its own it would rule out nearly everywhere); failing all of those, a
     * ladder shaft beside the grave with the room straight below. Null when even that would cut through something built.
     */
    @Nullable
    public static Way chooseWay(ServerLevel level, BlockPos grave, Direction first) {
        Direction[] order = {first, first.getClockWise(), first.getCounterClockWise(), first.getOpposite()};
        for (boolean strict : new boolean[] {true, false})
            for (Direction d : order)
                if (stairsFit(level, grave, d, strict)) return new Way(d, false, room(grave, d));
        for (Direction d : order)
            if (ladderFits(level, grave, d)) return new Way(d, true, ladderRoom(grave, d));
        return null;
    }

    static boolean stairsFit(ServerLevel level, BlockPos grave, Direction dir, boolean strict) {
        Direction side = dir.getClockWise();
        BlockPos room = room(grave, dir);
        BlockPos far = room.relative(dir, HALF).relative(side, HALF).above(HEIGHT + 1);
        BlockPos near = grave.relative(dir, 2).relative(side, -HALF).below(DEPTH + 1);
        if (strict && inhabitedBetween(level, near, far)) return false;
        if (blockEntityBetween(level, grave, near, far.above(STAIR_CLEAR + DEPTH))) return false;
        for (int i = 0; i < DEPTH; i++) {
            BlockPos s = stepAt(grave, dir, i);
            for (int w = -1; w <= STAIR_WIDTH; w++)
                for (int h = -1; h <= STAIR_CLEAR + 1; h++)
                    if (!terrain(level.getBlockState(s.relative(side, w).above(h)))) return false;
        }
        return roomFits(level, room);
    }

    static boolean ladderFits(ServerLevel level, BlockPos grave, Direction dir) {
        BlockPos room = ladderRoom(grave, dir);
        BlockPos shaft = grave.relative(dir, 2);
        for (int y = grave.getY() - 1; y > room.getY() + HEIGHT; y--) {
            BlockPos c = new BlockPos(shaft.getX(), y, shaft.getZ());
            if (!terrain(level.getBlockState(c))) return false;
            for (Direction d : Direction.Plane.HORIZONTAL)
                if (!terrain(level.getBlockState(c.relative(d)))) return false;
        }
        return roomFits(level, room);
    }

    /** Every block the room's shell and inside would cover is untouched terrain (or air or water). */
    static boolean roomFits(ServerLevel level, BlockPos center) {
        int floor = center.getY() - 1;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int a = -HALF; a <= HALF; a++)
            for (int b = -HALF; b <= HALF; b++)
                for (int y = floor; y <= floor + HEIGHT + 1; y++)
                    if (!terrain(level.getBlockState(m.set(center.getX() + a, y, center.getZ() + b)))) return false;
        return true;
    }

    /** Any chunk the box touches has been lived on ({@link Waypoints#inhabited}'s test, over the whole box). */
    static boolean inhabitedBetween(ServerLevel level, BlockPos a, BlockPos b) {
        for (int cx = Math.min(a.getX(), b.getX()) >> 4; cx <= Math.max(a.getX(), b.getX()) >> 4; cx++)
            for (int cz = Math.min(a.getZ(), b.getZ()) >> 4; cz <= Math.max(a.getZ(), b.getZ()) >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk != null && chunk.getInhabitedTime() > Waypoints.INHABITED_LIMIT) return true;
            }
        return false;
    }

    /** A block entity in the box (a block's width round it), other than the first grave's own pot. */
    static boolean blockEntityBetween(ServerLevel level, BlockPos grave, BlockPos a, BlockPos b) {
        int x0 = Math.min(a.getX(), b.getX()) - 1, x1 = Math.max(a.getX(), b.getX()) + 1;
        int z0 = Math.min(a.getZ(), b.getZ()) - 1, z1 = Math.max(a.getZ(), b.getZ()) + 1;
        int y0 = Math.min(a.getY(), b.getY()) - 1, y1 = Math.max(a.getY(), b.getY()) + 1;
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++)
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (BlockPos p : chunk.getBlockEntities().keySet()) {
                    if (p.getX() < x0 || p.getX() > x1 || p.getZ() < z0 || p.getZ() > z1 || p.getY() < y0 || p.getY() > y1) continue;
                    if (p.distManhattan(grave) <= 2) continue;   // the first grave's own pot
                    return true;
                }
            }
        return false;
    }

    /**
     * Untouched ground the way down may cut: soil, stone, sand, gravel, clay, ores, snow and ice, plants, leaves, air
     * and water. Never planks, glass, wool, cobble, logs, paths, farmland or anything else made or placed.
     */
    public static boolean terrain(BlockState s) {
        if (s.isAir()) return true;
        if (s.getBlock() instanceof LiquidBlock) return true;
        if (s.hasBlockEntity()) return false;
        return s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL)
                || s.is(Blocks.CLAY) || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.SANDSTONE) || s.is(Blocks.RED_SANDSTONE)
                || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.SNOW) || s.is(Blocks.POWDER_SNOW) || s.is(Blocks.ICE) || s.is(Blocks.PACKED_ICE)
                || s.is(Blocks.CALCITE) || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.POINTED_DRIPSTONE) || s.is(Blocks.SMOOTH_BASALT)
                || s.is(Tags.Blocks.ORES) || s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.REPLACEABLE_BY_TREES)
                || s.is(BlockTags.CAVE_VINES) || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.SHORT_GRASS) || s.is(Blocks.HANGING_ROOTS)
                || s.is(Blocks.GLOW_LICHEN) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.SEAGRASS) || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT);
    }

    /**
     * Opens the way: the room under the field, the way down to it (two-wide steps if the ground allows, else a
     * ladder shaft), and the Seventh inside, mourning. Once per world; returns false (and does nothing) until the
     * ground it covers is loaded, or while there's no way down that wouldn't cut through something built.
     */
    public static boolean open(ServerLevel level, BlockPos grave) {
        Data data = Data.get(level);
        if (data.opened) return false;
        int r = 2 + DEPTH + 2 * HALF + 2;
        if (!level.hasChunksAt(grave.getX() - r, grave.getZ() - r, grave.getX() + r, grave.getZ() + r)) return false;
        Way way = chooseWay(level, grave, away(level, grave));
        if (way == null) {
            AllClear.LOGGER.info("[STORY] no way under the first grave at {} that wouldn't cut through someone's building", grave);
            return false;
        }
        buildRoom(level, way.room(), way.dir());
        if (way.ladder()) buildLadder(level, grave, way.dir());
        else {
            buildSteps(level, grave, way.dir());
            door(level, way.room(), way.dir());
        }
        data.opened = true;
        data.room = way.room();
        data.dir = way.dir();
        data.ladder = way.ladder();
        data.setDirty();
        ensureSeventh(level, data);
        AllClear.LOGGER.info("[STORY] the way under the first grave opened at {} ({} {}, room {})", grave,
                way.ladder() ? "ladder" : "steps", way.dir(), way.room());
        return true;
    }

    /** The door: the last steps come down through the room's near wall, two wide and tall enough for it. */
    static void door(ServerLevel level, BlockPos room, Direction dir) {
        BlockPos door = room.relative(dir, -HALF);
        for (int w = 0; w < STAIR_WIDTH; w++)
            for (int h = 0; h < STAIR_CLEAR; h++) put(level, door.relative(dir.getClockWise(), w).above(h), Blocks.AIR.defaultBlockState());
    }

    /**
     * Dev ({@code /allclear dev seventh}): the grave, steps and room at {@code grave}, steps going {@code dir}, and the
     * Seventh mourning inside, with no checks and no saved state (for screenshots). Returns the room's floor centre.
     */
    public static BlockPos devBuild(ServerLevel level, BlockPos grave, Direction dir) {
        drawGrave(level, grave);
        BlockPos room = room(grave, dir);
        buildRoom(level, room, dir);
        buildSteps(level, grave, dir);
        door(level, room, dir);
        if (level.getDifficulty() != Difficulty.PEACEFUL) {
            SeventhEntity s = StoryItems.SEVENTH.get().spawn(level, room, MobSpawnType.EVENT);
            if (s != null) {
                s.setHome(room);
                s.startMourning(dir.toYRot());
            }
        }
        return room;
    }

    /**
     * The Seventh in its room, mourning, if it should be there and isn't. It counts as spawned only once it's still
     * alive a moment later (on Peaceful it's gone at once; it comes back on a later visit on another difficulty).
     */
    public static void ensureSeventh(ServerLevel level, Data data) {
        if (!data.opened || data.spawned || !data.state.isEmpty() || data.room == null) return;
        if (data.pending != null) {
            Entity e = level.getEntity(data.pending);
            data.pending = null;
            if (e instanceof SeventhEntity && e.isAlive()) {
                data.spawned = true;
                data.setDirty();
                return;
            }
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL || !level.isLoaded(data.room)) return;
        if (!level.getEntitiesOfClass(SeventhEntity.class, new AABB(data.room).inflate(24)).isEmpty()) {
            data.spawned = true;
            data.setDirty();
            return;
        }
        SeventhEntity s = StoryItems.SEVENTH.get().spawn(level, data.room, MobSpawnType.EVENT);
        if (s == null) return;
        s.setHome(data.room);
        Direction dir = data.dir == null ? Direction.NORTH : data.dir;
        s.startMourning(dir.toYRot());   // facing away from the door
        data.pending = s.getUUID();
    }

    /** Steps two wide with five clear above, cut by hand from beside the grave down to the room's door, propped where loose. */
    public static void buildSteps(ServerLevel level, BlockPos grave, Direction dir) {
        Direction side = dir.getClockWise();
        BlockState step = Blocks.MUD_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, dir.getOpposite());
        for (int i = 0; i < DEPTH; i++) {
            BlockPos s = stepAt(grave, dir, i);
            for (int w = 0; w < STAIR_WIDTH; w++) {
                BlockPos c = s.relative(side, w);
                put(level, c, step);
                for (int h = 1; h <= STAIR_CLEAR; h++) put(level, c.above(h), Blocks.AIR.defaultBlockState());
                prop(level, c.above(STAIR_CLEAR + 1), STAIR_CLEAR + 1);
                prop(level, c.below(), 0);
            }
            for (int h = 0; h <= STAIR_CLEAR + 1; h++) {
                prop(level, s.relative(side.getOpposite()).above(h), h);
                prop(level, s.relative(side, STAIR_WIDTH).above(h), h);
            }
            if (i % 4 == 3) put(level, s.relative(side).above(STAIR_CLEAR), Blocks.HANGING_ROOTS.defaultBlockState());
        }
    }

    /** The fallback way down: a one-block shaft beside the grave, a ladder all the way to the room's floor. */
    static void buildLadder(ServerLevel level, BlockPos grave, Direction dir) {
        BlockPos room = ladderRoom(grave, dir);
        BlockPos shaft = grave.relative(dir, 2);
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, dir);
        for (int y = grave.getY() - 1; y >= room.getY(); y--) {
            BlockPos c = new BlockPos(shaft.getX(), y, shaft.getZ());
            if (y > room.getY() + HEIGHT) {
                BlockPos wall = c.relative(dir.getOpposite());
                if (!level.getBlockState(wall).isFaceSturdy(level, wall, dir)) put(level, wall, Blocks.PACKED_MUD.defaultBlockState());
                for (Direction d : Direction.Plane.HORIZONTAL) if (d != dir.getOpposite()) prop(level, c.relative(d), 1);
            }
            put(level, c, ladder);
        }
    }

    /** Shores up a step's side, roof or bed where it would flood or fall in; leaves solid rock and open sky alone. */
    static void prop(ServerLevel level, BlockPos p, int h) {
        BlockState s = level.getBlockState(p);
        boolean loose = !level.getFluidState(p).isEmpty() || s.is(Blocks.SAND) || s.is(Blocks.RED_SAND) || s.is(Blocks.GRAVEL)
                || (s.isAir() && !level.canSeeSky(p));
        if (loose && !s.is(Blocks.HANGING_ROOTS)) put(level, p, Blocks.PACKED_MUD.defaultBlockState());
    }

    /**
     * The room: a mud-brick shell, a floor of turned earth, six graves in a ring with their candles out, one candle lit
     * on the floor in front of where the Seventh mourns, roots overhead.
     */
    static void buildRoom(ServerLevel level, BlockPos center, Direction dir) {
        Direction side = dir.getClockWise();
        int floor = center.getY() - 1;
        for (int a = -HALF; a <= HALF; a++)
            for (int b = -HALF; b <= HALF; b++)
                for (int y = floor; y <= floor + HEIGHT + 1; y++) {
                    BlockPos p = new BlockPos(center.getX(), y, center.getZ()).relative(dir, a).relative(side, b);
                    boolean shell = Math.abs(a) == HALF || Math.abs(b) == HALF || y == floor || y == floor + HEIGHT + 1;
                    BlockState s;
                    if (!shell) s = Blocks.AIR.defaultBlockState();
                    else if (y == floor) s = ((a * 7 + b * 13) & 3) == 0 ? Blocks.ROOTED_DIRT.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
                    else if (y == floor + HEIGHT + 1) s = Blocks.MUD_BRICKS.defaultBlockState();
                    else s = ((a + b + y) % 5 == 0) ? Blocks.PACKED_MUD.defaultBlockState() : Blocks.MUD_BRICKS.defaultBlockState();
                    put(level, p, s);
                }
        // The six who came before it: a ring of graves, each a pot on rooted earth with a headstone behind, candle out.
        for (int i = 0; i < 6; i++) {
            double ang = i * Math.PI / 3 + Math.PI / 6;
            int a = (int) Math.round(Math.cos(ang) * 5), b = (int) Math.round(Math.sin(ang) * 5);
            BlockPos pot = center.relative(dir, a).relative(side, b);
            put(level, pot.below(), Blocks.ROOTED_DIRT.defaultBlockState());
            put(level, pot, Blocks.DECORATED_POT.defaultBlockState());
            int oa = Integer.signum(a), ob = Integer.signum(b);
            BlockPos stone = Math.abs(a) >= Math.abs(b) ? pot.relative(dir, oa) : pot.relative(side, ob);
            put(level, stone, Blocks.MUD_BRICK_WALL.defaultBlockState());
            put(level, stone.above(), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, false));
        }
        // The one still lit, on the floor in front of it (it faces away from the door).
        // Four wicks, not one: a single candle left the room black under shaders (shot review 0121).
        put(level, center.relative(dir, 2), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true));
        for (int[] o : new int[][] {{-3, -3}, {3, 3}, {-3, 3}, {3, -3}, {0, -6}, {0, 6}})
            put(level, center.relative(dir, o[0]).relative(side, o[1]).above(HEIGHT - 1), Blocks.HANGING_ROOTS.defaultBlockState());
        // Glow lichen grown over the ceiling among the roots, so the ring of graves and the walls read in the dark.
        BlockState lichen = Blocks.GLOW_LICHEN.defaultBlockState().setValue(net.minecraft.world.level.block.MultifaceBlock.getFaceProperty(Direction.UP), true);
        for (int[] o : new int[][] {{-5, 0}, {5, 0}, {0, -4}, {0, 4}, {-6, -5}, {6, 5}, {-6, 5}, {6, -5}, {-1, 0}})
            put(level, center.relative(dir, o[0]).relative(side, o[1]).above(HEIGHT - 1), lichen);
    }

    // ---------------------------------------------------------------- how it ends

    /** It turned: everyone in the room learns it can hear them now (only if they carry the Concord). */
    public static void turned(ServerPlayer p) {
        boolean concord = p.getInventory().contains(new ItemStack(StoryItems.CONCORD_BELL.get()))
                || p.getInventory().contains(new ItemStack(StoryItems.CONCORD_INGOT.get()));
        Thoughts.think(p, concord ? "seventh_turned_concord" : "seventh_turned");
    }

    /** The first grave's candle: what's left of the Seventh, either way it ends (its loot table drops the same). */
    public static ItemStack trophy() {
        ItemStack c = new ItemStack(Items.WHITE_CANDLE);
        c.set(DataComponents.ITEM_NAME, Component.translatable("item.allclear.first_grave_candle"));
        c.set(DataComponents.LORE, new ItemLore(List.of(
                Component.translatable("item.allclear.first_grave_candle.lore").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC))));
        c.set(DataComponents.RARITY, Rarity.RARE);
        return c;
    }

    public static boolean isTrophy(ItemStack s) {
        return s.is(Items.WHITE_CANDLE) && s.get(DataComponents.ITEM_NAME) != null
                && s.get(DataComponents.ITEM_NAME).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && t.getKey().equals("item.allclear.first_grave_candle");
    }

    /** Calmed with the Concord: the cure. Nothing to loot, but the one who calmed it is left the first grave's candle. */
    public static void cured(ServerLevel level, SeventhEntity s, ServerPlayer by) {
        Data data = Data.get(level);
        data.state = "cured";
        data.setDirty();
        AllClearState.get(level).firstTime("seventh_cured");
        for (ServerPlayer p : witnesses(level, s, by)) {
            if (Story.award(p, "seventh_cured")) { Thoughts.think(p, "seventh_cured"); Story.bell(p); }
        }
        ItemStack candle = trophy();
        if (!by.getInventory().add(candle)) by.drop(candle, false);
        AllClear.LOGGER.info("[STORY] the Seventh calmed by {}", by.getGameProfile().getName());
    }

    /** How long, and how far from anyone, every Restless stops when the Seventh dies. */
    public static final int STILL_TICKS = 200, STILL_RANGE = 128;

    /** Killed: and for a while every Restless near anyone in the world stands where it is, the call gone out of it. */
    public static void down(ServerLevel level, SeventhEntity s, @Nullable ServerPlayer killer) {
        Data data = Data.get(level);
        data.state = "down";
        data.setDirty();
        AllClearState.get(level).firstTime("seventh_down");
        ServerLevel world = level.getServer().overworld();
        java.util.Set<RestlessEntity> still = new java.util.HashSet<>();
        for (ServerPlayer p : world.players())
            still.addAll(world.getEntitiesOfClass(RestlessEntity.class, p.getBoundingBox().inflate(STILL_RANGE),
                    r -> r != s && r.isAlive() && !(r instanceof SeventhEntity)));
        for (RestlessEntity r : still) {
            r.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STILL_TICKS, 254, false, true));
            r.mournAt(r.blockPosition(), STILL_TICKS);   // drops its target and won't take another while it lasts
            r.clearNoise();
        }
        for (ServerPlayer p : witnesses(level, s, killer)) {
            if (Story.award(p, "seventh_down")) { Thoughts.think(p, "seventh_down"); Story.bell(p); }
        }
    }

    static java.util.Set<ServerPlayer> witnesses(ServerLevel level, SeventhEntity s, @Nullable ServerPlayer by) {
        java.util.Set<ServerPlayer> out = new java.util.LinkedHashSet<>(level.getEntitiesOfClass(ServerPlayer.class, new AABB(s.blockPosition()).inflate(48),
                p -> !p.isSpectator()));
        if (by != null) out.add(by);
        return out;
    }

    /** A Concord Bell rung: any Seventh close enough to hear it. Returns true if one was calmed. */
    public static boolean bell(ServerPlayer by) {
        boolean any = false;
        for (SeventhEntity s : by.level().getEntitiesOfClass(SeventhEntity.class, by.getBoundingBox().inflate(16)))
            any |= s.concord(by);
        return any;
    }

    // ---------------------------------------------------------------- the endings (Endings hooks)

    /** The Seventh calmed counts for having seen the Restless mourn: you stood in their oldest grief. */
    public static boolean cured(ServerPlayer p) {
        return Story.has(p, "seventh_cured");
    }

    /** One more line on the ending: for whoever calmed the Seventh, or for everyone once it's been killed. */
    public static void afterEnding(ServerPlayer p, String ending) {
        boolean down = "down".equals(Data.get(p.serverLevel()).state) || Story.has(p, "seventh_down");
        if (ending.equals("cure") && cured(p)) Thoughts.speak(p, "ending_cure_seventh", 0);
        else if (ending.equals("cure") && down) Thoughts.speak(p, "ending_cure_seventh_down", 0);
        else if (ending.equals("fight") && down) Thoughts.speak(p, "ending_fight_seventh_down", 0);
    }

    // ---------------------------------------------------------------- saved

    public static final class Data extends SavedData {
        private static final String NAME = "allclear_seventh";
        public boolean decided, opened, spawned, ladder;
        @Nullable public BlockPos grave, room;
        @Nullable public Direction dir;
        /** "" while it lives (or hasn't been met), "down" or "cured". */
        public String state = "";
        /** The Seventh just spawned, not yet seen alive a moment later (not saved). */
        @Nullable UUID pending;
        /** No new try at opening the way before this game time (not saved). */
        long nextTry;

        public static Data get(ServerLevel level) {
            return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), NAME);
        }

        /** Forgets everything (tests). */
        public void clear() {
            decided = opened = spawned = ladder = false;
            grave = room = null;
            dir = null;
            state = "";
            pending = null;
            nextTry = 0;
            setDirty();
        }

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            d.decided = tag.getBoolean("Decided");
            d.opened = tag.getBoolean("Opened");
            d.spawned = tag.getBoolean("Spawned");
            d.ladder = tag.getBoolean("Ladder");
            d.state = tag.getString("State");
            if (tag.contains("Grave")) d.grave = BlockPos.of(tag.getLong("Grave"));
            if (tag.contains("Room")) d.room = BlockPos.of(tag.getLong("Room"));
            if (tag.contains("Dir")) d.dir = Direction.from2DDataValue(tag.getInt("Dir"));
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putBoolean("Decided", decided);
            tag.putBoolean("Opened", opened);
            tag.putBoolean("Spawned", spawned);
            tag.putBoolean("Ladder", ladder);
            tag.putString("State", state);
            if (grave != null) tag.putLong("Grave", grave.asLong());
            if (room != null) tag.putLong("Room", room.asLong());
            if (dir != null) tag.putInt("Dir", dir.get2DDataValue());
            return tag;
        }
    }
}
