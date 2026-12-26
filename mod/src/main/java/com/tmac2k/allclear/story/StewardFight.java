package com.tmac2k.allclear.story;

import com.tmac2k.allclear.registry.ModBlocks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.registry.ModEntities;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * STEWARD's last fight, phase 1 "Reroute" (docs/steward-boss.md v2, increment 2). The hex hall's wall is
 * STEWARD: at the start, six of the lattice's vertex nodes near the player are chosen, spread across the
 * wall and no higher than {@link #MAX_UP} over the player's feet. One at a time a node lights (a sea
 * lantern in the wall) and can be struck for {@link #LIT_TICKS}; {@link #HITS} strikes kill it (it goes black),
 * and the next lights. Left alone, STEWARD reroutes to another. The squad waves of {@link Endings} come
 * alongside. Found no wall (the fight begun outside the hall), the fight is the squad alone, as before.
 *
 * <p>State lives in the player's data, so a fight carries on after logging out. Melee strikes only for
 * now; arrows and the rest of the rules come in a later increment.
 */
public final class StewardFight {
    private StewardFight() {}

    public static final int NODES = 6, HITS = 5, LIT_TICKS = 200, MAX_UP = 5, SEARCH = 40;   // MAX_UP: high nodes still in reach from the floor
    /** Floor pulses (increment 4): every PULSE_EVERY ticks, PULSE_SPOTS spots crackle for PULSE_WARN, then strike. */
    public static final int PULSE_EVERY = 160, PULSE_WARN = 40, PULSE_SPOTS = 3;
    public static final float PULSE_DAMAGE = 4F;
    public static final double PULSE_RADIUS = 1.8;
    static final String TAG = "allclear_steward_fight";
    /** How the player fought phase 1 (melee, ranged or mobile), kept after the fight for phases 2 and 3. */
    public static final String STYLE_TAG = "allclear_steward_style";
    /** Blocks moved during phase 1, per counted strike, above which STEWARD calls you mobile. */
    public static final double MOBILE_PER_STRIKE = 8, MOBILE_MIN = 150;
    /** Phase 2 "Your voice": a fixed three Likenesses, 100 hp each. */
    public static final int LIKENESSES = 3;
    public static final float LIKENESS_HP = 100F;
    /** Phase 3a "The core" (Destroy): 450 hp, at most 25 a hit; bolts; overload at 10% for 20 s. */
    public static final float CORE_HP = 450F, CORE_CAP = 25F, BOLT_DAMAGE = 6F, OVERLOAD_AT = 0.1F;
    public static final int OVERLOAD_TICKS = 400, BOLT_WARN = 15;
    /** Phase 3b "The socket" (Stay and fight): three cycles of three ring nodes, three strikes each, 8 s before ejection. */
    public static final int CYCLES = 3, RING = 3, RING_HITS = 3, EJECT_TICKS = 160;
    public static final float EJECT_DAMAGE = 6F;
    /**
     * Rules: arrows count from within ARROW_RANGE; each extra player near adds PER_PLAYER to Likeness health and
     * CORE_PER_PLAYER to the core's.
     */
    public static final double ARROW_RANGE = 24, PER_PLAYER = 0.35, CORE_PER_PLAYER = 0.2, NEAR = 32;
    /** Counted arrow hits from one player are at least RANGED_GAP ticks apart; a full-power bow shot flies at FULL_SPEED. */
    public static final int RANGED_GAP = 12;
    public static final double FULL_SPEED = 3;
    /** Flying over the fight: more than FLY_UP blocks above the floor for two checks running brings a bolt each check. */
    public static final double FLY_UP = 3;
    public static final float FLY_BOLT = 8F;
    /** The node to strike: warm against the white sea-lantern lattice, with a column of light at it. */
    public static final net.minecraft.world.level.block.Block LIT_NODE = Blocks.OCHRE_FROGLIGHT;
    /** Each player's own last blow and last counted arrow (the spam guards are per striker, not per fight). */
    static final String LAST_BLOW = "allclear_steward_last_blow", LAST_SHOT = "allclear_steward_last_shot";
    /** Phase 2 on: rescued crew stand up and fight. Each step a squad Facsimile near a standing crew member may turn on them. */
    public static final double CREW_CALL = 64, CREW_AGGRO = 8, CREW_HEAL_RANGE = 12;
    /** A standing crew member near you patches you up: 1 heart every CREW_HEAL_STEPS watches (10 s). */
    public static final int CREW_HEAL_STEPS = 5;
    public static final float CREW_HEAL = 2F;
    /** Melee strikes on the wall closer together than this are ignored; the core's damage builds back over CHARGE_TICKS. */
    public static final int STRIKE_GAP = 10, CHARGE_TICKS = 20;
    /** STEWARD's own damage type: armour counts, down to Monolith.ARMOUR_FLOOR of the raw hit (fun review P1-10, Monolith r3). */
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> DAMAGE =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("allclear", "steward"));


    /** B1: STEWARD's units (Facsimile melee, STEWARD bolts): floored by the suit worn (Monolith.armourFloor); the death message names the figure. */
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> UNIT_DAMAGE =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("allclear", "steward_unit"));
    /** Both types: the armour floor reads this tag. */
    public static final net.minecraft.tags.TagKey<net.minecraft.world.damagesource.DamageType> FLOORED =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("allclear", "steward_floored"));

    public static net.minecraft.world.damagesource.DamageSource unitSource(net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity direct,
                                                                         @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity cause) {
        return level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolder(UNIT_DAMAGE)
                .map(h -> new net.minecraft.world.damagesource.DamageSource(h, direct, cause))
                .orElseGet(() -> level.damageSources().mobAttack(direct instanceof net.minecraft.world.entity.LivingEntity l ? l : null));
    }
    static net.minecraft.world.damagesource.DamageSource hurt(ServerLevel level) {
        return level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolder(DAMAGE)
                .map(net.minecraft.world.damagesource.DamageSource::new)
                .orElseGet(() -> level.damageSources().explosion(null, null));
    }

    /**
     * Melee spam guard (fun review P1-8): a blow within {@link #STRIKE_GAP} ticks of the last is swallowed. Returns the
     * charge of this blow: 0 when swallowed, up to 1 after {@link #CHARGE_TICKS}.
     */
    static float charge(ServerPlayer striker, boolean ranged) {
        CompoundTag pd = striker.getPersistentData();
        String key = ranged ? LAST_SHOT : LAST_BLOW;
        long now = striker.serverLevel().getGameTime(), last = pd.getLong(key);
        boolean first = !pd.contains(key);
        if (!first && now >= last && now - last < (ranged ? RANGED_GAP : STRIKE_GAP)) return 0F;
        pd.putLong(key, now);
        if (ranged) return 1F;
        return first || now < last ? 1F : Math.min(1F, (now - last) / (float) CHARGE_TICKS);
    }

    /** Only real arrows (and tridents, which are arrows underneath) count: no snowballs, eggs or pearls. */
    public static boolean countsAsShot(net.minecraft.world.entity.projectile.Projectile p) {
        return p instanceof net.minecraft.world.entity.projectile.AbstractArrow;
    }

    /** A shot's strength on the core: a full-power bow shot is 1, a dribble next to nothing. */
    public static float shotPower(Vec3 motion) {
        return (float) Math.min(1, motion.length() / FULL_SPEED);
    }

    /**
     * The fight's score (fun review backlog 16): the boss track, with a low stinger under it, for this player. The
     * track is bound to the player (an entity sound), so it follows them round the hall instead of fading behind.
     */
    public static void music(ServerPlayer player) {
        // The client's MusicDirector plays Directive I-III for the phase (MUSIC_DRAGON if the music jar is missing).
        MusicCues.refresh(player);
        if (!com.tmac2k.allclear.network.StoryNetwork.takesMusic(player)) {
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(null, SoundSource.MUSIC));
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundEntityPacket(SoundEvents.MUSIC_DRAGON, SoundSource.MUSIC,
                    player, 1F, 0.85F, player.getRandom().nextLong()));
        }
        player.playNotifySound(SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 0.8F, 0.6F);
    }

    /** Stops STEWARD's track for this player (the fight ends, resets, or an ending takes over). */
    public static void stopMusic(ServerPlayer player) {
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(
                SoundEvents.MUSIC_DRAGON.value().getLocation(), SoundSource.MUSIC));
        MusicCues.refresh(player);
    }

    /** Dev and tests: forgets the last blow and shot, so the next one lands fully charged. */
    public static void rest(ServerPlayer player) {
        player.getPersistentData().remove(LAST_BLOW);
        player.getPersistentData().remove(LAST_SHOT);
    }

    /** Marks a crew member brought in for the fight only (their real self is at home): gone when it ends. */
    public static final String STAND_IN_TAG = "allclear_crew_stand_in";

    public static void register(IEventBus bus) {
        bus.addListener(StewardFight::onLeftClick);
        bus.addListener(StewardFight::onBreak);
        bus.addListener(StewardFight::onProjectile);
        bus.addListener(StewardFight::onPearl);
        bus.addListener(StewardFight::onChorus);
        bus.addListener(StewardFight::onUseSocket);
    }

    static CompoundTag data(ServerPlayer p) {
        return p.getPersistentData().getCompound(TAG);
    }

    /** Picks the six nodes; false when there's no hex wall near (then the squad alone decides the fight). */
    public static boolean start(ServerPlayer player) {
        return start(player, SEARCH);
    }

    /** The same within {@code search} blocks (tests keep it tight, so a neighbouring test's wall is never picked). */
    public static boolean start(ServerPlayer player, int search) {
        ServerLevel level = player.serverLevel();
        BlockState node = ModBlocks.STEWARD_HEX_NODE.get().defaultBlockState();
        BlockPos feet = player.blockPosition();
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(feet.offset(-search, -12, -search), feet.offset(search, 12, search))) {
            if (!level.getBlockState(p).is(node.getBlock())) continue;   // lit or not: the pad's wave lights them
            // A vertex in a lit line: a lantern beside it (the slants leave a vertex diagonally, so one is enough),
            // and open air in front. The hidden network behind the wall has no air beside it.
            boolean lit = false;
            for (Direction d : Direction.values()) lit |= level.getBlockState(p.relative(d)).is(Blocks.SEA_LANTERN);
            if (!lit) continue;
            boolean faces = false;
            for (Direction d : Direction.Plane.HORIZONTAL) faces |= level.getBlockState(p.relative(d)).isAir();
            if (faces) found.add(p.immutable());
        }
        // Keep the ones in reach from the wall's own floor (its lowest nodes), wherever the player stands.
        int floor = found.stream().mapToInt(BlockPos::getY).min().orElse(0);
        found.removeIf(p -> p.getY() > floor + MAX_UP);
        if (found.size() < NODES) return false;
        // Spread them: sort along the wall, take one from each sixth, alternating low and high.
        boolean wallAlongX = found.stream().mapToInt(BlockPos::getX).max().orElse(0) - found.stream().mapToInt(BlockPos::getX).min().orElse(0)
                >= found.stream().mapToInt(BlockPos::getZ).max().orElse(0) - found.stream().mapToInt(BlockPos::getZ).min().orElse(0);
        found.sort(Comparator.comparingInt(p -> wallAlongX ? p.getX() : p.getZ()));
        ListTag picked = new ListTag();
        for (int k = 0; k < NODES; k++) {
            List<BlockPos> slice = found.subList(k * found.size() / NODES, (k + 1) * found.size() / NODES);
            final boolean high = k % 2 == 1;
            BlockPos pick = slice.stream().max(Comparator.comparingInt(p -> high ? p.getY() : -p.getY())).orElse(slice.get(0));
            picked.add(LongTag.valueOf(pick.asLong()));
        }
        CompoundTag d = new CompoundTag();
        d.put("nodes", picked);
        d.putInt("lit", -1);
        d.putInt("down", 0);
        int players = nearby(player);
        d.putInt("players", players);
        d.putFloat("scale", scale(players));
        d.putFloat("coreScale", coreScale(players));
        // The floor, for telling flight from a jump: the hall's own, or (no facility here) just under the lowest node.
        Arena arena = Arena.find(player);
        d.putDouble("floorY", arena != null ? arena.world(0, 0, 0).getY() : floor - 1);
        player.getPersistentData().put(TAG, d);
        player.getPersistentData().remove(STYLE_TAG);
        light(player, 0);
        return true;
    }

    public static boolean active(ServerPlayer p) {
        return p.getPersistentData().contains(TAG);
    }

    /** Nodes broken so far, out of {@link #NODES}. */
    public static int down(ServerPlayer p) {
        return data(p).getInt("down");
    }

    /** Dev: strikes each lit node down until phase 2 starts. False when there's no wall fight in phase 1. */
    public static boolean skipPhaseOne(ServerPlayer player) {
        if (!active(player) || phase(player) != 1) return false;
        for (int guard = 0; guard < NODES * hitsNeeded(data(player)) * 2 && active(player) && phase(player) == 1; guard++) {
            CompoundTag d = data(player);
            int lit = d.getInt("lit");
            if (lit < 0) light(player, next(d, lit));
            lit = data(player).getInt("lit");
            if (lit < 0) return false;
            rest(player);
            strike(player, pos(data(player).getList("nodes", Tag.TAG_LONG), lit), false);
        }
        return phase(player) >= 2;
    }

    /** Called from the defence watch (every 2 s): reroutes a node left alone too long. */
    public static void step(ServerPlayer player) {
        if (!active(player)) return;
        CompoundTag d = data(player);
        long now = player.serverLevel().getGameTime();
        if (d.getInt("down") < NODES && (d.getInt("lit") < 0 || now >= d.getLong("until"))) light(player, next(d, d.getInt("lit")));
        beacon(player, d);
        boolean flying = flight(player, d);
        // STEWARD learns you: how far you move between watches.
        if (d.contains("lx")) {
            double dx = player.getX() - d.getDouble("lx"), dz = player.getZ() - d.getDouble("lz");
            d.putDouble("moved", d.getDouble("moved") + Math.min(20, Math.sqrt(dx * dx + dz * dz)));
        }
        if (phase(player) >= 2) crewStep(player, d);
        if (phase(player) == 2 && likenesses(player).isEmpty()) { if (destroying(player)) phaseThree(player); else socket(player); }
        if (phase(player) == 3) { if (destroying(player)) coreStep(player, d, now); else socketStep(player, d, now); }
        // Ranged Likenesses shoot, the way you did; any Likeness takes up a bow against a player in the air.
        if (phase(player) == 2 && (flying || style(player).equals("ranged")))
            for (FacsimileEntity f : likenesses(player)) {
                if (!f.getMainHandItem().is(Items.BOW)) f.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                if (f.hasLineOfSight(player) && f.distanceTo(player) < (flying ? 32 : 20)) shoot(f, player);
            }
        d.putDouble("lx", player.getX());
        d.putDouble("lz", player.getZ());
        long pulse = d.getLong("pulse");
        if (pulse == 0) d.putLong("pulse", now + PULSE_EVERY);
        else if (now >= pulse) { d.putLong("pulse", now + PULSE_EVERY); pulse(player); }
    }

    static void shoot(FacsimileEntity from, ServerPlayer at) {
        Arrow arrow = new Arrow(from.level(), from, new ItemStack(Items.ARROW), null);
        double dx = at.getX() - from.getX(), dz = at.getZ() - from.getZ(), dy = at.getY(0.33) - arrow.getY();
        arrow.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.6F, 4F);
        arrow.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED;
        from.level().addFreshEntity(arrow);
        from.playSound(SoundEvents.SKELETON_SHOOT, 1F, 1.2F);
    }

    /**
     * Flying over the fight (elytra, creative-style flight, a tower of blocks): more than {@link #FLY_UP} over the
     * floor for two checks running, STEWARD bolts the player every check, harder. True while that holds.
     */
    static boolean flight(ServerPlayer player, CompoundTag d) {
        if (!d.contains("floorY")) return false;   // fights begun before the floor was kept
        // Everyone striking the wall answers to it, not only the one whose fight it is (design review P1).
        boolean any = false;
        for (ServerPlayer s : strikers(player)) any |= flight(player, s, d);
        return any;
    }

    /** One striker's flight check: their own count of checks running, and bolts at them. */
    static boolean flight(ServerPlayer player, ServerPlayer striker, CompoundTag d) {
        String key = striker == player ? "fly" : "fly:" + striker.getStringUUID();
        boolean high = striker.getY() - d.getDouble("floorY") > FLY_UP;
        int checks = high ? d.getInt(key) + 1 : 0;
        d.putInt(key, checks);
        if (checks < 2) return false;
        if (checks == 2) Thoughts.say(striker, "steward_grounded", Thoughts.STEWARD);
        BlockPos from;
        if (phase(player) == 3) from = core(player);
        else {
            ListTag nodes = d.getList("nodes", Tag.TAG_LONG);
            int lit = d.getInt("lit");
            from = pos(nodes, lit >= 0 && lit < nodes.size() ? lit : NODES / 2);
        }
        bolt(striker, from, FLY_BOLT);
        return true;
    }

    /** A teammate counts as a striker for this many ticks after their last blow or shot on the fight. */
    public static final int STRIKER_TICKS = 200;

    /** Remembers a teammate's strike on this fight (the owner is always a striker). */
    static void noteStriker(ServerPlayer player, CompoundTag d, ServerPlayer striker) {
        if (striker == player) return;
        CompoundTag s = d.getCompound("strikers");
        s.putLong(striker.getStringUUID(), player.serverLevel().getGameTime());
        d.put("strikers", s);
    }

    /** The owner, then every teammate who struck this fight in the last {@link #STRIKER_TICKS} ticks and is still here. */
    public static List<ServerPlayer> strikers(ServerPlayer player) {
        List<ServerPlayer> out = new ArrayList<>();
        out.add(player);
        CompoundTag d = data(player);
        if (!d.contains("strikers")) return out;
        CompoundTag s = d.getCompound("strikers");
        long now = player.serverLevel().getGameTime();
        for (String id : List.copyOf(s.getAllKeys())) {
            long at = s.getLong(id);
            if (now < at || now - at > STRIKER_TICKS) { s.remove(id); continue; }
            ServerPlayer p = player.server.getPlayerList().getPlayer(UUID.fromString(id));
            if (p != null && p != player && p.isAlive() && p.level() == player.level()) out.add(p);
        }
        return out;
    }

    /** Phase 1 strikes per node for {@code players} fighting: two more for each one past the first. */
    public static int hitsFor(int players) {
        return HITS + 2 * Math.max(0, players - 1);
    }

    static int hitsNeeded(CompoundTag d) {
        return hitsFor(Math.max(1, d.getInt("players")));
    }

    /** Strikes each phase 1 node takes in this player's fight. */
    public static int hitsNeeded(ServerPlayer player) {
        return hitsNeeded(data(player));
    }

    /** The nodes to strike right now: phase 1's lit node, or the socket's ring. */
    static List<BlockPos> litNodes(ServerPlayer player, CompoundTag d) {
        List<BlockPos> out = new ArrayList<>();
        ListTag nodes = d.getList("nodes", Tag.TAG_LONG);
        int phase = phase(player);
        if (phase == 1 && d.getInt("lit") >= 0 && d.getInt("lit") < nodes.size()) out.add(pos(nodes, d.getInt("lit")));
        if (phase == 3 && !destroying(player))
            for (int i = 0; i < nodes.size(); i++) if ((d.getInt("ring") & (1 << i)) != 0) out.add(pos(nodes, i));
        return out;
    }

    /** A column of light in front of each node to strike, a few bursts across the check, so it reads across the hall. */
    static void beacon(ServerPlayer player, CompoundTag d) {
        ServerLevel level = player.serverLevel();
        List<BlockPos> lit = litNodes(player, d);
        if (lit.isEmpty()) return;
        for (int t = 0; t < 40; t += 10)
            Scenes.after(t, () -> { for (BlockPos p : lit) if (level.getBlockState(p).is(LIT_NODE)) column(level, p); });
    }

    static void column(ServerLevel level, BlockPos node) {
        Direction face = Direction.NORTH;
        for (Direction dir : Direction.Plane.HORIZONTAL) if (level.getBlockState(node.relative(dir)).isAir()) { face = dir; break; }
        double x = node.getX() + 0.5 + face.getStepX() * 0.7, z = node.getZ() + 0.5 + face.getStepZ() * 0.7;
        for (int k = -6; k <= 6; k++) level.sendParticles(ParticleTypes.END_ROD, x, node.getY() + 0.5 + k * 0.4, z, 1, 0.04, 0.05, 0.04, 0.005);
    }

    /** Picks the pulse spots (one under the player, the rest near) and warns; they strike {@link #PULSE_WARN} later. */
    public static List<Vec3> pulse(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        List<Vec3> spots = new ArrayList<>();
        spots.add(new Vec3(player.getX(), player.getY(), player.getZ()));
        for (int k = 1; k < PULSE_SPOTS; k++) {
            double a = level.random.nextDouble() * Math.PI * 2, r = 3 + level.random.nextDouble() * 4;
            spots.add(new Vec3(player.getX() + Math.cos(a) * r, player.getY(), player.getZ() + Math.sin(a) * r));
        }
        level.playSound(null, player.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.2F, 1.8F);
        for (int t = 0; t < PULSE_WARN; t += 8) Scenes.after(t, () -> { for (Vec3 s : spots) ring(level, s, ParticleTypes.ELECTRIC_SPARK, 10); });
        Scenes.after(PULSE_WARN, () -> strikeFloor(level, spots));
        return spots;
    }

    static void ring(ServerLevel level, Vec3 c, net.minecraft.core.particles.ParticleOptions type, int n) {
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            level.sendParticles(type, c.x + Math.cos(a) * PULSE_RADIUS, c.y + 0.1, c.z + Math.sin(a) * PULSE_RADIUS, 1, 0, 0, 0, 0);
        }
    }

    /** The pulse lands: players standing in a ring take {@link #PULSE_DAMAGE} and are thrown up. */
    public static void strikeFloor(ServerLevel level, List<Vec3> spots) {
        strikeFloor(level, spots, List.copyOf(level.players()));
    }

    public static void strikeFloor(ServerLevel level, List<Vec3> spots, List<ServerPlayer> players) {
        for (Vec3 s : spots) {
            ring(level, s, ParticleTypes.SONIC_BOOM, 4);
            level.playSound(null, BlockPos.containing(s), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 0.6F, 1.8F);
            for (ServerPlayer p : players) {
                if (p.gameMode.getGameModeForPlayer() != net.minecraft.world.level.GameType.SURVIVAL && p.gameMode.getGameModeForPlayer() != net.minecraft.world.level.GameType.ADVENTURE) continue;
                double dx = p.getX() - s.x, dz = p.getZ() - s.z;
                if (dx * dx + dz * dz > PULSE_RADIUS * PULSE_RADIUS || Math.abs(p.getY() - s.y) > 1.5) continue;
                p.hurt(hurt(level), PULSE_DAMAGE);
                p.setDeltaMovement(p.getDeltaMovement().add(0, 0.8, 0));
                p.hurtMarked = true;
            }
        }
    }

    /** Lights node {@code i} (unlights the old one), resetting its strikes. */
    static void light(ServerPlayer player, int i) {
        ServerLevel level = player.serverLevel();
        CompoundTag d = data(player);
        ListTag nodes = d.getList("nodes", Tag.TAG_LONG);
        int old = d.getInt("lit");
        if (old >= 0 && old < nodes.size() && !isDown(d, old)) level.setBlockAndUpdate(pos(nodes, old), ModBlocks.STEWARD_HEX_NODE.get().defaultBlockState());
        if (i < 0) { d.putInt("lit", -1); return; }
        BlockPos at = pos(nodes, i);
        level.setBlockAndUpdate(at, LIT_NODE.defaultBlockState());
        level.playSound(null, at, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.5F, 1.6F);
        column(level, at);
        d.putInt("lit", i);
        d.putInt("hits", 0);
        d.putLong("until", level.getGameTime() + LIT_TICKS);
    }

    static BlockPos pos(ListTag nodes, int i) {
        return BlockPos.of(((LongTag) nodes.get(i)).getAsLong());
    }

    static boolean isDown(CompoundTag d, int i) {
        return (d.getInt("deadMask") & (1 << i)) != 0;
    }

    /** The next node still standing after {@code from}, or -1. */
    static int next(CompoundTag d, int from) {
        for (int k = 1; k <= NODES; k++) {
            int i = Math.floorMod(from + k, NODES);
            if (!isDown(d, i) && i != from) return i;
        }
        return isDown(d, from) || from < 0 ? -1 : from;
    }

    private static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        if (strike(player, event.getPos(), false)) event.setCanceled(true);
    }

    /** An arrow (or a trident) on the lit node counts as a strike, and an arrow is used up. */
    private static void onProjectile(ProjectileImpactEvent event) {
        var shot = event.getProjectile();
        if (!countsAsShot(shot) || !(shot.getOwner() instanceof ServerPlayer player) || !(event.getRayTraceResult() instanceof BlockHitResult hit)) return;
        if (player.position().distanceTo(Vec3.atCenterOf(hit.getBlockPos())) > ARROW_RANGE) return;
        if (strike(player, hit.getBlockPos(), true, shotPower(shot.getDeltaMovement()))
                && !(shot instanceof net.minecraft.world.entity.projectile.ThrownTrident)) shot.discard();
    }

    public static boolean strike(ServerPlayer player, BlockPos at) {
        return strike(player, at, false);
    }

    public static boolean strike(ServerPlayer player, BlockPos at, boolean ranged) {
        return strike(player, at, ranged, 1F);
    }

    /** Whether {@code at} is one of this player's fight nodes (the core and socket are nodes too). */
    static boolean holds(ServerPlayer p, BlockPos at) {
        CompoundTag d = data(p);
        if (d.contains("corePos") && d.getLong("corePos") == at.asLong()) return true;
        ListTag nodes = d.getList("nodes", Tag.TAG_LONG);
        for (int i = 0; i < nodes.size(); i++) if (pos(nodes, i).equals(at)) return true;
        return false;
    }

    /** The player whose fight owns the node at {@code at} (any online player in the level with a fight on), or null. */
    @org.jetbrains.annotations.Nullable
    public static ServerPlayer owner(ServerLevel level, BlockPos at) {
        for (ServerPlayer p : level.players()) if (active(p) && holds(p, at)) return p;
        return null;
    }

    /**
     * A strike at {@code at} by {@code striker}: true when it was a node to strike (counted, or swallowed as too soon).
     * It counts toward whichever fight owns that node, so a teammate's blows and arrows help the one fighting STEWARD.
     * {@code power} scales a shot's damage on the core.
     */
    public static boolean strike(ServerPlayer striker, BlockPos at, boolean ranged, float power) {
        ServerPlayer player = active(striker) && holds(striker, at) ? striker : owner(striker.serverLevel(), at);
        if (player == null) return false;
        CompoundTag d = data(player);
        noteStriker(player, d, striker);
        if (phase(player) == 3) return destroying(player) ? hitCore(player, striker, d, at, ranged, power) : hitRing(player, striker, d, at, ranged);
        int lit = d.getInt("lit");
        if (lit < 0 || !at.equals(pos(d.getList("nodes", Tag.TAG_LONG), lit))) return false;
        ServerLevel level = player.serverLevel();
        if (charge(striker, ranged) == 0F) return true;   // too soon: swallowed, but it was the node
        int hits = d.getInt("hits") + (!ranged && mandate(striker) ? 2 : 1);   // the Mandate Blade does double
        d.putInt("hits", hits);
        // STEWARD learns the one whose fight it is, not their teammates.
        if (striker == player) d.putInt(ranged ? "ranged" : "melee", d.getInt(ranged ? "ranged" : "melee") + 1);
        int need = hitsNeeded(d);
        level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 1.5F, 0.6F + hits * 0.75F / need);
        if (hits < need) return true;
        // Down: the node goes black for good, and the next one lights.
        d.putInt("deadMask", d.getInt("deadMask") | (1 << lit));
        d.putInt("down", d.getInt("down") + 1);
        level.setBlockAndUpdate(at, Blocks.BLACK_CONCRETE.defaultBlockState());
        level.playSound(null, at, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 2F, 0.5F);
        d.putInt("lit", -1);
        int n = next(d, lit);
        if (n >= 0) light(player, n);
        if (d.getInt("down") >= NODES) { learned(player, d); phaseTwo(player); }
        return true;
    }

    /** Phase 1 is over: STEWARD names how you fought, and keeps it. */
    static void learned(ServerPlayer player, CompoundTag d) {
        String style = style(d.getInt("melee"), d.getInt("ranged"), d.getDouble("moved"));
        player.getPersistentData().putString(STYLE_TAG, style);
        Thoughts.say(player, "steward_learned_" + style, Thoughts.STEWARD);
    }

    public static String style(int melee, int ranged, double moved) {
        int strikes = Math.max(1, melee + ranged);
        if (moved >= MOBILE_MIN && moved / strikes >= MOBILE_PER_STRIKE) return "mobile";
        return ranged > melee ? "ranged" : "melee";
    }

    public static String style(ServerPlayer player) {
        String s = player.getPersistentData().getString(STYLE_TAG);
        return s.isEmpty() ? "melee" : s;
    }

    /** Phase 2: three Likenesses of the player, fighting the way STEWARD saw them fight. */
    static void phaseTwo(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        CompoundTag d = data(player);
        String style = style(player);
        ListTag ids = new ListTag();
        for (int i = 0; i < LIKENESSES; i++) {
            double a = i * Math.PI * 2 / LIKENESSES;
            BlockPos at = QuietEarth.openFloor(level, player.blockPosition().offset((int) (Math.cos(a) * 7), 0, (int) (Math.sin(a) * 7)), 0, 4);
            if (at == null) at = player.blockPosition().offset((int) (Math.cos(a) * 4), 0, (int) (Math.sin(a) * 4));
            FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, at, MobSpawnType.EVENT);
            if (f == null) continue;
            f.setRole(FacsimileEntity.Role.SQUAD);
            f.setPersistenceRequired();
            f.getPersistentData().putString(TAG, player.getStringUUID());   // a fight figure: no bestiary credit
            f.setCustomName(Component.literal("Likeness of " + player.getGameProfile().getName()).withStyle(ChatFormatting.AQUA));
            f.getAttribute(Attributes.MAX_HEALTH).setBaseValue(LIKENESS_HP * scale(player) * MissionProfile.of(player.level()).bossHealth());
            f.setHealth(f.getMaxHealth());
            switch (style) {
                case "ranged" -> f.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                case "mobile" -> {
                    f.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, -1, 1));
                    f.addEffect(new MobEffectInstance(MobEffects.JUMP, -1, 1));
                }
                default -> f.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            }
            // It's as hard to hurt as you are (fun review P1-10): a plain set matching your armour, never a copy
            // of your own suit (no dupes, no enchantments, nothing to drop).
            net.minecraft.world.item.Item[] set = likenessArmour(player.getArmorValue());
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int s = 0; s < slots.length; s++) {
                f.setItemSlot(slots[s], new ItemStack(set[s]));
                f.setDropChance(slots[s], 0F);
            }
            f.setDropChance(EquipmentSlot.MAINHAND, 0F);
            f.setTarget(player);
            ids.add(StringTag.valueOf(f.getStringUUID()));
        }
        d.put("likeness", ids);
        d.putInt("phase", 2);
        rally(player);
        music(player);
        level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 2F, 0.7F);
        Thoughts.say(player, "steward_phase2", Thoughts.STEWARD);
        // Your voice: STEWARD plays back what you sent home (honest players hear their warnings, twisted).
        String which = Story.has(player, "report_warned") ? "warned" : "well";
        for (int k = 1; k <= 3; k++) {
            final int line = k;
            Scenes.after(player, 160 * k, () -> { if (active(player) && phase(player) == 2) Thoughts.say(player, "steward_replay_" + which + "_" + line, Thoughts.STEWARD); });
        }
    }

    /**
     * The crew you rescued stand up and fight beside you; crew still in pods stay asleep. Those near come to you;
     * one rescued but far off (at home, unloaded) comes as a stand-in for the fight. Returns how many came.
     */
    public static int rally(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var state = com.tmac2k.allclear.world.AllClearState.get(level);
        ListTag ids = new ListTag();
        boolean[] here = new boolean[CrewEntity.VARIANTS + 1];
        for (CrewEntity c : level.getEntitiesOfClass(CrewEntity.class, player.getBoundingBox().inflate(CREW_CALL),
                c -> c.isAlive() && !c.isAsleep() && !c.getPersistentData().contains(STAND_IN_TAG))) {
            if (here[c.getVariant()]) continue;   // one of each face
            here[c.getVariant()] = true;
            c.joinFight(player);
            if (c.distanceTo(player) > 12) {
                BlockPos at = QuietEarth.openFloor(level, player.blockPosition(), 2, 5);
                if (at != null) c.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            }
            ids.add(StringTag.valueOf(c.getStringUUID()));
        }
        for (int v = 1; v <= CrewEntity.VARIANTS; v++) {
            if (here[v] || !state.has("crew_freed:" + v)) continue;
            BlockPos at = QuietEarth.openFloor(level, player.blockPosition(), 2, 6);
            if (at == null) at = player.blockPosition();
            CrewEntity c = ModEntities.CREW.get().create(level);
            if (c == null) continue;
            c.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.random.nextFloat() * 360F, 0F);
            c.setVariant(v);
            c.getPersistentData().putBoolean(STAND_IN_TAG, true);
            c.joinFight(player);
            level.addFreshEntity(c);
            level.sendParticles(ParticleTypes.POOF, c.getX(), c.getY() + 1, c.getZ(), 8, 0.3, 0.5, 0.3, 0.02);
            ids.add(StringTag.valueOf(c.getStringUUID()));
        }
        CompoundTag d = data(player);
        d.put("crew", ids);
        player.getPersistentData().put(TAG, d);
        if (!ids.isEmpty()) Thoughts.say(player, "steward_crew_" + (ids.size() >= CrewEntity.VARIANTS ? "all" : "rise"), Thoughts.CREW);
        return ids.size();
    }

    /** The crew fighting beside this player (down or standing). */
    public static List<CrewEntity> crew(ServerPlayer player) {
        List<CrewEntity> out = new ArrayList<>();
        for (Tag t : data(player).getList("crew", Tag.TAG_STRING))
            if (player.serverLevel().getEntity(UUID.fromString(t.getAsString())) instanceof CrewEntity c && c.isAlive()) out.add(c);
        return out;
    }

    /** The crew pull the squad off you, and patch you up while one of them is still standing near. */
    static void crewStep(ServerPlayer player, CompoundTag d) {
        List<CrewEntity> standing = new ArrayList<>();
        for (CrewEntity c : crew(player)) if (c.isStanding()) standing.add(c);
        if (standing.isEmpty()) return;
        ServerLevel level = player.serverLevel();
        for (FacsimileEntity f : level.getEntitiesOfClass(FacsimileEntity.class, player.getBoundingBox().inflate(NEAR),
                f -> f.getRole() == FacsimileEntity.Role.SQUAD && !f.isDark() && f.isAlive())) {
            CrewEntity near = standing.stream().filter(c -> c.distanceTo(f) <= CREW_AGGRO).min(Comparator.comparingDouble(c -> c.distanceTo(f))).orElse(null);
            if (near != null && level.random.nextBoolean()) f.setTarget(near);
        }
        int beat = d.getInt("crewBeat") + 1;
        d.putInt("crewBeat", beat);
        if (beat % CREW_HEAL_STEPS == 0 && player.getHealth() < player.getMaxHealth()
                && standing.stream().anyMatch(c -> c.distanceTo(player) <= CREW_HEAL_RANGE)) {
            player.heal(CREW_HEAL);
            level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.8, player.getZ(), 2, 0.3, 0.2, 0.3, 0);
        }
    }

    /** The fight is over: the crew stand down (healed), and stand-ins go home. */
    static void releaseCrew(ServerPlayer player) {
        for (CrewEntity c : crew(player)) {
            if (c.getPersistentData().contains(STAND_IN_TAG)) c.discard();
            else c.leaveFight();
        }
    }

    /** The Likenesses still standing. */
    public static List<FacsimileEntity> likenesses(ServerPlayer player) {
        List<FacsimileEntity> out = new ArrayList<>();
        for (Tag t : data(player).getList("likeness", Tag.TAG_STRING))
            if (player.serverLevel().getEntity(UUID.fromString(t.getAsString())) instanceof FacsimileEntity f && f.isAlive()) out.add(f);
        return out;
    }

    public static int phase(ServerPlayer player) {
        return Math.max(1, data(player).getInt("phase"));
    }

    /** The wall fight is won: every node out and every Likeness down. */
    public static boolean done(ServerPlayer player) {
        if (!active(player) || phase(player) < 2 || !likenesses(player).isEmpty()) return false;
        return phase(player) >= 4;
    }

    /** How much of the fight is done, as a count out of {@code of} (for the STEWARD bar). */
    public static int bar(ServerPlayer player, int of) {
        double part = of / 3.0;
        int phase = phase(player);
        if (phase < 2) return (int) Math.round(down(player) * part / NODES);
        if (phase == 2) {
            double hp = 0;
            for (FacsimileEntity f : likenesses(player)) hp += f.getHealth();
            return (int) Math.round(part + part * (1 - hp / (LIKENESSES * LIKENESS_HP * scale(player) * MissionProfile.of(player.level()).bossHealth())));
        }
        double third = destroying(player) ? 1 - data(player).getFloat("core") / (CORE_HP * coreScale(player)) : data(player).getInt("cycle") / (double) CYCLES;
        return (int) Math.round(Math.min(of, 2 * part + part * third));
    }

    /** Health scale for {@code players} fighting: +35% for each one past the first. */
    public static float scale(int players) {
        return (float) (1 + PER_PLAYER * Math.max(0, players - 1));
    }

    public static float scale(ServerPlayer player) {
        float s = data(player).getFloat("scale");
        return s <= 0 ? 1F : s;
    }

    /** The core's health scale for {@code players} fighting: +20% for each one past the first. */
    public static float coreScale(int players) {
        return (float) (1 + CORE_PER_PLAYER * Math.max(0, players - 1));
    }

    public static float coreScale(ServerPlayer player) {
        float s = data(player).getFloat("coreScale");
        return s <= 0 ? 1F : s;
    }

    /** The plain armour set (head, chest, legs, feet) a Likeness wears for a player with this armour value. */
    public static net.minecraft.world.item.Item[] likenessArmour(int armour) {
        if (armour <= 15) return new net.minecraft.world.item.Item[] {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
        if (armour <= 20) return new net.minecraft.world.item.Item[] {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
        return new net.minecraft.world.item.Item[] {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
    }

    /** Survival players within {@link #NEAR} blocks, this one included. */
    static int nearby(ServerPlayer player) {
        int n = 0;
        for (ServerPlayer p : player.serverLevel().players())
            if (p.gameMode.getGameModeForPlayer().isSurvival() && p.distanceTo(player) <= NEAR) n++;
        return Math.max(1, n);
    }

    /** No shortcuts in STEWARD's house: pearls and chorus fruit fail while the fight is on. */
    private static void onPearl(EntityTeleportEvent.EnderPearl event) {
        if (event.getPlayer() != null && active(event.getPlayer())) { event.setCanceled(true); noShortcuts(event.getPlayer()); }
    }

    private static void onChorus(EntityTeleportEvent.ChorusFruit event) {
        if (event.getEntityLiving() instanceof ServerPlayer p && active(p)) { event.setCanceled(true); noShortcuts(p); }
    }

    static void noShortcuts(ServerPlayer player) {
        CompoundTag d = data(player);
        if (d.getBoolean("toldShortcuts")) return;
        d.putBoolean("toldShortcuts", true);
        Thoughts.say(player, "steward_no_shortcuts", Thoughts.STEWARD);
    }

    /** STEWARD's lattice turned on itself: the Mandate Blade in hand. */
    public static boolean mandate(ServerPlayer player) {
        return player.getMainHandItem().is(com.tmac2k.allclear.registry.StoryItems.MANDATE_BLADE.get());
    }

    static boolean destroying(ServerPlayer player) {
        return "destroy".equals(player.getPersistentData().getString(Endings.FIGHT_ENDING_TAG));
    }

    /** Phase 3a: the lattice opens on the core, the middle of the wall. */
    static void phaseThree(ServerPlayer player) {
        CompoundTag d = data(player);
        ListTag nodes = d.getList("nodes", Tag.TAG_LONG);
        BlockPos core = pos(nodes, NODES / 2);
        player.serverLevel().setBlockAndUpdate(core, Blocks.BEACON.defaultBlockState());
        d.putLong("corePos", core.asLong());
        d.putFloat("core", CORE_HP * coreScale(player));
        d.putInt("phase", 3);
        player.serverLevel().playSound(null, core, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.5F, 1.4F);
        music(player);
        Thoughts.say(player, "steward_core", Thoughts.STEWARD);
    }

    /** Phase 3b: the Vesper seated, STEWARD tries to throw it out. */
    static void socket(ServerPlayer player) {
        CompoundTag d = data(player);
        BlockPos core = pos(d.getList("nodes", Tag.TAG_LONG), NODES / 2);
        player.serverLevel().setBlockAndUpdate(core, Blocks.LODESTONE.defaultBlockState());
        d.putLong("corePos", core.asLong());
        d.putInt("phase", 3);
        d.putInt("cycle", 0);
        d.putBoolean("seated", false);
        d.putLong("seatBy", player.serverLevel().getGameTime() + SEAT_GRACE);
        music(player);
        Thoughts.say(player, "steward_socket", Thoughts.STEWARD);
        // Polish plan D leftover: the Vesper has to be seated by hand before the ring fight starts.
        seatPrompt(player);
    }

    static void seatPrompt(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.allclear.steward.seat").withStyle(ChatFormatting.GREEN), true);
    }

    /**
     * Ticks before a player carrying no Vesper has it seated for them (they forged it; that's the key). One who
     * carries it but never seats it has it seated for them after three times as long.
     */
    public static final int SEAT_GRACE = 200;

    static boolean vesper(net.minecraft.world.item.ItemStack s) {
        return s.is(com.tmac2k.allclear.registry.StoryItems.VESPER_INGOT.get());
    }

    static boolean carriesVesper(ServerPlayer player) {
        for (var s : player.getInventory().items) if (vesper(s)) return true;
        return vesper(player.getOffhandItem());
    }

    /** The Vesper goes into the socket: the lattice convulses, and STEWARD starts trying to throw it out. */
    public static void seat(ServerPlayer player) {
        CompoundTag d = data(player);
        if (d.getBoolean("seated") || phase(player) != 3 || destroying(player)) return;
        d.putBoolean("seated", true);
        ServerLevel level = player.serverLevel();
        level.playSound(null, core(player), SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.HOSTILE, 2F, 0.6F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, core(player).getX() + 0.5, core(player).getY() + 0.5, core(player).getZ() + 0.5, 20, 0.5, 0.5, 0.5, 0);
        Thoughts.say(player, "steward_seated", Thoughts.STEWARD);
        ring(player, d);
    }

    private static void onUseSocket(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !active(player) || phase(player) != 3 || destroying(player)) return;
        if (!event.getPos().equals(core(player)) || data(player).getBoolean("seated")) return;
        var held = player.getItemInHand(event.getHand());
        if (!vesper(held)) return;
        held.shrink(1);
        seat(player);
        event.setCanceled(true);
    }

    /** Lights this cycle's ring: three of the wall's other nodes, and starts the ejection charge. */
    static void ring(ServerPlayer player, CompoundTag d) {
        ListTag nodes = d.getList("nodes", Tag.TAG_LONG);
        int mask = 0, cycle = d.getInt("cycle");
        for (int k = 0; k < RING; k++) {
            int i = (cycle + k) % (NODES - 1);
            if (i >= NODES / 2) i++;   // skip the socket itself
            mask |= 1 << i;
            d.putInt("rh" + i, 0);
            player.serverLevel().setBlockAndUpdate(pos(nodes, i), LIT_NODE.defaultBlockState());
        }
        d.putInt("ring", mask);
        d.putLong("eject", player.serverLevel().getGameTime() + EJECT_TICKS);
        player.serverLevel().playSound(null, core(player), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2F, 0.8F);
    }

    /** A strike on a lit ring node; the ring broken wins the cycle. */
    static boolean hitRing(ServerPlayer player, ServerPlayer striker, CompoundTag d, BlockPos at, boolean ranged) {
        ListTag nodes = d.getList("nodes", Tag.TAG_LONG);
        int mask = d.getInt("ring");
        for (int i = 0; i < NODES; i++) {
            if ((mask & (1 << i)) == 0 || !pos(nodes, i).equals(at)) continue;
            ServerLevel level = player.serverLevel();
            if (charge(striker, ranged) == 0F) return true;
            int hits = d.getInt("rh" + i) + 1;
            d.putInt("rh" + i, hits);
            level.playSound(null, at, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.HOSTILE, 1.5F, 0.8F + hits * 0.2F);
            if (hits < RING_HITS) return true;
            level.setBlockAndUpdate(at, Blocks.BLACK_CONCRETE.defaultBlockState());
            mask &= ~(1 << i);
            d.putInt("ring", mask);
            if (mask == 0) {
                int cycle = d.getInt("cycle") + 1;
                d.putInt("cycle", cycle);
                level.playSound(null, core(player), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 2F, 0.5F + cycle * 0.2F);
                Thoughts.say(player, "steward_bargain_" + cycle, Thoughts.STEWARD);
                if (cycle >= CYCLES) {
                    d.putInt("phase", 4);
                    level.setBlockAndUpdate(core(player), Blocks.CRYING_OBSIDIAN.defaultBlockState());
                } else ring(player, d);
            }
            return true;
        }
        return false;
    }

    /**
     * The ejection charge: run out, it throws you back and the ring relights. The core bolts every 4 s once the
     * Vesper is seated, every 2 s in the last cycle; before that it holds fire and keeps asking for the Vesper.
     */
    static void socketStep(ServerPlayer player, CompoundTag d, long now) {
        if (d.contains("seated") && !d.getBoolean("seated")) {   // waiting on the Vesper (fights begun by older builds have no flag)
            seatPrompt(player);
            long by = d.getLong("seatBy");
            if (now >= by + 2L * SEAT_GRACE || (now >= by && !carriesVesper(player))) seat(player);
            return;
        }
        d.putInt("beat", d.getInt("beat") + 1);
        if (d.getInt("beat") % 2 == 0 || d.getInt("cycle") >= CYCLES - 1) bolt(player, core(player));
        if (now < d.getLong("eject")) return;
        ServerLevel level = player.serverLevel();
        level.playSound(null, core(player), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5F, 1.2F);
        Vec3 away = player.position().subtract(Vec3.atCenterOf(core(player))).multiply(1, 0, 1).normalize();
        player.hurt(hurt(level), EJECT_DAMAGE);
        player.setDeltaMovement(away.x * 1.6, 0.6, away.z * 1.6);
        player.hurtMarked = true;
        Thoughts.say(player, "steward_eject", Thoughts.STEWARD);
        ring(player, d);
    }

    public static BlockPos core(ServerPlayer player) {
        return BlockPos.of(data(player).getLong("corePos"));
    }

    public static float coreHealth(ServerPlayer player) {
        return data(player).getFloat("core");
    }

    /** A blow or an arrow on the core: capped damage (a shot's scaled by its speed); none while it overloads. */
    static boolean hitCore(ServerPlayer player, ServerPlayer striker, CompoundTag d, BlockPos at, boolean ranged, float power) {
        if (!at.equals(core(player))) return false;
        if (d.getLong("overload") != 0) return true;
        float charge = charge(striker, ranged);
        if (charge == 0F) return true;
        float dmg = ranged ? 10F * Math.max(0F, Math.min(1F, power))
                : (float) Math.max(4, striker.getAttributeValue(Attributes.ATTACK_DAMAGE) * 2.5) * (0.2F + 0.8F * charge);
        if (!ranged && mandate(striker)) dmg *= 2;   // still inside the cap
        float hp = Math.max(0, d.getFloat("core") - Math.min(CORE_CAP, dmg));
        d.putFloat("core", hp);
        ServerLevel level = player.serverLevel();
        level.playSound(null, at, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.HOSTILE, 1.5F, 0.6F + 0.8F * (1 - hp / (CORE_HP * coreScale(player))));
        if (hp <= CORE_HP * coreScale(player) * OVERLOAD_AT) {
            d.putLong("overload", level.getGameTime() + OVERLOAD_TICKS);
            level.playSound(null, at, SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2F, 0.6F);
            Thoughts.say(player, "steward_overload", Thoughts.STEWARD);
        }
        return true;
    }

    /** The core fights back: bolts every 4 s, every 2 s below half or overloading; the overload runs out. */
    static void coreStep(ServerPlayer player, CompoundTag d, long now) {
        long overload = d.getLong("overload");
        if (overload != 0 && now >= overload) {
            // The overload only ends STEWARD if you saw it through, alive and in the hall (fun review P0-1).
            Arena arena = Arena.find(player);
            boolean away = (arena != null && !arena.contains(player)) || player.position().distanceTo(Vec3.atCenterOf(core(player))) > SEARCH;
            if (!player.isAlive() || away) {
                d.putLong("overload", 0);
                d.putFloat("core", CORE_HP * coreScale(player) * 0.3F);
                Thoughts.say(player, "steward_recovered", Thoughts.STEWARD);
                return;
            }
            d.putInt("phase", 4);
            ServerLevel level = player.serverLevel();
            level.setBlockAndUpdate(core(player), Blocks.BLACK_CONCRETE.defaultBlockState());
            level.playSound(null, core(player), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2F, 0.5F);
            return;
        }
        boolean fast = overload != 0 || d.getFloat("core") < CORE_HP * coreScale(player) / 2;
        d.putInt("beat", d.getInt("beat") + 1);
        if (fast || d.getInt("beat") % 2 == 0) bolt(player, core(player));
        if (overload != 0) pulse(player);
        // Your style turned on you (docs/steward-boss.md): it holds a melee player off, and won't let a ranged one sit back.
        Vec3 c = Vec3.atCenterOf(core(player));
        double far = player.position().distanceTo(c), flat = Math.hypot(player.getX() - c.x, player.getZ() - c.z);
        switch (style(player)) {
            case "melee" -> {
                if (flat < 3.5) {   // across the floor only: a core high in the wall still pushes the player under it
                    Vec3 away = player.position().subtract(Vec3.atCenterOf(core(player))).multiply(1, 0, 1).normalize();
                    player.setDeltaMovement(away.x * 1.2, 0.4, away.z * 1.2);
                    player.hurtMarked = true;
                    player.serverLevel().playSound(null, core(player), SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.HOSTILE, 1.5F, 1.4F);
                }
            }
            case "ranged" -> {
                // Nobody sits back: every striker hanging off more than 12 blocks gets a bolt.
                for (ServerPlayer s : strikers(player)) if (s.position().distanceTo(c) > 12) bolt(s, core(player));
            }
            default -> { }
        }
    }

    /** A bolt: a line of sparks to where the player stands, then it lands there {@link #BOLT_WARN} ticks later. */
    public static void bolt(ServerPlayer player, BlockPos from) {
        bolt(player, from, BOLT_DAMAGE);
    }

    public static void bolt(ServerPlayer player, BlockPos from, float damage) {
        ServerLevel level = player.serverLevel();
        Vec3 a = Vec3.atCenterOf(from), b = player.position().add(0, 1, 0);
        // A mobile player gets cut off: the bolt lands where they're heading.
        if (style(player).equals("mobile")) b = b.add(player.getDeltaMovement().multiply(BOLT_WARN, 0, BOLT_WARN));
        final Vec3 target = b;
        for (int i = 0; i <= 16; i++) {
            Vec3 p = a.lerp(target, i / 16.0);
            level.sendParticles(ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, from, SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 2F, 2F);
        Scenes.after(BOLT_WARN, () -> land(level, from, target, player, damage));
    }

    /**
     * The bolt lands at {@code target}, unless something solid stands between it and the core: then it breaks on that
     * (sparks, a crack) and the player behind it is safe. True when it hurt the player.
     */
    public static boolean land(ServerLevel level, BlockPos from, Vec3 target, ServerPlayer player, float damage) {
        Vec3 core = Vec3.atCenterOf(from);
        // Traced from the target back to the core, so the wall round the core itself never counts as cover.
        BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(target, core, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && hit.getLocation().distanceTo(core) > 1.5) {
            Vec3 at = hit.getLocation();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 16, 0.2, 0.2, 0.2, 0.2);
            level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0.01);
            level.playSound(null, hit.getBlockPos(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1.2F, 0.7F);
            return false;
        }
        level.sendParticles(ParticleTypes.FLASH, target.x, target.y, target.z, 1, 0, 0, 0, 0);
        if (player.isAlive() && player.position().add(0, 1, 0).distanceTo(target) < 1.5) {
            player.hurt(hurt(level), damage);
            return true;
        }
        return false;
    }

    /** Fight nodes (and the core or socket) can't be mined out of the wall, by anyone, while any fight is on. */
    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        if (owner(player.serverLevel(), event.getPos()) != null) event.setCanceled(true);
    }

    /**
     * The fight is called off (the player died): Likenesses go, the crew stand down, and every node goes back into the
     * wall as it was (black ones relit as nodes), so a new fight finds all six again.
     */
    public static void reset(ServerPlayer player) {
        if (!active(player)) return;
        for (FacsimileEntity f : likenesses(player)) f.discard();
        releaseCrew(player);
        ListTag nodes = data(player).getList("nodes", Tag.TAG_LONG);
        BlockState node = ModBlocks.STEWARD_HEX_NODE.get().defaultBlockState();
        for (int i = 0; i < nodes.size(); i++) player.serverLevel().setBlockAndUpdate(pos(nodes, i), node);
        player.getPersistentData().remove(TAG);
        player.getPersistentData().remove(STYLE_TAG);
        rest(player);
        stopMusic(player);
    }

    /** The fight is over: any node still lit goes back to sleep, and the state is dropped. */
    public static void end(ServerPlayer player) {
        if (!active(player)) return;
        for (FacsimileEntity f : likenesses(player)) f.discard();
        releaseCrew(player);
        if (phase(player) == 3) {
            ListTag nodes = data(player).getList("nodes", Tag.TAG_LONG);
            for (int i = 0; i < NODES; i++) player.serverLevel().setBlockAndUpdate(pos(nodes, i), Blocks.BLACK_CONCRETE.defaultBlockState());
        }
        light(player, -1);
        player.getPersistentData().remove(TAG);
        rest(player);
        stopMusic(player);
    }
}
