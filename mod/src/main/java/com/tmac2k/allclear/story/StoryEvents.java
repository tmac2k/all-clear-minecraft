package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.network.StoryNetwork;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.ModSounds;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.world.AllClearState;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Chapter 1's story beats (game plan stage 1), all keyed to one player's first days after waking:
 * the empty seats, the captain's log, the visor's sunset countdown, the shelter check at a crash
 * seat, dusk, night one's pack (sized by the day's noise), first light, the first hunt night and
 * its Packleader, and the radio. Each beat awards a story event (for the quest book) and usually a
 * thought.
 */
public final class StoryEvents {
    private StoryEvents() {}

    /** FTB Quests' book item: the player's mission log. */
    private static final ResourceLocation QUEST_BOOK = ResourceLocation.parse("ftbquests:book");
    private static final String DATA = "allclear_story";
    /** Day-relative times. Sunset at 12000; the visor turns orange with three minutes left. */
    public static final int SUNSET = 12000, LATE = SUNSET - 3 * 60 * 20, PACK_ARRIVES = 13800, HUNT_STARTS = 13200;
    /** Players whose visor timer is showing (so it's sent once). */
    private static final Set<UUID> VISOR_ON = new HashSet<>();

    public static void register(IEventBus bus) {
        StewardFight.register(bus);
        Monolith.register(bus);   // once left unwired: relay left-clicks, arrows, the vault lock and respawns were dead
        FacilityHardware.register(bus);
        TutorialRelay.register(bus);
        FacilityDefenses.register(bus);
        bus.addListener(StoryEvents::onLogin);
        bus.addListener(StoryEvents::onPlayerTick);
        bus.addListener(StoryEvents::onRightClickBlock);
        bus.addListener(StoryEvents::onBreak);
        bus.addListener(StoryEvents::onGameEvent);
        bus.addListener(StoryEvents::onPickup);
        bus.addListener(StoryEvents::onDeath);
        bus.addListener(StoryEvents::onClone);
        bus.addListener(StoryEvents::onSleep);
        bus.addListener(StoryEvents::onHandoff);
        bus.addListener(StoryEvents::onCrafted);
        bus.addListener(StoryEvents::onIncomingDamage);
        bus.addListener(StoryEvents::onBreakSpeed);
        Thoughts.register(bus);
        Scenes.register(bus);
        Welcome.register(bus);
        Recast.register(bus);
        FirstSettlers.register(bus);
        SettlerSwaps.register(bus);
        AerialPearl.register(bus);   // Powah's Aerial Pearl works on the Restless
        Motif.register(bus);
        Ambience.register(bus);
        MusicCues.register(bus);
        Bestiary.register(bus);
        MachineNoise.register(bus);
        StewardOffer.register(bus);   // D1: STEWARD's Offer
        FacilityAlert.register(bus);   // B3: the Facility alert level
        BlackBox.register(bus);   // E S1: the black box
        SuitAbilities.register(bus);   // D7: suit abilities
        VoicedBounties.register(bus);   // D9: voiced bounties
        CounterMoves.register(bus);   // C12
        Whispers.register(bus);   // E S3
        FlightLog.register(bus);   // E S4

        Ledger.register(bus);   // C6: STEWARD's ledger
        ForgedReports.register(bus);   // C7: forged report sheets
    }

    /**
     * The opening cinematic ends "the next morning", and world time runs while it plays. So when the
     * first player in a new world takes control, morning starts then: a full day one, not two thirds
     * of one. (Only on the world's first day, so nobody else's clock jumps back later.)
     */
    private static void onHandoff(com.tmac2k.allclear.cinematic.Act0Server.Act0HandoffEvent event) {
        ServerPlayer player = event.getPlayer();
        ServerLevel level = player.serverLevel();
        long now = level.getDayTime();
        if (now < SUNSET && level.players().size() == 1) {
            level.setDayTime(0);
            data(player).putLong("WakeDay", 0);
            VISOR_ON.remove(player.getUUID());
            AllClear.LOGGER.info("[STORY] {} took control at {}: morning starts now", player.getGameProfile().getName(), now);
        }
    }

    /**
     * No sleeping through night one or the first hunt night: those nights are the point. (Sleep would
     * skip the pack entirely.) Any other night, sleep as usual.
     */
    private static void onSleep(net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getProblem() != null) return;
        long wakeDay = wakeDay(player);
        if (wakeDay < 0) return;
        long now = player.level().getDayTime(), day = now / 24000L;
        CompoundTag d = data(player);
        boolean nightOne = isNightOne(player, now);
        boolean hunt = isHuntNight(d, day)
                || MissionProfile.of(player.level()).noSleepAllHunts() && com.tmac2k.allclear.world.HuntNight.isActive(player.level());   // E S2: Hunted
        // D1: nor through the siege of the first mine.
        if (StewardOffer.siegeTonight(player)) {
            event.setProblem(net.minecraft.world.entity.player.Player.BedSleepingProblem.OTHER_PROBLEM);
            player.displayClientMessage(Component.translatable("message.allclear.cant_sleep_siege").withStyle(ChatFormatting.GOLD), true);
            Thoughts.think(player, "cant_sleep_siege");
            return;
        }
        if (nightOne || hunt) {
            event.setProblem(net.minecraft.world.entity.player.Player.BedSleepingProblem.OTHER_PROBLEM);
            player.displayClientMessage(Component.translatable("message.allclear.cant_sleep").withStyle(ChatFormatting.GOLD), true);
            Thoughts.think(player, nightOne ? "cant_sleep" : "cant_sleep_hunt");
            return;
        }
        // Nobody sleeps through someone else's first night or hunt night either (fun review r1, P1-7).
        for (ServerPlayer other : player.serverLevel().players()) {
            if (other == player || wakeDay(other) < 0) continue;
            CompoundTag od = data(other);
            if (isNightOne(other, now) || isHuntNight(od, day)) {
                event.setProblem(net.minecraft.world.entity.player.Player.BedSleepingProblem.OTHER_PROBLEM);
                player.displayClientMessage(Component.translatable("message.allclear.cant_sleep_team", other.getDisplayName()).withStyle(ChatFormatting.GOLD), true);
                return;
            }
        }
        if (!Story.has(player, "first_dawn")) return;
        // Every other night: sleep only behind walls, with nothing hunting close by. A pack on your scent wakes you.
        ServerLevel level = player.serverLevel();
        // Only ones that matter: hunting you, in sight, or right outside. One in a cave below doesn't keep you up.
        var near = level.getEntitiesOfClass(RestlessEntity.class, player.getBoundingBox().inflate(16), r -> r.isAlive() && !r.isNoAi()
                && (r.getTarget() == player || player.hasLineOfSight(r) || r.distanceToSqr(player) < 6 * 6));
        if (!near.isEmpty()) {
            event.setProblem(net.minecraft.world.entity.player.Player.BedSleepingProblem.NOT_SAFE);
            // Show what's keeping you up, so it can be dealt with.
            for (RestlessEntity r : near) r.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 100, 0, false, false));
            Thoughts.think(player, "cant_sleep_near");
            return;
        }
        // A loud day: they followed the noise home. Not tonight (unless tonight's pack has already come).
        if (Noise.keepsAwake(player)) {
            event.setProblem(net.minecraft.world.entity.player.Player.BedSleepingProblem.OTHER_PROBLEM);
            player.displayClientMessage(Component.translatable("message.allclear.cant_sleep_heat").withStyle(ChatFormatting.GOLD), true);
            return;
        }
        // Sleep skips a night, so it can't skip every night: never two nights running.
        if (d.contains("SleptDay") && d.getLong("SleptDay") == day - 1) {
            event.setProblem(net.minecraft.world.entity.player.Player.BedSleepingProblem.OTHER_PROBLEM);
            player.displayClientMessage(Component.translatable("message.allclear.cant_sleep_again").withStyle(ChatFormatting.GOLD), true);
            Thoughts.think(player, "cant_sleep_again");
            return;
        }
        Shelter.Result r = Shelter.check(level, besideBed(level, event.getPos()));
        // A space too big to check (a great hall, a base joined to its mine) counts as sealed for sleeping.
        if (!r.sealed() && !r.tooBig()) {
            event.setProblem(net.minecraft.world.entity.player.Player.BedSleepingProblem.OTHER_PROBLEM);
            player.displayClientMessage(Component.translatable("message.allclear.cant_sleep_open")
                    .withStyle(ChatFormatting.GOLD), true);
            Shelter.showDrafts(level, r);
            Thoughts.think(player, "cant_sleep_open");
            return;
        }
        d.putLong("SleptDay", day);
    }

    /**
     * Night one is the dusk day itself (or the wake day after sunset, before dusk is recorded). Missing it
     * (offline, another dimension) never blocks sleep for good.
     */
    static boolean isNightOne(ServerPlayer player, long dayTime) {
        CompoundTag d = data(player);
        long day = dayTime / 24000L;
        return d.contains("DuskDay") ? day == d.getLong("DuskDay") && !Story.has(player, "first_dawn")
                : d.contains("WakeDay") && day == d.getLong("WakeDay") && dayTime % 24000L >= SUNSET;
    }

    /** The first hunt night, or a night it's run again on (the Packleader still not down). */
    static boolean isHuntNight(CompoundTag d, long day) {
        return d.contains("DuskDay") && day == d.getLong("DuskDay") + 2 || d.contains("HuntRerunDay") && day == d.getLong("HuntRerunDay");
    }

    /** An open cell beside the bed, inside the room (not above it, which may be the ceiling). */
    static BlockPos besideBed(ServerLevel level, BlockPos bed) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = bed.relative(d);
            if (Shelter.open(level, p) && !level.getBlockState(p).is(net.minecraft.tags.BlockTags.BEDS)) return p;
        }
        return bed.above();
    }

    /** Server stopped: drop in-memory flags. */
    static void clearAll() {
        VISOR_ON.clear();
        MusicCues.clearAll();
    }

    // ---------------------------------------------------------------- per-player story data

    public static CompoundTag data(ServerPlayer p) {
        CompoundTag d = p.getPersistentData().getCompound(DATA);
        p.getPersistentData().put(DATA, d);
        return d;
    }

    /** The game day this player woke on (their "day one"), or -1 before waking. */
    public static long wakeDay(ServerPlayer p) {
        CompoundTag d = data(p);
        return d.contains("WakeDay") ? d.getLong("WakeDay") : -1;
    }

    private static void onClone(PlayerEvent.Clone event) {
        CompoundTag d = event.getOriginal().getPersistentData().getCompound(DATA);
        if (!d.isEmpty()) event.getEntity().getPersistentData().put(DATA, d.copy());
        CompoundTag noise = event.getOriginal().getPersistentData();
        if (noise.contains("allclear_day_noise")) event.getEntity().getPersistentData().putInt("allclear_day_noise", noise.getInt("allclear_day_noise"));
        // The survey pylons already reached: dying doesn't make them new again.
        String pylons = com.tmac2k.allclear.world.Waypoints.PLAYER_KEY;
        if (noise.contains(pylons)) event.getEntity().getPersistentData().putInt(pylons, noise.getInt(pylons));
    }

    // ---------------------------------------------------------------- waking

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        StoryGates.sync(player);
        com.tmac2k.allclear.network.StoryNetwork.sendReadiness(player, 0);   // the readiness line (proposal D3)
        VISOR_ON.remove(player.getUUID());
        // Settlers left frozen by a reveal that a save-and-quit interrupted: back to their day.
        for (var f : player.serverLevel().getEntitiesOfClass(com.tmac2k.allclear.entity.FacsimileEntity.class, player.getBoundingBox().inflate(96),
                f -> f.getPersistentData().getBoolean("allclear_frozen"))) {
            f.setNoAi(false);
            f.setFaceOpen(false);
            f.getPersistentData().remove("allclear_frozen");
        }
        Endings.resume(player);
        Endings.lateArrivals(player);
        if (Story.award(player, "wake")) {
            // Joining after sunset (a server mid-night): the story clock starts at the next morning, not mid-pack.
            long now = player.level().getDayTime();
            data(player).putLong("WakeDay", now / 24000L + (now % 24000L >= SUNSET ? 1 : 0));
            // The mission log and the survey multi-tool, in hand from the first minute (FTB Quests may be absent in dev).
            BuiltInRegistries.ITEM.getOptional(QUEST_BOOK).filter(i -> i != Items.AIR)
                    .ifPresent(book -> player.getInventory().add(new ItemStack(book)));
            player.getInventory().add(new ItemStack(StoryItems.MULTITOOL.get()));
            com.tmac2k.allclear.registry.SurveySuit.equip(player);   // waking in the survey suit, visor open
            Thoughts.think(player, "wake");
            // Say once, plainly, where the mission lives.
            Scenes.after(player, 200, () -> player.displayClientMessage(
                    Component.translatable("message.allclear.book_prompt").withStyle(ChatFormatting.GOLD), true));
            Scenes.after(player, 400, () -> player.displayClientMessage(
                    Component.translatable("message.allclear.book_prompt").withStyle(ChatFormatting.GOLD), true));
        }
        // Boss credit earned while away, or before the quest book shared it.
        if (huntDown(player, data(player))) Story.award(player, "packleader_down");
        if (Bestiary.kills(player, Bestiary.Kind.CUSTODIAN) > 0) Story.award(player, "custodian_down");
        if (player.getStats().getValue(net.minecraft.stats.Stats.ENTITY_KILLED.get(net.minecraft.world.entity.EntityType.WITHER)) > 0) Story.award(player, "armistice_down");
        LandingPoint.onLogin(player);   // E S8: a world that starts mid-story
        Scenes.after(player, 60, () -> QuestBook.catchUp(player));   // worlds already stuck behind an unticked page
    }

    /** Silence costs time: the multi-tool digs at half speed while you sneak. */
    private static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (event.getEntity().isShiftKeyDown() && (event.getEntity().getMainHandItem().is(StoryItems.MULTITOOL.get())
                || event.getEntity().getMainHandItem().is(StoryItems.MULTITOOL_MK2.get()))) {
            event.setNewSpeed(event.getNewSpeed() * 0.5F);
        }
    }

    /** The Mandate Blade: STEWARD's own lattice cuts its people deep, and leaves them reeling. */
    private static void onIncomingDamage(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof com.tmac2k.allclear.entity.FacsimileEntity f
                && event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player p
                && p.getMainHandItem().is(StoryItems.MANDATE_BLADE.get())) {
            event.setAmount(event.getAmount() * 2.5F);
            f.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
        }
    }

    private static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Endings.onCrafted(player, event.getCrafting());
    }

    // ---------------------------------------------------------------- every second

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        Hearing.tick(player);   // C10
        CounterMoves.tick(player);   // C12
        Whispers.tick(player);   // E S3
        if (!player.isSpectator() && player.level().dimension() != Level.OVERWORLD) {
            // Off Earth's surface: the Scorch (the Nether), the debris ring (the End), or space itself (Ad Astra).
            var dim = player.level().dimension().location();
            if (dim.getNamespace().equals("ad_astra") && Story.award(player, "left_earth")) Thoughts.think(player, "left_earth");
            else if (player.level().dimension() == Level.NETHER && Story.award(player, "scorch")) Thoughts.think(player, "scorch");
            else if (player.level().dimension() == Level.END && Story.award(player, "debris_ring")) {
                Story.award(player, "left_earth");   // the debris ring is in orbit: off the world
                Thoughts.think(player, "debris_ring");
            }
        }
        if (player.isSpectator() || player.level().dimension() != Level.OVERWORLD) { Thoughts.tick(player); return; }
        ServerLevel level = player.serverLevel();
        AllClearState state = AllClearState.get(level);
        BlockPos wake = state.getLanderSpawn();

        // The empty seats: the first look round the cabin after waking.
        // Only the Pilgrim's own seats: crash seats can be crafted now (Dec 6), and one in a base isn't the wreck.
        if (!Story.has(player, "seats_seen") && player.tickCount > 200 && nearBlock(level, player.blockPosition(), ModBlocks.CRASH_SEAT.get(), 4)
                && com.tmac2k.allclear.world.WorldEvents.inWreck(level, player.blockPosition())) {
            Story.award(player, "seats_seen");
            Thoughts.think(player, "seats");
            Thoughts.think(player, "shelter_hint");   // a safe place, said early (team feedback, fun review r1 batch 2)
        }
        // The flight consoles still glow: a nudge toward the captain's log.
        if (!Story.has(player, "read_log") && Story.has(player, "seats_seen") && nearBlock(level, player.blockPosition(), ModBlocks.FLIGHT_CONSOLE.get(), 3)) {
            Thoughts.think(player, "console");
        }
        // Step outside: out of the Pilgrim, under the open sky, away from where you woke.
        if (wake != null && player.blockPosition().distSqr(wake) > 18 * 18 && level.canSeeSky(player.blockPosition().above())) {
            if (Story.award(player, "step_outside")) {
                Thoughts.think(player, "outside");
                Thoughts.think(player, "drag_marks");
            }
        }
        trail(player, level);
        wearMask(player);
        if (player.tickCount % 40 == 0 && !Thoughts.had(player, "listener")) {
            for (var l : level.getEntitiesOfClass(com.tmac2k.allclear.entity.ListenerEntity.class, player.getBoundingBox().inflate(20))) {
                if (player.hasLineOfSight(l)) { Thoughts.think(player, "listener"); break; }
            }
        }
        // Fun review P1-11: the first sight of each new kind gets a line.
        if (player.tickCount % 40 == 20) RestlessKinds.firstSightings(player, level);
        // Rain: they don't hide from rain. Said once, the first time it rains by day after night one.
        if (level.isRaining() && level.isDay() && Story.has(player, "first_dawn")) Thoughts.think(player, "rain");
        dayOne(player, level);
        Welcome.tick(player, level);
        QuietEarth.tick(player, level);
        FirstSettlers.tick(player, level);
        if (player.tickCount % 20 == 7) StewardOffer.tick(player, level);   // D1: the siege of the first mine
        if (player.tickCount % 20 == 3) BlackBox.secondTick(player, BlackBox.clock.getAsLong());   // E S1: objective, idle and stuck clocks
        Keystone.tick(player, level);
        Facility.tick(player, level);
        CrewChannels.tick(player);   // C2: the crew band
        FacilityDefenses.tick(player, level);
        FacilityGuide.tick(player, level);
        OwnVoice.tickHelpers(player, level);
        Thoughts.tick(player);
    }

    /** The crew trail (world plan N2): reaching one of its markers, and carrying one of its torn pages. */
    private static void trail(ServerPlayer player, ServerLevel level) {
        if (!Story.has(player, "trail_found") && player.tickCount % 60 == 0) {
            for (var m : com.tmac2k.allclear.worldgen.CrewTrailFeature.markers(level.getSeed())) {
                if (m.index() == 0) continue;   // the first marker is at the lander itself
                double dx = m.x() + 0.5 - player.getX(), dz = m.z() + 0.5 - player.getZ();
                if (dx * dx + dz * dz < 7 * 7) {
                    Story.award(player, "trail_found");
                    Thoughts.think(player, "trail_found");
                    break;
                }
            }
        }
        // The kit explains itself the first time it's in the pack, however it got there (locker, reward, pickup).
        if (player.tickCount % 40 == 0) {
            var inv = player.getInventory();
            if (inv.contains(new ItemStack(StoryItems.CUTTING_TORCH.get()))) Thoughts.think(player, "cutting_torch");
            if (inv.contains(new ItemStack(StoryItems.SIGNAL_BOARD.get()))) Thoughts.think(player, "signal_board");
            RelayKit.check(player);   // D2: the relay parts tick on the card
            // An alloy in the pack, however it got there (an autocrafter, a teammate), counts as forged.
            for (var alloy : new net.minecraft.world.item.Item[] {StoryItems.MANDATE_INGOT.get(), StoryItems.VESPER_INGOT.get(), StoryItems.CONCORD_INGOT.get()}) {
                if (inv.contains(new ItemStack(alloy))) Endings.onCrafted(player, new ItemStack(alloy));
            }
        }
        if (Story.has(player, "trail_found") && !Story.has(player, "trail_page") && player.tickCount % 20 == 0) emptyPages(player, level);
        if (!Story.has(player, "trail_page")) {
            for (ItemStack s : player.getInventory().items) {
                var book = s.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
                if (book != null && Story.isStoryBook(s, book) && book.title().raw().startsWith("Torn notebook page")) {
                    Story.award(player, "trail_page");
                    Thoughts.think(player, "trail_page");
                    break;
                }
            }
        }
    }

    /** Story data: the page chests (a bit each) this player has stood by and found without a page. */
    static final String PAGES_GONE = "TrailPagesGone";

    /**
     * Beside a page flag with no page left there: the arrow moves on to the next. With none left anywhere (the ground had
     * no room for the chests, or teammates took all three) the step is passed, since the radio waits on it.
     */
    static void emptyPages(ServerPlayer player, ServerLevel level) {
        CompoundTag d = data(player);
        int gone = d.getInt(PAGES_GONE);
        boolean left = false, any = false;
        for (var m : com.tmac2k.allclear.worldgen.CrewTrailFeature.markers(level.getSeed())) {
            if (m.page() == 0) continue;
            any = true;
            double dx = m.x() + 0.5 - player.getX(), dz = m.z() + 0.5 - player.getZ();
            if ((gone >> m.page() & 1) == 0 && dx * dx + dz * dz < 8 * 8 && !com.tmac2k.allclear.worldgen.CrewTrailFeature.hasPage(level, m)) gone |= 1 << m.page();
            if ((gone >> m.page() & 1) == 0) left = true;
        }
        if (gone != d.getInt(PAGES_GONE)) d.putInt(PAGES_GONE, gone);
        if (any && !left) Story.award(player, "trail_page");
    }

    /** Day one and the first nights, measured from this player's wake day. */
    static void dayOne(ServerPlayer player, ServerLevel level) {
        long wakeDay = wakeDay(player);
        if (wakeDay < 0) return;
        long now = level.getDayTime(), day = now / 24000L, t = now % 24000L;
        CompoundTag d = data(player);

        if (day == wakeDay && t < SUNSET) {
            // The visor counts down to sunset once the log has said why it matters, or with three minutes left anyway.
            if ((Story.has(player, "read_log") || t >= LATE - 2400) && VISOR_ON.add(player.getUUID())) {
                StoryNetwork.sendVisor(player, SUNSET);
            }
            if (t >= LATE) Thoughts.think(player, "light_going");
        }
        if (!Story.has(player, "first_dusk") && (day > wakeDay || day == wakeDay && t >= SUNSET)) {
            AllClear.LOGGER.info("[STORY] first dusk: dayTime {}, day {}, t {}, wakeDay {}", now, day, t, wakeDay);
            Story.award(player, "first_dusk");
            d.putLong("DuskDay", day);
            StoryNetwork.sendVisor(player, -1);
            VISOR_ON.remove(player.getUUID());
            Thoughts.think(player, "dusk");
            farCall(player, 0.5F);
        }
        if (!Story.has(player, "first_dusk")) return;
        long duskDay = d.getLong("DuskDay");

        // Night one: a pack comes to wherever the player is, sized by the noise they made all day.
        if (day == duskDay && t >= PACK_ARRIVES && !d.getBoolean("PackSent")) {
            d.putBoolean("PackSent", true);
            int n = Noise.nightOnePack(player);
            int spawned = spawnPack(level, player, n, false);
            AllClear.LOGGER.info("[STORY] night one pack for {}: {} (noise {}), spawned {}", player.getGameProfile().getName(), n, Noise.dayOne(player), spawned);
            farCall(player, 0.9F);
        }
        if (day == duskDay && t >= PACK_ARRIVES && !Thoughts.had(player, "not_animal")
                && !level.getEntitiesOfClass(RestlessEntity.class, player.getBoundingBox().inflate(24)).isEmpty()) {
            Thoughts.think(player, "not_animal");
        }
        // First light after night one.
        if (day > duskDay && t < SUNSET && !Story.has(player, "first_dawn")) {
            Story.award(player, "first_dawn");
            if (!d.getBoolean("DiedNightOne")) Story.award(player, "survived_night_one");
            Thoughts.think(player, d.getBoolean("DiedNightOne") ? "dawn_after_death" : "dawn");
        }
        // Heat: every night after the first hunt night, a loud day brings a pack to wherever you are.
        // At dusk, before anyone can get to bed.
        if (Noise.packDay(d, day) && t >= SUNSET && !Noise.packCame(d, day) && Noise.heat(player) >= Noise.heatPack(player.level())) {
            d.putLong("HeatNight", day);
            int n = Math.min(6, 2 + Noise.heat(player) / Noise.heatPack(player.level()));
            // B4: when the machines made at least half the heat, the pack goes for the loudest one, led by a Burrower.
            BlockPos machine = MachineNoise.packTarget(player, level);
            // D1: nothing comes for a base STEWARD watches. The heat still goes.
            if (StewardOffer.watched(level, player.blockPosition(), StewardOffer.PARTY)) { n = 0; Ledger.add(player, Ledger.CALLED_OFF); }
            else if (machine != null) {
                spawnPack(level, player, n, false, null, machine);
                Thoughts.think(player, "machine_pack");
            } else spawnPack(level, player, n, false);
            Noise.setHeat(player, 0);
            if (n > 0) {
                farCall(player, 0.9F);
                Thoughts.think(player, "heat_pack");
            }
            AllClear.LOGGER.info("[STORY] heat pack of {} for {}", n, player.getGameProfile().getName());
        }
        // Each morning the noise of yesterday fades a little.
        if (t < 100 && d.getLong("HeatFaded") != day) {
            d.putLong("HeatFaded", day);
            Ledger.dawn(player, d, day, duskDay + 2);   // C6
            Noise.setHeat(player, Noise.heat(player) * 6 / 10);
            MachineNoise.fade(player);
            // And last night's pack melts back into the shade instead of camping outside for good.
            for (RestlessEntity r : level.getEntitiesOfClass(RestlessEntity.class, player.getBoundingBox().inflate(128),
                    r -> r.getPersistentData().getBoolean("allclear_night_pack") && r.getTarget() == null)) r.discard();
        }
        // The first hunt night is the second night after night one, led by the Packleader.
        long huntDay = duskDay + 2;
        // Fun review backlog 20: every later hunt night they test the walls, however quiet and well lit you are.
        // A Packleader leads; the pack grows a little with each week survived.
        if (day > huntDay && t >= HUNT_STARTS + 600 && d.getLong("ProbeNight") != day && !isHuntNight(d, day)
                && com.tmac2k.allclear.world.HuntNight.isActive(level)
                && !StewardOffer.watched(level, player.blockPosition(), StewardOffer.PARTY)) {   // D1: not at a watched base
            d.putLong("ProbeNight", day);
            Ledger.add(player, Ledger.HUNTS);   // C6
            farCall(player, 1.0F);
            Thoughts.think(player, "probe_pack");
            // One base, one probe: a teammate close by already drew tonight's.
            if (!probeNear(level, player, day)) {
                d.putLong("ProbePackDay", day);
                int n = 3 + (int) Math.min(3, (day - huntDay) / 8);
                BlockPos machine = MachineNoise.packTarget(player, level);
                if (machine != null) spawnPack(level, player, n, true, null, machine);
                else spawnPack(level, player, n, true);
                AllClear.LOGGER.info("[STORY] hunt-night probe of {} for {}", n, player.getGameProfile().getName());
            }
        }
        // The warning comes on the hunt night itself, as the light goes (it had been a night early).
        if (day == huntDay && t >= SUNSET - 2400 && t < HUNT_STARTS) Thoughts.think(player, "hunt_coming");
        // Away that night (in the Nether, or logged out): it comes the first night they are back, while the story still waits on it.
        boolean late = day > huntDay && AllClearState.get(level).getChapter() <= 3 && !huntDown(player, d);
        if ((day == huntDay || late) && t >= HUNT_STARTS && !d.getBoolean("HuntSent")) {
            d.putBoolean("HuntSent", true);
            if (late) for (String k : new String[] {"HuntRerunDay", "HuntRerunSent", "HuntDusk"}) d.putLong(k, day);   // tonight is the hunt night
            Ledger.add(player, Ledger.HUNTS);   // C6
            spawnPack(level, player, MissionProfile.of(level).firstHunt(), true, leader -> d.putUUID("HuntLeader", leader.getUUID()));
            farCall(player, 1.0F);
            Thoughts.think(player, "hunt_night");
        }
        huntAgain(player, level, d, day, t, huntDay);
    }

    /** At most this many re-runs of the first hunt, for a player who keeps missing its Packleader. */
    static final int MAX_HUNT_RERUNS = 3;

    /** A Packleader killed this close to a player puts that player's hunt down too (shared kills, design review P1). */
    static final double HUNT_SHARE = 64, HUNT_SHARE_PENDING = 128;
    /** Players this close share one re-run pack, and one hunt-night probe, a night (one base, one pack). */
    static final double HUNT_SAME_BASE = 96;
    /** The daytime Packleader calls every this many ticks, heard out to {@link #DAY_CALL_RANGE} blocks. */
    static final int DAY_CALL_TICKS = 600;
    static final float DAY_CALL_RANGE = 48;
    /** World-state keys: a player's hunt put down (kept for whoever is offline), a leader confirmed dead or killed. */
    static final String HUNT_DOWN_KEY = "hunt_down:", LEADER_DEAD_KEY = "hunt_leader_dead:", LEADER_DOWN_KEY = "hunt_leader_down:";

    /** True once this player's first-hunt Packleader (or any Packleader or Elder near them) is down. */
    static boolean huntDown(ServerPlayer player, CompoundTag d) {
        if (d.getBoolean("HuntLeaderDown")) return true;
        if (Bestiary.kills(player, Bestiary.Kind.PACKLEADER) + Bestiary.kills(player, Bestiary.Kind.ELDER) > 0) return true;
        AllClearState state = AllClearState.get(player.serverLevel());
        boolean down = state.has(HUNT_DOWN_KEY + player.getStringUUID())
                || d.hasUUID("HuntLeader") && state.has(LEADER_DOWN_KEY + d.getUUID("HuntLeader"));
        if (down) d.putBoolean("HuntLeaderDown", true);
        return down;
    }

    /**
     * Fun review r2: a quiet player can sit the first hunt out, and chapter 3 waits on its Packleader
     * (or an Elder). Until one is down, the hunt's Packleader calls by day and leaves trampled ground
     * where it beds down, so it can be found; it calls at dusk, and the hunt comes again the next night
     * (up to three times).
     */
    private static void huntAgain(ServerPlayer player, ServerLevel level, CompoundTag d, long day, long t, long huntDay) {
        if (!d.hasUUID("HuntLeader")) return;   // hunts sent before this rule (older saves) are left as they were
        UUID leaderId = d.getUUID("HuntLeader");
        var found = level.getEntity(leaderId);
        var leader = found instanceof com.tmac2k.allclear.entity.PackleaderEntity p && p.isAlive() ? p : null;
        // Only a death seen by the death event frees the hunt for a new leader. Not loaded (far off, unloaded) is not dead.
        boolean leaderDead = leader == null && AllClearState.get(level).has(LEADER_DEAD_KEY + leaderId);
        if (huntDown(player, d)) return;
        if (leader != null && t < SUNSET) dayCall(level, leader);
        long last = d.contains("HuntRerunDay") ? d.getLong("HuntRerunDay") : huntDay;
        // Dusk after a hunt night with the Packleader still about: it calls, and (while re-runs are left) the hunt comes again.
        if (day > last && t >= SUNSET && d.getLong("HuntDusk") != day) {
            d.putLong("HuntDusk", day);
            if (leader != null || d.getInt("HuntReruns") < MAX_HUNT_RERUNS) farCall(player, 1.0F);
            if (d.getInt("HuntReruns") < MAX_HUNT_RERUNS) {
                int n = d.getInt("HuntReruns") + 1;
                d.putInt("HuntReruns", n);
                d.putLong("HuntRerunDay", day);
                Thoughts.speak(player, "hunt_back_" + n, Thoughts.SELF);
                AllClear.LOGGER.info("[STORY] hunt re-run {} for {} (Packleader {})", n,
                        player.getGameProfile().getName(), leader != null ? "still about" : leaderDead ? "dead" : "not loaded");
            } else {
                // Out of re-runs: say once where else the story can go.
                Thoughts.think(player, "hunt_gone_quiet");
                if (leader != null) leader.hearNoise(player.blockPosition(), false);
            }
        }
        if (d.contains("HuntRerunDay") && day == d.getLong("HuntRerunDay") && t >= HUNT_STARTS && d.getLong("HuntRerunSent") != day) {
            d.putLong("HuntRerunSent", day);
            farCall(player, 1.0F);
            // One base, one pack: a teammate close by already drew tonight's re-run.
            if (rerunNear(level, player, day)) return;
            d.putLong("HuntRerunPackDay", day);
            if (leader == null) {
                // Dead (not by a player), or left behind somewhere that isn't loaded: a new one leads this pack, as the player is told.
                spawnPack(level, player, MissionProfile.of(level).firstHunt(), true, l -> d.putUUID("HuntLeader", l.getUUID()));
            } else {
                // Still about: it sends a new pack in, and comes itself if it can hear.
                spawnPack(level, player, 4, false);
                leader.hearNoise(player.blockPosition(), false);
            }
        }
    }

    /** Has a player within {@link #HUNT_SAME_BASE} blocks already drawn a hunt-night probe tonight? */
    static boolean probeNear(ServerLevel level, ServerPlayer player, long day) {
        for (ServerPlayer o : level.players()) {
            if (o == player || o.distanceTo(player) > HUNT_SAME_BASE) continue;
            CompoundTag od = data(o);
            if (od.contains("ProbePackDay") && od.getLong("ProbePackDay") == day) return true;
        }
        return false;
    }

    /** Has a player within {@link #HUNT_SAME_BASE} blocks already drawn a re-run pack tonight? */
    static boolean rerunNear(ServerLevel level, ServerPlayer player, long day) {
        for (ServerPlayer o : level.players()) {
            if (o == player || o.distanceTo(player) > HUNT_SAME_BASE) continue;
            CompoundTag od = data(o);
            if (od.contains("HuntRerunPackDay") && od.getLong("HuntRerunPackDay") == day) return true;
        }
        return false;
    }

    /**
     * The hunt's Packleader by day: no glow. A call from where it lies every {@link #DAY_CALL_TICKS} ticks, heard out to
     * {@link #DAY_CALL_RANGE} blocks, and where it beds down the ground is trampled to coarse dirt and scratched.
     */
    static void dayCall(ServerLevel level, net.minecraft.world.entity.Mob leader) {
        CompoundTag pd = leader.getPersistentData();
        long now = level.getGameTime();
        if (pd.contains("allclear_day_call") && now - pd.getLong("allclear_day_call") < DAY_CALL_TICKS && now >= pd.getLong("allclear_day_call")) return;
        pd.putLong("allclear_day_call", now);
        // A sound's reach is 16 blocks per unit of volume.
        level.playSound(null, leader.blockPosition(), ModSounds.RESTLESS_AMBIENT.get(), SoundSource.HOSTILE, DAY_CALL_RANGE / 16F, 0.55F);
        if (!leader.getNavigation().isDone()) return;   // only where it lies up
        trample(level, leader.blockPosition());
    }

    /** Trampled, scratched ground round {@code at}: grass and dirt turn to coarse dirt, with a puff of it. */
    static void trample(ServerLevel level, BlockPos at) {
        var rnd = level.getRandom();
        for (int i = 0; i < 4; i++) {
            BlockPos p = at.offset(rnd.nextInt(5) - 2, -1, rnd.nextInt(5) - 2);
            for (int dy = 1; dy >= -1; dy--) {
                BlockPos q = p.above(dy);
                BlockState s = level.getBlockState(q);
                if ((s.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) || s.is(net.minecraft.world.level.block.Blocks.DIRT)
                        || s.is(net.minecraft.world.level.block.Blocks.PODZOL)) && level.getBlockState(q.above()).getCollisionShape(level, q.above()).isEmpty()) {
                    level.setBlockAndUpdate(q, net.minecraft.world.level.block.Blocks.COARSE_DIRT.defaultBlockState());
                    break;
                }
            }
        }
        level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                net.minecraft.world.level.block.Blocks.COARSE_DIRT.defaultBlockState()), at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, 12, 1.0, 0.05, 1.0, 0.05);
    }

    /**
     * A Packleader died. Any death of a player's own hunt leader frees their hunt for a new leader. Killed by a player, it
     * puts the hunt down for everyone within {@link #HUNT_SHARE} blocks, the killer, and anyone with a hunt still pending
     * within {@link #HUNT_SHARE_PENDING} blocks; kept in world state, so whoever is offline gets it too.
     */
    static void onHuntLeaderDeath(ServerLevel level, net.minecraft.world.entity.Entity leader, @org.jetbrains.annotations.Nullable ServerPlayer killer) {
        AllClearState state = AllClearState.get(level);
        state.firstTime(LEADER_DEAD_KEY + leader.getUUID());
        if (killer == null) return;
        state.firstTime(LEADER_DOWN_KEY + leader.getUUID());
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            CompoundTag d = data(p);
            boolean ownLeader = d.hasUUID("HuntLeader") && d.getUUID("HuntLeader").equals(leader.getUUID());
            boolean near = p.level() == level && p.distanceTo(leader) <= HUNT_SHARE;
            boolean pending = p.level() == level && d.hasUUID("HuntLeader") && !d.getBoolean("HuntLeaderDown") && p.distanceTo(leader) <= HUNT_SHARE_PENDING;
            if (p == killer || ownLeader || near || pending) {
                d.putBoolean("HuntLeaderDown", true);
                state.firstTime(HUNT_DOWN_KEY + p.getStringUUID());
                Story.award(p, "packleader_down");   // Hunt Night in the quest book, for everyone who shares the kill
            }
        }
    }

    /** Is a hunt night forced for anyone right now (the first hunt night of a player's story, or a re-run of it)? */
    public static boolean storyHuntNight(ServerLevel level) {
        long now = level.getDayTime(), day = now / 24000L, t = now % 24000L;
        if (t < SUNSET) return false;
        for (ServerPlayer p : level.players()) {
            CompoundTag d = data(p);
            if (d.getBoolean("HuntSent") && isHuntNight(d, day)) return true;
        }
        return false;
    }

    /**
     * A Restless call somewhere out in the dark, louder each time. E S5: heard from a real bearing, 40 blocks out,
     * the way tonight's pack will come from ({@link #packBearing}), so you can hear which way they're coming.
     */
    public static void farCall(ServerPlayer player, float volume) {
        double a = packBearing(player);
        double x = player.getX() + Math.cos(a) * 40, z = player.getZ() + Math.sin(a) * 40;
        // Volume over 1 widens the range (16 blocks per unit) at full gain; 4 + 6v gives 64-80% gain at 40 blocks, louder each time.
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(ModSounds.RESTLESS_AMBIENT,
                SoundSource.HOSTILE, x, player.getEyeY(), z, 4F + volume * 6F, 0.6F, player.getRandom().nextLong()));
    }

    /** Tonight's bearing for this player's pack (radians), picked once a night so the call and the pack agree. */
    public static double packBearing(ServerPlayer player) {
        CompoundTag d = data(player);
        long night = (player.level().getDayTime() + 12000L) / 24000L;
        if (d.getLong("PackBearingNight") != night || !d.contains("PackBearing")) {
            d.putLong("PackBearingNight", night);
            d.putDouble("PackBearing", player.getRandom().nextDouble() * Math.PI * 2);
        }
        return d.getDouble("PackBearing");
    }

    /**
     * Puts a pack on the ground 36-44 blocks from the player, out of sight, and sends it toward
     * where the player is. They find them, or don't, by the usual rules: sound, scent and sight.
     */
    public static int spawnPack(ServerLevel level, ServerPlayer player, int count, boolean withLeader) {
        return spawnPack(level, player, count, withLeader, null);
    }

    /** As {@link #spawnPack(ServerLevel, ServerPlayer, int, boolean)}, handing the Packleader (if one spawned) to {@code onLeader}. */
    static int spawnPack(ServerLevel level, ServerPlayer player, int count, boolean withLeader,
            java.util.function.Consumer<RestlessEntity> onLeader) {
        var rnd = level.getRandom();
        double angle = packBearing(player);   // E S5: from where the far call came
        int spawned = 0;
        // From chapter 3 a Thrower, Caller or Burrower may come along (fun review P1-11).
        var kinds = RestlessKinds.packKinds(level, count, rnd, player.position());
        BlockPos feet = player.blockPosition();
        boolean tunnels = !level.canSeeSky(feet.above()) && !com.tmac2k.allclear.world.WorldEvents.inWreck(level, feet)
                && !QuietEarth.sealedIn(level, feet) && !com.tmac2k.allclear.sky.Ship.aboard(player);
        for (int i = 0; i < kinds.size() + (withLeader ? 1 : 0); i++) {
            double a = angle + (rnd.nextDouble() - 0.5) * 0.6, r = 36 + rnd.nextInt(9);
            int x = player.getBlockX() + (int) Math.round(Math.cos(a) * r), z = player.getBlockZ() + (int) Math.round(Math.sin(a) * r);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos at = new BlockPos(x, y, z);
            // Underground (a mine, a cave): they come through the tunnels, at the player's level, not on the grass above.
            // Never inside a shut-in shelter (the Pilgrim's cockpit with its hatch closed, a sealed bunker), and never
            // inside the Pilgrim's hull: there they come from outside and have to get in.
            if (tunnels) {
                BlockPos under = QuietEarth.openFloor(level, player.blockPosition(), 14, 30);
                if (under != null && !com.tmac2k.allclear.world.WorldEvents.inWreck(level, under) && !CradleDefence.room(level, under)) at = under;
            }
            boolean leader = withLeader && i == 0;
            RestlessEntity mob = leader ? StoryItems.PACKLEADER.get().spawn(level, at, MobSpawnType.EVENT)
                    : kinds.get(withLeader ? i - 1 : i).spawn(level, at, MobSpawnType.EVENT);
            if (mob == null) continue;
            // Only the Packleader stays for good; the rest circle, and drift off into the shade by day.
            if (leader) {
                mob.setPersistenceRequired();
                if (onLeader != null) onLeader.accept(mob);
            } else mob.getPersistentData().putBoolean("allclear_night_pack", true);
            mob.hearNoise(player.blockPosition(), false);
            spawned++;
        }
        if (spawned > 0) Ledger.pack(player);   // C6
        return spawned;
    }

    /**
     * B4: as above, but the pack is sent at {@code centre} (the loudest machine), spawning 36-44 blocks from it and
     * listening there, with a Burrower leading in place of a plain Restless.
     */
    static int spawnPack(ServerLevel level, ServerPlayer player, int count, boolean withLeader,
            java.util.function.Consumer<RestlessEntity> onLeader, @org.jetbrains.annotations.Nullable BlockPos centre) {
        if (centre == null) return spawnPack(level, player, count, withLeader, onLeader);
        var rnd = level.getRandom();
        double angle = packBearing(player);   // E S5: from where the far call came
        var kinds = new java.util.ArrayList<>(RestlessKinds.packKinds(level, count, rnd, net.minecraft.world.phys.Vec3.atCenterOf(centre)));
        if (!kinds.isEmpty() && !kinds.contains(StoryItems.BURROWER.get())) kinds.set(0, StoryItems.BURROWER.get());
        int spawned = 0;
        for (int i = 0; i < kinds.size() + (withLeader ? 1 : 0); i++) {
            double a = angle + (rnd.nextDouble() - 0.5) * 0.6, r = 36 + rnd.nextInt(9);
            int x = centre.getX() + (int) Math.round(Math.cos(a) * r), z = centre.getZ() + (int) Math.round(Math.sin(a) * r);
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            boolean leader = withLeader && i == 0;
            RestlessEntity mob = leader ? StoryItems.PACKLEADER.get().spawn(level, at, MobSpawnType.EVENT)
                    : kinds.get(withLeader ? i - 1 : i).spawn(level, at, MobSpawnType.EVENT);
            if (mob == null) continue;
            if (leader) {
                mob.setPersistenceRequired();
                if (onLeader != null) onLeader.accept(mob);
            } else mob.getPersistentData().putBoolean("allclear_night_pack", true);
            mob.hearNoise(centre, false);
            spawned++;
        }
        if (spawned > 0) Ledger.pack(player);   // C6
        return spawned;
    }

    // ---------------------------------------------------------------- the lander's fittings and the radio

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer reader
                && event.getLevel().getBlockEntity(event.getPos()) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern) {
            Keystone.onLectern(reader, lectern);
            Welcome.onLectern(reader, lectern);
            Archive.onLectern(reader, lectern);   // the quest book's Archive (game plan 11.5)
        }
        // Shipments: sneaking with an item skips the block's own use, so the relay is handled here, on both
        // sides (the client mustn't place the held block against it while the server ships it).
        if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && event.getEntity().isShiftKeyDown()
                && event.getLevel().getBlockState(event.getPos()).is(StoryItems.RELAY.get())
                && OwnVoice.shippable(event.getEntity().getMainHandItem())) {
            if (event.getEntity() instanceof ServerPlayer sp) OwnVoice.ship(sp, event.getPos());
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            return;
        }
        // C7: STEWARD's screens read. The client can't tell a fitted terminal from a player's monitor (it doesn't
        // know the facility's frame), so it skips its own use of any monitor clicked without sneaking: that use only
        // steps the day, which the server does anyway when it isn't a terminal. The server decides.
        if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && !event.getEntity().isShiftKeyDown()
                && event.getLevel().getBlockState(event.getPos()).is(ModBlocks.MONITOR.get())) {
            if (event.getLevel().isClientSide() || (event.getEntity() instanceof ServerPlayer sp && FacilityLife.onMonitor(sp, event.getPos()))) {
                event.setCanceled(true);
                event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                return;
            }
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        ServerLevel level = player.serverLevel();
        BlockPos pos = event.getPos();
        BlockState s = level.getBlockState(pos);
        if (s.is(ModBlocks.FLIGHT_CONSOLE.get())) {
            boolean holds = false;   // E S4: the console hands a fresh, filled-in copy to anyone without one
            for (var st : player.getInventory().items) if (FlightLog.isFlightLog(st)) holds = true;
            if (!holds && Story.has(player, "read_log")) {
                ItemStack fresh = captainsLog();
                FlightLog.refresh(player, fresh);
                player.getInventory().add(fresh);
            }
            if (Story.award(player, "read_log")) {
                player.getInventory().add(captainsLog());
                player.displayClientMessage(Component.translatable("message.allclear.log.taken").withStyle(ChatFormatting.GOLD), true);
                Thoughts.think(player, "log");
                Thoughts.think(player, "log_dark");
            }
            event.setCanceled(true);
        } else if (s.is(ModBlocks.CRASH_SEAT.get()) && !player.isShiftKeyDown()) {
            bunk(player, level, pos);
            event.setCanceled(true);
        } else if (s.is(ModBlocks.RADIO.get())) {
            if (Welcome.onRadio(player, pos)) event.setCanceled(true);
            else if (Story.award(player, "radio_called")) Thoughts.think(player, "radio_called");
        }
    }

    /**
     * Use a crash seat: check the space round it as a shelter, show where it leaks, and if it's sealed
     * make the seat this player's bunk (where they wake after dying).
     */
    static void bunk(ServerPlayer player, ServerLevel level, BlockPos seat) {
        BlockPos stand = standingSpot(level, seat);
        Shelter.Result r = Shelter.check(level, stand != null ? stand : seat.above());
        Shelter.showDrafts(level, r);
        if (!r.sealed()) {
            player.displayClientMessage((r.tooBig() ? Component.translatable("message.allclear.shelter.too_big")
                    : Component.translatable("message.allclear.shelter.leaks", r.drafts().size())).withStyle(ChatFormatting.GOLD), true);
            Thoughts.think(player, "shelter_leaks");
            return;
        }
        Story.award(player, "shelter_sealed");
        if (r.solid() && r.woodWalls().isEmpty()) Story.award(player, "shelter_solid");   // walls that really hold: no soft walls, no wood
        if (r.lit()) Story.award(player, "shelter_lit");
        String report = !r.solid() ? "message.allclear.shelter.soft"
                : !r.woodWalls().isEmpty() ? "message.allclear.shelter.wood"
                : r.lit() ? "message.allclear.shelter.good" : "message.allclear.shelter.dark";
        int count = r.solid() ? r.woodWalls().size() : r.softWalls().size();
        player.displayClientMessage(Component.translatable(report, count).withStyle(ChatFormatting.GOLD), true);
        if (!r.solid()) Thoughts.think(player, "shelter_soft");
        else if (!r.woodWalls().isEmpty()) Thoughts.think(player, "shelter_wood");
        else if (!r.lit()) Thoughts.think(player, "shelter_dark");
        if (stand != null) {
            player.setRespawnPosition(level.dimension(), stand, player.getYRot(), true, false);
            if (Story.award(player, "bunk")) Thoughts.think(player, r.solid() ? "bunk" : "bunk_soft");
        }
    }

    /** An open spot beside the seat where a player can stand (and wake up). */
    static BlockPos standingSpot(ServerLevel level, BlockPos seat) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = seat.relative(d);
            if (Shelter.open(level, p) && Shelter.open(level, p.above()) && !Shelter.open(level, p.below())) return p;
        }
        return Shelter.open(level, seat.above()) && Shelter.open(level, seat.above(2)) ? seat.above() : null;
    }

    static ItemStack captainsLog() {
        return com.tmac2k.allclear.worldgen.Builder.book(
                Component.translatable("book.allclear.captains_log.title").getString(),
                Component.translatable("book.allclear.captains_log.author").getString(),
                Component.translatable("book.allclear.captains_log.1").getString(),
                Component.translatable("book.allclear.captains_log.2").getString(),
                Component.translatable("book.allclear.captains_log.3").getString());
    }

    // ---------------------------------------------------------------- noise, tools, deaths

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.getAbilities().instabuild) return;
        boolean quiet = player.isShiftKeyDown() && player.getMainHandItem().is(StoryItems.MULTITOOL.get());
        if (!quiet && SuitAbilities.quietHands(player)) {   // D7: Cradle halves it
            Noise.add(player, Noise.BLOCK);
            if (Noise.dayOne(player) >= 12 && !Story.has(player, "first_dusk")) Thoughts.think(player, "noise");
            // Each time the day's noise is enough to bring one more of them tonight, the player feels it.
            int pack = Noise.nightOnePack(player);
            CompoundTag d = data(player);
            if (!Story.has(player, "first_dusk") && pack > Math.max(3, d.getInt("PackFelt"))) {
                d.putInt("PackFelt", pack);
                Thoughts.think(player, "noise_pack_" + Math.min(pack, 6));
            }
        }
    }

    /** The scent mask wears off three times as fast in rain, in water, or at a sprint. */
    private static void wearMask(ServerPlayer player) {
        var mask = player.getEffect(com.tmac2k.allclear.registry.ModEffects.MASKED);
        if (mask == null || !(player.isInWaterOrRain() || player.isSprinting())) return;
        int left = mask.getDuration() - 40;
        player.removeEffect(com.tmac2k.allclear.registry.ModEffects.MASKED);
        if (left > 0) player.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.tmac2k.allclear.registry.ModEffects.MASKED,
                left, mask.getAmplifier(), mask.isAmbient(), mask.isVisible(), mask.showIcon()));
        else Thoughts.think(player, "mask_gone");
    }

    /** The multi-tool, used carefully (sneaking), breaks blocks without a sound the Restless can hear. */
    private static void onGameEvent(VanillaGameEvent event) {
        if (!event.getVanillaEvent().is(GameEvent.BLOCK_DESTROY)) return;
        if (event.getCause() instanceof ServerPlayer p && p.isShiftKeyDown() && p.getMainHandItem().is(StoryItems.MULTITOOL.get())) {
            event.setCanceled(true);
        }
    }

    private static void onPickup(ItemEntityPickupEvent.Post event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        ItemStack stack = event.getOriginalStack();
        if (stack.is(StoryItems.CUTTING_TORCH.get())) Thoughts.think(player, "cutting_torch");
        else if (stack.is(StoryItems.SIGNAL_BOARD.get())) Thoughts.think(player, "signal_board");
        else if (stack.is(StoryItems.RAW_CRADLIUM.get()) && Story.award(player, "cradlite_found")) Thoughts.think(player, "cradlite");
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer dead) Hearing.abort(dead);   // C10: death ends the hearing
        if (event.getEntity() instanceof com.tmac2k.allclear.entity.ForgottenEntity && event.getSource().getEntity() instanceof ServerPlayer fk)
            data(fk).putInt("ForgottenKilled", data(fk).getInt("ForgottenKilled") + 1);   // E S4
        if (event.getEntity() instanceof com.tmac2k.allclear.entity.CustodianEntity
                && event.getSource().getEntity() instanceof ServerPlayer killer) {
            // Shared, like the other bosses: the killer and everyone close enough to have fought it.
            for (ServerPlayer p : killer.server.getPlayerList().getPlayers())
                if (p == killer || !p.isSpectator() && p.level() == event.getEntity().level() && p.distanceTo(event.getEntity()) <= 48) {
                    Story.award(p, "custodian_down");
                    Thoughts.think(p, "custodian_down");
                }
            StoryRecord.emit(killer, "boss", "who", "custodian", "result", "down");   // E S1
        }
        // The First Listener (the Warden, chapter 5) and the Armistice (the Wither, chapter 6): however it dies,
        // everyone close enough to have fought it gets the credit (co-op).
        if (event.getEntity() instanceof net.minecraft.world.entity.monster.warden.Warden w && w.level() instanceof ServerLevel sl) {
            for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, w.getBoundingBox().inflate(48)))
                if (Story.award(p, "listener_down")) Thoughts.think(p, "listener_down");
            StoryRecord.emit(sl.getServer(), "boss", null, "who", "first_listener", "result", "down");   // E S1
        }
        if (event.getEntity() instanceof net.minecraft.world.entity.boss.wither.WitherBoss wb && wb.level() instanceof ServerLevel sl) {
            for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, wb.getBoundingBox().inflate(64)))
                if (Story.award(p, "armistice_down")) Thoughts.think(p, "armistice_down");
            StoryRecord.emit(sl.getServer(), "boss", null, "who", "armistice", "result", "down");   // E S1
        }
        // The Likeness, however it dies (a sentry, lava, a Create saw): Hexium drops and everyone near gets credit.
        if (event.getEntity() instanceof com.tmac2k.allclear.entity.FacsimileEntity f && f.getPersistentData().getBoolean("allclear_likeness")
                && f.level() instanceof ServerLevel sl) {
            Facility.onLikenessDown(sl, f);
            StoryRecord.emit(sl.getServer(), "boss", null, "who", "likeness", "result", "down");   // E S1
        }
        if (event.getEntity() instanceof com.tmac2k.allclear.entity.FacsimileEntity f) Endings.onSquadDeath(f);
        if (event.getEntity() instanceof com.tmac2k.allclear.entity.PackleaderEntity leader && leader.level() instanceof ServerLevel sl) {
            onHuntLeaderDeath(sl, leader, event.getSource().getEntity() instanceof ServerPlayer killer ? killer : null);
            StoryRecord.emit(sl.getServer(), "boss", null, "who", "packleader", "result", "down", "elder", leader.getPersistentData().getBoolean("allclear_elder"));   // E S1
        }
        // ARGUS down: STEWARD loses the orbital relay it forges reports through. From now on, Marian hears only you.
        if (event.getEntity() instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon && event.getEntity().level() instanceof ServerLevel sl
                && sl.dimension() == net.minecraft.world.level.Level.END && AllClearState.get(sl).firstTime("argus_down")) {
            for (ServerPlayer p : sl.getServer().getPlayerList().getPlayers()) {
                p.sendSystemMessage(Component.translatable("message.allclear.argus_down").withStyle(ChatFormatting.DARK_AQUA));
                Thoughts.think(p, "argus_down");
            }
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Endings.onPlayerDeath(player);   // STEWARD's fight resets: nothing ends while you're dead
        BlackBox.death(player, event.getSource());   // E S1
        CompoundTag d = data(player);
        if (Story.has(player, "first_dusk") && !Story.has(player, "first_dawn")) d.putBoolean("DiedNightOne", true);
    }

    /** A Restless clawed through a wall: anyone close hears it, once. */
    public static void onClawedThrough(ServerLevel level, BlockPos pos) {
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(16))) {
            Thoughts.think(p, "clawed_through");
        }
    }

    private static boolean nearBlock(ServerLevel level, BlockPos at, net.minecraft.world.level.block.Block block, int r) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-r, -1, -r), at.offset(r, 2, r))) {
            if (level.getBlockState(p).is(block)) return true;
        }
        return false;
    }
}
