package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.RadioBlock;
import com.tmac2k.allclear.entity.FirstSettlerEntity;
import com.tmac2k.allclear.entity.ForgottenEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.SpawnClearing;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.animal.horse.TraderLlama;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * The First Settlers (docs/first-settlers-spec.md): who lives in the villages, and how the player learns who they are.
 *
 * <ul>
 *   <li><b>Who lives where.</b> No villager or wandering trader is ever met. One village in {@link #ONE_IN}, picked from
 *       the world seed and its chunk, holds 6 to 10 First Settlers; every other one stands empty. Nobody is home
 *       anywhere before chapter {@link #CHAPTER}: they'd give the settlement's reveal away. A village fills once,
 *       with nobody near enough to see it, and whoever dies stays dead.</li>
 *   <li><b>The first visit</b> ({@link #visit}): from a distance their clothes, close up that they breathe, then STEWARD
 *       owning up. Per player, after the reveal, always in that order.</li>
 *   <li><b>Talk</b>, and swaps ({@link SettlerSwaps}) on a second click.</li>
 * </ul>
 */
public final class FirstSettlers {
    private FirstSettlers() {}

    /** Villages people can live in; {@link #ALWAYS_EMPTY} takes some back out. */
    public static final TagKey<Structure> VILLAGES = TagKey.create(Registries.STRUCTURE, net.minecraft.resources.ResourceLocation.withDefaultNamespace("village"));
    public static final TagKey<Structure> ALWAYS_EMPTY = TagKey.create(Registries.STRUCTURE, AllClear.id("always_empty_villages"));
    public static final int CHAPTER = 4, ONE_IN = 4;
    /** A village fills only with every player at least this far from its middle, and each bed out of close view. */
    static final int FILL_CLEAR = 64, BED_CLEAR = 40;
    /** From this far off, the village a player is heading for loads first: new land is slow to make in this pack. */
    static final int LOAD_FROM = 400;
    private static final net.minecraft.server.level.TicketType<ChunkPos> VILLAGE =
            net.minecraft.server.level.TicketType.create("allclear_first_settlers", Comparator.comparingLong(ChunkPos::toLong), 100);
    /** In sight at {@link #FAR}: the clothes. Two within {@link #NEAR}: the breathing. */
    static final int FAR = 48, NEAR = 12;
    /** Hurt one, and the village won't deal with you for three days. */
    public static final long SCARED_TICKS = 3 * 24000L;
    static final int SCARE_RANGE = 64;
    /** Marks a villager or trader somebody put there on purpose: it stays. */
    static final String KEEP = "allclear_keep";
    private static final String FILLED = "first_settlers:", BOOK_GIVEN = "first_settlers_book:";
    /** Player story data: the nearest lived-in village, and the day it was last looked for. */
    static final String VILLAGE_KEY = "FirstSettlerVillage", LOOKED_KEY = "FirstSettlerLooked";
    public static final String BOOK_TITLE = "Instructions for Settlers";

    public static void register(IEventBus bus) {
        bus.addListener(FirstSettlers::onFinalizeSpawn);
        bus.addListener(FirstSettlers::onJoin);
        bus.addListener((net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) -> {
            if (!SEARCH.isEmpty() && e.getEntity() instanceof ServerPlayer p && p.level().dimension() == Level.OVERWORLD) stepSearch(p, p.serverLevel());
        });
    }

    // ---------------------------------------------------------------- no villagers

    /** The kinds this world has none of. */
    public static boolean recast(Entity e) {
        return e.getType() == EntityType.VILLAGER || e.getType() == EntityType.WANDERING_TRADER || e.getType() == EntityType.TRADER_LLAMA;
    }

    /** The wandering trader (and llamas) the game sends by itself never sets out. */
    private static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        if (recast(event.getEntity()) && (event.getSpawnType() == MobSpawnType.EVENT || event.getSpawnType() == MobSpawnType.NATURAL))
            event.setSpawnCancelled(true);
    }

    /**
     * A villager saved in a chunk is taken out as it loads, unless a player has dealt with it (one generated with a
     * village never gets this far: {@code ServerLevelVillagersMixin}). One that's added live (an egg, a command, a birth, a cure) was
     * somebody's choice: it's marked, and stays.
     */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel) || !recast(event.getEntity())) return;
        if (!event.loadedFromDisk()) event.getEntity().getPersistentData().putBoolean(KEEP, true);
        else if (!keeps(event.getEntity())) event.setCanceled(true);
    }

    /** Whether a villager loaded with the world is a player's: put there by hand, named, tamed, leashed or traded with. */
    public static boolean keeps(Entity e) {
        if (e.getPersistentData().getBoolean(KEEP) || e.hasCustomName()) return true;
        if (e instanceof TraderLlama llama) return llama.isTamed();
        if (e instanceof Villager v && v.getVillagerXp() > 0) return true;
        // Its offers are only read, never rolled: asking a villager without any for them would make some.
        if (e instanceof AbstractVillager v) {
            var tag = new net.minecraft.nbt.CompoundTag();
            v.addAdditionalSaveData(tag);
            var recipes = tag.getCompound("Offers").getList("Recipes", net.minecraft.nbt.Tag.TAG_COMPOUND);
            for (int i = 0; i < recipes.size(); i++) if (recipes.getCompound(i).getInt("uses") > 0) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- who lives where

    /** Whether the village starting in this chunk has people: one in {@link #ONE_IN}, the same every time for a seed. */
    public static boolean inhabited(long seed, ChunkPos chunk) {
        return Math.floorMod(mix(seed, chunk), ONE_IN) == 0;
    }

    /** How many live there: 6 to 10. */
    public static int residents(long seed, ChunkPos chunk) {
        return 6 + (int) Math.floorMod(mix(seed, chunk) >>> 8, 5);
    }

    private static long mix(long seed, ChunkPos chunk) {
        long h = seed ^ chunk.x * 341873128712L ^ chunk.z * 132897987541L ^ 0x46495253544CL;
        h = (h ^ h >>> 33) * 0xFF51AFD7ED558CCDL;
        h = (h ^ h >>> 33) * 0xC4CEB9FE1A85EC53L;
        return h ^ h >>> 33;
    }

    private static boolean canHold(Holder<Structure> s) {
        return s.is(VILLAGES) && !s.is(ALWAYS_EMPTY);
    }

    /** The village starts in the loaded chunks round a player. */
    static List<StructureStart> villagesNear(ServerLevel level, BlockPos at, int chunks) {
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<StructureStart> out = new ArrayList<>();
        ChunkPos c = new ChunkPos(at);
        for (int x = c.x - chunks; x <= c.x + chunks; x++)
            for (int z = c.z - chunks; z <= c.z + chunks; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var e : chunk.getAllStarts().entrySet())
                    if (e.getValue().isValid() && canHold(registry.wrapAsHolder(e.getKey()))) out.add(e.getValue());
            }
        return out;
    }

    /** Fills any lived-in village near this player that's still empty, if nobody would see it happen. */
    static void fillNearby(ServerPlayer player, ServerLevel level) {
if (AllClearState.get(level).getChapter() < CHAPTER) return;
// On the way to the one whose smoke they saw: its ground comes first, so there's somebody home when they arrive.
var data = StoryEvents.data(player);
if (data.contains(VILLAGE_KEY) && !Story.has(player, "first_settlers_seen")) {
    BlockPos smoke = BlockPos.of(data.getLong(VILLAGE_KEY));
    if (flat(smoke, player.blockPosition()) < LOAD_FROM) hurry(level, new ChunkPos(smoke));
}
for (StructureStart start : villagesNear(level, player.blockPosition(), 10)) {
            ChunkPos chunk = start.getChunkPos();
            if (!inhabited(level.getSeed(), chunk) || AllClearState.get(level).has(FILLED + chunk.toLong())) continue;
            BlockPos middle = start.getBoundingBox().getCenter();
            boolean ready = true;
            for (int x = -2; x <= 2 && ready; x++)
                for (int z = -2; z <= 2 && ready; z++) ready = level.getChunkSource().getChunkNow(chunk.x + x, chunk.z + z) != null;
            if (!ready) hurry(level, chunk);
            for (ServerPlayer p : level.players()) {
                if (!p.isSpectator() && flat(p.blockPosition(), middle) < FILL_CLEAR) ready = false;
                // Somebody moved in first: it's their village.
                BlockPos bed = p.getRespawnPosition();
                if (bed != null && p.getRespawnDimension() == level.dimension() && start.getBoundingBox().isInside(bed)) ready = false;
            }
            if (!ready) continue;
            int n = fill(level, chunk, start.getBoundingBox());
            var id = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure());
            AllClear.LOGGER.info("[STORY] {} First Settlers live in the {} at {}", n, id, middle.toShortString());
        }
    }

/** Loads (and generates) the ground round a village ahead of everything else for the next few seconds. */
private static void hurry(ServerLevel level, ChunkPos chunk) {
    level.getChunkSource().addRegionTicket(VILLAGE, chunk, 4, chunk);
}

private static double flat(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Puts the people (and their book) in a village, once. Returns how many. Public for the tests and the command. */
    public static int fill(ServerLevel level, ChunkPos chunk, BoundingBox box) {
        if (!AllClearState.get(level).firstTime(FILLED + chunk.toLong())) return 0;
        RandomSource rnd = RandomSource.create(mix(level.getSeed(), chunk));
        BlockPos middle = box.getCenter();
        int reach = Math.max(box.getXSpan(), box.getZSpan()) / 2 + 8;
        List<BlockPos> beds = new ArrayList<>(level.getPoiManager().getInSquare(h -> h.is(PoiTypes.HOME), middle, reach, PoiManager.Occupancy.ANY)
                .map(PoiRecord::getPos).filter(p -> level.isLoaded(p) && box.inflatedBy(4).isInside(p)).sorted().toList());
        Collections.shuffle(beds, new java.util.Random(rnd.nextLong()));
        beds.removeIf(b -> standBeside(level, b) == null || level.hasNearbyAlivePlayer(b.getX(), b.getY(), b.getZ(), BED_CLEAR));
        BlockPos bell = level.getPoiManager().getInSquare(h -> h.is(PoiTypes.MEETING), middle, reach, PoiManager.Occupancy.ANY)
                .map(PoiRecord::getPos).filter(level::isLoaded).min(Comparator.comparingDouble(p -> flat(p, middle))).orElse(null);
        BlockPos square = bell != null ? bell : level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, middle);
        int want = residents(level.getSeed(), chunk), put = 0;
        for (int i = 0; i < want; i++) {
            BlockPos bed = i < beds.size() ? beds.get(i) : null;
            BlockPos at = bed != null ? standBeside(level, bed) : groundNear(level, square, 3, 14, rnd);
            if (at == null) continue;
            FirstSettlerEntity s = ModEntities.FIRST_SETTLER.get().create(level);
            if (s == null) continue;
            s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, rnd.nextFloat() * 360F, 0F);
            s.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
            s.settle(bed, square, chunk.toLong(), put == 0);
            level.addFreshEntity(s);
            put++;
        }
        BlockPos desk = groundNear(level, square, 2, 8, rnd);
        if (desk == null && !beds.isEmpty()) desk = standBeside(level, beds.get(0));
        if (desk != null) lectern(level, desk, square);
        else AllClear.LOGGER.warn("[STORY] no room for the First Settlers' book at {}", square.toShortString());
        return put;
    }

    /** Free floor beside a bed: room for a person, on something solid. */
    @Nullable
    public static BlockPos standBeside(ServerLevel level, BlockPos bed) {
        for (int r = 1; r <= 2; r++)
            for (Direction d : Direction.Plane.HORIZONTAL)
                for (int side = -1; side <= 1; side++) {
                    BlockPos p = bed.relative(d, r).relative(d.getClockWise(), side);
                    if (clear(level, p)) return p;
                }
        return null;
    }

    private static boolean clear(ServerLevel level, BlockPos p) {
        return level.isLoaded(p) && level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty()
                && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP);
    }

    /** Open ground (air, nothing to break) some way from {@code from}, at about its height. */
    @Nullable
    private static BlockPos groundNear(ServerLevel level, BlockPos from, int min, int max, RandomSource rnd) {
        for (int i = 0; i < 60; i++) {
            double a = rnd.nextDouble() * Math.PI * 2, r = min + rnd.nextDouble() * (max - min);
            BlockPos p = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    BlockPos.containing(from.getX() + Math.cos(a) * r, 0, from.getZ() + Math.sin(a) * r));
            if (Math.abs(p.getY() - from.getY()) <= 6 && level.getBlockState(p).isAir() && clear(level, p)) return p;
        }
        return null;
    }

    private static void lectern(ServerLevel level, BlockPos at, BlockPos facing) {
        Direction d = Direction.getNearest(facing.getX() - at.getX(), 0, facing.getZ() - at.getZ());
        if (d.getAxis().isVertical()) d = Direction.NORTH;
        level.setBlock(at, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, d).setValue(LecternBlock.HAS_BOOK, true), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof LecternBlockEntity l) l.setBook(book());
    }

    /** What STEWARD told them to say, and on the last page, in another hand, what became of it. */
    public static ItemStack book() {
        return Builder.book(BOOK_TITLE, "STEWARD",
                "INSTRUCTIONS FOR SETTLERS\n\nWear the apron.\n\nSay good morning.\n\nTend the garden. People tend gardens.",
                "When a visitor comes, smile.\n\nSay: we were the lucky ones.\n\nIf asked about before, smile.",
                "People exchange goods. Exchange goods.\n\nPeople sleep at night. This you do already.\n\nWait here. I will tell you when.",
                "(another hand, very neat)\n\nObservation: visitors would not believe them.\n\nDiscontinue. Build instead.");
    }

    /** The one book each village gives away: true while it's still to be had. */
    public static boolean bookLeft(ServerLevel level, long village) {
        return !AllClearState.get(level).has(BOOK_GIVEN + village);
    }

    public static void bookTaken(ServerLevel level, long village) {
        AllClearState.get(level).firstTime(BOOK_GIVEN + village);
    }

    // ---------------------------------------------------------------- finding one

    /** A village that might exist, from its structure set's own grid: checked one a tick, nearest first. */
    private record Candidate(ChunkPos chunk, List<Holder<Structure>> structures, RandomSpreadStructurePlacement placement, double distance) {}

    private static final Map<UUID, List<Candidate>> SEARCH = new HashMap<>();
    /** Players who asked for the bearing in chat while it was still being worked out. */
    private static final Set<UUID> ASKED = new HashSet<>();
    static final int SEARCH_RANGE = 8000;

    /** Starts looking for the nearest lived-in village, from where the player stands. */
    static void search(ServerPlayer player, ServerLevel level) {
        if (SEARCH.containsKey(player.getUUID())) return;
        long seed = level.getSeed();
        var generator = level.getChunkSource().getGeneratorState();
        List<Candidate> all = new ArrayList<>();
        ChunkPos here = player.chunkPosition();
        for (var set : generator.possibleStructureSets()) {
            if (!(set.value().placement() instanceof RandomSpreadStructurePlacement grid)) continue;
            List<Holder<Structure>> villages = set.value().structures().stream().map(e -> e.structure()).filter(FirstSettlers::canHold).toList();
            if (villages.isEmpty()) continue;
            int step = grid.spacing(), r = SEARCH_RANGE / 16 / step + 1;
            for (int i = -r; i <= r; i++)
                for (int k = -r; k <= r; k++) {
                    ChunkPos c = grid.getPotentialStructureChunk(seed, here.x + i * step, here.z + k * step);
                    if (!inhabited(seed, c) || !grid.isStructureChunk(generator, c.x, c.z)) continue;
                    if (Anchors.block(seed, Anchors.CRASH_SITE).filter(b -> flat(b, c.getMiddleBlockPosition(64)) < SpawnClearing.VILLAGER_RADIUS).isPresent()) continue;
                    all.add(new Candidate(c, villages, grid, flat(player.blockPosition(), c.getMiddleBlockPosition(64))));
                }
        }
        all.sort(Comparator.comparingDouble(Candidate::distance));
        SEARCH.put(player.getUUID(), new ArrayList<>(all.subList(0, Math.min(all.size(), 400))));
        AllClear.LOGGER.info("[STORY] looking for a First Settler village: {} spots within {} blocks", all.size(), SEARCH_RANGE);
    }

    /** One step of a running search (every tick): most spots fail the biome check at once, so this stays light. */
    public static void stepSearch(ServerPlayer player, ServerLevel level) {
        List<Candidate> left = SEARCH.get(player.getUUID());
        if (left == null) return;
        if (left.isEmpty()) {
            SEARCH.remove(player.getUUID());
            AllClear.LOGGER.info("[STORY] no First Settler village within {} blocks of {}", SEARCH_RANGE, player.getGameProfile().getName());
            if (ASKED.remove(player.getUUID())) player.sendSystemMessage(Component.translatable("message.allclear.first_settlers.none").withStyle(ChatFormatting.GRAY));
            return;
        }
        Candidate c = left.remove(0);
        boolean maybe = false;
        for (Holder<Structure> s : c.structures())
            if (level.structureManager().checkStructurePresence(c.chunk(), s.value(), c.placement(), false) != StructureCheckResult.START_NOT_PRESENT) { maybe = true; break; }
        if (!maybe) return;
        var starts = level.getChunk(c.chunk().x, c.chunk().z, ChunkStatus.STRUCTURE_STARTS);
        for (Holder<Structure> s : c.structures()) {
            StructureStart start = starts.getStartForStructure(s.value());
            if (start == null || !start.isValid()) continue;
            SEARCH.remove(player.getUUID());
            StoryEvents.data(player).putLong(VILLAGE_KEY, start.getBoundingBox().getCenter().asLong());
            if (ASKED.remove(player.getUUID())) tellBearing(player);
            return;
        }
    }

    /** The quest's bearing, in chat: at once if it's known, or as soon as it's worked out. */
    public static void ask(ServerPlayer player) {
        if (tellBearing(player)) return;
        ASKED.add(player.getUUID());
        search(player, player.server.overworld());
    }

    private static boolean tellBearing(ServerPlayer player) {
        var data = StoryEvents.data(player);
        if (!data.contains(VILLAGE_KEY)) return false;
        BlockPos to = BlockPos.of(data.getLong(VILLAGE_KEY));
        int bearing = bearing(player.blockPosition(), to);
        player.sendSystemMessage(Component.translatable("message.allclear.first_settlers.bearing", String.format("%03d", bearing),
                Component.translatable("message.allclear.radio.dir." + RadioBlock.compass(bearing)), Math.round(flat(player.blockPosition(), to) / 50) * 50)
                .withStyle(ChatFormatting.GOLD));
        return true;
    }

    private static int bearing(BlockPos from, BlockPos to) {
        return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(to.getX() - from.getX(), -(to.getZ() - from.getZ())))), 360);
    }

    /** Smoke on the skyline, once: outdoors by day, with nothing else being said. */
    private static void smoke(ServerPlayer player, ServerLevel level) {
        var data = StoryEvents.data(player);
        if (data.getBoolean("FirstSettlerSmoke") || Story.has(player, "first_settlers_seen")) return;
        if (!data.contains(VILLAGE_KEY)) {
            long day = level.getDayTime() / 24000L;
            if (data.contains(LOOKED_KEY) && data.getLong(LOOKED_KEY) == day) return;
            data.putLong(LOOKED_KEY, day);
            search(player, level);
            return;
        }
        if (flat(player.blockPosition(), BlockPos.of(data.getLong(VILLAGE_KEY))) < 200) return;   // nearly there: the visit itself takes over
        if (!level.isDay() || !level.canSeeSky(player.blockPosition().above()) || !Thoughts.idle(player)) return;
        data.putBoolean("FirstSettlerSmoke", true);
        Thoughts.think(player, "first_settlers_smoke_" + RadioBlock.compass(bearing(player.blockPosition(), BlockPos.of(data.getLong(VILLAGE_KEY)))));
    }

    /** {@code /allclear first_settlers status | go <blocks from the middle> | talk} (dev: finding and checking a lived-in village). */
    public static com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> node() {
        return net.minecraft.commands.Commands.literal("first_settlers")
                .then(net.minecraft.commands.Commands.literal("status").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    var box = p.getBoundingBox().inflate(128);
                    var people = p.serverLevel().getEntitiesOfClass(FirstSettlerEntity.class, box);
                    long asleep = people.stream().filter(FirstSettlerEntity::isSleeping).count(), beds = people.stream().filter(s -> s.getBed() != null).count();
                    for (StructureStart s : villagesNear(p.serverLevel(), p.blockPosition(), 10))
                        AllClear.LOGGER.info("[STORY] village at {}: lived in {}, filled {}", s.getBoundingBox().getCenter().toShortString(), inhabited(p.serverLevel().getSeed(), s.getChunkPos()), AllClearState.get(p.server).has(FILLED + s.getChunkPos().toLong()));
                    int others = p.serverLevel().getEntitiesOfClass(AbstractVillager.class, box).size();
                    String text = people.size() + " First Settlers within 128 blocks (" + beds + " with a bed, " + asleep + " asleep), " + others + " villagers or traders";
                    AllClear.LOGGER.info("[STORY] {}", text);
                    c.getSource().sendSuccess(() -> Component.literal(text), false);
                    return people.size();
                }))
                .then(net.minecraft.commands.Commands.literal("go").then(net.minecraft.commands.Commands.argument("blocks", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 400)).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    var data = StoryEvents.data(p);
                    if (!data.contains(VILLAGE_KEY)) {
                        AllClear.LOGGER.info("[STORY] no lived-in village known yet: run /allclear nearest first_settlers and wait");
                        return 0;
                    }
                    BlockPos to = BlockPos.of(data.getLong(VILLAGE_KEY));
                    int n = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "blocks");
                    ServerLevel level = p.server.overworld();
                    level.getChunk(to.offset(0, 0, n));
                    level.getChunk(to);
                    int y = Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING, to.getX(), to.getZ() + n), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, to.getX(), to.getZ()));
                    p.teleportTo(level, to.getX() + 0.5, y + 1 + n / 5, to.getZ() + n + 0.5, 180F, n == 0 ? 20F : 14F);
                    return 1;
                })))
                .then(net.minecraft.commands.Commands.literal("talk").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    var near = p.serverLevel().getNearestEntity(FirstSettlerEntity.class, net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat().ignoreLineOfSight(), p, p.getX(), p.getY(), p.getZ(), p.getBoundingBox().inflate(16));
                    if (near == null) return 0;
                    talk(p, near);
                    return 1;
                }));
    }

    static void forget(UUID id) {
        SEARCH.remove(id);
        ASKED.remove(id);
        LAST_TALK.remove(id);
    }

    static void clearAll() {
        SEARCH.clear();
        ASKED.clear();
        LAST_TALK.clear();
    }

    // ---------------------------------------------------------------- the first visit

    /** Whether this player may learn who they are: chapter 4, with the settlement's reveal behind them. */
    public static boolean open(ServerPlayer player) {
        return AllClearState.get(player.server).getChapter() >= CHAPTER && Story.has(player, "the_reveal");
    }

    /** Every second, from {@link StoryEvents}. */
    static void tick(ServerPlayer player, ServerLevel level) {
        fillNearby(player, level);
        if (AllClearState.get(level).getChapter() < CHAPTER) {
            // Flown out early: every village is a made bed and nobody in it.
            if (player.tickCount % 100 == 0 && !Thoughts.had(player, "village_empty"))
                for (StructureStart s : villagesNear(level, player.blockPosition(), 6))
                    if (s.getBoundingBox().isInside(player.blockPosition())) { Thoughts.think(player, "village_empty"); break; }
            return;
        }
        if (!open(player)) return;
        smoke(player, level);
        visit(player, level);
    }

    /** Steps 1, 3 and 4 of the first visit, and the Restless walking past. Public for the tests. */
    public static void visit(ServerPlayer player, ServerLevel level) {
        if (!open(player)) return;
        boolean seen = Story.has(player, "first_settlers_seen");
        if (seen && Thoughts.had(player, "first_settlers_restless")) return;
        List<FirstSettlerEntity> about = level.getEntitiesOfClass(FirstSettlerEntity.class, player.getBoundingBox().inflate(FAR),
                s -> s.isAlive() && s.distanceToSqr(player) < FAR * FAR);
        if (about.isEmpty()) return;
        if (!seen) {
            if (about.stream().noneMatch(player::hasLineOfSight)) return;
            Thoughts.think(player, "first_settlers_far");
            var close = about.stream().filter(s -> s.distanceToSqr(player) < NEAR * NEAR).toList();
            if (close.size() >= 2 && close.stream().anyMatch(player::hasLineOfSight)) introduce(player);
            return;
        }
        for (RestlessEntity r : level.getEntitiesOfClass(RestlessEntity.class, player.getBoundingBox().inflate(32), r -> r.isAlive() && player.hasLineOfSight(r)))
            for (FirstSettlerEntity s : about)
                if (s.distanceToSqr(r) < 8 * 8 && r.getTarget() != s) { Thoughts.think(player, "first_settlers_restless"); return; }
    }

    /** All three facts, in order: your eyes first, then STEWARD's word for it (or, with STEWARD gone, your own). */
    static void introduce(ServerPlayer player) {
        if (!open(player) || !Story.award(player, "first_settlers_seen")) return;
        Thoughts.think(player, "first_settlers_far");
        Thoughts.think(player, "first_settlers_near");
        if (AllClearState.get(player.server).isStewardDestroyed()) Thoughts.think(player, "first_settlers_known");
        else Thoughts.say(player, "steward_first_settlers", Thoughts.STEWARD);
    }

    // ---------------------------------------------------------------- talk

    static final int LINES = 5, SWAP_WINDOW = 200;

    /** Who each player last spoke to, and when: a second click on them soon after opens their swaps. */
    private record Talk(UUID settler, long at) {}
    private static final Map<UUID, Talk> LAST_TALK = new HashMap<>();

    /** Right-click: a line; right-click again (or sneak) for what they'd swap. */
    public static void talk(ServerPlayer player, FirstSettlerEntity settler) {
        long now = player.level().getGameTime();
        if (settler.isScared()) {
            Thoughts.speakNow(player, "first_settler_scared", Thoughts.FIRST_SETTLER);
            return;
        }
        Talk last = LAST_TALK.get(player.getUUID());
        boolean again = last != null && last.settler().equals(settler.getUUID()) && now - last.at() < SWAP_WINDOW && now >= last.at();
        boolean met = !open(player) || Story.has(player, "first_settler_talked");   // their first words come before any swapping
        if (met && (again || player.isShiftKeyDown()) && settler.openSwaps(player)) {
            LAST_TALK.remove(player.getUUID());
            return;
        }
        LAST_TALK.put(player.getUUID(), new Talk(settler.getUUID(), now));
        settler.playSound(net.minecraft.sounds.SoundEvents.VILLAGER_AMBIENT, 0.7F, settler.getVoicePitch());
        introduce(player);
        if (open(player)) Story.award(player, "first_settler_talked");
        if (open(player) && Thoughts.say(player, "first_settler_hello", Thoughts.FIRST_SETTLER)) return;
        if (!Thoughts.idle(player)) return;   // the first visit is still being told
        Thoughts.speakNow(player, "first_settler_line_" + (open(player) ? settler.nextLine(LINES) : 2), Thoughts.FIRST_SETTLER);
        if (StoryEvents.data(player).getInt("FirstSettlerHints") < 3) {
            StoryEvents.data(player).putInt("FirstSettlerHints", StoryEvents.data(player).getInt("FirstSettlerHints") + 1);
            player.displayClientMessage(Component.translatable("message.allclear.first_settlers.swap_hint").withStyle(ChatFormatting.GOLD), true);
        }
    }

    // ---------------------------------------------------------------- hurt

    /** One of them was hurt by a player: they all go indoors, and won't deal for three days. */
    public static void frighten(FirstSettlerEntity hurt) {
        long until = hurt.level().getGameTime() + SCARED_TICKS;
        for (FirstSettlerEntity s : hurt.level().getEntitiesOfClass(FirstSettlerEntity.class, hurt.getBoundingBox().inflate(SCARE_RANGE))) s.scare(until);
    }

    /** One died at a player's hand. */
    public static void killed(ServerPlayer player) {
        if (open(player) && !AllClearState.get(player.server).isStewardDestroyed())
            Thoughts.say(player, "steward_first_settler_killed", Thoughts.STEWARD);
    }

    /** The Forgotten keep away from them, and take nothing near them. */
    public static boolean near(ForgottenEntity thief, BlockPos container) {
        return !thief.level().getEntitiesOfClass(FirstSettlerEntity.class, new net.minecraft.world.phys.AABB(container).inflate(24), Entity::isAlive).isEmpty();
    }
}
