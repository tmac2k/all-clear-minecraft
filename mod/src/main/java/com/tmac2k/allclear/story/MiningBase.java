package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Chapter 3, Dig In (game plan stage 3): what makes a mining base, as the survey beacon sees it. Four
 * things within {@link #RADIUS} blocks: a <b>drill</b> (Create's mechanical drill, Oritech's deep
 * drill...), <b>storage</b>, <b>smelting</b> (a furnace, Create's basin or millstone, Oritech's
 * foundry...) and <b>power</b> (a water wheel, windmill, generator, furnator...). Recognised by block
 * name, so any mod's machines count. Drill and storage complete objective 2 ("First Mining Base");
 * smelting and power complete objective 3 ("Smelters, Power, Fabricators").
 *
 * <p>And STEWARD helps: the first beacon a player places gets a supply cache beside it and two settlers
 * who come to work the base. Every base the player builds is a landing site Marian will use.
 */
public final class MiningBase {
    private MiningBase() {}

    public static final int RADIUS = 12;

    public record Status(boolean drill, boolean storage, boolean smelting, boolean power) {
        public boolean mining() {
            return drill && storage;
        }

        public boolean industry() {
            return smelting && power;
        }

        public boolean complete() {
            return mining() && industry();
        }
    }

    static boolean any(String path, String... words) {
        for (String w : words) if (path.contains(w)) return true;
        return false;
    }

    public static Status scan(ServerLevel level, BlockPos at) {
        boolean drill = false, storage = false, smelting = false, power = false;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-RADIUS, -RADIUS, -RADIUS), at.offset(RADIUS, RADIUS, RADIUS))) {
            var state = level.getBlockState(p);
            if (state.isAir()) continue;
            String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            if (!drill && any(path, "drill", "miner", "quarry")) drill = true;
            if (!storage && any(path, "chest", "barrel", "drawer", "crate", "vault", "storage")) storage = true;
            if (!smelting && any(path, "furnace", "smelter", "foundry", "basin", "millstone", "pulverizer", "crushing_wheel", "blaze_burner"))
                smelting = true;
            if (!power && any(path, "generator", "water_wheel", "windmill", "steam_engine", "solar", "furnator", "magmator", "creative_motor"))
                power = true;
            if (drill && storage && smelting && power) break;
        }
        return new Status(drill, storage, smelting, power);
    }

    /** From the beacon's tick: awards everyone near a base what it has earned. Returns whether it's complete. */
    public static boolean check(ServerLevel level, BlockPos at) {
        Status s = scan(level, at);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(at).inflate(48))) {
            if (s.mining() && Story.award(p, "base_mining")) {
                Story.award(p, "mission_mining");
                Thoughts.think(p, "base_mining");
            }
            if (s.industry() && Story.award(p, "base_power")) {
                Story.award(p, "mission_power");
                Thoughts.think(p, "base_power");
            }
            if (s.complete()) VoicedBounties.baseComplete(p, at);   // D9: A Second Site
            if (s.complete() && Story.award(p, "landing_marked")) {
                Thoughts.say(p, "steward_landing", Thoughts.STEWARD);
                StewardOffer.onLandingMarked(p, at);   // D1: the siege comes the next night
            }
            if (Story.has(p, "beacon_placed")) help(p, level, at);   // STEWARD's help, if they left before it came
        }
        return s.complete();
    }

    /**
     * Each complete base is a landing site. The third completes mission objective 5 ("Prepare landing
     * sites"), which after the map room is a choice: it raises Marian's launch readiness by 20.
     */
    static void countBase(ServerPlayer p, BlockPos at) {
        var data = StoryEvents.data(p);
        var bases = data.getList("Bases", net.minecraft.nbt.Tag.TAG_LONG);
        for (var t : bases) if (((net.minecraft.nbt.LongTag) t).getAsLong() == at.asLong()) return;
        bases.add(net.minecraft.nbt.LongTag.valueOf(at.asLong()));
        data.put("Bases", bases);
        if (bases.size() >= 3 && Story.award(p, "mission_landing")) {
            var st = com.tmac2k.allclear.world.AllClearState.get(p.level());
            if (!st.isStewardDestroyed()) Thoughts.say(p, st.has("argus_down") ? "steward_landing_sites_quiet" : "steward_landing_sites", Thoughts.STEWARD);
        }
    }

    /** Using the beacon: what the base has and what it still needs. */
    public static void report(ServerPlayer player, ServerLevel level, BlockPos at) {
        Status s = scan(level, at);
        // Chapter 8: sneak and use a complete base to transmit it to Marian as a landing site (objective 5). A choice.
        if (player.isShiftKeyDown() && s.complete() && com.tmac2k.allclear.world.AllClearState.get(level).getChapter() >= 8) {
            countBase(player, at);
            player.displayClientMessage(Component.translatable("message.allclear.base.transmitted",
                    StoryEvents.data(player).getList("Bases", net.minecraft.nbt.Tag.TAG_LONG).size()).withStyle(ChatFormatting.GOLD), true);
            return;
        }
        Component line = Component.translatable("message.allclear.base.status", mark(s.drill()), mark(s.storage()), mark(s.smelting()), mark(s.power()));
        player.displayClientMessage(line.copy().withStyle(ChatFormatting.GOLD), true);
        player.displayClientMessage(surveyLine(level, at).copy().withStyle(ChatFormatting.GRAY), false);
        check(level, at);
    }

    /** How far the beacon looks for Cradlite: this many blocks to each side, and all the way down. */
    public static final int SURVEY_RANGE = 24;

    /**
     * The nearest Cradlite ore to the beacon, or null (docs/questline-review.md: the beacon's job on the ore
     * ladder). Only loaded chunks are read, so a survey never generates terrain.
     */
    public static BlockPos survey(ServerLevel level, BlockPos at) {
        var ore = StoryItems.CRADLITE_ORE.get();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int top = Math.min(at.getY(), -16), bottom = level.getMinBuildHeight();
        for (int x = at.getX() - SURVEY_RANGE; x <= at.getX() + SURVEY_RANGE; x++) {
            for (int z = at.getZ() - SURVEY_RANGE; z <= at.getZ() + SURVEY_RANGE; z++) {
                if (!level.hasChunkAt(p.set(x, at.getY(), z))) continue;
                for (int y = top; y >= bottom; y--) {
                    if (!level.getBlockState(p.set(x, y, z)).is(ore)) continue;
                    double d = p.distSqr(at);
                    if (d < bestDist) { bestDist = d; best = p.immutable(); }
                }
            }
        }
        return best;
    }

    /** "Cradlite 31 blocks down, 12 to the north-east", for the player using the beacon. */
    public static Component surveyLine(ServerLevel level, BlockPos at) {
        BlockPos ore = survey(level, at);
        if (ore == null) return Component.translatable("message.allclear.survey.none", SURVEY_RANGE);
        int dx = ore.getX() - at.getX(), dz = ore.getZ() - at.getZ(), down = at.getY() - ore.getY();
        int flat = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        if (flat < 3) return Component.translatable("message.allclear.survey.below", down);
        return Component.translatable("message.allclear.survey.found", down, flat,
                Component.translatable("message.allclear.survey.dir." + compass(dx, dz)));
    }

    /** Eight-way compass word for an offset (north is negative z, east positive x). */
    public static String compass(int dx, int dz) {
        String[] names = {"e", "se", "s", "sw", "w", "nw", "n", "ne"};
        double a = Math.toDegrees(Math.atan2(dz, dx));
        return names[(int) Math.floorMod(Math.round(a / 45.0), 8L)];
    }

    private static Component mark(boolean ok) {
        return Component.literal(ok ? "✔" : "✘").withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    /** The first beacon a player places: STEWARD's supply cache and two settlers come to help. */
    public static void onBeaconPlaced(ServerPlayer player, BlockPos at) {
        Guidance.onBeaconPlaced(player, at);   // every beacon: the visor's base checklist follows the latest
        if (!Story.award(player, "beacon_placed")) return;
        ServerLevel level = player.serverLevel();
        Thoughts.think(player, "beacon");
        help(player, level, at);
    }

    /** Whose help is on its way now. The player object, not just the id: a new one (back from a logout or a death) starts afresh. */
    private static final java.util.Map<java.util.UUID, ServerPlayer> HELPING = new java.util.HashMap<>();

    static void clearAll() {
        HELPING.clear();
    }

    /**
     * STEWARD's supply cache, then its two settlers: whichever this player is still owed. A scene is dropped when its
     * player leaves or dies, so a beacon with that player near ({@link #check}) starts what was missed again.
     */
    static void help(ServerPlayer player, ServerLevel level, BlockPos at) {
        boolean cacheOwed = !Story.has(player, "steward_cache"), settlersOwed = !Story.has(player, "base_settlers");
        if (!cacheOwed && !settlersOwed || player.isSpectator() || HELPING.get(player.getUUID()) == player) return;
        if (com.tmac2k.allclear.world.AllClearState.get(level).isStewardDestroyed()) return;
        HELPING.put(player.getUUID(), player);
        int settlersAt = cacheOwed ? 600 : 200;
        if (cacheOwed) Scenes.after(player, 200, () -> {
            if (!canHelp(player, level, at)) return;
            BlockPos cache = cache(level, at);
            if (cache != null) {
                Story.award(player, "steward_cache");
                Thoughts.say(player, "steward_cache", Thoughts.STEWARD);
                Thoughts.think(player, "cache_found");
            }
        });
        if (settlersOwed) Scenes.after(player, settlersAt, () -> {
            if (canHelp(player, level, at)) settlers(player, level, at);
        });
        Scenes.after(player, (settlersOwed ? settlersAt : 200) + 1, () -> HELPING.remove(player.getUUID()));
    }

    /** Still there to see it, and STEWARD still there to send it. If not, it waits for the next time at a beacon. */
    private static boolean canHelp(ServerPlayer player, ServerLevel level, BlockPos at) {
        return player.serverLevel() == level && level.isLoaded(at) && !com.tmac2k.allclear.world.AllClearState.get(level).isStewardDestroyed();
    }

    private static void settlers(ServerPlayer player, ServerLevel level, BlockPos at) {
        for (int i = 0; i < 2; i++) {
            BlockPos spot = ground(level, at.offset(i == 0 ? 3 : -3, 0, 2));
            FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, spot, MobSpawnType.EVENT);
            if (f != null) {
                f.setHome(at);
                f.getPersistentData().putBoolean("allclear_helper", true);
                f.getPersistentData().putString("allclear_helper_owner", player.getStringUUID());
                f.setPersistenceRequired();
            }
        }
        Story.award(player, "base_settlers");
        Thoughts.say(player, "steward_helpers", Thoughts.STEWARD);
        Thoughts.think(player, "helpers");
    }

    /** A chest a few blocks from the beacon with what the base needs next, and a cyan light on top. */
    public static BlockPos cache(ServerLevel level, BlockPos at) {
        BlockPos p = null;
        Direction d = Direction.NORTH;
        // Four blocks out if there's room; closer, or at the beacon's own level, in a cave or a tight base.
        search:
        for (int dist : new int[] {4, 3, 2, 5}) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                for (BlockPos c : new BlockPos[] {ground(level, at.relative(dir, dist)), at.relative(dir, dist)}) {
                    if (level.getBlockState(c).canBeReplaced() && level.getBlockState(c.above()).canBeReplaced()
                            && !level.getBlockState(c.below()).canBeReplaced()) {
                        p = c;
                        d = dir;
                        break search;
                    }
                }
            }
        }
        if (p != null) {
            level.setBlockAndUpdate(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, d.getOpposite()));
            if (level.getBlockEntity(p) instanceof ChestBlockEntity chest) {
                chest.setItem(0, new ItemStack(Items.IRON_INGOT, 16));
                chest.setItem(1, new ItemStack(Items.REDSTONE, 16));
                chest.setItem(2, new ItemStack(Items.COPPER_INGOT, 16));
                chest.setItem(3, new ItemStack(StoryItems.FLARE.get(), 4));
                BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse("create:andesite_alloy"))
                        .filter(i -> i != Items.AIR).ifPresent(alloy -> chest.setItem(4, new ItemStack(alloy, 16)));
                chest.setItem(13, com.tmac2k.allclear.worldgen.Builder.book(
                        Component.translatable("book.allclear.steward_note.title").getString(), "S.",
                        Component.translatable("book.allclear.steward_note.1").getString()));
            }
            level.setBlockAndUpdate(p.above(), ModBlocks.LIGHT_STRIPS.get("cyan").get().defaultBlockState());
            level.playSound(null, p, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6F, 1.8F);
            AllClear.LOGGER.info("[STORY] STEWARD cache at {}", p);
            return p;
        }
        AllClear.LOGGER.debug("[STORY] no room for STEWARD's cache near {}", at);
        return null;
    }

    /**
     * STEWARD pays better the further the mission goes: what a "well" report earns on top of the starter
     * cache, by chapter. The temptation should still tempt in chapter 8.
     */
    public static BlockPos gift(ServerLevel level, BlockPos at, int chapter) {
        BlockPos p = cache(level, at);
        if (p == null || !(level.getBlockEntity(p) instanceof ChestBlockEntity chest)) return p;
        int tier = Math.max(0, chapter - 5);   // 1 in chapter 6, up to 4
        chest.setItem(5, new ItemStack(StoryItems.CRADLIUM_INGOT.get(), 8 * tier));
        chest.setItem(6, new ItemStack(StoryItems.VIGILITE_SHARD.get(), 2 * tier));
        chest.setItem(7, new ItemStack(Items.DIAMOND, 4 * tier));
        if (tier >= 2) chest.setItem(8, new ItemStack(StoryItems.HEXIUM_SHARD.get(), tier - 1));
        if (tier >= 3) chest.setItem(9, new ItemStack(Items.NETHERITE_INGOT, tier - 2));
        return p;
    }

    public static BlockPos ground(ServerLevel level, BlockPos near) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, near.getX(), near.getZ());
        // Under a roof (a base built underground or indoors): stay at the beacon's level.
        if (Math.abs(y - near.getY()) > 6) return near;
        return new BlockPos(near.getX(), y, near.getZ());
    }
}
