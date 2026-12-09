package com.tmac2k.allclear.story;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.world.AllClearState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jetbrains.annotations.Nullable;

/**
 * D1: STEWARD's Offer, the siege of the first mine. The night after the beacon marks the landing site, two waves come
 * for the base. STEWARD offers to send them away, if it may stand one of its people on the roof. Accept and the pack
 * leaves, the watcher stays, and no night pack comes for that base again while STEWARD stands. Refuse, hold till dawn.
 *
 * <p>Per-player story data: {@code OfferBase} (beacon), {@code OfferDay}, {@code OfferStage} (0 pending, 1 wave one,
 * 2 wave two, 3 offered, 4 refused, 9 done), {@code SiegeDay}. World flags: {@code offer_base:<pos>},
 * {@code offer_answered:<pos>}, {@code offer_forged:<pos>}.
 */
public final class StewardOffer {
    private StewardOffer() {}

    public static final int WAVE_TWO = 17000, OFFER_AT = 17600, NEAR = 96, PARTY = 64, CAP = 12, SHARE = 32;
    public static final String SIEGE_TAG = "allclear_siege", WATCHER_TAG = "allclear_watcher",
            WATCHER_BASE = "allclear_watcher_base", WATCHER_OWNER = "allclear_watcher_owner";
    static final int PENDING = 0, WAVE1 = 1, WAVE2 = 2, OFFERED = 3, REFUSED = 4, DONE = 9;

    public static void register(IEventBus bus) {
        NeoForge.EVENT_BUS.addListener(StewardOffer::onDeath);
    }

    public static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("allclear_offer")
                .then(Commands.argument("choice", StringArgumentType.word()).executes(ctx ->
                        answer(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "choice")) ? 1 : 0)));
    }

    // ---------------------------------------------------------------- scheduling

    /** The beacon has just signed the base off: the siege comes the next night (or the one after, if it's dusk already). */
    public static void onLandingMarked(ServerPlayer p, BlockPos beacon) {
        AllClearState state = AllClearState.get(p.server);
        if (state.isStewardDestroyed()) return;
        CompoundTag d = StoryEvents.data(p);
        if (d.contains("OfferBase")) return;
        // Another player's siege already owns a base here: share it, no second siege.
        for (String k : state.keysStarting("offer_base:")) {
            try {
                if (BlockPos.of(Long.parseLong(k.substring("offer_base:".length()))).closerThan(beacon, SHARE)) return;
            } catch (NumberFormatException ignored) {}
        }
        state.firstTime("offer_base:" + beacon.asLong());
        long now = p.level().getDayTime(), day = now / 24000L;
        d.putLong("OfferBase", beacon.asLong());
        d.putLong("OfferDay", day + (now % 24000L >= StoryEvents.SUNSET ? 2 : 1));
        d.putInt("OfferStage", PENDING);
    }

    /** Once a second from the player tick. */
    public static void tick(ServerPlayer p, ServerLevel level) {
        CompoundTag d = StoryEvents.data(p);
        if (d.contains("HeldBase")) held(p, level, d);
        if (!d.contains("OfferBase")) return;
        int stage = d.getInt("OfferStage");
        if (stage == DONE) return;
        AllClearState state = AllClearState.get(level);
        BlockPos base = BlockPos.of(d.getLong("OfferBase"));
        long now = level.getDayTime(), day = now / 24000L, t = now % 24000L;
        // STEWARD gone, or the story moved past it: dropped quietly.
        if (state.isStewardDestroyed() || (stage == PENDING && state.getChapter() >= 6) || level != p.server.overworld()) {
            if (stage != REFUSED) d.putInt("OfferStage", DONE);
            return;
        }
        boolean near = p.blockPosition().closerThan(base, NEAR);
        switch (stage) {
            case PENDING -> {
                if (day < d.getLong("OfferDay") || !near) return;
                if (t >= StoryEvents.SUNSET - 2400 && t < StoryEvents.HUNT_STARTS) Thoughts.think(p, "siege_coming");
                if (t >= StoryEvents.HUNT_STARTS && t < WAVE_TWO && !huntTonight(level, d, day)) {
                    d.putInt("OfferStage", WAVE1);
                    d.putLong("SiegeDay", day);
                    d.putLong("HeatNight", day);   // the siege is tonight's pack
                    Noise.setHeat(p, 0);
                    StoryEvents.farCall(p, 1.0F);
                    int n = spawnWave(level, base, 1, partySize(level, base));
                    d.putInt("SiegeSpawned", n);
                    AllClear.LOGGER.info("[STORY] siege wave one of {} at {} for {}", n, base, p.getGameProfile().getName());
                }
            }
            case WAVE1, WAVE2, OFFERED -> {
                if (day != d.getLong("SiegeDay")) {   // dawn
                    if (stage == OFFERED && !state.has("offer_answered:" + base.asLong())) markHeld(level, base, day - 1);
                    d.putInt("OfferStage", DONE);
                    return;
                }
                walkPast(p, level, base);
                if (stage == WAVE1 && t >= WAVE_TWO) {
                    d.putInt("OfferStage", WAVE2);
                    int n = spawnWave(level, base, 2, partySize(level, base), CAP - d.getInt("SiegeSpawned"));
                    StoryEvents.farCall(p, 1.0F);
                    AllClear.LOGGER.info("[STORY] siege wave two of {} at {}", n, base);
                    stage = WAVE2;
                }
                if ((stage == WAVE1 || stage == WAVE2) && (t >= OFFER_AT && stage == WAVE2 || hurting(level, base))) {
                    d.putInt("OfferStage", OFFERED);
                    for (ServerPlayer q : level.players()) if (q.blockPosition().closerThan(base, NEAR)) offer(q, base);
                }
                // A death or a relog: the offer stands until dawn, so it's offered again.
                if (stage == OFFERED && near && d.getInt("OfferShownTo") != p.getId() && !state.has("offer_answered:" + base.asLong())) offer(p, base);
            }
            default -> {}
        }
    }

    private static boolean huntTonight(ServerLevel level, CompoundTag d, long day) {
        return com.tmac2k.allclear.world.HuntNight.isActive(level) || StoryEvents.isHuntNight(d, day);
    }

    /** Players within {@link #PARTY} blocks of the base (at least 1). */
    static int partySize(ServerLevel level, BlockPos base) {
        int n = 0;
        for (ServerPlayer q : level.players()) if (q.blockPosition().closerThan(base, PARTY)) n++;
        return Math.max(1, n);
    }

    /** Wave one: a Caller and three, wave two: the Elder and four; one more each per extra player. Never over the cap. */
    public static int waveSize(int wave, int players, int room) {
        return Math.max(0, Math.min(room, (wave == 1 ? 4 : 5) + Math.max(0, players - 1)));
    }

    static int spawnWave(ServerLevel level, BlockPos base, int wave, int players) {
        return spawnWave(level, base, wave, players, CAP);
    }

    static int spawnWave(ServerLevel level, BlockPos base, int wave, int players, int room) {
        int size = waveSize(wave, players, room);
        if (size == 0) return 0;
        var rnd = level.getRandom();
        List<EntityType<? extends RestlessEntity>> kinds = new ArrayList<>(
                RestlessKinds.packKinds(level, size - 1, rnd, net.minecraft.world.phys.Vec3.atCenterOf(base)));
        boolean tunnels = !level.canSeeSky(base.above(2));
        double angle = rnd.nextDouble() * Math.PI * 2;
        int spawned = 0;
        for (int i = 0; i < size; i++) {
            double a = angle + (rnd.nextDouble() - 0.5) * 0.8, r = 36 + rnd.nextInt(9);
            int x = base.getX() + (int) Math.round(Math.cos(a) * r), z = base.getZ() + (int) Math.round(Math.sin(a) * r);
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (tunnels) {
                BlockPos under = QuietEarth.openFloor(level, base, 14, 30);
                if (under != null) at = under;
            }
            RestlessEntity mob;
            if (i == 0 && wave == 1) mob = StoryItems.CALLER.get().spawn(level, at, MobSpawnType.EVENT);
            else if (i == 0) {
                mob = StoryItems.PACKLEADER.get().spawn(level, at, MobSpawnType.EVENT);
                if (mob != null) {
                    mob.getPersistentData().putBoolean("allclear_elder", true);
                    mob.setCustomName(Component.translatable("entity.allclear.elder"));
                    mob.setPersistenceRequired();   // till dawn: the night-pack sweep takes it if it has nobody to chase
                }
            } else mob = kinds.get(i - 1).spawn(level, at, MobSpawnType.EVENT);
            if (mob == null) continue;
            mob.getPersistentData().putBoolean("allclear_night_pack", true);
            mob.getPersistentData().putBoolean(SIEGE_TAG, true);
            mob.hearNoise(base, false);
            spawned++;
        }
        return spawned;
    }

    /** A player near the base at 40% health or less with a siege Restless close by. */
    private static boolean hurting(ServerLevel level, BlockPos base) {
        for (ServerPlayer q : level.players()) {
            if (!q.blockPosition().closerThan(base, PARTY) || q.getHealth() > q.getMaxHealth() * 0.4F) continue;
            if (!level.getEntitiesOfClass(RestlessEntity.class, q.getBoundingBox().inflate(24),
                    r -> r.getPersistentData().getBoolean(SIEGE_TAG)).isEmpty()) return true;
        }
        return false;
    }

    /** The first time a siege Restless walks right past one of the base's helpers. */
    private static void walkPast(ServerPlayer p, ServerLevel level, BlockPos base) {
        if (StoryEvents.data(p).getBoolean("SiegeWalkPast")) return;
        for (FacsimileEntity f : level.getEntitiesOfClass(FacsimileEntity.class, new AABB(base).inflate(PARTY),
                f -> f.getPersistentData().getBoolean("allclear_helper"))) {
            if (!level.getEntitiesOfClass(RestlessEntity.class, f.getBoundingBox().inflate(4),
                    r -> r.getPersistentData().getBoolean(SIEGE_TAG)).isEmpty() && p.distanceTo(f) < 32) {
                StoryEvents.data(p).putBoolean("SiegeWalkPast", true);
                Thoughts.think(p, "siege_walk_past");
                return;
            }
        }
    }

    // ---------------------------------------------------------------- the offer

    static void offer(ServerPlayer p, BlockPos base) {
        StoryEvents.data(p).putInt("OfferShownTo", p.getId());
        Thoughts.speak(p, "steward_offer_1", Thoughts.STEWARD);
        Scenes.after(p, 70, () -> {
            Thoughts.speak(p, "steward_offer_2", Thoughts.STEWARD);
            p.sendSystemMessage(Component.empty().append(choice("accept", ChatFormatting.AQUA)).append("   ")
                    .append(choice("refuse", ChatFormatting.GOLD)));
        });
    }

    private static Component choice(String key, ChatFormatting color) {
        return Component.translatable("offer.allclear." + key).withStyle(Style.EMPTY.withColor(color).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/allclear_offer " + key))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("offer.allclear.hover." + key))));
    }

    /** The open offer the player is standing near: their own, or a teammate's. */
    @Nullable
    static BlockPos openOffer(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        AllClearState state = AllClearState.get(level);
        for (ServerPlayer q : level.players()) {
            CompoundTag d = StoryEvents.data(q);
            if (!d.contains("OfferBase") || d.getInt("OfferStage") != OFFERED) continue;
            BlockPos base = BlockPos.of(d.getLong("OfferBase"));
            if (p.blockPosition().closerThan(base, NEAR) && !state.has("offer_answered:" + base.asLong())) return base;
        }
        return null;
    }

    public static boolean answer(ServerPlayer p, String choice) {
        if (!choice.equals("accept") && !choice.equals("refuse")) return false;
        BlockPos base = openOffer(p);
        if (base == null) {
            p.displayClientMessage(Component.translatable("offer.allclear.away").withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        ServerLevel level = p.serverLevel();
        AllClearState state = AllClearState.get(level);
        state.firstTime("offer_answered:" + base.asLong());
        boolean accept = choice.equals("accept");
        long day = level.getDayTime() / 24000L;
        List<ServerPlayer> near = new ArrayList<>();
        for (ServerPlayer q : level.players()) if (q.blockPosition().closerThan(base, NEAR)) near.add(q);
        for (ServerPlayer q : near) {
            Story.award(q, "offer_answered");
            Story.award(q, accept ? "steward_offer_accepted" : "steward_offer_refused");
            CompoundTag d = StoryEvents.data(q);
            if (d.contains("OfferBase") && BlockPos.of(d.getLong("OfferBase")).equals(base)) d.putInt("OfferStage", accept ? DONE : REFUSED);
        }
        if (accept) {
            for (RestlessEntity r : level.getEntitiesOfClass(RestlessEntity.class, new AABB(base).inflate(128),
                    r -> r.getPersistentData().getBoolean(SIEGE_TAG))) {
                r.breakPack(base, 200);
                Scenes.after(200, () -> { if (r.isAlive()) r.discard(); });
            }
            postWatcher(level, base, p);
            state.watch(base);
            if (state.firstTime("offer_forged:" + base.asLong())) OwnVoice.forge(p.server, OwnVoice.FORGED);
            for (ServerPlayer q : near) {
                Thoughts.think(q, "offer_accepted");
                Scenes.after(q, 70, () -> Thoughts.say(q, "steward_offer_done", Thoughts.STEWARD));
            }
        } else {
            for (ServerPlayer q : near) {
                Thoughts.say(q, "steward_offer_refused", Thoughts.STEWARD);
                StoryEvents.data(q).putLong("HeldBase", base.asLong());
                StoryEvents.data(q).putLong("HeldDay", day);
            }
        }
        AllClear.LOGGER.info("[STORY] STEWARD's offer at {}: {} by {}", base, choice, p.getGameProfile().getName());
        StoryRecord.emit(p, "offer", "choice", choice, "pos", base);   // E S1
        return true;
    }

    /** Players near at dawn after an unanswered offer held it too. */
    private static void markHeld(ServerLevel level, BlockPos base, long siegeDay) {
        for (ServerPlayer q : level.players()) {
            if (!q.blockPosition().closerThan(base, NEAR)) continue;
            StoryEvents.data(q).putLong("HeldBase", base.asLong());
            StoryEvents.data(q).putLong("HeldDay", siegeDay);
        }
    }

    /** Morning after a refusal: the beacon still stands, and nothing of STEWARD's on the roof. */
    private static void held(ServerPlayer p, ServerLevel level, CompoundTag d) {
        long day = level.getDayTime() / 24000L;
        if (day <= d.getLong("HeldDay")) return;
        BlockPos base = BlockPos.of(d.getLong("HeldBase"));
        d.remove("HeldBase");
        d.remove("HeldDay");
        if (level.isLoaded(base) && !level.getBlockState(base).is(StoryItems.SURVEY_BEACON.get())) return;
        if (Story.award(p, "base_held")) Thoughts.think(p, "base_held");
    }

    // ---------------------------------------------------------------- the watcher

    /** One of STEWARD's people on the highest point beside the beacon, face closed, watching. */
    public static FacsimileEntity postWatcher(ServerLevel level, BlockPos base, ServerPlayer owner) {
        BlockPos post = base.above();
        int best = Integer.MIN_VALUE;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (dx == 0 && dz == 0) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base.getX() + dx, base.getZ() + dz);
                // Not up through a mine's roof: keep it within reach of the base.
                if (y > best && y - base.getY() < 24) {
                    best = y;
                    post = new BlockPos(base.getX() + dx, y, base.getZ() + dz);
                }
            }
        }
        FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, post, MobSpawnType.EVENT);
        if (f == null) return null;
        f.getPersistentData().putBoolean(WATCHER_TAG, true);
        f.getPersistentData().putLong(WATCHER_BASE, base.asLong());
        f.getPersistentData().putString(WATCHER_OWNER, owner.getStringUUID());
        f.setHome(post);
        f.setFaceOpen(false);
        f.setPersistenceRequired();
        return f;
    }

    public static boolean isWatcher(FacsimileEntity f) {
        return f.getPersistentData().getBoolean(WATCHER_TAG);
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof FacsimileEntity f) || !isWatcher(f) || !(f.level() instanceof ServerLevel level)) return;
        AllClearState state = AllClearState.get(level);
        state.unwatch(BlockPos.of(f.getPersistentData().getLong(WATCHER_BASE)));
        if (state.isStewardDestroyed()) return;
        try {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(java.util.UUID.fromString(f.getPersistentData().getString(WATCHER_OWNER)));
            if (owner != null) Thoughts.say(owner, "steward_watcher_lost", Thoughts.STEWARD);
        } catch (IllegalArgumentException ignored) {}
    }

    /** No night pack for a watched base, while STEWARD stands. */
    public static boolean watched(ServerLevel level, BlockPos pos, double r) {
        AllClearState state = AllClearState.get(level);
        return !state.isStewardDestroyed() && level.dimension() == net.minecraft.world.level.Level.OVERWORLD && state.watchedNear(pos, r) != null;
    }

    /** Tonight is (or is about to be) a siege night at a base near this player: no sleeping through it. */
    static boolean siegeTonight(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        long day = level.getDayTime() / 24000L;
        for (ServerPlayer q : level.players()) {
            CompoundTag d = StoryEvents.data(q);
            if (!d.contains("OfferBase") || !p.blockPosition().closerThan(BlockPos.of(d.getLong("OfferBase")), NEAR)) continue;
            int stage = d.getInt("OfferStage");
            if (stage == WAVE1 || stage == WAVE2 || stage == OFFERED) return true;
            if (stage == PENDING && day >= d.getLong("OfferDay") && !AllClearState.get(level).isStewardDestroyed()
                    && AllClearState.get(level).getChapter() < 6 && !huntTonight(level, d, day)) return true;
        }
        return false;
    }

    /** For the callbacks: which way this player answered, if they did. */
    public static boolean accepted(ServerPlayer p) {
        return Story.has(p, "steward_offer_accepted");
    }

    public static boolean refused(ServerPlayer p) {
        return Story.has(p, "steward_offer_refused");
    }
}
