package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.AdamEntity;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.world.AllClearState;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Game plan 8.3, <b>Adam</b>: the first finished new human (game-design-review, the boss table). Not a fight but a
 * choice, folded into the ethical resolution (design critique, "defer unless integrated"):
 * <ul>
 *   <li>He wakes in the growth chambers the first time a player who has entered the facility walks in, once per
 *   facility, at run time (old worlds get him too). {@code adam_met}. His nameplate stays hidden until STEWARD
 *   names him ({@code steward_adam}).</li>
 *   <li>Use him and he talks, in his own pale voice: gentle, and he repeats STEWARD's phrases because they're the
 *   only ones he has.</li>
 *   <li>Sneak and use him to take him with you ({@code adam_kept}), and again to leave him where he stands. Once
 *   taken he's never stranded: every {@link #KEEP_EVERY} ticks (and on login, respawn and dimension change)
 *   {@link #keepUp} brings him to you if he's in another dimension, more than {@link #STRAY} blocks off, or his
 *   chunk is unloaded (forced back in, and as a last resort a copy from the last snapshot, the old UUID retired so
 *   there are never two).</li>
 *   <li>Hit him twice on purpose and he fights back, frightened, for a few seconds, then dies: no loot
 *   ({@code adam_killed}).</li>
 *   <li>His fate is kept in the world state ({@link AllClearState} one-offs, by facility and player), so an
 *   attacker who logged out still learns it, and a player he was taken from forgets they kept him.</li>
 *   <li>The endings answer for him ({@link #endingLine}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = AllClear.MODID)
public final class Adam {
    private Adam() {}

    /** Where he stands, in the facility's local frame: down the growth chambers' aisle, near the slit of light. */
    public static final int X = 31, Y = 0, Z = 20;
    /** He faces back up the aisle, toward the door. */
    static final Direction FACING = Direction.WEST;
    /** The world's once-per-facility key (plus the halls' origin). */
    public static final String WOKEN = "adam_woken:";
    /** In the player's story data: told him to stay (or never took him). */
    static final String LEFT = "AdamLeft";
    /** ...and where they left him was well away from the facility (their base, say). */
    static final String LEFT_FAR = "AdamLeftFar";
    /** Someone else took him (or he's gone), so he's neither kept nor left by this player. */
    static final String TAKEN = "AdamTaken";
    static final String TALKS = "AdamTalks";
    /** The kept Adam: his UUID, a snapshot, where he was last seen, and the chunk forced to find him. */
    static final String KEPT = "AdamKept", SNAP = "AdamSnap", DIM = "AdamDim", AT = "AdamAt", SEEK = "AdamSeek",
            FORCED = "AdamForced", FORCED_DIM = "AdamForcedDim";
    /** World-state fate keys ({@link AllClearState#has}): by facility and player, plus the UUIDs that aren't him. */
    public static final String FATE_KEPT = "adam_kept:", FATE_LEFT = "adam_left:", FATE_KILLED = "adam_killed:",
            KILLED_BY = "adam_killed_by:", TAKEN_FROM = "adam_taken_from:", GONE = "adam_gone:";
    /** How near he must be when an ending plays for it to count him there. */
    public static final double NEAR = 32;
    /** Further than this (or another dimension) and he's brought to his leader. */
    public static final double STRAY = 64;
    /** Left this far from his facility, he's waiting at your base, not in the chambers. */
    public static final double FAR_FROM_FACILITY = 200;
    public static final int KEEP_EVERY = 40;
    /** Checks with him missing (his chunk forced since the first) before a copy is carried on instead. */
    public static final int RESUMMON_AFTER = 4;
    /** His lines (thought.allclear.adam_talk_N): in order the first time round, then any. */
    public static final int TALK_LINES = 7;

    // ---------------------------------------------------------------- waking

    /** From {@link FacilityGuide#tick}, once a second, while a player stands in the growth chambers. */
    public static void onGrowth(ServerPlayer player, ServerLevel level, Arena frame) {
        if (!Story.has(player, "facility_entered")) return;
        AllClearState state = AllClearState.get(level);
        String key = WOKEN + frame.origin().asLong();
        if (state.has(key)) {
            // A teammate walking in later meets him too.
            if (!Story.has(player, "adam_met") && !level.getEntitiesOfClass(AdamEntity.class, player.getBoundingBox().inflate(16)).isEmpty())
                meet(player, level);
            return;
        }
        if (wake(level, frame, player) != null) {
            state.firstTime(key);
            meet(player, level);
        }
    }

    /** Puts him in the aisle (or the nearest open floor to the player), just finding his feet. Null when there's no room. */
    @Nullable
    public static AdamEntity wake(ServerLevel level, Arena frame, ServerPlayer near) {
        BlockPos at = frame.world(X, Y, Z);
        if (!level.isLoaded(at)) return null;
        if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty())
            at = QuietEarth.openFloor(level, near.blockPosition(), 4, 10);
        if (at == null) return null;
        AdamEntity adam = ModEntities.ADAM.get().create(level);
        if (adam == null) return null;
        float yaw = frame.rot().rotate(FACING).toYRot();
        adam.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0F);
        adam.setYHeadRot(yaw);
        adam.setYBodyRot(yaw);
        adam.setCustomName(Component.translatable("entity.allclear.adam"));
        adam.setCustomNameVisible(false);   // nobody has named him yet: STEWARD does (steward_adam)
        adam.setFacility(Long.toString(frame.origin().asLong()));
        adam.stay(at);
        adam.flinch(60);   // first steps
        adam.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null);
        level.addFreshEntity(adam);
        level.playSound(null, at, SoundEvents.PLAYER_BREATH, SoundSource.NEUTRAL, 1.0F, 1.1F);
        AllClear.LOGGER.info("[STORY] Adam woke at {} for {}", at, near.getGameProfile().getName());
        return adam;
    }

    static void meet(ServerPlayer player, ServerLevel level) {
        if (!Story.award(player, "adam_met")) return;
        StoryEvents.data(player).putBoolean(LEFT, true);   // until you take him
        Thoughts.think(player, "adam");
        if (!AllClearState.get(level).isStewardDestroyed()) Thoughts.say(player, "steward_adam", Thoughts.STEWARD);
    }

    // ---------------------------------------------------------------- talking and the choice

    /** Use: he says something. One line at a time, never over a line still playing. */
    public static void talk(ServerPlayer player, AdamEntity adam) {
        if (!Story.has(player, "adam_met")) meet(player, player.serverLevel());
        if (!Thoughts.idle(player)) return;
        CompoundTag d = StoryEvents.data(player);
        int n = d.getInt(TALKS);
        d.putInt(TALKS, n + 1);
        String line;
        if (AllClearState.get(player.serverLevel()).isStewardDestroyed() && n % 3 == 2) line = "adam_talk_dark";
        else line = "adam_talk_" + (n < TALK_LINES ? n + 1 : 1 + player.getRandom().nextInt(TALK_LINES));
        Thoughts.speak(player, line, Thoughts.ADAM);
        adam.getLookControl().setLookAt(player, 30F, 30F);
        if (n == 0) player.displayClientMessage(Component.translatable("message.allclear.adam_hint").withStyle(ChatFormatting.GRAY), true);
    }

    /** Sneak and use: take him with you, or leave him where he stands. */
    public static void choose(ServerPlayer player, AdamEntity adam) {
        if (!Story.has(player, "adam_met")) meet(player, player.serverLevel());
        ServerLevel level = player.serverLevel();
        AllClearState state = AllClearState.get(level);
        CompoundTag d = StoryEvents.data(player);
        String me = player.getUUID().toString();
        if (adam.isFollowing(player)) {
            adam.stay(adam.blockPosition());
            adam.setLeftBy(player.getUUID());
            d.putBoolean(LEFT, true);
            d.putBoolean(LEFT_FAR, farFromFacility(adam));
            forgetKept(player.server, d);
            state.forgetOnce(FATE_KEPT + adam.getFacility() + ":" + me);
            state.firstTime(FATE_LEFT + adam.getFacility() + ":" + me);
            player.displayClientMessage(Component.translatable("message.allclear.adam_stay").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        // Taken from someone else (following them, or left by them): they no longer have him to keep or to leave.
        if (adam.getLeader() != null && !adam.getLeader().equals(player.getUUID())) release(level, adam, adam.getLeader());
        if (adam.getLeftBy() != null && !adam.getLeftBy().equals(player.getUUID())) release(level, adam, adam.getLeftBy());
        adam.setLeftBy(null);
        adam.follow(player);
        state.forgetOnce(TAKEN_FROM + me);
        state.forgetOnce(FATE_LEFT + adam.getFacility() + ":" + me);
        state.firstTime(FATE_KEPT + adam.getFacility() + ":" + me);
        d.putBoolean(LEFT, false);
        d.remove(TAKEN);
        d.putUUID(KEPT, adam.getUUID());
        remember(d, adam);
        player.displayClientMessage(Component.translatable("message.allclear.adam_follow").withStyle(ChatFormatting.GOLD), true);
        if (Story.award(player, "adam_kept")) {
            Thoughts.speak(player, "adam_kept_reply", Thoughts.ADAM);
            Thoughts.think(player, "adam_kept");
        }
    }

    static boolean farFromFacility(AdamEntity adam) {
        if (adam.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) return true;
        try {
            return !adam.getFacility().isEmpty()
                    && !adam.blockPosition().closerThan(BlockPos.of(Long.parseLong(adam.getFacility())), FAR_FROM_FACILITY);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * {@code who} no longer has him (someone else took him, he turned, or he died): their kept/left flags clear,
     * now if they're online, else on their next login (the world state remembers).
     */
    public static void release(ServerLevel level, AdamEntity adam, UUID who) {
        AllClearState state = AllClearState.get(level);
        state.forgetOnce(FATE_KEPT + adam.getFacility() + ":" + who);
        state.forgetOnce(FATE_LEFT + adam.getFacility() + ":" + who);
        state.firstTime(TAKEN_FROM + who);
        if (adam.getLeftBy() != null && adam.getLeftBy().equals(who)) adam.setLeftBy(null);
        if (level.getServer().getPlayerList().getPlayer(who) instanceof ServerPlayer p) catchUp(p);
    }

    // ---------------------------------------------------------------- harm

    /** Someone hit him on purpose, twice: he turns on them, and STEWARD notices. */
    public static void onTurned(ServerPlayer player, AdamEntity adam) {
        adam.flinch(10);
        if (!AllClearState.get(player.serverLevel()).isStewardDestroyed()) Thoughts.speak(player, "steward_adam_hurt", Thoughts.STEWARD);
    }

    /** He died: his UUID is retired, and whoever killed him carries it, now or at their next login. */
    public static void onDeath(ServerLevel level, AdamEntity adam) {
        AllClearState state = AllClearState.get(level);
        state.firstTime(GONE + adam.getUUID());
        if (adam.getLeader() != null) release(level, adam, adam.getLeader());
        if (adam.getLeftBy() != null) release(level, adam, adam.getLeftBy());
        UUID w = adam.getWrongedBy();
        if (w == null) return;
        state.firstTime(FATE_KILLED + adam.getFacility() + ":" + w);
        state.firstTime(KILLED_BY + w);
        AllClear.LOGGER.info("[STORY] Adam killed by {}", w);
        if (level.getServer().getPlayerList().getPlayer(w) instanceof ServerPlayer p) {
            if (!Story.has(p, "adam_met")) meet(p, level);
            if (!Story.has(p, "adam_killed")) Thoughts.speak(p, "adam_last", Thoughts.ADAM);
            catchUp(p);
        }
    }

    /** A UUID that isn't Adam any more (he died, or a copy of him was carried on): any such entity found is dropped. */
    public static boolean isGone(ServerLevel level, UUID id) {
        return AllClearState.get(level).has(GONE + id);
    }

    /** What the world remembers about Adam that this player hasn't heard yet: killed by them, or taken from them. */
    public static void catchUp(ServerPlayer p) {
        AllClearState state = AllClearState.get(p.server);
        CompoundTag d = StoryEvents.data(p);
        if (state.has(KILLED_BY + p.getUUID()) && Story.award(p, "adam_killed")) Thoughts.think(p, "adam_killed");
        if (state.has(TAKEN_FROM + p.getUUID())) {
            state.forgetOnce(TAKEN_FROM + p.getUUID());
            forgetKept(p.server, d);
            d.putBoolean(TAKEN, true);
            d.putBoolean(LEFT, false);
        }
    }

    // ---------------------------------------------------------------- never stranded

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && p.tickCount % KEEP_EVERY == 0) keepUp(p);
    }

    @SubscribeEvent
    static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) keepUp(p);
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        StoryEvents.data(p).remove(SEEK);   // his chunk may just be loading with yours
        keepUp(p);
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) keepUp(p);
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) unforce(p.server, StoryEvents.data(p));
    }

    /** A player's own swing: the only kind of hit that can turn him ({@link AdamEntity#hurt}). */
    @SubscribeEvent
    static void onAttack(AttackEntityEvent event) {
        if (event.getTarget() instanceof AdamEntity adam) adam.markSwing(event.getEntity());
    }

    /**
     * Keeps the player's Adam with them: brought over if he's in another dimension or more than {@link #STRAY}
     * blocks off; if he isn't loaded anywhere, his last chunk is forced in, and if he still can't be found after
     * {@link #RESUMMON_AFTER} checks, a copy is made from the last snapshot beside the player, under a new UUID,
     * and the old UUID is retired ({@link #GONE}) so it drops itself wherever it turns up.
     */
    public static void keepUp(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) return;
        catchUp(p);
        // Nameplate: once STEWARD has named him to you, his name shows.
        if (Thoughts.had(p, "steward_adam"))
            for (AdamEntity a : p.serverLevel().getEntitiesOfClass(AdamEntity.class, p.getBoundingBox().inflate(NEAR), a -> !a.isCustomNameVisible()))
                a.setCustomNameVisible(true);
        CompoundTag d = StoryEvents.data(p);
        MinecraftServer server = p.server;
        if (!d.hasUUID(KEPT)) {
            adopt(p, d);
            return;
        }
        UUID id = d.getUUID(KEPT);
        if (isGone(p.serverLevel(), id)) {
            forgetKept(server, d);
            return;
        }
        AdamEntity adam = find(server, id);
        if (adam != null) {
            unforce(server, d);
            d.remove(SEEK);
            if (!adam.isAlive() || adam.isTurned()) return;
            if (!adam.isFollowing(p)) {
                forgetKept(server, d);
                d.putBoolean(TAKEN, true);
                return;
            }
            if (adam.level() != p.level() || adam.distanceToSqr(p) > STRAY * STRAY) adam = bring(p, adam);
            if (adam != null) remember(d, adam);
            return;
        }
        int seek = d.getInt(SEEK) + 1;
        d.putInt(SEEK, seek);
        if (seek == 1) force(server, d);
        else if (seek >= RESUMMON_AFTER) resummon(p, d, id);
    }

    /** A save from before {@link #KEPT}: an Adam following this player close by is theirs. */
    private static void adopt(ServerPlayer p, CompoundTag d) {
        if (!Story.has(p, "adam_kept") || d.getBoolean(LEFT) || d.getBoolean(TAKEN)) return;
        for (AdamEntity a : p.serverLevel().getEntitiesOfClass(AdamEntity.class, p.getBoundingBox().inflate(STRAY), a -> a.isAlive() && a.isFollowing(p))) {
            d.putUUID(KEPT, a.getUUID());
            remember(d, a);
            return;
        }
    }

    @Nullable
    private static AdamEntity find(MinecraftServer server, UUID id) {
        for (ServerLevel l : server.getAllLevels())
            if (l.getEntity(id) instanceof AdamEntity a && !a.isRemoved()) return a;
        return null;
    }

    /** Somewhere to stand beside the player. */
    private static BlockPos beside(ServerPlayer p) {
        BlockPos at = QuietEarth.openFloor(p.serverLevel(), p.blockPosition(), 1, 3);
        return at != null ? at : p.blockPosition();
    }

    /** Moves him beside the player, across dimensions if need be. Returns him (a new entity, same UUID, after a dimension change). */
    @Nullable
    private static AdamEntity bring(ServerPlayer p, AdamEntity adam) {
        BlockPos at = beside(p);
        UUID id = adam.getUUID();
        if (adam.level() == p.level()) {
            adam.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            adam.getNavigation().stop();
            return adam;
        }
        if (!adam.teleportTo(p.serverLevel(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.of(), p.getYRot(), 0F)) return null;
        AllClear.LOGGER.info("[STORY] Adam brought to {} in {}", p.getGameProfile().getName(), p.level().dimension().location());
        return p.serverLevel().getEntity(id) instanceof AdamEntity moved ? moved : null;
    }

    /** Carries him on from his snapshot: a new UUID, the old one retired, so there's never two of him. */
    private static void resummon(ServerPlayer p, CompoundTag d, UUID old) {
        CompoundTag snap = d.getCompound(SNAP).copy();
        ServerLevel level = p.serverLevel();
        unforce(p.server, d);
        if (snap.isEmpty()) {
            forgetKept(p.server, d);
            return;
        }
        snap.putString("id", EntityType.getKey(ModEntities.ADAM.get()).toString());
        Entity e = EntityType.loadEntityRecursive(snap, level, x -> x);
        if (!(e instanceof AdamEntity adam)) {
            d.remove(SEEK);
            return;
        }
        AllClearState.get(level).firstTime(GONE + old);
        BlockPos at = beside(p);
        adam.setUUID(UUID.randomUUID());
        adam.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p.getYRot(), 0F);
        adam.follow(p);
        if (!level.addFreshEntity(adam)) {
            AllClear.LOGGER.warn("[STORY] Adam couldn't be carried on at {} (loaded {}, removed {}, uuid taken {})", at.toShortString(),
                    level.isLoaded(at), adam.isRemoved(), level.getEntity(adam.getUUID()) != null);
            d.remove(SEEK);
            return;
        }
        d.putUUID(KEPT, adam.getUUID());
        d.remove(SEEK);
        remember(d, adam);
        AllClear.LOGGER.info("[STORY] Adam carried on to {} (his chunk never loaded; {} retired)", p.getGameProfile().getName(), old);
    }

    private static void remember(CompoundTag d, AdamEntity adam) {
        d.putString(DIM, adam.level().dimension().location().toString());
        d.putLong(AT, adam.blockPosition().asLong());
        d.put(SNAP, adam.saveWithoutId(new CompoundTag()));
    }

    /** Stops keeping track of a kept Adam (the LEFT/TAKEN flags are the caller's). */
    private static void forgetKept(MinecraftServer server, CompoundTag d) {
        unforce(server, d);
        d.remove(KEPT);
        d.remove(SNAP);
        d.remove(DIM);
        d.remove(AT);
        d.remove(SEEK);
    }

    @Nullable
    private static ServerLevel levelOf(MinecraftServer server, String dim) {
        ResourceLocation id = ResourceLocation.tryParse(dim);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    /** Forces the chunk he was last seen in, so he loads (unless someone else already forces it). */
    private static void force(MinecraftServer server, CompoundTag d) {
        if (!d.contains(AT)) return;
        ServerLevel level = levelOf(server, d.getString(DIM));
        if (level == null) return;
        ChunkPos c = new ChunkPos(BlockPos.of(d.getLong(AT)));
        if (level.getForcedChunks().contains(c.toLong())) return;
        level.setChunkForced(c.x, c.z, true);
        d.putLong(FORCED, c.toLong());
        d.putString(FORCED_DIM, d.getString(DIM));
    }

    private static void unforce(MinecraftServer server, CompoundTag d) {
        if (!d.contains(FORCED)) return;
        ServerLevel level = levelOf(server, d.getString(FORCED_DIM));
        ChunkPos c = new ChunkPos(d.getLong(FORCED));
        if (level != null) level.setChunkForced(c.x, c.z, false);
        d.remove(FORCED);
        d.remove(FORCED_DIM);
    }

    // ---------------------------------------------------------------- the endings

    /** Whether Adam is alive and within {@link #NEAR} of the player. */
    public static boolean near(ServerPlayer p) {
        return !p.serverLevel().getEntitiesOfClass(AdamEntity.class, p.getBoundingBox().inflate(NEAR), AdamEntity::isAlive).isEmpty();
    }

    /** {@link #endingLineKey(String, boolean, boolean, boolean, boolean, boolean, boolean, boolean)}, never taken, left in the chambers. */
    @Nullable
    public static String endingLineKey(String ending, boolean met, boolean kept, boolean killed, boolean left, boolean near) {
        return endingLineKey(ending, met, kept, killed, left, near, false, false);
    }

    /**
     * The extra line an ending gets for Adam, or null: his own when he's been taken and stands beside you for
     * Amend, the cure or Destroy; yours, in Destroy, when you killed him or left him behind (in the chambers, or
     * {@code leftFar} at your base). Nothing when someone else {@code taken} him from you.
     */
    @Nullable
    public static String endingLineKey(String ending, boolean met, boolean kept, boolean killed, boolean left, boolean near, boolean taken, boolean leftFar) {
        boolean beside = kept && !killed && !left && !taken && near;
        return switch (ending) {
            case "amend", "cure" -> beside ? "ending_" + ending + "_adam" : null;
            case "destroy" -> killed ? "ending_destroy_adam_killed"
                    : beside ? "ending_destroy_adam_kept"
                    : !taken && met && (left || !kept) && !near ? (left && leftFar ? "ending_destroy_adam_left_base" : "ending_destroy_adam_left")
                    : null;
            default -> null;
        };
    }

    /** From {@link Endings#play}, after an ending's own lines: Adam's line, if this ending has one for him. */
    static void endingLine(ServerPlayer p, String ending) {
        catchUp(p);
        boolean killed = Story.has(p, "adam_killed");
        CompoundTag d = StoryEvents.data(p);
        String key = endingLineKey(ending, Story.has(p, "adam_met"), Story.has(p, "adam_kept"), killed,
                d.getBoolean(LEFT), !killed && near(p), d.getBoolean(TAKEN), d.getBoolean(LEFT_FAR));
        if (key != null) Thoughts.speak(p, key, key.endsWith("_adam") || key.endsWith("_adam_kept") ? Thoughts.ADAM : Thoughts.SELF);
    }
}
