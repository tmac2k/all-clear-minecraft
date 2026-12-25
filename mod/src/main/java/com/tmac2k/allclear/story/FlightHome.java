package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.network.StoryNetwork;
import com.tmac2k.allclear.port.Port;
import com.tmac2k.allclear.port.PortData;
import com.tmac2k.allclear.port.PortSite;
import com.tmac2k.allclear.port.PortState;
import com.tmac2k.allclear.port.PortTalk;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Stage 16, the flight home (docs/mars-return-brief.md): the story ends at Mars, not at the Keystone.
 * <ol>
 *   <li><b>The decision</b> stays at the Keystone: the ending's four lines play there ({@link Endings#play}), but its
 *       title waits.</li>
 *   <li><b>The last night</b>: Marian Control has a launch window at first light. Until then no rocket of the player's
 *       will launch, and the night is the ending's: the biggest surge of the game after Destroy (nothing holds the
 *       Restless now), smaller packs that bound STEWARD calls out after Stay and fight, a quiet night STEWARD keeps
 *       after Amend, the Restless coming only to watch after the cure, an ordinary hard night after Warn and leave.
 *       Kept in player data by world time, so a logout or a restart picks it up where it was.</li>
 *   <li><b>The ship</b>: at first light the player is cleared for one flight straight to Mars, whatever their rocket's
 *       tier (the Ad Astra mixins ask {@link #marsCleared}). Freed crew beside them at take-off fly with them.</li>
 *   <li><b>The homecoming</b>: the first time through the lock at Lifeboat Field after that, Noor says the ending's line,
 *       the crew who flew stand in the arrivals room, and the ALL CLEAR title plays. Then the door, if they're cleared.</li>
 *   <li><b>Earth after the credits</b>: after Stay and fight, Marian's camps go up beside the bases the player sent as
 *       landing sites; after the cure, the Restless no longer hunt that player.</li>
 * </ol>
 * An ending with no {@code flight_window} (a scene cut off by a logout or a death, or an ending chosen before the flight
 * was in the game) is given one at the next login ({@link #catchUp}): the book asks for the last night either way.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = AllClear.MODID)
public final class FlightHome {
    private FlightHome() {}

    // Player data (StoryEvents.data) keys.
    static final String ENDING = "FlightEnding", START = "LastNightStart", DAWN = "LastNightDawn", NEXT = "LastNightNext",
            WAVES = "LastNightWaves", BEGUN = "LastNightBegun", EARTH_X = "LastEarthX", EARTH_Y = "LastEarthY", EARTH_Z = "LastEarthZ",
            PASSENGERS = "Passengers", CAMPS = "Camps";
    /** World-state prefixes: a crew member flown to Mars, and one standing in the arrivals room. */
    public static final String FLOWN = "crew_flown:", HOME = "crew_home:";

    public static final int DAY = 24000, NIGHT_FROM = StoryEvents.HUNT_STARTS;
    /** A night that has less than this left is too short to be the last one: the next night is. */
    static final int MIN_NIGHT = 4000;
    /** Freed crew this close to the launch spot board with the player. */
    static final double BOARD_RANGE = 24;
    /** How close a landing-site base has to be for its camp to go up (it has to be loaded). */
    static final double CAMP_RANGE = 48;

    /** Waves, their size, and whether the last brings a Packleader, per ending. */
    record Night(int waves, int size, boolean leader) {}

    static Night night(String ending) {
        return switch (ending) {
            case "destroy" -> new Night(5, 6, true);
            case "fight" -> new Night(3, 3, false);
            case "cure" -> new Night(2, 4, false);
            case "leave" -> new Night(3, 4, true);
            default -> new Night(0, 0, false);   // amend: STEWARD keeps them off
        };
    }

    // ---------------------------------------------------------------- state

    /** The ending is chosen and the flight home is still ahead (or under way). */
    public static boolean pending(ServerPlayer p) {
        return Story.has(p, "flight_window") && !Story.has(p, "homecoming");
    }

    /** The last night is still ahead or under way: no rocket of theirs leaves. */
    public static boolean holdLaunch(ServerPlayer p) {
        return Story.has(p, "flight_window") && !Story.has(p, "last_night_survived") && !p.isCreative() && !p.isSpectator();
    }

    /** Cleared for the one flight home: first light has come, and they haven't come home yet. */
    public static boolean cleared(ServerPlayer p) {
        return Story.has(p, "last_night_survived") && !Story.has(p, "homecoming");
    }

    /** Client copy of {@link #cleared} for the planet screen (sent by {@link #sync}). */
    public static volatile boolean clientCleared;

    /** The Ad Astra planet screen and land check: this player may pick Mars on a rocket of any tier. */
    public static boolean marsCleared(Player p) {
        if (p == null) return false;
        if (p.level().isClientSide) return clientCleared;
        return p instanceof ServerPlayer sp && cleared(sp);
    }

    static final ResourceLocation MARS = ResourceLocation.fromNamespaceAndPath("ad_astra", "mars");

    /** The land check, for an Ad Astra planet object: Mars only, from a rocket, for a cleared player. */
    public static boolean marsClearedFor(Player p, Object planet) {
        if (!(p instanceof ServerPlayer sp) || !cleared(sp) || planet == null) return false;
        Entity v = p.getVehicle();
        if (v == null) return false;
        ResourceLocation type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(v.getType());
        if (!type.getNamespace().equals("ad_astra") || !type.getPath().contains("rocket")) return false;
        try {
            Object key = planet.getClass().getMethod("dimension").invoke(planet);
            return key instanceof net.minecraft.resources.ResourceKey<?> k && MARS.equals(k.location());
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** Sends the client whether the planet screen should offer Mars. */
    public static void sync(ServerPlayer p) {
        StoryNetwork.sendClearance(p, cleared(p));
    }

    // ---------------------------------------------------------------- the decision, then the window

    /** An ending chosen whose window has not opened yet: kept in player data, because the lines before it are not. */
    static final String OWED = "FlightOwed";

    /** The ending is chosen: its window is owed until {@link #begin} opens it, whatever happens to the lines in between. */
    public static void owe(ServerPlayer p, String ending) {
        if (!Story.has(p, "flight_window")) StoryEvents.data(p).putString(OWED, ending);
    }

    /** A save whose ending was chosen but never got its window, from before that was kept: it is owed one now. */
    public static void catchUp(ServerPlayer p) {
        if (!Endings.ended(p) || Story.has(p, "flight_window") || Story.has(p, "homecoming") || !StoryEvents.data(p).getString(OWED).isEmpty()) return;
        owe(p, com.tmac2k.allclear.port.PortEpilogue.ending(p));
    }

    /** Back after a logout, a restart or a death during the ending's lines, which drop the step that opens the window: open it now. */
    public static void resume(ServerPlayer p) {
        String ending = StoryEvents.data(p).getString(OWED);
        if (!ending.isEmpty()) Scenes.after(p, 100, () -> begin(p, ending));
    }

    /**
     * Called once the ending's lines at the Keystone are said: Marian's launch window, and the night before it.
     * Tonight if enough of it is left, else tomorrow night; first light ends it.
     */
    public static void begin(ServerPlayer p, String ending) {
        CompoundTag d = StoryEvents.data(p);
        d.remove(OWED);
        if (!Story.award(p, "flight_window")) return;
        long[] w = window(p.level().getDayTime());
        d.putString(ENDING, ending);
        d.putLong(START, w[0]);
        d.putLong(DAWN, w[1]);
        d.remove(BEGUN);
        d.remove(WAVES);
        d.remove(NEXT);
        AllClear.LOGGER.info("[STORY] {}'s last night: {} to {} ({})", p.getGameProfile().getName(), w[0], w[1], ending);
        Thoughts.speak(p, "flight_window_1", Thoughts.MARIAN);
        Thoughts.speak(p, "flight_window_2", Thoughts.MARIAN);
        Thoughts.speak(p, "flight_window_self_" + ending + ("destroy".equals(ending) && Story.has(p, "steward_ledger_read") ? "_ledger" : ""), Thoughts.SELF);   // C6
        Scenes.afterThoughts(p, 20, () -> p.sendSystemMessage(Component.translatable("message.allclear.flight.window").withStyle(ChatFormatting.GOLD)));
    }

    /** When the last night begins and when first light ends it, for an ending chosen at {@code now} (day time). */
    public static long[] window(long now) {
        long day = Math.floorDiv(now, DAY), tod = Math.floorMod(now, DAY);
        if (tod >= NIGHT_FROM && DAY - tod >= MIN_NIGHT) return new long[] {now + 200, (day + 1) * DAY};
        if (tod < NIGHT_FROM) return new long[] {day * DAY + NIGHT_FROM, (day + 1) * DAY};
        return new long[] {(day + 1) * DAY + NIGHT_FROM, (day + 2) * DAY};
    }

    // ---------------------------------------------------------------- every second

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 7) return;
        if (!Story.has(p, "flight_window")) return;
        boolean earth = p.level().dimension() == Level.OVERWORLD;
        if (earth && !p.isSpectator()) markEarth(p);
        if (!Story.has(p, "last_night_survived")) lastNight(p, earth);
        else if (earth && Story.has(p, "homecoming")) afterwards(p);
    }

    /** Where they last stood on Earth. Not while riding: a rocket is hundreds of blocks up before it leaves, and the crew are by the pad. */
    static void markEarth(ServerPlayer p) {
        CompoundTag d = StoryEvents.data(p);
        if (p.isPassenger() && d.contains(EARTH_X)) return;
        d.putDouble(EARTH_X, p.getX());
        d.putDouble(EARTH_Y, p.getY());
        d.putDouble(EARTH_Z, p.getZ());
    }

    /** The night's beats by world time: dusk, the waves, first light. */
    static void lastNight(ServerPlayer p, boolean earth) {
        CompoundTag d = StoryEvents.data(p);
        long now = p.level().getDayTime();
        // Old saves or a world whose clock was set back: start the window again from here.
        if (!d.contains(DAWN) || now < d.getLong(START) - 2 * DAY) {
            long[] w = window(now);
            d.putLong(START, w[0]);
            d.putLong(DAWN, w[1]);
        }
        if (now >= d.getLong(DAWN)) {
            firstLight(p);
            return;
        }
        if (now < d.getLong(START) || !earth || p.isCreative() || p.isSpectator()) return;
        String ending = d.getString(ENDING);
        Night n = night(ending);
        if (!d.getBoolean(BEGUN)) {
            d.putBoolean(BEGUN, true);
            Thoughts.speak(p, "last_night_" + ending, ending.equals("amend") || ending.equals("fight") ? Thoughts.STEWARD : Thoughts.SELF);
            p.level().playSound(null, p.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.8F, 0.5F);
            long gap = Math.max(600, (d.getLong(DAWN) - now) / (n.waves() + 1));
            d.putLong(NEXT, now + Math.min(gap, 400));
            d.putLong("LastNightGap", gap);
        }
        int sent = d.getInt(WAVES);
        if (sent < n.waves() && now >= d.getLong(NEXT)) {
            d.putInt(WAVES, sent + 1);
            d.putLong(NEXT, now + d.getLong("LastNightGap"));
            wave(p, ending, n, sent + 1 == n.waves());
        }
        if (ending.equals("cure")) watchers(p, 64, 400);
    }

    /** One wave of the last night, round the player. */
    static void wave(ServerPlayer p, String ending, Night n, boolean last) {
        ServerLevel level = p.serverLevel();
        int got = StoryEvents.spawnPack(level, p, n.size(), last && n.leader());
        AllClear.LOGGER.info("[STORY] last night wave for {} ({}): {}", p.getGameProfile().getName(), ending, got);
        if (ending.equals("fight")) Thoughts.speak(p, "last_night_fight_wave", Thoughts.STEWARD);
        else if (ending.equals("destroy") && last) Thoughts.speak(p, "last_night_destroy_last", Thoughts.SELF);
        if (ending.equals("cure")) Scenes.after(p, 60, () -> watchers(p, 64, 400));
    }

    /** The cure: the Restless near this player come close, stop, and watch. None of them hunts. */
    static int watchers(ServerPlayer p, double range, int ticks) {
        int n = 0;
        for (RestlessEntity r : p.serverLevel().getEntitiesOfClass(RestlessEntity.class, p.getBoundingBox().inflate(range), Entity::isAlive)) {
            double dx = r.getX() - p.getX(), dz = r.getZ() - p.getZ(), len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
            BlockPos at = BlockPos.containing(p.getX() + dx / len * 8, r.getY(), p.getZ() + dz / len * 8);
            if (r.getTarget() == p || len > 10) r.mournAt(at, ticks);
            n++;
        }
        return n;
    }

    /**
     * The last night's music flags (docs/music-critique.md): on from dusk until first light, on Earth; the Cure and
     * the Amend keep their night silent ("they watch"), so only First Light sounds.
     */
    public static int musicFlags(ServerPlayer p) {
        if (!Story.has(p, "flight_window") || Story.has(p, "last_night_survived") || p.level().dimension() != Level.OVERWORLD) return 0;
        CompoundTag d = StoryEvents.data(p);
        long now = p.level().getDayTime();
        if (!d.contains(DAWN) || now < d.getLong(START) || now >= d.getLong(DAWN)) return 0;
        String ending = d.getString(ENDING);
        boolean quiet = ending.equals("cure") || ending.equals("amend");
        return MusicContext.LAST_NIGHT_ON | (quiet ? MusicContext.LAST_NIGHT_QUIET : 0);
    }

    /** First light: the window is open. */
    static void firstLight(ServerPlayer p) {
        if (!Story.award(p, "last_night_survived")) return;
        if (p.level().dimension() == Level.OVERWORLD) MusicCues.stinger(p, MusicContext.FIRST_LIGHT);
        Thoughts.speak(p, "first_light_1", Thoughts.MARIAN);
        Thoughts.speak(p, "first_light_self", Thoughts.SELF);
        Scenes.afterThoughts(p, 20, () -> p.sendSystemMessage(Component.translatable("message.allclear.flight.cleared").withStyle(ChatFormatting.GOLD)));
        sync(p);
    }

    // ---------------------------------------------------------------- take-off: who comes

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            sync(p);
            catchUp(p);
            resume(p);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) resume(p);
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getFrom() != Level.OVERWORLD) return;
        if (!event.getTo().location().getNamespace().equals("ad_astra") || !cleared(p)) return;
        board(p, p.server.overworld());
    }

    /**
     * Leaving Earth, cleared: freed crew following the player, or settled close to where they took off, come too. They
     * leave Earth (discarded there) and are recorded with the world, so they can stand in the arrivals room. Returns how many.
     */
    public static int board(ServerPlayer p, ServerLevel earth) {
        CompoundTag d = StoryEvents.data(p);
        if (!d.contains(EARTH_X)) return 0;
        net.minecraft.world.phys.Vec3 from = new net.minecraft.world.phys.Vec3(d.getDouble(EARTH_X), d.getDouble(EARTH_Y), d.getDouble(EARTH_Z));
        AllClearState st = AllClearState.get(p.server);
        ListTag list = d.getList(PASSENGERS, Tag.TAG_INT);
        int n = 0;
        for (CrewEntity c : earth.getEntitiesOfClass(CrewEntity.class, new net.minecraft.world.phys.AABB(from, from).inflate(BOARD_RANGE),
                c -> c.isAlive() && c.getCrewState() != CrewEntity.State.CAPTIVE)) {
            if (c.getLeaderId() != null && !c.getLeaderId().equals(p.getUUID())) continue;   // someone else's
            int v = c.getVariant();
            if (st.has(FLOWN + v)) continue;
            st.firstTime(FLOWN + v);
            list.add(IntTag.valueOf(v));
            c.discard();
            n++;
        }
        d.put(PASSENGERS, list);
        if (n > 0) {
            AllClear.LOGGER.info("[STORY] {} took {} crew home", p.getGameProfile().getName(), n);
            Thoughts.speak(p, n == 1 ? "flight_crew_one" : "flight_crew_many", Thoughts.SELF);
        }
        return n;
    }

    // ---------------------------------------------------------------- the homecoming

    /** Places in the arrivals room (port-local) where the crew who flew home stand, by crew number. */
    static final BlockPos[] CREW_SPOTS = {new BlockPos(41, 0, 3), new BlockPos(43, 0, 3), new BlockPos(45, 0, 3),
            new BlockPos(41, 0, -2), new BlockPos(43, 0, -2)};

    /** Through the lock (PortTalk): the first time after the window, the story's last scene. */
    public static void onRoom(ServerPlayer p, PortData d) {
        if (!pending(p) || !Story.has(p, "last_night_survived")) return;
        homecoming(p, d);
    }

    static void homecoming(ServerPlayer p, PortData d) {
        StoryRecord.emit(p, "home");   // E S1
        if (!Story.award(p, "homecoming")) return;
        sync(p);
        String ending = StoryEvents.data(p).getString(ENDING);
        if (ending.isEmpty()) ending = com.tmac2k.allclear.port.PortEpilogue.ending(p);
        if (ending == null) ending = "leave";
        final String e = ending;
        boolean launched = PortState.state(p.server) == PortSite.LAUNCHED;
        int crew = crewHome(p, d);
        AllClear.LOGGER.info("[STORY] {} came home ({}, {} crew)", p.getGameProfile().getName(), e, crew);
        if (launched) {
            Thoughts.speak(p, "homecoming_launched", Thoughts.SELF);
        } else {
            Thoughts.speak(p, "noor_homecoming_" + e, Thoughts.MARIAN);
            if (crew > 0) Thoughts.speak(p, "noor_homecoming_crew", Thoughts.MARIAN);
            Thoughts.speak(p, "homecoming_self", Thoughts.SELF);
        }
        Scenes.afterThoughts(p, 40, () -> {
            title(p, e);
            Scenes.after(p, 220, () -> PortTalk.afterHomecoming(p));
        });
    }

    /** The title, the motif and the ending's score: what used to play at the Keystone. */
    public static void title(ServerPlayer p, String ending) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(30, 140, 60));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("ending.allclear.subtitle." + ending).withStyle(ChatFormatting.GRAY)));
        p.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("ending.allclear.title").withStyle(ChatFormatting.GOLD)));
        boolean dark = ending.equals("destroy");
        Motif.play(p, dark ? Motif.Variant.END_DARK : Motif.Variant.END);
        Scenes.after(p, 60, () -> MusicCues.ending(p, dark));
        Scenes.after(p, 200, () -> p.sendSystemMessage(Component.translatable("ending.allclear.after_home").withStyle(ChatFormatting.GRAY)));
        Scenes.after(p, 220, () -> FlightLog.sendCard(p));   // E S4: the mission card
    }

    /** The crew this player flew home, standing in the arrivals room (each once per world). Returns how many stand there now. */
    public static int crewHome(ServerPlayer p, PortData d) {
        ServerLevel level = p.serverLevel();
        AllClearState st = AllClearState.get(p.server);
        int n = 0;
        for (Tag t : StoryEvents.data(p).getList(PASSENGERS, Tag.TAG_INT)) {
            int v = ((IntTag) t).getAsInt();
            if (v < 1 || v > CREW_SPOTS.length) continue;
            n++;
            if (!st.firstTime(HOME + v)) continue;
            BlockPos at = Port.world(d, CREW_SPOTS[v - 1]);
            CrewEntity c = ModEntities.CREW.get().create(level);
            if (c == null) continue;
            c.setVariant(v);
            c.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, -90F, 0F);
            c.stayHome(at);
            c.setPersistenceRequired();
            level.addFreshEntity(c);
        }
        return n;
    }

    // ---------------------------------------------------------------- Earth, after

    /** Once a second on Earth, after the homecoming: what the ending left behind. */
    static void afterwards(ServerPlayer p) {
        CompoundTag d = StoryEvents.data(p);
        String ending = d.getString(ENDING);
        if (ending.equals("cure") && p.tickCount % 40 == 7) {
            // They don't hunt you any more. They still come and look.
            for (RestlessEntity r : p.serverLevel().getEntitiesOfClass(RestlessEntity.class, p.getBoundingBox().inflate(32), r -> r.getTarget() == p))
                r.mournAt(r.blockPosition(), 200);
        }
        if (ending.equals("fight")) camps(p, d);
    }

    /** Stay and fight: beside every base the player sent Marian as a landing site, the convoy's camp goes up. */
    static int camps(ServerPlayer p, CompoundTag d) {
        ListTag bases = d.getList("Bases", Tag.TAG_LONG), done = d.getList(CAMPS, Tag.TAG_LONG);
        int built = 0;
        outer:
        for (Tag t : bases) {
            long key = ((LongTag) t).getAsLong();
            for (Tag c : done) if (((LongTag) c).getAsLong() == key) continue outer;
            BlockPos base = BlockPos.of(key);
            if (base.distToCenterSqr(p.position()) > CAMP_RANGE * CAMP_RANGE || !p.level().isLoaded(base)) continue;
            done.add(LongTag.valueOf(key));
            if (camp(p.serverLevel(), base) > 0) built++;
        }
        d.put(CAMPS, done);
        if (built > 0 && Thoughts.think(p, "camp_found")) Thoughts.speak(p, "camp_found_marian", Thoughts.MARIAN);
        return built;
    }

    /** A small Marian camp: supply cases, a barrel, a lamp on a post. Only on open ground; returns blocks placed. */
    public static int camp(ServerLevel level, BlockPos beacon) {
        int placed = 0;
        BlockPos[] spots = {new BlockPos(6, 0, 0), new BlockPos(7, 0, 0), new BlockPos(6, 0, 1), new BlockPos(7, 0, 1), new BlockPos(6, 1, 0), new BlockPos(5, 0, 2)};
        BlockState[] what = {ModBlocks.SUPPLY_CASE.get().defaultBlockState(), ModBlocks.SUPPLY_CASE.get().defaultBlockState(),
                Blocks.BARREL.defaultBlockState(), ModBlocks.HULL_PLATE.get().defaultBlockState(), ModBlocks.SUPPLY_CASE.get().defaultBlockState(),
                Blocks.IRON_BARS.defaultBlockState()};
        // A camp already stands here: never a second on top of it.
        for (int dy = -6; dy <= 6; dy++)
            if (level.getBlockState(beacon.offset(6, dy, 0)).is(ModBlocks.SUPPLY_CASE.get())) return 0;
        // The first open block over solid ground beside the base, within 6 of the beacon's height; none, no camp.
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos(beacon.getX() + 6, beacon.getY() + 6, beacon.getZ());
        BlockPos ground = null;
        for (int i = 0; i <= 12; i++, probe.move(Direction.DOWN)) {
            BlockPos below = probe.below();
            if (level.getBlockState(probe).isAir() && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                ground = new BlockPos(beacon.getX(), probe.getY(), beacon.getZ());
                break;
            }
        }
        if (ground == null) return 0;   // a cliff, a pit or a build: no camp
        for (int i = 0; i < spots.length; i++) {
            BlockPos at = ground.offset(spots[i]);
            if (i == 4 && !level.getBlockState(at.below()).is(ModBlocks.SUPPLY_CASE.get())) continue;
            if (!level.getBlockState(at).isAir()) continue;
            if (i != 4 && !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) continue;
            level.setBlock(at, what[i], 3);
            placed++;
        }
        BlockPos lamp = ground.offset(5, 1, 2);
        if (level.getBlockState(ground.offset(5, 0, 2)).is(Blocks.IRON_BARS) && level.getBlockState(lamp).isAir()) {
            level.setBlock(lamp, Blocks.LANTERN.defaultBlockState(), 3);
            placed++;
        }
        return placed;
    }

    // ---------------------------------------------------------------- tests

    /** Test hook: this player's last night starts now and runs a while. */
    public static void testStartNight(ServerPlayer p) {
        CompoundTag d = StoryEvents.data(p);
        long now = p.level().getDayTime();
        d.putLong(START, now);
        d.putLong(DAWN, now + 6000);
    }

    /** Test hook: jump this player's last night to first light. */
    public static void testFirstLight(ServerPlayer p) {
        firstLight(p);
    }

    /** Test hook: one wave of an ending's last night (mock players count as creative, so the clock never sends one). */
    public static void testWave(ServerPlayer p, String ending) {
        Night n = night(ending);
        wave(p, ending, n, true);
    }

    /** Test hook: where the player last stood on Earth (the tick records it for real players). */
    public static void testMarkEarth(ServerPlayer p) {
        markEarth(p);
    }

    /** Test hook: what the last night sends for an ending. */
    public static int[] testNight(String ending) {
        Night n = night(ending);
        return new int[] {n.waves(), n.size(), n.leader() ? 1 : 0};
    }
}
