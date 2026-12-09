package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.RelayBreakerBlock;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.StewardCoreEntity;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModEntities;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.BuildPiece;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.joml.Vector3f;

/**
 * STEWARD's last fight, v3: the Directive Monolith (docs/steward-boss.md, docs/steward-build-spec.md).
 *
 * <p>A stationary tower ({@link StewardCoreEntity}) in the middle of the facility's server vault. The loop: survive
 * a scripted attack sequence, switch off the four shield relays (strike their breakers), hit the open core in a
 * short window, get clear before it closes. Four phases by health: Observation, Adaptation (it says what it
 * learned and adds a countermeasure), Preservation (faster, Facsimiles), Unrestricted (below 20%: the shield is gone
 * and the ending branches). Destroy: bring it to zero. Stay and fight: seat the Vesper in the socket and survive
 * three ejection attempts.
 *
 * <p>The arena (dais, pedestal, cover columns, relays, socket) is laid into the vault at run time
 * ({@link #dress}), the first time anyone walks the facility, so older worlds get it too.
 */
public final class Monolith {
    private Monolith() {}

    // ------------------------------------------------------------------ numbers (build spec sections 4 to 7)

    public static final float HEALTH = 420F, HIT_CAP = 12F, WINDOW_SHARE = 0.15F, UNRESTRICTED_AT = 0.2F;
    // 15% a window, not 20%: six windows to the finale instead of four (balance pass). They open at 100, 85, 70,
    // 55, 40 and 25%; the sixth crosses 20% after about two hits and the finale takes over.
    // Destroy's last phase: smaller, slower hits, so the 20% left lasts about 40 seconds instead of 4 (review r1).
    public static final float UNRESTRICTED_CAP = 4F;
    public static final int UNRESTRICTED_GAP = 20;
    public static final int HIT_GAP = 10, WINDOW_TICKS = 240, DISCONNECT_TICKS = 360, FIRST_DISCONNECT_TICKS = 480, CLOSE_TICKS = 100,
            INIT_TICKS = 120, END_TICKS = 200, SEAT_TICKS = 40, GAP_TICKS = 100;
    public static final double REACH = 30, FRONT_ARC = 100;   // degrees either side of the tower's facing that count as the front
    public static final float WEAK_HIT = 5F;                  // a full-strength stone sword; less doesn't count toward the window's hits
    public static final double SECTOR_HALF = 30;              // degrees either side of the wedge's centre line
    public static final float LASER_DAMAGE = 5F, PURGE_DAMAGE = 12F, SEISMIC_DAMAGE = 10F, SPARK_DAMAGE = 5F, SECTOR_DAMAGE = 10F,
            VENT_DAMAGE = 14F, EJECT_DAMAGE = 6F;
    public static final int[] ATTEMPT_TICKS = {500, 600, 700};
    public static final int EJECTION = 35;
    static final String MONOLITH_TAG = "allclear_monolith";

    public enum State { DORMANT, PAUSED, INIT, ATTACK, DISCONNECT, WINDOW, CLOSE, UNRESTRICTED, CONTAIN, GAP, DEAD, CONTAINED, SPENT }

    public static State state(StewardCoreEntity c) {
        return State.values()[Math.max(0, Math.min(State.values().length - 1, c.state))];
    }

    /** States in which the fight is running (the owner must be in the vault, or it pauses). */
    static boolean live(State s) {
        return s == State.INIT || s == State.ATTACK || s == State.DISCONNECT || s == State.WINDOW || s == State.CLOSE
                || s == State.UNRESTRICTED || s == State.CONTAIN || s == State.GAP;
    }

    // ------------------------------------------------------------------ the vault frame

    /** The vault piece's frame: local (x, h, z), h over the floor block, +z north (the hex wall). */
    public record Vault(BlockPos origin, Rotation rot) {
        public static final int HALF = com.tmac2k.allclear.worldgen.design.Facility.Vaults.HALF;
        public static final int BOTTOM = com.tmac2k.allclear.worldgen.design.Facility.Vaults.BOTTOM;

        public BlockPos world(int x, int h, int z) {
            return origin.offset(new BlockPos(x, BOTTOM + h, z).rotate(rot));
        }

        public int floorY() {
            return origin.getY() + BOTTOM;
        }

        public Vec3 centre() {
            return new Vec3(origin.getX() + 0.5, floorY() + 1, origin.getZ() + 0.5);
        }

        /** A local horizontal direction in the world. */
        public Vec3 dir(double x, double z) {
            return switch (rot) {
                case NONE -> new Vec3(x, 0, z);
                case CLOCKWISE_90 -> new Vec3(-z, 0, x);
                case CLOCKWISE_180 -> new Vec3(-x, 0, -z);
                case COUNTERCLOCKWISE_90 -> new Vec3(z, 0, -x);
            };
        }

        public boolean contains(Vec3 p) {
            return Math.abs(p.x - (origin.getX() + 0.5)) <= HALF + 0.5 && Math.abs(p.z - (origin.getZ() + 0.5)) <= HALF + 0.5
                    && p.y >= floorY() && p.y <= floorY() + 47;
        }

        public AABB box() {
            return new AABB(origin.getX() - HALF, floorY(), origin.getZ() - HALF, origin.getX() + HALF + 1, floorY() + 47, origin.getZ() + HALF + 1);
        }
    }

    static Vault vault(StewardCoreEntity c) {
        return new Vault(c.origin, c.rot);
    }

    /** Breakers W, E, NW, NE (local x, h, z), the light over each, the socket, the pad, the cover columns. */
    static final int[][] BREAKERS = {{-20, 3, 0}, {20, 3, 0}, {-20, 11, 22}, {20, 11, 22}};
    static final int[][] LAMPS = {{-20, 6, 0}, {20, 6, 0}, {-20, 14, 22}, {20, 14, 22}};
    static final int[] SOCKET = {0, 2, -11}, PAD = {0, 1, -18};
    static final int[][] COLUMNS = {{-12, -12}, {12, -12}, {-12, 12}, {12, 12}};
    public static final String[] SYMBOLS_LIT = {"●", "■", "▲", "◆"}, SYMBOLS_OFF = {"○", "□", "△", "◇"};
    // As you face STEWARD from the pad (facing +z, +x is on your left): the floor pair and the pair high on the hex wall.
    static final String[] RELAY_NAMES = {"Floor R", "Floor L", "High R", "High L"};

    public static BlockPos breaker(StewardCoreEntity c, int i) {
        int[] b = BREAKERS[i];
        return vault(c).world(b[0], b[1], b[2]);
    }

    public static BlockPos socket(StewardCoreEntity c) {
        return vault(c).world(SOCKET[0], SOCKET[1], SOCKET[2]);
    }

    // ------------------------------------------------------------------ finding the vault and the core

    /** The vault piece of the facility the player stands in, or null. */
    @org.jetbrains.annotations.Nullable
    public static Vault locate(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var facility = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Facility.FACILITY);
        if (facility == null) return null;
        var start = level.structureManager().getStructureWithPieceAt(player.blockPosition(), facility);
        if (!start.isValid()) return null;
        for (var piece : start.getPieces())
            if (piece instanceof BuildPiece bp && bp.design().equals("facility_vaults")) return new Vault(bp.origin(), bp.rot());
        return null;
    }

    @org.jetbrains.annotations.Nullable
    public static StewardCoreEntity core(ServerLevel level, Vault v) {
        List<StewardCoreEntity> found = level.getEntitiesOfClass(StewardCoreEntity.class, v.box());
        return found.isEmpty() ? null : found.get(0);
    }

    /** The core of the fight this player started, if its chunk is loaded. */
    @org.jetbrains.annotations.Nullable
    public static StewardCoreEntity ownedBy(ServerPlayer p) {
        for (StewardCoreEntity c : p.serverLevel().getEntitiesOfClass(StewardCoreEntity.class, p.getBoundingBox().inflate(96)))
            if (p.getUUID().equals(c.owner)) return c;
        return null;
    }

    /** Towers seen ticking or spawned: block events check these, not a 97-block entity query every time (review r4). */
    static final Set<StewardCoreEntity> KNOWN = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    static StewardCoreEntity near(ServerLevel level, BlockPos at) {
        KNOWN.removeIf(StewardCoreEntity::isRemoved);
        for (StewardCoreEntity c : KNOWN)
            if (c.level() == level && Math.abs(c.getX() - at.getX()) <= 48 && Math.abs(c.getY() - at.getY()) <= 48 && Math.abs(c.getZ() - at.getZ()) <= 48) return c;
        return null;
    }

    /** Every 3 s from {@link Facility#tick}: the arena is laid in once per facility and the tower stands in it. */
    static void ensure(ServerPlayer player) {
        Vault v = locate(player);
        if (v == null) return;
        ServerLevel level = player.serverLevel();
        BlockPos c = v.world(0, 3, 0);
        if (!level.isPositionEntityTicking(c)) return;
        for (BlockPos corner : new BlockPos[] {v.world(-Vault.HALF, 0, -Vault.HALF), v.world(Vault.HALF, 0, Vault.HALF),
                v.world(-Vault.HALF, 0, Vault.HALF), v.world(Vault.HALF, 0, -Vault.HALF)})
            if (!level.hasChunkAt(corner)) return;
        AllClearState state = AllClearState.get(level);
        String key = "monolith_dressed:" + v.origin().asLong();
        if (!state.has(key)) {
            dress(level, v);
            state.firstTime(key);
        }
        hardware(level, v, core(level, v));
        if (core(level, v) == null) spawnCore(level, v);
    }

    /** The AE2 hardware goes in once per vault, never mid-fight (also into arenas dressed by older builds). */
    static void hardware(ServerLevel level, Vault v, StewardCoreEntity c) {
        if (!MonolithHardware.available() || (c != null && live(state(c)))) return;
        AllClearState state = AllClearState.get(level);
        String key = "monolith_hardware:" + v.origin().asLong();
        if (state.has(key)) return;
        state.firstTime(key);
        MonolithHardware.install(level, v, state.isStewardDestroyed());
    }

    /** Puts the tower on its pedestal: dormant, or dark if STEWARD is already gone in this world. */
    public static StewardCoreEntity spawnCore(ServerLevel level, Vault v) {
        StewardCoreEntity c = ModEntities.STEWARD_CORE.get().create(level);
        if (c == null) return null;
        BlockPos at = v.world(0, 3, 0);
        Vec3 south = v.dir(0, -1);
        c.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw(south), 0F);
        c.origin = v.origin();
        c.rot = v.rot();
        if (AllClearState.get(level).isStewardDestroyed()) {
            c.state = State.SPENT.ordinal();
            c.setLook(StewardCoreEntity.DEAD);
            c.setRelays(0);
        }
        level.addFreshEntity(c);
        KNOWN.add(c);
        return c;
    }

    public static float yaw(Vec3 d) {
        return (float) Math.toDegrees(Math.atan2(-d.x, d.z));
    }

    static Vec3 forward(StewardCoreEntity c) {
        double r = Math.toRadians(c.getYRot());
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }

    // ------------------------------------------------------------------ the arena

    static final BlockState TRIM = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    static final BlockState CHAR = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    static final BlockState AIR = Blocks.AIR.defaultBlockState();

    static BlockState hex() { return ModBlocks.STEWARD_HEX_PANEL.get().defaultBlockState(); }
    static BlockState gloss() { return ModBlocks.BLACK_GLOSSY_PANEL.get().defaultBlockState(); }
    static BlockState lamp(boolean lit) { return lit ? Blocks.SEA_LANTERN.defaultBlockState() : gloss(); }

    static BlockState strip(String colour, Direction facing) {
        return ModBlocks.LIGHT_STRIPS.get(colour).get().defaultBlockState()
                .setValue(com.tmac2k.allclear.block.LightStripBlock.FACING, facing);
    }

    static void set(ServerLevel level, Vault v, int x, int h, int z, BlockState s) {
        put(level, v.world(x, h, z), s, 2);
    }

    /** Set while our own code changes the vault, so the lock ({@link #refuses}) lets it through. */
    private static boolean editing;

    /** Every block change the fight makes in a vault goes through here: the lock holds against everything else. */
    public static boolean put(net.minecraft.world.level.Level level, BlockPos pos, BlockState s, int flags) {
        boolean was = editing;
        editing = true;
        try {
            return level.setBlock(pos, s, flags);
        } finally {
            editing = was;
        }
    }

    /**
     * Lays the arena into a vault (build spec section 2): the dais with four ramps, the pedestal, four cover columns,
     * the two floor relays and the two high relays on the first catwalk, the Vesper socket, and the middle spans of
     * the two lowest bridges taken out so they don't run through the tower.
     */
    public static void dress(ServerLevel level, Vault v) {
        // Dais: 19 x 19, one high, corners cut by three, a white strip round its edge, ramps in the middle of each side.
        for (int x = -9; x <= 9; x++)
            for (int z = -9; z <= 9; z++) {
                int ax = Math.abs(x), az = Math.abs(z);
                if (ax > 6 && az > 6 && (ax - 6) + (az - 6) > 3) continue;
                boolean edge = ax == 9 || az == 9 || (ax > 6 && az > 6 && (ax - 6) + (az - 6) == 3);
                boolean ramp = (az == 9 && ax <= 1) || (ax == 9 && az <= 1);
                if (ramp) {
                    Direction up = az == 9 ? (z > 0 ? Direction.SOUTH : Direction.NORTH) : (x > 0 ? Direction.WEST : Direction.EAST);
                    set(level, v, x, 1, z, Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.StairBlock.FACING, rotate(v, up).getOpposite()));
                    set(level, v, x, 2, z, AIR);
                    continue;
                }
                set(level, v, x, 1, z, TRIM);
                set(level, v, x, 2, z, edge ? strip("white", Direction.UP) : AIR);
            }
        // Pedestal: the tower stands on it.
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) set(level, v, x, 2, z, CHAR);
        // Cover columns: they stop the laser and nothing else.
        for (int[] col : COLUMNS)
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int h = 1; h <= 8; h++)
                set(level, v, col[0] + dx, h, col[1] + dz, (dx == 0 || dz == 0) ? TRIM : CHAR);
        // The bridges at h 8 (along x) and h 18 (along z) lose their middles.
        for (int x = -12; x <= 12; x++) for (int z = -1; z <= 1; z++) { set(level, v, x, 8, z, AIR); set(level, v, x, 9, z, AIR); }
        for (int z = -12; z <= 12; z++) for (int x = -1; x <= 1; x++) { set(level, v, x, 18, z, AIR); set(level, v, x, 19, z, AIR); }
        // Floor relays W and E: a 5 x 5 frame across x, breaker in the middle, its light on top.
        for (int side = 0; side < 2; side++) {
            int x = side == 0 ? -20 : 20;
            for (int z = -2; z <= 2; z++)
                for (int h = 1; h <= 5; h++) set(level, v, x, h, z, (Math.abs(z) == 2 || h == 1 || h == 5) ? hex() : gloss());
            set(level, v, x, 3, 0, breakerState(RelayBreakerBlock.State.CLOSED));
            set(level, v, x, 6, 0, lamp(true));
        }
        // High relays NW and NE: frames on brackets off the first catwalk, by the hex wall.
        for (int side = 0; side < 2; side++) {
            int xc = side == 0 ? -20 : 20;
            for (int x = xc - 2; x <= xc + 2; x++) {
                set(level, v, x, 8, 22, gloss());
                for (int h = 9; h <= 13; h++) set(level, v, x, h, 22, (Math.abs(x - xc) == 2 || h == 9 || h == 13) ? hex() : gloss());
            }
            set(level, v, xc, 11, 22, breakerState(RelayBreakerBlock.State.CLOSED));
            set(level, v, xc, 14, 22, lamp(true));
        }
        // The Vesper socket's cradle, south of the dais, facing the stairs.
        for (int x = -3; x <= 3; x++) set(level, v, x, 1, SOCKET[2], gloss());
        for (int h = 2; h <= 4; h++) { set(level, v, -3, h, SOCKET[2], hex()); set(level, v, 3, h, SOCKET[2], hex()); }
        set(level, v, SOCKET[0], SOCKET[1], SOCKET[2], ModBlocks.STEWARD_SOCKET.get().defaultBlockState());
        AllClear.LOGGER.info("[STORY] STEWARD's vault dressed at {}", v.origin());
    }

    static Direction rotate(Vault v, Direction d) {
        return v.rot().rotate(d);
    }

    static BlockState breakerState(RelayBreakerBlock.State s) {
        return ModBlocks.RELAY_BREAKER.get().defaultBlockState().setValue(RelayBreakerBlock.STATE, s);
    }

    /** Sets breaker i and its light. */
    static void relay(StewardCoreEntity c, int i, RelayBreakerBlock.State s) {
        ServerLevel level = (ServerLevel) c.level();
        Vault v = vault(c);
        put(level, breaker(c, i), breakerState(s), 3);
        int[] l = LAMPS[i];
        put(level, v.world(l[0], l[1], l[2]), lamp(s != RelayBreakerBlock.State.TRIPPED), 3);
        MonolithHardware.power(c, i, s != RelayBreakerBlock.State.TRIPPED);   // the real frame goes dark with it
        int mask = c.relays();
        c.setRelays(s == RelayBreakerBlock.State.TRIPPED ? mask & ~(1 << i) : mask | (1 << i));
    }

    static void relays(StewardCoreEntity c, RelayBreakerBlock.State s) {
        for (int i = 0; i < 4; i++) relay(c, i, s);
    }

    static RelayBreakerBlock.State relayState(StewardCoreEntity c, int i) {
        BlockState s = c.level().getBlockState(breaker(c, i));
        return s.is(ModBlocks.RELAY_BREAKER.get()) ? s.getValue(RelayBreakerBlock.STATE) : RelayBreakerBlock.State.CLOSED;
    }

    static int tripped(StewardCoreEntity c) {
        int n = 0;
        for (int i = 0; i < 4; i++) if (relayState(c, i) == RelayBreakerBlock.State.TRIPPED) n++;
        return n;
    }

    /** The stair opening into the vault, sealed with hex panels while the fight runs. */
    static void seal(StewardCoreEntity c, boolean closed) {
        ServerLevel level = (ServerLevel) c.level();
        Vault v = vault(c);
        for (int x = -22; x <= -18; x++)
            for (int z = -26; z <= -22; z++) {
                BlockPos p = v.world(x, 47, z);
                BlockState now = level.getBlockState(p);
                if (closed && now.isAir()) put(level, p, hex(), 3);
                else if (!closed && now.is(ModBlocks.STEWARD_HEX_PANEL.get())) put(level, p, AIR, 3);
            }
    }

    // ------------------------------------------------------------------ starting

    /**
     * The fight begins (from {@link Endings#lastDefence}): the player, and anyone with them, is moved to the pad
     * in the vault, and the tower wakes. False when there's no vault here (then the old defence runs).
     */
    public static boolean begin(ServerPlayer player, String ending) {
        Vault v = locate(player);
        if (v == null) return false;
        ServerLevel level = player.serverLevel();
        for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) level.getChunk(v.world(cx * 16, 0, cz * 16));
        AllClearState state = AllClearState.get(level);
        String key = "monolith_dressed:" + v.origin().asLong();
        if (!state.has(key)) { dress(level, v); state.firstTime(key); }
        StewardCoreEntity c = core(level, v);
        hardware(level, v, c);
        if (c == null) c = spawnCore(level, v);
        if (c == null) return false;
        if (state(c) == State.SPENT) return false;
        // Someone else's fight is already running here: join it rather than restart it at full health.
        if (c.owner != null && !c.owner.equals(player.getUUID()) && state(c) != State.DORMANT) {
            ServerPlayer was = owner(c);
            if (was != null) Endings.clearDefence(was);
            c.owner = player.getUUID();
            // The fight keeps the ending it started with: switching mid-fight mixed up the finale (review r3).
            player.getPersistentData().putBoolean(MONOLITH_TAG, true);
            return true;
        }
        List<ServerPlayer> party = new ArrayList<>();
        for (ServerPlayer o : level.players())
            if (o.isAlive() && !o.isSpectator() && (o == player || o.distanceToSqr(player) < 32 * 32 || v.contains(o.position()))) party.add(o);
        BlockPos pad = v.world(PAD[0], PAD[1], PAD[2]);
        float face = yaw(v.dir(0, 1));
        for (int i = 0; i < party.size(); i++) {
            ServerPlayer o = party.get(i);
            if (v.contains(o.position())) continue;
            Vec3 side = v.dir((i % 3 - 1) * 2, -(i / 3));
            o.teleportTo(level, pad.getX() + 0.5 + side.x, pad.getY(), pad.getZ() + 0.5 + side.z, face, 0F);
        }
        start(c, player, ending, party.size());
        for (ServerPlayer o : party) o.displayClientMessage(Component.translatable("message.allclear.monolith.ready").withStyle(ChatFormatting.AQUA), true);
        return true;
    }

    /** Sets the fight up on a core (also the game tests' way in). */
    public static void start(StewardCoreEntity c, ServerPlayer owner, String ending, int players) {
        c.owner = owner.getUUID();
        c.ending = ending;
        c.bossFactor = MissionProfile.of(owner.level()).bossHealth();   // E S2
        c.maxHealth = (float) (HEALTH * Math.pow(Math.max(1, players), 0.7)) * c.bossFactor;
        c.health = c.maxHealth;
        c.cycle = 0;
        c.meleeHits = c.rangedHits = 0;
        c.moved = 0;
        c.profile = "";
        c.attempt = 0;
        c.integrity = 100;
        c.run = new Run();
        c.state = State.PAUSED.ordinal();
        var d = owner.getPersistentData();
        d.putBoolean(MONOLITH_TAG, true);
        AllClear.LOGGER.info("[STORY] STEWARD wakes for {} ({}, {} players, {} health)", owner.getGameProfile().getName(), ending, players, (int) c.maxHealth);
    }

    /** Players the window's hit count scales with, from the health set at the start. */
    static int party(StewardCoreEntity c) {
        return Math.max(1, (int) Math.round(Math.pow(c.maxHealth / c.bossFactor / HEALTH, 1 / 0.7)));
    }

    public static int hitsNeeded(StewardCoreEntity c) {
        // Scaled by who is still here, not who started: a party of four down to one faces a solo window.
        int here = Math.max(1, run(c).players.size());
        // Ten: a weak weapon still closes on the timer or the damage share, not on a count it fills at half damage.
        return 10 + 2 * (Math.min(party(c), here) - 1);
    }

    // ------------------------------------------------------------------ working state

    enum Kind { LASER, PURGE, SEISMIC, SECTOR, VENT, COUNTER }

    static final class Attack {
        final Kind kind;
        int t;
        UUID target;
        Vec3 dir;
        final List<BlockPos> cells = new ArrayList<>();
        double r;
        double angle, yLow, yHigh;
        final Set<UUID> hit = new HashSet<>();
        boolean primary = true;

        Attack(Kind kind) { this.kind = kind; }
    }

    static final class Spark {
        Vec3 pos, vel;
        int life;
    }

    static final class Run {
        final List<Attack> attacks = new ArrayList<>();
        final List<Spark> sparks = new ArrayList<>();
        int script, nextAt;
        final Map<UUID, Long> lastHit = new HashMap<>(), laserHit = new HashMap<>();
        final Map<UUID, Vec3> snap = new HashMap<>(), vel = new HashMap<>(), lastHitPos = new HashMap<>();
        Vec3 lastShotFrom;
        int windowHits;
        float windowDealt;
        final List<UUID> spawned = new ArrayList<>();
        UUID seating;
        int seatTicks;
        int containMask, sequenceLeft;
        UUID likeness;
        List<ServerPlayer> players = List.of();
        int crewAssists;
        boolean ventDone, reportPlayed, said12, said5, retry;
        long lastTripAt = -100;   // E S3: the paired cut
        UUID lastTripBy;
        boolean paired, skipPurge;
    }

    /** E S3: the window's length: 300 ticks after a paired cut, else {@link #WINDOW_TICKS}. */
    public static int windowTicks(StewardCoreEntity c) {
        return c.run instanceof Run r && r.paired ? PAIRED_WINDOW_TICKS : WINDOW_TICKS;
    }

    public static final int PAIRED_WINDOW_TICKS = 300, PAIR_GAP = 40;

    /** Two different players tripping breakers within {@link #PAIR_GAP} ticks of each other in a disconnect. */
    static boolean paired(StewardCoreEntity c, Run r, ServerPlayer by, long now) {
        boolean pair = r.lastTripBy != null && !r.lastTripBy.equals(by.getUUID()) && now - r.lastTripAt <= PAIR_GAP;
        r.lastTripAt = now;
        r.lastTripBy = by.getUUID();
        if (pair && !r.paired) {
            r.paired = true;
            r.skipPurge = true;
            say(c, "monolith_paired");
        }
        return pair;
    }

    static Run run(StewardCoreEntity c) {
        if (!(c.run instanceof Run)) {
            c.run = new Run();
            if (live(state(c))) pause(c, false);   // reloaded mid-fight: the working state is gone, so start the phase again
        }
        return (Run) c.run;
    }

    @org.jetbrains.annotations.Nullable
    static ServerPlayer owner(StewardCoreEntity c) {
        if (c.owner == null || c.getServer() == null) return null;
        return c.getServer().getPlayerList().getPlayer(c.owner);
    }

    static boolean present(StewardCoreEntity c, ServerPlayer p) {
        // The vault is enough: a distance check paused the fight from the upper catwalk corners.
        return p != null && p.isAlive() && !p.isSpectator() && p.level() == c.level() && vault(c).contains(p.position());
    }

    // ------------------------------------------------------------------ the tick

    public static void tick(StewardCoreEntity c) {
        KNOWN.add(c);
        ServerLevel level = (ServerLevel) c.level();
        Run r = run(c);
        State s = state(c);
        Vault v = vault(c);
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers())
            if (p.level() == level && p.isAlive() && !p.isSpectator() && v.contains(p.position())) players.add(p);
        r.players = players;
        if (c.tickCount % 5 == 0) for (ServerPlayer p : players) {
            Vec3 old = r.snap.put(p.getUUID(), p.position());
            if (old != null) r.vel.put(p.getUUID(), p.position().subtract(old).scale(1 / 5.0));
        }
        if (s == State.DORMANT || s == State.SPENT || s == State.PAUSED) {
            idle(c, players, s);
            return;
        }
        ServerPlayer owner = owner(c);
        // The phase resets only when nobody is left fighting in the vault (or the owner has logged out): one death
        // doesn't throw the whole party back, and the fallen are returned to the pad when they respawn.
        if (live(s) && (owner == null || players.isEmpty())) { pause(c, true); return; }
        if (live(s)) for (ServerPlayer p : players) PARTY.put(p.getUUID(), c);
        // Left the vault alive (pearl, stairs): no longer of the party, so a death elsewhere doesn't bring them back.
        if (live(s) && c.tickCount % 20 == 0)
            PARTY.entrySet().removeIf(e -> e.getValue() == c && !e.getKey().equals(c.owner) && level.getServer().getPlayerList().getPlayer(e.getKey()) instanceof ServerPlayer q
                    && q.isAlive() && !players.contains(q));
        ServerPlayer focus = present(c, owner) ? owner : nearest(c, players);
        c.stateTicks++;
        if (c.tickCount % 10 == 0) bar(c, players);
        switch (s) {
            case INIT -> {
                face(c, focus.position(), 4F);
                if (c.stateTicks == 1) {
                    seal(c, true);
                    // Clear the thought queue of anything that isn't the fight, so its lines land on time.
                    for (ServerPlayer p : players) Thoughts.dropExcept(p, "monolith_");
                    for (ServerPlayer p : players) StewardFight.music(p);
                    say(c, "monolith_init");
                    sound(c, SoundEvents.BEACON_ACTIVATE, 3F, 0.5F);
                }
                if (c.stateTicks == 60 && c.cycle == 0 && !unrestricted(c))
                    for (ServerPlayer p : players)
                        p.displayClientMessage(Component.translatable("message.allclear.monolith.guide").withStyle(ChatFormatting.AQUA), true);
                if (c.stateTicks >= INIT_TICKS) to(c, unrestricted(c) ? State.UNRESTRICTED : State.ATTACK);
            }
            case ATTACK -> {
                script(c, r, players);
                if (r.script >= script(c).length && r.attacks.isEmpty()) to(c, State.DISCONNECT);
            }
            case DISCONNECT -> disconnectStep(c, r, players);
            case WINDOW -> {
                c.setArmour(Math.min(1F, c.armour() + 0.1F));
                if (nearest(c, players) != null) face(c, nearest(c, players).position(), 1.5F);
                if ("melee".equals(c.profile) || ("mixed".equals(c.profile) && c.cycle % 3 == 0))
                    if (phase(c) >= 2 && c.stateTicks == 100 && !r.ventDone) { r.ventDone = true; launch(c, r, Kind.VENT, focus); }
                if (windowTicks(c) - c.stateTicks <= 60 && windowTicks(c) - c.stateTicks > 0 && (windowTicks(c) - c.stateTicks) % 20 == 0)
                    sound(c, SoundEvents.NOTE_BLOCK_HAT.value(), 3F, 1.2F);
                if (c.stateTicks >= windowTicks(c)) { to(c, State.CLOSE); r.paired = false; }
            }
            case CLOSE -> {
                c.setArmour(Math.max(0F, c.armour() - 0.025F));
                if (c.stateTicks == 1) launch(c, r, Kind.VENT, focus);
                if (c.stateTicks >= CLOSE_TICKS && r.attacks.isEmpty()) {
                    relays(c, RelayBreakerBlock.State.CLOSED);
                    sound(c, SoundEvents.BEACON_POWER_SELECT, 2F, 0.8F);
                    c.cycle++;
                    to(c, State.ATTACK);
                }
            }
            case UNRESTRICTED -> {
                c.setArmour(1F);
                script(c, r, players);
                if (r.script >= script(c).length && r.attacks.isEmpty()) r.script = 0;
                seatStep(c, r);
            }
            case CONTAIN -> containStep(c, r, players);
            case GAP -> {
                if (c.stateTicks >= GAP_TICKS) {
                    c.attempt++;
                    if (c.attempt > 3) resolveContainment(c);
                    else beginAttempt(c, r);
                }
            }
            case DEAD, CONTAINED -> {
                if (s == State.DEAD) dying(c);
                if (c.stateTicks >= END_TICKS) finish(c, s == State.DEAD ? "destroy" : "fight");
            }
            default -> {}
        }
        attacks(c, r, players);
        sparks(c, r, players);
        // Nobody stands on the tower: anyone up there is pushed off the edge.
        for (ServerPlayer p : players) {
            double dx = p.getX() - c.getX(), dz = p.getZ() - c.getZ();
            if (dx * dx + dz * dz < 25 && p.getY() > c.getY() + 4) {
                double hd = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
                if (c.tickCount % 10 == 0) push(p, dx / hd, dz / hd, 0.9);
            }
        }
        // The open core throws light out of the tower's front, so the target reads from anywhere in the vault.
        if ((s == State.WINDOW || (s == State.UNRESTRICTED && "destroy".equals(c.ending))) && c.tickCount % 4 == 0) {
            Vec3 core = corePos(c).add(forward(c).scale(0.8));
            for (int k = 0; k < 4; k++) fx(c, ParticleTypes.END_ROD, core.x, core.y - 1.5 + k, core.z, 1, 0.4, 0.1, 0.4, 0.01);
        }
        // Open breakers throw a column of light up, so they can be found across the vault.
        if ((s == State.DISCONNECT || s == State.CONTAIN) && c.tickCount % 8 == 0)
            for (int i = 0; i < 4; i++) if (relayState(c, i) == RelayBreakerBlock.State.OPEN) {
                BlockPos b = breaker(c, i);
                for (int k = 0; k < 6; k++) fx(c, ParticleTypes.END_ROD, b.getX() + 0.5, b.getY() + 1.5 + k, b.getZ() + 0.5, 1, 0.05, 0.2, 0.05, 0.005);
                fx(c, ParticleTypes.WAX_ON, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 3, 0.6, 0.6, 0.6, 0.1);
            }
    }

    /** Dormant or paused: the tower watches the nearest person; paused, it waits for its owner to come back. */
    static void idle(StewardCoreEntity c, List<ServerPlayer> players, State s) {
        if (s == State.SPENT) return;
        ServerPlayer n = nearest(c, players);
        if (n != null) face(c, n.position(), 1F);
        // It waits until its owner steps off the pad: a respawn there is a moment to gather yourself, not a restart.
        if (s == State.PAUSED && present(c, owner(c)) && offPad(c, owner(c))) {
            c.setLook(unrestricted(c) ? StewardCoreEntity.UNRESTRICTED : StewardCoreEntity.SHIELDED);
            to(c, State.INIT);
        }
    }

    static boolean offPad(StewardCoreEntity c, ServerPlayer p) {
        return p.position().distanceTo(Vec3.atBottomCenterOf(vault(c).world(PAD[0], PAD[1], PAD[2]))) > 4;
    }

    static ServerPlayer nearest(StewardCoreEntity c, List<ServerPlayer> players) {
        ServerPlayer best = null;
        double d = Double.MAX_VALUE;
        for (ServerPlayer p : players) if (p.distanceToSqr(c) < d) { d = p.distanceToSqr(c); best = p; }
        return best;
    }

    static void face(StewardCoreEntity c, Vec3 at, float maxStep) {
        Vec3 d = at.subtract(c.position());
        if (d.horizontalDistanceSqr() < 0.01) return;
        float want = yaw(d), now = c.getYRot();
        float diff = net.minecraft.util.Mth.wrapDegrees(want - now);
        c.setYRot(now + net.minecraft.util.Mth.clamp(diff, -maxStep, maxStep));
        c.setYHeadRot(c.getYRot());
    }

    static void to(StewardCoreEntity c, State s) {
        c.state = s.ordinal();
        c.stateTicks = 0;
        Run r = run(c);
        switch (s) {
            case ATTACK -> {
                // After a missed disconnect the script picks up at its last attack, not the top.
                r.script = r.retry ? Math.max(0, script(c).length - 1) : 0;
                r.retry = false;
                r.nextAt = c.cycle == 0 ? 60 : 30;
                c.setLook(StewardCoreEntity.SHIELDED);
                c.setArmour(0F);
            }
            case DISCONNECT -> {
                for (int i = 0; i < 4; i++) if (relayState(c, i) != RelayBreakerBlock.State.TRIPPED) relay(c, i, RelayBreakerBlock.State.OPEN);
                sound(c, SoundEvents.IRON_DOOR_OPEN, 2F, 0.6F);
                r.nextAt = 120;
                r.crewAssists = 0;
                say(c, "monolith_disconnect");
                for (ServerPlayer p : r.players)
                    p.displayClientMessage(Component.translatable("message.allclear.monolith.relays").withStyle(ChatFormatting.GOLD), true);
                if (phase(c) == 2) launch(c, r, Kind.LASER, owner(c)).primary = false;
                if (phase(c) == 3) facsimiles(c, r);
            }
            case WINDOW -> {
                r.windowHits = 0;
                r.windowDealt = 0;
                r.ventDone = false;
                c.setLook(StewardCoreEntity.OPEN);
                r.attacks.removeIf(a -> a.kind == Kind.PURGE);
                sound(c, SoundEvents.IRON_TRAPDOOR_OPEN, 3F, 0.5F);
                sound(c, SoundEvents.BEACON_DEACTIVATE, 3F, 1.2F);
                for (ServerPlayer p : r.players)
                    p.displayClientMessage(Component.translatable("message.allclear.monolith.open").withStyle(ChatFormatting.AQUA), true);
                if (c.cycle == 0 && !r.reportPlayed) { r.reportPlayed = true; sayAs(c, report1(r), Thoughts.SELF); say(c, "monolith_window"); }
            }
            case CLOSE -> { c.setLook(StewardCoreEntity.SHIELDED); sound(c, SoundEvents.IRON_TRAPDOOR_CLOSE, 3F, 0.5F); }
            case UNRESTRICTED -> {
                r.script = 0;
                r.nextAt = 160;   // room for the report and STEWARD's answer before the last phase's first attack
                c.setLook(StewardCoreEntity.UNRESTRICTED);
                c.setArmour(1F);
                // Destroy: a vent clears the dais at once, so the pause for the lines isn't free damage (combat review r2).
                if ("destroy".equals(c.ending)) launch(c, r, Kind.VENT, null).primary = false;
                relays(c, RelayBreakerBlock.State.TRIPPED);
                if ("fight".equals(c.ending) && c.attempt == 0)
                    for (ServerPlayer p : r.players)
                        p.displayClientMessage(Component.translatable("message.allclear.monolith.seat").withStyle(ChatFormatting.GREEN), true);
            }
            case DEAD -> {
                seal(c, false);
                r.attacks.clear();
                r.sparks.clear();
                c.setLook(StewardCoreEntity.DEAD);
                c.setRelays(0);
                c.bar.removeAllPlayers();
                clearSpawned(c, r);
                sound(c, SoundEvents.BEACON_DEACTIVATE, 4F, 0.5F);
                sound(c, SoundEvents.CONDUIT_DEACTIVATE, 4F, 0.6F);
            }
            case CONTAINED -> {
                seal(c, false);
                r.attacks.clear();
                ServerPlayer seater = owner(c);
                if (seater != null) for (var stack : seater.getInventory().items) if (StewardFight.vesper(stack)) { stack.shrink(1); break; }
                r.sparks.clear();
                c.setLook(StewardCoreEntity.CONTAINED);
                c.bar.removeAllPlayers();
                clearSpawned(c, r);
                sound(c, SoundEvents.END_PORTAL_FRAME_FILL, 4F, 0.6F);
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ phases and scripts

    public static float share(StewardCoreEntity c) {
        return c.maxHealth <= 0 ? 1F : c.health / c.maxHealth;
    }

    /** 1 Observation, 2 Adaptation, 3 Preservation, 4 Unrestricted. */
    public static int phase(StewardCoreEntity c) {
        float f = share(c);
        return f > 0.75F ? 1 : f > 0.45F ? 2 : f > UNRESTRICTED_AT ? 3 : 4;
    }

    static boolean unrestricted(StewardCoreEntity c) {
        return phase(c) == 4;
    }

    static float phaseTop(int phase) {
        return switch (phase) { case 1 -> 1F; case 2 -> 0.75F; case 3 -> 0.45F; default -> UNRESTRICTED_AT; };
    }

    static Kind[] script(StewardCoreEntity c) {
        if (c.cycle == 0 && phase(c) == 1) return new Kind[] {Kind.LASER, Kind.PURGE};
        return switch (phase(c)) {
            case 1 -> new Kind[] {Kind.LASER, Kind.PURGE, Kind.SEISMIC};
            case 2 -> new Kind[] {Kind.LASER, Kind.SEISMIC, Kind.SECTOR, Kind.COUNTER};
            case 3 -> new Kind[] {Kind.SECTOR, Kind.LASER, Kind.SEISMIC, Kind.COUNTER};
            default -> (c.cycle + run(c).crewAssists) % 2 == 0
                    ? new Kind[] {Kind.LASER, Kind.PURGE, Kind.SEISMIC, Kind.VENT, Kind.COUNTER, Kind.PURGE}
                    : new Kind[] {Kind.LASER, Kind.SEISMIC, Kind.SECTOR, Kind.PURGE, Kind.COUNTER, Kind.LASER};
        };
    }

    /** The next scripted attack when the last is done and the gap has passed. */
    static void script(StewardCoreEntity c, Run r, List<ServerPlayer> players) {
        if (r.attacks.stream().anyMatch(a -> a.primary)) return;
        Kind[] list = script(c);
        if (r.script >= list.length) return;
        if (r.nextAt > 0) { r.nextAt--; return; }
        Kind k = list[r.script++];
        int last = phase(c) == 4 ? 30 + c.getRandom().nextInt(10) : 50 + c.getRandom().nextInt(20);
        r.nextAt = c.cycle == 0 && phase(c) == 1 ? last + 30 : last;
        // Crew 4 and 5 (Destroy): a last-phase attack cancelled from inside.
        if (phase(c) == 4 && "destroy".equals(c.ending) && r.script == 2 && crewCancels(c, r)) return;
        ServerPlayer target = pick(c, players);
        if (target == null) return;
        if (k == Kind.COUNTER) { counter(c, r, target); return; }
        launch(c, r, k, target);
        if (k == Kind.LASER && players.size() >= 3) {
            ServerPlayer other = players.stream().filter(p -> p != target).findAny().orElse(null);
            if (other != null) launch(c, r, Kind.LASER, other);
        }
        // Preservation: a Purge inside the laser.
        if (k == Kind.LASER && phase(c) == 3) { Attack inner = launch(c, r, Kind.PURGE, target); inner.primary = false; inner.t = -45; }
    }

    /** B3: crew cancels allowed: 2 with all five out, 1 with four, and one more with three or more freed unseen. */
    public static int allowedCancels(int crew, int unlogged) {
        return (crew >= 5 ? 2 : crew >= 4 ? 1 : 0) + (unlogged >= 3 ? 1 : 0);
    }

    /** C9: the first report as the fight's players sent it (the first of them). */
    static String report1(Run r) {
        String k = r.players.isEmpty() ? "" : StoryEvents.data(r.players.get(0)).getString(Welcome.FIRST_KEY);
        return k.equals("wary") || k.equals("alarm") ? "monolith_report_1_" + k : "monolith_report_1";
    }

    static boolean crewCancels(StewardCoreEntity c, Run r) {
        int crew = crew(c);
        int allowed = allowedCancels(crew, c.level() instanceof net.minecraft.server.level.ServerLevel sl ? FacilityAlert.unlogged(sl) : 0);
        String key = "monolith_cancel:" + c.getStringUUID();
        AllClearState st = AllClearState.get(c.level());
        int used = st.has(key + ":3") ? 3 : st.has(key + ":2") ? 2 : st.has(key + ":1") ? 1 : 0;
        if (used >= allowed) return false;
        st.firstTime(key + ":" + (used + 1));
        sayAs(c, "monolith_crew_cancel_" + (used + 1), Thoughts.CREW);
        return true;
    }

    static ServerPlayer pick(StewardCoreEntity c, List<ServerPlayer> players) {
        if (players.isEmpty()) return null;
        return players.get(c.getRandom().nextInt(players.size()));
    }

    /** The countermeasure for the profile it learned (Adaptation on). */
    static void counter(StewardCoreEntity c, Run r, ServerPlayer target) {
        String p = c.profile.isEmpty() ? "mixed" : c.profile;
        if (p.equals("mixed")) p = new String[] {"melee", "ranged", "mobile"}[c.cycle % 3];
        switch (p) {
            case "melee" -> launch(c, r, Kind.VENT, target);
            case "ranged" -> {
                Vec3 at = r.lastShotFrom != null ? r.lastShotFrom : target.position();
                Attack a = launch(c, r, Kind.PURGE, target);
                a.cells.clear();
                a.cells.add(BlockPos.containing(at));
                a.cells.add(BlockPos.containing(at).offset(2, 0, 2));
            }
            default -> launch(c, r, Kind.SECTOR, target);
        }
    }

    static int crew(StewardCoreEntity c) {
        AllClearState st = AllClearState.get(c.level());
        int n = 0;
        for (int v = 1; v <= 5; v++) if (st.has("crew_freed:" + v)) n++;
        return n;
    }

    // ------------------------------------------------------------------ disconnect, window, damage

    static void disconnectStep(StewardCoreEntity c, Run r, List<ServerPlayer> players) {
        int crew = crew(c);
        int limit = disconnectTicks(c);
        int left = limit - c.stateTicks;
        if (left <= 100 && left > 0 && left % 20 == 0) sound(c, SoundEvents.NOTE_BLOCK_HAT.value(), 3F, 1.6F);
        // Rescued crew cut a relay from inside: crew 2 in the first cycle, crew 3 in the third as well.
        if (c.stateTicks == 140 && ((crew >= 2 && c.cycle == 0) || (crew >= 3 && c.cycle == 2))) {
            for (int i = 0; i < 4; i++) if (relayState(c, i) == RelayBreakerBlock.State.OPEN) {
                relay(c, i, RelayBreakerBlock.State.TRIPPED);
                sound(c, SoundEvents.ANVIL_LAND, 1.5F, 0.6F);
                sayAs(c, c.cycle == 0 ? "monolith_crew_relay" : "monolith_crew_relay_2", Thoughts.CREW);
                break;
            }
        }
        // Purges keep coming while you run for the breakers.
        int every = phase(c) >= 3 ? 100 : 120;
        if (--r.nextAt <= 0) {
            r.nextAt = every;
            ServerPlayer t = pick(c, players);
            if (t != null) launch(c, r, Kind.PURGE, t).primary = false;
        }
        if (tripped(c) >= 4) { to(c, State.WINDOW); return; }
        if (c.stateTicks >= limit) {
            // Relays already cut stay cut until the cycle ends; only the open ones close again.
            for (int i = 0; i < 4; i++) if (relayState(c, i) == RelayBreakerBlock.State.OPEN) relay(c, i, RelayBreakerBlock.State.CLOSED);
            sound(c, SoundEvents.BEACON_POWER_SELECT, 2F, 0.6F);
            say(c, "monolith_relays_reset");
            r.retry = true;
            to(c, State.ATTACK);
        }
    }

    public static int disconnectTicks(StewardCoreEntity c) {
        return (c.cycle == 0 ? FIRST_DISCONNECT_TICKS : DISCONNECT_TICKS) + (crew(c) >= 1 ? 40 : 0);
    }

    /** Destroy: the relay lamps go dark one by one at a falling pitch, light leaves the core, then the end. */
    static void dying(StewardCoreEntity c) {
        int t = c.stateTicks;
        if (t % 30 == 0 && t >= 30 && t <= 120) {
            int i = t / 30 - 1;
            int[] l = LAMPS[i];
            put(c.level(), vault(c).world(l[0], l[1], l[2]), lamp(false), 3);
            MonolithHardware.power(c, i, false);
            BlockPos b = breaker(c, i);
            fx(c, ParticleTypes.ELECTRIC_SPARK, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 20, 0.5, 0.5, 0.5, 0.15);
            sound(c, SoundEvents.CONDUIT_DEACTIVATE, 3F, 0.9F - 0.12F * i);
        }
        if (t % 10 == 0 && t < 150) {
            Vec3 core = corePos(c);
            fx(c, ParticleTypes.END_ROD, core.x, core.y + t / 15.0, core.z, 6, 1.2, 0.6, 1.2, 0.02);
        }
        if (t == 160) sound(c, SoundEvents.BEACON_DEACTIVATE, 4F, 0.4F);
    }

    /** A breaker struck (blow, use or arrow). Only an open one in the disconnect step or a containment attempt counts. */
    public static boolean strikeBreaker(ServerPlayer player, BlockPos pos, boolean ranged) {
        if (TutorialRelay.strike(player, pos, ranged)) return true;   // the hex hall's damaged relay
        if (FacilityDefenses.strike(player, pos)) return true;   // STEWARD's perimeter relays, out in the wilds
        StewardCoreEntity c = near(player.serverLevel(), pos);
        if (c == null || !vault(c).contains(player.position())) return false;
        int i = -1;
        for (int k = 0; k < 4; k++) if (breaker(c, k).equals(pos)) i = k;
        if (i < 0) return false;
        State s = state(c);
        if (relayState(c, i) == RelayBreakerBlock.State.CLOSED && live(s)) {
            player.displayClientMessage(Component.translatable("message.allclear.monolith.breaker_locked").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (relayState(c, i) != RelayBreakerBlock.State.OPEN) return false;
        if (s != State.DISCONNECT && s != State.CONTAIN) return false;
        relay(c, i, RelayBreakerBlock.State.TRIPPED);
        int n = tripped(c);
        ServerLevel level = player.serverLevel();
        if (s == State.DISCONNECT) paired(c, run(c), player, level.getGameTime());   // E S3
        level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.5F, 0.5F + 0.15F * n);
        level.playSound(null, c.blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.HOSTILE, 3F, 0.6F + 0.2F * n);
        fx(c, ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, 0.6, 0.6, 0.6, 0.2);
        if (s == State.DISCONNECT) {
            for (ServerPlayer p : run(c).players)
                p.displayClientMessage(Component.translatable("message.allclear.monolith.tripped", RELAY_NAMES[i], n).withStyle(ChatFormatting.GOLD), true);
            // The first cut relay carries your own first report back to you, from the relay itself.
            Run rr = run(c);
            if (c.cycle == 0 && !rr.reportPlayed) { rr.reportPlayed = true; sayAs(c, report1(rr), Thoughts.SELF); say(c, "monolith_window"); }
            if (n >= 4) to(c, State.WINDOW);
        } else containTrip(c, run(c), i);
        bar(c, run(c).players);
        return true;
    }

    /** A blow or a shot on the tower. Counts only on the open core, from a real player in the vault, within reach. */
    public static boolean hurt(StewardCoreEntity c, DamageSource source, float amount) {
        if (!(source.getEntity() instanceof ServerPlayer p) || p instanceof net.neoforged.neoforge.common.util.FakePlayer) return false;
        State s = state(c);
        Run r = run(c);
        boolean ranged = source.getDirectEntity() instanceof Projectile;
        if (ranged && !StewardFight.countsAsShot((Projectile) source.getDirectEntity())) return false;
        if (!vault(c).contains(p.position()) || p.position().distanceTo(c.position()) > REACH) { shielded(c, p); return false; }
        boolean open = s == State.WINDOW || (s == State.UNRESTRICTED && !("fight".equals(c.ending)));
        if (!open) { shielded(c, p); return false; }
        Vec3 from = ranged ? source.getDirectEntity().position() : p.position();
        Vec3 d = from.subtract(c.position());
        if (d.x * d.x + d.z * d.z < 16) { shielded(c, p); return false; }   // from on top of the tower: there's no front up there
        double ang = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, forward(c).dot(new Vec3(d.x, 0, d.z).normalize())))));
        if (ang > FRONT_ARC) { shielded(c, p); return false; }
        long now = c.level().getGameTime();
        Long last = r.lastHit.get(p.getUUID());
        boolean finale = s == State.UNRESTRICTED;
        if (last != null && now - last < (finale ? UNRESTRICTED_GAP : HIT_GAP) && now >= last) {
            p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.4F, 1.6F);
            return false;
        }
        r.lastHit.put(p.getUUID(), now);
        float dmg = Math.min(finale ? UNRESTRICTED_CAP : HIT_CAP, amount * (StewardFight.mandate(p) && !ranged ? 2F : 1F));
        if (dmg <= 0) return false;
        int before = phase(c);
        if (s == State.WINDOW) {
            // Judged before the clamp, so the blow that closes the window never reads as weak (review r3).
            boolean strong = dmg >= WEAK_HIT;
            dmg = Math.min(dmg, c.maxHealth * WINDOW_SHARE - r.windowDealt);
            if (dmg <= 0) return false;
            // Only a real blow fills a pip: spam-clicked or half-drawn hits still hurt, but don't use the window up.
            if (strong) r.windowHits++;
            else p.displayClientMessage(Component.translatable("message.allclear.monolith.weak").withStyle(ChatFormatting.GRAY), true);
            r.windowDealt += dmg;
        }
        if (before == 1) {
            if (ranged) { c.rangedHits++; r.lastShotFrom = p.position(); } else c.meleeHits++;
            Vec3 lp = r.lastHitPos.put(p.getUUID(), p.position());
            if (lp != null) c.moved += lp.distanceTo(p.position());
        } else if (ranged) r.lastShotFrom = p.position();
        c.health = Math.max(0F, c.health - dmg);
        ServerLevel level = (ServerLevel) c.level();
        Vec3 core = corePos(c);
        level.playSound(null, core.x, core.y, core.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 2F, 0.5F + level.random.nextFloat() * 0.3F);
        fx(c, ParticleTypes.END_ROD, core.x, core.y, core.z, 10, 0.6, 0.8, 0.6, 0.08);
        int after = phase(c);
        if (after != before) phaseChanged(c, after);
        if (finale && c.health > 0) {
            if (!r.said12 && share(c) <= 0.12F) { r.said12 = true; say(c, "monolith_12"); }
            if (!r.said5 && share(c) <= 0.05F) { r.said5 = true; say(c, "monolith_5"); }
        }
        if (c.health <= 0 && "destroy".equals(c.ending)) { to(c, State.DEAD); return true; }
        if (s == State.WINDOW) {
            if (after == 4) to(c, State.UNRESTRICTED);
            else if (r.windowHits >= hitsNeeded(c) || r.windowDealt >= c.maxHealth * WINDOW_SHARE - 0.01F) to(c, State.CLOSE);
        }
        bar(c, r.players);
        return true;
    }

    static void shielded(StewardCoreEntity c, ServerPlayer p) {
        Vec3 at = p.getEyePosition().add(c.position().add(0, 4, 0).subtract(p.getEyePosition()).normalize().scale(1.5));
        p.serverLevel().playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 1F, 0.6F);
        if (state(c) != State.DORMANT && state(c) != State.SPENT)
            p.displayClientMessage(Component.translatable(state(c) == State.UNRESTRICTED ? "message.allclear.monolith.locked"
                    : "message.allclear.monolith.shielded").withStyle(ChatFormatting.GRAY), true);
    }

    static void phaseChanged(StewardCoreEntity c, int phase) {
        switch (phase) {
            case 2 -> {
                int all = c.meleeHits + c.rangedHits;
                double perHit = all == 0 ? 0 : c.moved / all;
                c.profile = perHit > StewardFight.MOBILE_PER_STRIKE ? "mobile"
                        : all > 0 && c.meleeHits >= 0.6 * all ? "melee" : all > 0 && c.rangedHits >= 0.6 * all ? "ranged" : "mixed";
                say(c, "monolith_learned_" + c.profile);
                if (c.level() instanceof net.minecraft.server.level.ServerLevel sl && c.profile.equals(HoldPlan.last(sl)))
                    say(c, "monolith_learned_again");   // B2: as at the relays
                AllClear.LOGGER.info("[STORY] STEWARD's profile: {} (melee {}, ranged {}, moved {})", c.profile, c.meleeHits, c.rangedHits, (int) c.moved);
            }
            case 3 -> say(c, "monolith_45");
            case 4 -> {
                // Your last report to Marian, played back from the relay; STEWARD's answer depends on what you said.
                ServerPlayer o = owner(c);
                String last = o == null ? "" : StoryEvents.data(o).getString("LastReport");
                boolean known = last.equals("warn") || last.equals("hold") || last.equals("well");
                sayAs(c, known ? "monolith_report_2_" + last : "monolith_report_2", Thoughts.SELF);
                String sheet = o == null ? "" : StoryEvents.data(o).getString(ForgedReports.LAST_LINE);   // C7: its own copy
                if (!sheet.isEmpty()) for (ServerPlayer p : run(c).players) Thoughts.say(p, "monolith_report_2_sheet", Thoughts.STEWARD, sheet);
                say(c, last.equals("warn") ? "monolith_20_warn" : "monolith_20");
            }
            default -> {}
        }
        for (ServerPlayer p : run(c).players) StewardFight.music(p);
    }

    public static Vec3 corePos(StewardCoreEntity c) {
        return c.position().add(forward(c).scale(3.6)).add(0, 2.5 + lift(c), 0);
    }

    static Vec3 eye(StewardCoreEntity c) {
        return c.position().add(forward(c).scale(3.6)).add(0, 13 + lift(c), 0);
    }

    static double lift(StewardCoreEntity c) {
        return c.look() == StewardCoreEntity.UNRESTRICTED ? 2 : 0;
    }

    // ------------------------------------------------------------------ pausing, ending

    /** The owner died, left the vault or logged out: back to the start of the phase, doors open, waiting for them. */
    static void pause(StewardCoreEntity c, boolean announce) {
        // Everyone but the owner is let go; the owner is brought back to the pad when they respawn, even solo.
        PARTY.entrySet().removeIf(e -> e.getValue() == c && !e.getKey().equals(c.owner));
        Run r = (Run) c.run;
        int phase = phase(c);
        c.health = c.maxHealth * phaseTop(phase);
        r.attacks.clear();
        r.sparks.clear();
        r.seating = null;
        clearSpawned(c, r);
        boolean un = phase == 4;
        relays(c, un ? RelayBreakerBlock.State.TRIPPED : RelayBreakerBlock.State.CLOSED);
        c.setArmour(un ? 1F : 0F);
        c.setCharge(0F);
        c.attempt = 0;
        c.integrity = 100;
        ServerLevel level = (ServerLevel) c.level();
        BlockPos sock = socket(c);
        if (level.getBlockState(sock).is(ModBlocks.STEWARD_SOCKET.get()))
            put(level, sock, ModBlocks.STEWARD_SOCKET.get().defaultBlockState(), 3);
        seal(c, false);
        c.bar.removeAllPlayers();
        c.state = State.PAUSED.ordinal();
        c.stateTicks = 0;
        ServerPlayer o = owner(c);
        if (o != null) {
            StewardFight.stopMusic(o);
            if (announce) Thoughts.speak(o, "monolith_reset", Thoughts.STEWARD);
        }
        AllClear.LOGGER.info("[STORY] STEWARD's fight paused at phase {} ({} health)", phase, (int) c.health);
    }

    /** Dev and tests: drops a fight without an ending, the tower back to dormant. */
    public static void abort(StewardCoreEntity c) {
        if (!(c.run instanceof Run)) c.run = new Run();
        pause(c, false);
        relays(c, RelayBreakerBlock.State.CLOSED);
        c.state = State.DORMANT.ordinal();
        c.owner = null;
        c.setLook(StewardCoreEntity.DORMANT);
        c.setArmour(0F);
    }

    static void finish(StewardCoreEntity c, String ending) {
        ServerPlayer o = owner(c);
        if (o == null) return;   // wait for them to log back in
        c.state = State.SPENT.ordinal();
        seal(c, false);
        // STEWARD is gone (or held): its servers go dark. Their power cells come out, so nothing in the vault is a free creative power source.
        MonolithHardware.powerDown((ServerLevel) c.level(), vault(c));
        FacilityHardware.powerDown((ServerLevel) c.level(), vault(c));   // and the rooms upstairs
        if (MonolithHardware.salvage((ServerLevel) c.level(), vault(c)) != null)   // and its spares, by the pad
            for (ServerPlayer p : run(c).players) Scenes.afterThoughts(p, 400, () -> Thoughts.think(p, "monolith_salvage"));
        PARTY.values().removeIf(x -> x == c);
        for (ServerPlayer p : run(c).players) StewardFight.stopMusic(p);
        AllClear.LOGGER.info("[STORY] STEWARD's fight over: {}", ending);
        Endings.monolithDone(o, ending);
    }

    static void clearSpawned(StewardCoreEntity c, Run r) {
        ServerLevel level = (ServerLevel) c.level();
        for (UUID id : r.spawned) if (level.getEntity(id) instanceof FacsimileEntity f) f.discard();
        // After a reload the list is empty but the escorts are still there: sweep the vault for anything the fight spawned.
        for (FacsimileEntity f : level.getEntitiesOfClass(FacsimileEntity.class, vault(c).box(), e -> e.getPersistentData().getBoolean(MONOLITH_TAG))) f.discard();
        r.spawned.clear();
        r.likeness = null;
    }

    // ------------------------------------------------------------------ Preservation's Facsimiles

    static void facsimiles(StewardCoreEntity c, Run r) {
        ServerLevel level = (ServerLevel) c.level();
        Vault v = vault(c);
        r.spawned.removeIf(id -> !(level.getEntity(id) instanceof FacsimileEntity f) || !f.isAlive());
        int want = Math.min(4, 2 + (party(c) - 1) / 2) - r.spawned.size();
        int[][] spots = {{-24, 1, -12}, {24, 1, -12}, {-24, 1, 12}, {24, 1, 12}};
        for (int i = 0; i < want; i++) {
            int[] sp = spots[(c.cycle + i) % spots.length];
            BlockPos at = v.world(sp[0], sp[1], sp[2]);
            FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, at, MobSpawnType.EVENT);
            if (f == null) continue;
            f.setRole(FacsimileEntity.Role.SQUAD);
            f.setPersistenceRequired();
            f.getPersistentData().putBoolean(MONOLITH_TAG, true);
            ServerPlayer t = pick(c, r.players);
            if (t != null) f.setTarget(t);
            r.spawned.add(f.getUUID());
            fx(c, ParticleTypes.POOF, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 12, 0.3, 0.6, 0.3, 0.02);
        }
        if (want > 0) say(c, "monolith_facsimiles");
    }

    // ------------------------------------------------------------------ Stay and fight: the socket and containment

    public static void useSocket(ServerPlayer player, BlockPos pos) {
        StewardCoreEntity c = near(player.serverLevel(), pos);
        if (c == null || !socket(c).equals(pos)) return;
        State s = state(c);
        if (s != State.UNRESTRICTED || !"fight".equals(c.ending)) {
            player.displayClientMessage(Component.translatable("message.allclear.monolith.socket_idle").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        Run r = run(c);
        if (r.seating != null) return;
        r.seating = player.getUUID();
        r.seatTicks = 0;
        player.displayClientMessage(Component.translatable("message.allclear.monolith.seating").withStyle(ChatFormatting.GREEN), true);
        player.serverLevel().playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 1.5F, 0.8F);
    }

    static void seatStep(StewardCoreEntity c, Run r) {
        if (r.seating == null) return;
        ServerPlayer p = c.getServer().getPlayerList().getPlayer(r.seating);
        BlockPos sock = socket(c);
        if (p == null || !p.isAlive() || p.position().distanceTo(Vec3.atCenterOf(sock)) > 2.8) {
            if (p != null) p.displayClientMessage(Component.translatable("message.allclear.monolith.seat_broken").withStyle(ChatFormatting.GOLD), true);
            r.seating = null;
            return;
        }
        r.seatTicks++;
        if (r.seatTicks % 10 == 0) fx(c, ParticleTypes.HAPPY_VILLAGER, sock.getX() + 0.5, sock.getY() + 1, sock.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
        if (r.seatTicks < SEAT_TICKS) return;
        r.seating = null;
        // The Vesper is only used up once it holds (CONTAINED): a throw-out or a reset sends you back to seat it again.
        put(c.level(), sock, ModBlocks.STEWARD_SOCKET.get().defaultBlockState().setValue(com.tmac2k.allclear.block.StewardSocketBlock.LIT, true), 3);
        sound(c, SoundEvents.END_PORTAL_FRAME_FILL, 3F, 0.6F);
        say(c, "monolith_seated");
        r.attacks.clear();
        c.attempt = 1;
        beginAttempt(c, r);
    }

    static void beginAttempt(StewardCoreEntity c, Run r) {
        c.state = State.CONTAIN.ordinal();
        c.stateTicks = 0;
        r.script = 0;
        r.nextAt = 60;
        r.containMask = 0;
        r.sequenceLeft = 0;
        List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3));
        java.util.Collections.shuffle(order, new java.util.Random(c.getRandom().nextLong()));
        switch (c.attempt) {
            case 1 -> { relay(c, order.get(0), RelayBreakerBlock.State.OPEN); relay(c, order.get(1), RelayBreakerBlock.State.OPEN);
                r.containMask = (1 << order.get(0)) | (1 << order.get(1)); }
            case 2 -> { relay(c, order.get(0), RelayBreakerBlock.State.OPEN); r.containMask = 1 << order.get(0); likeness(c, r); }
            default -> { relay(c, order.get(0), RelayBreakerBlock.State.OPEN); r.containMask = 1 << order.get(0); r.sequenceLeft = 2; }
        }
        for (ServerPlayer p : r.players) {   // replays on a retry
            if (c.attempt == 2) Thoughts.speak(p, "monolith_eject_2", Thoughts.STEWARD, String.valueOf(Ledger.days(p)));   // C6: the true count
            else Thoughts.speak(p, "monolith_eject_" + c.attempt, Thoughts.STEWARD);
        }   // replays on a retry
        int crew = crew(c);
        if ((c.attempt == 1 && crew >= 4) || (c.attempt == 2 && crew >= 5)) sayAs(c, "monolith_crew_time_" + c.attempt, Thoughts.CREW);
        sound(c, SoundEvents.WARDEN_SONIC_CHARGE, 3F, 0.5F);
        for (ServerPlayer p : r.players)
            p.displayClientMessage(Component.translatable("message.allclear.monolith.attempt_" + c.attempt).withStyle(ChatFormatting.GOLD), true);
    }

    static int attemptTicks(StewardCoreEntity c) {
        int t = ATTEMPT_TICKS[Math.max(0, Math.min(2, c.attempt - 1))];
        int crew = crew(c);
        if ((c.attempt == 1 && crew >= 4) || (c.attempt == 2 && crew >= 5)) t += 200;
        return t;
    }

    static void containStep(StewardCoreEntity c, Run r, List<ServerPlayer> players) {
        c.setArmour(1F);
        // The instruction again every 10 s: attacks keep coming, and a 3-second line is easy to lose.
        if (c.stateTicks % 200 == 0 && c.stateTicks > 0)
            for (ServerPlayer p : players)
                p.displayClientMessage(Component.translatable("message.allclear.monolith.attempt_" + c.attempt).withStyle(ChatFormatting.GOLD), true);
        script(c, r, players);
        if (r.script >= script(c).length && r.attacks.isEmpty()) r.script = 0;
        if (attemptDone(c, r)) {
            sound(c, SoundEvents.CONDUIT_DEACTIVATE, 3F, 1.2F);
            say(c, "monolith_held_" + c.attempt);
            endAttempt(c, r);
            return;
        }
        if (c.stateTicks >= attemptTicks(c)) {
            c.integrity -= EJECTION;
            sound(c, SoundEvents.WARDEN_SONIC_BOOM, 4F, 0.7F);
            BlockPos sock = socket(c);
            fx(c, ParticleTypes.SONIC_BOOM, sock.getX() + 0.5, sock.getY() + 1, sock.getZ() + 0.5, 1, 0, 0, 0, 0);
            for (ServerPlayer p : players) hurtPlayer(c, p, EJECT_DAMAGE);
            for (ServerPlayer p : players)
                p.displayClientMessage(Component.translatable("message.allclear.monolith.ejection", Math.max(0, c.integrity)).withStyle(ChatFormatting.RED), true);
            endAttempt(c, r);
        }
    }

    static boolean likenessUp(StewardCoreEntity c, Run r) {
        return c.attempt == 2 && r.likeness != null && c.level() instanceof ServerLevel level && level.getEntity(r.likeness) instanceof FacsimileEntity f && f.isAlive();
    }

    static boolean attemptDone(StewardCoreEntity c, Run r) {
        if (r.containMask != 0 || r.sequenceLeft > 0) return false;
        if (c.attempt == 2 && r.likeness != null && c.level() instanceof ServerLevel level
                && level.getEntity(r.likeness) instanceof FacsimileEntity f && f.isAlive()) return false;
        return true;
    }

    static void containTrip(StewardCoreEntity c, Run r, int i) {
        r.containMask &= ~(1 << i);
        if (r.containMask == 0 && r.sequenceLeft > 0) {
            r.sequenceLeft--;
            int k = (i + 1 + c.getRandom().nextInt(3)) % 4;   // any relay but the one just struck
            relay(c, k, RelayBreakerBlock.State.OPEN);
            r.containMask = 1 << k;
        }
    }

    static void endAttempt(StewardCoreEntity c, Run r) {
        relays(c, RelayBreakerBlock.State.TRIPPED);
        clearSpawned(c, r);
        r.attacks.clear();
        c.state = State.GAP.ordinal();
        c.stateTicks = 0;
        if (c.integrity <= 0) resolveContainment(c);
    }

    static void resolveContainment(StewardCoreEntity c) {
        Run r = run(c);
        if (c.integrity > 0 && c.attempt > 3) { to(c, State.CONTAINED); return; }
        if (c.integrity > 0) return;
        // Thrown out: back to the last phase; the socket can be tried again.
        for (ServerPlayer p : r.players) Thoughts.speak(p, "monolith_thrown_out", Thoughts.STEWARD);   // every time, not once
        c.attempt = 0;
        c.integrity = 100;
        put(c.level(), socket(c), ModBlocks.STEWARD_SOCKET.get().defaultBlockState(), 3);
        to(c, State.UNRESTRICTED);
        r.nextAt = 100;
    }

    static void likeness(StewardCoreEntity c, Run r) {
        ServerPlayer o = owner(c);
        if (o == null) return;
        ServerLevel level = (ServerLevel) c.level();
        BlockPos at = vault(c).world(0, 1, -20);
        FacsimileEntity f = ModEntities.FACSIMILE.get().spawn(level, at, MobSpawnType.EVENT);
        if (f == null) return;
        f.setRole(FacsimileEntity.Role.SQUAD);
        f.setCustomName(o.getName().copy());
        f.setCustomNameVisible(true);
        f.getPersistentData().putBoolean(MONOLITH_TAG, true);
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            // Your look without your stats: no enchantments (Thorns, Protection) and no armour values.
            var copy = o.getItemBySlot(slot).copy();
            copy.remove(net.minecraft.core.component.DataComponents.ENCHANTMENTS);
            copy.set(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
            f.setItemSlot(slot, copy);
            f.setDropChance(slot, 0F);
        }
        f.setItemSlot(EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        f.setDropChance(EquipmentSlot.MAINHAND, 0F);
        var hp = f.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) hp.setBaseValue(60);
        f.setHealth(60);
        f.setPersistenceRequired();
        f.setTarget(o);
        r.likeness = f.getUUID();
        r.spawned.add(f.getUUID());
    }

    // ------------------------------------------------------------------ attacks (build spec section 5)

    static Attack launch(StewardCoreEntity c, Run r, Kind k, ServerPlayer target) {
        Attack a = new Attack(k);
        if (target != null) a.target = target.getUUID();
        int fy = vault(c).floorY();
        switch (k) {
            case PURGE -> {
                if (target != null) {
                    BlockPos foot = BlockPos.containing(target.position());
                    a.cells.add(foot);
                    Vec3 v = r.vel.getOrDefault(target.getUUID(), Vec3.ZERO);
                    double lead = "mobile".equals(c.profile) ? 30 : 20;
                    a.cells.add(BlockPos.containing(target.position().add(v.x * lead, 0, v.z * lead)));
                    double ang = c.getRandom().nextDouble() * Math.PI * 2, dist = 3 + c.getRandom().nextDouble() * 3;
                    a.cells.add(foot.offset((int) Math.round(Math.cos(ang) * dist), 0, (int) Math.round(Math.sin(ang) * dist)));
                }
                sound(c, SoundEvents.FIRE_EXTINGUISH, 1.5F, 0.6F);
            }
            case LASER -> sound(c, SoundEvents.GUARDIAN_ATTACK, 4F, phase(c) == 4 ? 0.9F : 0.7F);
            case SEISMIC -> sound(c, SoundEvents.WARDEN_SONIC_CHARGE, 4F, 0.6F);
            case SECTOR -> {
                List<ServerPlayer> ps = r.players;
                double best = 0;
                int bestN = -1;
                for (ServerPlayer p : ps) {
                    double ang = Math.atan2(p.getZ() - c.getZ(), p.getX() - c.getX());
                    int n = 0;
                    for (ServerPlayer q : ps) if (Math.abs(net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(Math.atan2(q.getZ() - c.getZ(), q.getX() - c.getX()) - ang))) <= SECTOR_HALF) n++;
                    if (n > bestN) { bestN = n; best = ang; }
                }
                a.angle = best;
                double high = target != null ? target.getY() : fy + 1;
                if (high > fy + 13) { a.yLow = high - 2; a.yHigh = high + 4; }
                else { a.yLow = fy + 1; a.yHigh = fy + 12; }
                sound(c, SoundEvents.BEACON_POWER_SELECT, 3F, 1.4F);
            }
            case VENT -> sound(c, SoundEvents.BLAZE_SHOOT, 3F, 0.5F);
            default -> {}
        }
        if (k == Kind.PURGE && r.skipPurge) { r.skipPurge = false; a.cells.clear(); return a; }   // E S3: the paired cut skips the next purge
        r.attacks.add(a);
        return a;
    }

    static void attacks(StewardCoreEntity c, Run r, List<ServerPlayer> players) {
        boolean fast = phase(c) == 4;
        float charge = 0F, heat = 0F;
        for (var it = r.attacks.iterator(); it.hasNext(); ) {
            Attack a = it.next();
            a.t++;
            boolean done = switch (a.kind) {
                case LASER -> laser(c, r, a, players, fast);
                case PURGE -> purge(c, a, players, fast);
                case SEISMIC -> seismic(c, r, a, players, fast);
                case SECTOR -> sector(c, a, players);
                case VENT -> vent(c, a, players);
                default -> true;
            };
            if (a.kind == Kind.LASER && !done) charge = Math.max(charge, Math.min(1F, a.t / (float) (fast ? 40 : 60)));
            // Vent and Seismic wind up on the body: the heat-sink bands go white and the tower rises before the slam.
            if ((a.kind == Kind.VENT || a.kind == Kind.SEISMIC) && !done && a.t < 40) heat = Math.max(heat, a.t / 40F);
            if (done) it.remove();
        }
        c.setCharge(charge);
        c.setHeat(heat);
    }

    static ServerPlayer target(StewardCoreEntity c, Attack a, List<ServerPlayer> players) {
        for (ServerPlayer p : players) if (p.getUUID().equals(a.target)) return p;
        return players.isEmpty() ? null : players.get(0);
    }

    // Emissive particles only: coloured dust renders as dark smudges under shader packs in the vault's low light.
    static final ParticleOptions CYAN = ParticleTypes.GLOW, THIN = ParticleTypes.ELECTRIC_SPARK, WHITE = ParticleTypes.END_ROD;

    /** Optical Suppression: a tracking line, then a slow-turning beam that cover columns stop. */
    static boolean laser(StewardCoreEntity c, Run r, Attack a, List<ServerPlayer> players, boolean fast) {
        int wind = fast ? 40 : 60, fire = 50;
        ServerPlayer t = target(c, a, players);
        if (t == null) return true;
        Vec3 eye = eye(c);
        Vec3 aim = t.position().add(0, 1.0, 0);
        if (a.t <= wind) {
            face(c, t.position(), 8F);
            // Stops 3 blocks short of you: a rod at your face blooms over the crosshair under shaders.
            Vec3 near = aim.subtract(aim.subtract(eye).normalize().scale(3));
            if (a.t % 2 == 0) line(c, eye, near, WHITE, 1.5, 30);
            if (a.t == wind) {
                a.dir = aim.subtract(eye(c)).normalize();
                sound(c, SoundEvents.BEACON_ACTIVATE, 4F, 1.6F);
            }
            return false;
        }
        Vec3 want = aim.subtract(eye).normalize();
        // A sprint (0.28 a tick) always outruns the sweep: far out it turns slower than you can run (review r3).
        double dist = Math.max(1, aim.distanceTo(eye));
        a.dir = turn(a.dir, want, Math.min(Math.toRadians(1.5), Math.atan(0.22 / dist)));
        face(c, c.position().add(a.dir), 3F);
        Vec3 end = c.level().clip(new ClipContext(eye, eye.add(a.dir.scale(40)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c)).getLocation();
        // A short-lived white core where the beam is now, a sparse cyan halo (GLOW drifts and smears the old path).
        line(c, eye, end, THIN, 0.5, 90);
        if (a.t % 4 == 0) line(c, eye, end, CYAN, 2.0, 22);
        if (a.t % 4 == 0) fx(c, ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 4, 0.2, 0.2, 0.2, 0.1);
        long now = c.level().getGameTime();
        for (ServerPlayer p : players) {
            Vec3 pc = p.position().add(0, 0.9, 0);
            if (distToSegment(pc, eye, end) > 1.0) continue;
            if (a.t < wind + 6) continue;   // the beam snaps onto you: six ticks before it burns
            Long last = r.laserHit.get(p.getUUID());
            if (last != null && now - last < 10) continue;
            r.laserHit.put(p.getUUID(), now);
            hurtPlayer(c, p, LASER_DAMAGE);
        }
        return a.t >= wind + fire;
    }

    /** Thermal Purge: three 3 x 3 cells steam, then burn. */
    static boolean purge(StewardCoreEntity c, Attack a, List<ServerPlayer> players, boolean fast) {
        int warn = fast ? 25 : 30;
        if (a.t < warn) {
            if (a.t % 3 == 0) for (BlockPos cell : a.cells) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                    if (dx != 0 || dz != 0) fx(c, WHITE, cell.getX() + 0.5 + dx * 1.4, cell.getY() + 0.1, cell.getZ() + 0.5 + dz * 1.4, 1, 0.05, 0, 0.05, 0);
                fx(c, ParticleTypes.CLOUD, cell.getX() + 0.5, cell.getY() + 0.2, cell.getZ() + 0.5, 3, 0.6, 0.05, 0.6, 0.02);
            }
            return false;
        }
        for (BlockPos cell : a.cells) {
            for (int h = 0; h < 8; h++) {
                fx(c, ParticleTypes.SOUL_FIRE_FLAME, cell.getX() + 0.5, cell.getY() + h + 0.3, cell.getZ() + 0.5, 6, 0.6, 0.4, 0.6, 0.01);
                fx(c, WHITE, cell.getX() + 0.5, cell.getY() + h + 0.3, cell.getZ() + 0.5, 3, 0.5, 0.4, 0.5, 0);
            }
            c.level().playSound(null, cell, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.5F, 0.7F);
            for (ServerPlayer p : players)
                if (Math.abs(p.getX() - (cell.getX() + 0.5)) <= 1.6 && Math.abs(p.getZ() - (cell.getZ() + 0.5)) <= 1.6
                        && p.getY() >= cell.getY() - 1 && p.getY() <= cell.getY() + 8 && a.hit.add(p.getUUID()))
                    hurtPlayer(c, p, PURGE_DAMAGE);
        }
        return true;
    }

    /** Seismic Discharge: a ground wave you jump, then homing sparks. */
    static boolean seismic(StewardCoreEntity c, Run r, Attack a, List<ServerPlayer> players, boolean fast) {
        int wind = 40;
        int fy = vault(c).floorY();
        Vec3 o = c.position();
        if (a.t < wind) {
            // On the dais top (fy + 2.15), not inside it; a second ring at eye height is in frame when you look up.
            if (a.t % 4 == 0) { ring(c, o, 5.5, fy + 2.15, CYAN, 40); ring(c, o, 5.5, fy + 3.2, CYAN, 30); }   // the second ring is in frame when you look up
            return false;
        }
        if (a.t == wind) { a.r = 5; sound(c, SoundEvents.GENERIC_EXPLODE.value(), 3F, 0.5F); sound(c, SoundEvents.ANVIL_LAND, 3F, 0.5F); }
        a.r += 0.4;
        // Short-lived sparks for the moving band, so the floor behind it isn't left glittering; a few rods mark the edge.
        double band = a.r < 9.5 ? fy + 2.15 : fy + 1.15;   // over the dais it runs on the dais top
        ring(c, o, a.r, band, THIN, (int) Math.min(120, a.r * 5));
        if (a.t % 2 == 0) ring(c, o, a.r + 0.3, band + 0.15, WHITE, (int) Math.min(40, a.r * 1.5));
        for (ServerPlayer p : players) {
            double hd = Math.sqrt(Math.pow(p.getX() - o.x, 2) + Math.pow(p.getZ() - o.z, 2));
            // Only standing players are hit: any jump clears it, on the floor or the dais.
            boolean standing = p.onGround() && p.getY() < fy + 3.2;
            if (Math.abs(hd - a.r) < 0.7 && standing && a.hit.add(p.getUUID())) hurtPlayer(c, p, SEISMIC_DAMAGE);
        }
        if (a.r >= 26) {
            int n = fast ? 6 : 4;
            for (int i = 0; i < n; i++) {
                Spark s = new Spark();
                double ang = c.getRandom().nextDouble() * Math.PI * 2;
                s.pos = corePos(c).add(Math.cos(ang), 0, Math.sin(ang));
                s.vel = new Vec3(Math.cos(ang), 0.05, Math.sin(ang)).normalize().scale(0.25);
                s.life = 160;
                r.sparks.add(s);
            }
            sound(c, SoundEvents.TRIDENT_THUNDER.value(), 2F, 1.6F);
            return true;
        }
        return false;
    }

    static void sparks(StewardCoreEntity c, Run r, List<ServerPlayer> players) {
        for (var it = r.sparks.iterator(); it.hasNext(); ) {
            Spark s = it.next();
            ServerPlayer t = null;
            double d = Double.MAX_VALUE;
            for (ServerPlayer p : players) { double dd = p.position().distanceToSqr(s.pos); if (dd < d) { d = dd; t = p; } }
            if (t != null) s.vel = turn(s.vel.normalize(), t.position().add(0, 0.9, 0).subtract(s.pos).normalize(), Math.toRadians(4)).scale(0.25);
            s.pos = s.pos.add(s.vel);
            fx(c, ParticleTypes.ELECTRIC_SPARK, s.pos.x, s.pos.y, s.pos.z, 2, 0.05, 0.05, 0.05, 0.01);
            fx(c, ParticleTypes.END_ROD, s.pos.x, s.pos.y, s.pos.z, 1, 0, 0, 0, 0);
            boolean gone = --s.life <= 0 || !c.level().getBlockState(BlockPos.containing(s.pos)).getCollisionShape(c.level(), BlockPos.containing(s.pos)).isEmpty();
            if (!gone && t != null && t.position().add(0, 0.9, 0).distanceTo(s.pos) < 0.9) { hurtPlayer(c, t, SPARK_DAMAGE); gone = true; }
            if (gone) { fx(c, ParticleTypes.ELECTRIC_SPARK, s.pos.x, s.pos.y, s.pos.z, 8, 0.2, 0.2, 0.2, 0.1); it.remove(); }
        }
    }

    /** Sector Isolation: a 90 degree wedge outlined, then swept. */
    static boolean sector(StewardCoreEntity c, Attack a, List<ServerPlayer> players) {
        int warn = phase(c) == 4 ? 40 : 50;
        double half = Math.toRadians(SECTOR_HALF);
        Vec3 o = c.position();
        if (a.t < warn) {
            if (a.t % 4 == 0) {
                for (double edge : new double[] {a.angle - half, a.angle + half})
                    for (double d = 5; d <= 27; d += 1) {
                        double ex = o.x + Math.cos(edge) * d, ez = o.z + Math.sin(edge) * d;
                        // Next to a player, short sparks instead of rods (a rod beside the camera fills the screen).
                        boolean close = players.stream().anyMatch(p -> (p.getX() - ex) * (p.getX() - ex) + (p.getZ() - ez) * (p.getZ() - ez) < 6.25);
                        fx(c, close ? THIN : WHITE, ex, a.yLow + 0.15, ez, 1, 0, 0, 0, 0);
                    }
                for (double t = -half; t <= half; t += 0.06)
                    fx(c, CYAN, o.x + Math.cos(a.angle + t) * 27, a.yLow + 0.15, o.z + Math.sin(a.angle + t) * 27, 1, 0, 0, 0, 0);
            }
            return false;
        }
        for (int i = 0; i < 160; i++) {
            double t = a.angle + (c.getRandom().nextDouble() - 0.5) * 2 * half, d = 5 + c.getRandom().nextDouble() * 22;
            fx(c, ParticleTypes.ELECTRIC_SPARK, o.x + Math.cos(t) * d, a.yLow + 0.3 + c.getRandom().nextDouble() * 1.5, o.z + Math.sin(t) * d, 1, 0, 0, 0, 0.05);
        }
        sound(c, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.5F, 1.8F);
        for (ServerPlayer p : players) {
            double dx = p.getX() - o.x, dz = p.getZ() - o.z, hd = Math.sqrt(dx * dx + dz * dz);
            double off = Math.abs(net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx) - a.angle)));
            if (off <= SECTOR_HALF && hd >= 4.5 && hd <= 28 && p.getY() >= a.yLow - 0.5 && p.getY() <= a.yHigh) {
                hurtPlayer(c, p, SECTOR_DAMAGE);
                push(p, dx / hd, dz / hd, 1.0);
            }
        }
        return true;
    }

    /** Emergency Venting: everything on the dais is blown off. */
    static boolean vent(StewardCoreEntity c, Attack a, List<ServerPlayer> players) {
        int fy = vault(c).floorY();
        Vec3 o = c.position();
        if (a.t < 40) {
            if (a.t % 4 == 0) ring(c, o, 9.3, fy + 2.1, WHITE, 60);
            if (a.t % 2 == 0) fx(c, THIN, o.x, o.y + 2, o.z, 8, 3.5, 1, 3.5, 0.02);   // clouds render as brown smudges under shaders
            return false;
        }
        fx(c, ParticleTypes.EXPLOSION, o.x, o.y + 1, o.z, 6, 4, 1, 4, 0);
        fx(c, WHITE, o.x, o.y + 1, o.z, 60, 5, 1, 5, 0.3);
        sound(c, SoundEvents.GENERIC_EXTINGUISH_FIRE, 4F, 0.5F);
        sound(c, SoundEvents.WARDEN_SONIC_BOOM, 2F, 1.3F);
        for (ServerPlayer p : players) {
            double dx = p.getX() - o.x, dz = p.getZ() - o.z, hd = Math.max(0.1, Math.sqrt(dx * dx + dz * dz));
            if (hd <= 9.5 && p.getY() < fy + 6) { hurtPlayer(c, p, VENT_DAMAGE); push(p, dx / hd, dz / hd, 1.6); }
        }
        return true;
    }

    // ------------------------------------------------------------------ helpers

    static void hurtPlayer(StewardCoreEntity c, ServerPlayer p, float amount) {
        p.hurt(StewardFight.hurt((ServerLevel) c.level()), amount);
    }

    static void push(ServerPlayer p, double x, double z, double strength) {
        p.push(x * strength, 0.4, z * strength);
        p.hurtMarked = true;
    }

    static Vec3 turn(Vec3 from, Vec3 to, double maxRad) {
        double dot = Math.max(-1, Math.min(1, from.dot(to)));
        double ang = Math.acos(dot);
        if (ang <= maxRad || ang < 1e-6) return to;
        double t = maxRad / ang;
        return from.scale(1 - t).add(to.scale(t)).normalize();
    }

    static double distToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double len = ab.lengthSqr();
        double t = len == 0 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / len));
        return p.distanceTo(a.add(ab.scale(t)));
    }

    static void line(StewardCoreEntity c, Vec3 a, Vec3 b, ParticleOptions type, double step, int cap) {
        double len = a.distanceTo(b);
        int n = (int) Math.min(cap, len / step);
        for (int i = 0; i <= n; i++) {
            Vec3 p = a.lerp(b, n == 0 ? 0 : i / (double) n);
            fx(c, type, p.x, p.y, p.z, 1, 0, 0, 0, 0);
        }
    }

    static void ring(StewardCoreEntity c, Vec3 o, double radius, double y, ParticleOptions type, int n) {
        for (int i = 0; i < n; i++) {
            double t = i * Math.PI * 2 / n;
            fx(c, type, o.x + Math.cos(t) * radius, y, o.z + Math.sin(t) * radius, 1, 0, 0, 0, 0);
        }
    }

    /** Particles for everyone in the vault, at any distance (the vault is wider than the usual 32 blocks). */
    static void fx(StewardCoreEntity c, ParticleOptions type, double x, double y, double z, int n, double dx, double dy, double dz, double speed) {
        ServerLevel level = (ServerLevel) c.level();
        List<ServerPlayer> ps = c.run instanceof Run r ? r.players : List.of();
        for (ServerPlayer p : ps) level.sendParticles(p, type, true, x, y, z, n, dx, dy, dz, speed);
    }

    static void sound(StewardCoreEntity c, SoundEvent s, float vol, float pitch) {
        c.level().playSound(null, c.getX(), c.getY() + 8, c.getZ(), s, SoundSource.HOSTILE, vol, pitch);
    }

    static void say(StewardCoreEntity c, String id) {
        sayAs(c, id, Thoughts.STEWARD);
    }

    static void sayAs(StewardCoreEntity c, String id, int voice) {
        for (ServerPlayer p : run(c).players) Thoughts.say(p, id, voice);
    }

    // ------------------------------------------------------------------ the boss bar (build spec section 8)

    static void bar(StewardCoreEntity c, List<ServerPlayer> players) {
        State s = state(c);
        Run r = run(c);
        // Cut relays go dark grey, not just hollow: the hollow glyphs are hard to tell apart at boss-bar size.
        net.minecraft.network.chat.MutableComponent relays = Component.empty();
        for (int i = 0; i < 4; i++) {
            boolean cut = relayState(c, i) == RelayBreakerBlock.State.TRIPPED;
            if (i > 0) relays.append(" ");
            relays.append(Component.literal(RELAY_NAMES[i]).withStyle(cut ? ChatFormatting.DARK_GRAY : ChatFormatting.GOLD));
        }
        Component name = switch (s) {
            case DISCONNECT -> Component.translatable("boss.allclear.monolith.disconnect", relays, tripped(c),
                    Math.max(0, (disconnectTicks(c) - c.stateTicks + 19) / 20));
            case WINDOW -> {
                // "3/7 hits": the pips were too small to read beside the bar's big text (review r3).
                Component pips = Component.literal(r.windowHits + "/" + hitsNeeded(c) + " hits").withStyle(ChatFormatting.WHITE);
                yield Component.translatable("boss.allclear.monolith.open", pips, Math.max(0, (windowTicks(c) - c.stateTicks + 19) / 20));
            }
            case UNRESTRICTED -> Component.translatable("fight".equals(c.ending) ? "boss.allclear.monolith.unrestricted_fight" : "boss.allclear.monolith.unrestricted");
            case CONTAIN -> Component.translatable(likenessUp(c, r) ? "boss.allclear.monolith.contain_likeness" : "boss.allclear.monolith.contain_live",
                    Math.min(3, Math.max(1, c.attempt)), Math.max(0, c.integrity), relays, Math.max(0, (attemptTicks(c) - c.stateTicks + 19) / 20));
            case GAP -> Component.translatable("boss.allclear.monolith.contain", Math.min(3, Math.max(1, c.attempt)), Math.max(0, c.integrity));
            default -> Component.translatable("boss.allclear.monolith.shielded");
        };
        c.bar.setName(name.copy().withStyle(ChatFormatting.AQUA));
        c.bar.setProgress(Math.max(0F, Math.min(1F, share(c))));
        // White means danger everywhere else in the fight, so the shielded bar is green-blue, the open one blue.
        c.bar.setColor(s == State.WINDOW ? net.minecraft.world.BossEvent.BossBarColor.BLUE
                : s == State.UNRESTRICTED ? net.minecraft.world.BossEvent.BossBarColor.WHITE : net.minecraft.world.BossEvent.BossBarColor.GREEN);
        c.bar.setVisible(true);
        for (ServerPlayer p : players) if (!c.bar.getPlayers().contains(p)) c.bar.addPlayer(p);
        for (ServerPlayer p : new ArrayList<>(c.bar.getPlayers())) if (!players.contains(p)) c.bar.removePlayer(p);
    }

    // ------------------------------------------------------------------ events

    /** Armour and Protection count against STEWARD, but never take off more than this share: the suit ladder matters, one enchantment doesn't decide the fight (review r3). */
    public static final float ARMOUR_FLOOR = 0.4F;

    static void onDamage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Pre event) {
        var dc = event.getContainer();
        if (!dc.getSource().is(StewardFight.FLOORED) || dc.getBlockedDamage() > 0) return;   // a raised shield still blocks
        // From what got past the hurt frames, so a second hit inside them isn't floored at its full size (review r4).
        float base = dc.getOriginalDamage() - dc.getReduction(net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction.INVULNERABILITY);
        dc.setNewDamage(Math.max(dc.getNewDamage(), base * ARMOUR_FLOOR));
    }

    public static void register(IEventBus bus) {
        bus.addListener(Monolith::onLeftClick);
        bus.addListener(Monolith::onProjectile);
        bus.addListener(Monolith::onBreak);
        bus.addListener(Monolith::onPlace);
        bus.addListener(Monolith::onRespawn);
        bus.addListener(Monolith::onUse);
        bus.addListener(Monolith::onExplode);
        bus.addListener(Monolith::onDamage);
        bus.addListener(Monolith::onUseItem);
        bus.addListener(Monolith::onPiston);
        bus.addListener(Monolith::onDrops);
    }

    /** The server tick in which a creative player last broke or used something in a vault: their edits pass the lock. */
    private static int creativeTick = -1;

    static void creative(ServerLevel level, BlockPos pos) {
        if (vaultAt(level, pos) != null || FacilityHardware.near(level, pos) || TutorialRelay.sealedAt(level, pos)) creativeTick = level.getServer().getTickCount();
    }

    /**
     * The lock against everything the player events don't see: buckets, dispensers, machines (Create drills, Mekanism
     * miners, block breakers that skip the break event), fluids and fire. Called from {@code LevelMixin} at the head of
     * every {@code Level.setBlock}, so the cheap checks come first. A change of state within the same block (a lamp,
     * a waterlogged slab, AE2's own blocks) always passes; our own changes go through {@link #put}. Item placement by
     * a player (or a deployer's fake player) is left to {@link #onPlace}, which says why.
     */
    public static boolean refuses(net.minecraft.world.level.Level level, BlockPos pos, BlockState next) {
        if ((KNOWN.isEmpty() && FacilityHardware.SITES.isEmpty() && TutorialRelay.SEALED.isEmpty()) || editing || level.isClientSide() || level.captureBlockSnapshots || !(level instanceof ServerLevel sl)) return false;
        if (!sl.getServer().isSameThread() || sl.getServer().getTickCount() == creativeTick) return false;
        if (FacilityHardware.refuses(level, pos, next)) return true;   // the rooms' hardware, against machines too
        if (TutorialRelay.sealedAt(level, pos) && !level.getBlockState(pos).is(next.getBlock())) return true;   // and the sealed locker
        if (KNOWN.isEmpty()) return false;
        StewardCoreEntity c = vaultAt(sl, pos);
        if (c == null) return false;
        BlockState now = level.getBlockState(pos);
        if (now.is(next.getBlock())) return false;
        return state(c) != State.SPENT || MonolithHardware.hardware(now);
    }

    private static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity().isCreative()) creative(level, event.getEntity().blockPosition());
    }

    /** Pistons don't push into a held vault or pull out of it (a half-done move would copy the vault's blocks). */
    private static void onPiston(net.neoforged.neoforge.event.level.PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || KNOWN.isEmpty() || near(level, event.getPos()) == null) return;
        List<BlockPos> touched = new ArrayList<>(List.of(event.getPos(), event.getFaceOffsetPos()));
        var moves = event.getStructureHelper();
        if (moves != null && moves.resolve()) {
            for (BlockPos p : moves.getToPush()) { touched.add(p); touched.add(p.relative(moves.getPushDirection())); }
            touched.addAll(moves.getToDestroy());
        }
        for (BlockPos p : touched)
            if (lockAt(level, p) != null || guarded(level, p)) { event.setCanceled(true); return; }
    }

    /**
     * Nothing in a held vault drops: a machine whose break the lock refused (Create's drill drops first and removes
     * second) would otherwise mine the same block for ever.
     */
    private static void onDrops(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        ServerLevel level = event.getLevel();
        if (KNOWN.isEmpty()) return;
        if (lockAt(level, event.getPos()) != null || (MonolithHardware.hardware(event.getState()) && vaultAt(level, event.getPos()) != null))
            event.setCanceled(true);
    }

    /** Who has fought in a running fight lately, so they can be sent back to the pad when they respawn. */
    static final Map<UUID, StewardCoreEntity> PARTY = new HashMap<>();

    /** The live fight whose vault holds this position, if any. */
    @org.jetbrains.annotations.Nullable
    static StewardCoreEntity liveAt(ServerLevel level, BlockPos pos) {
        StewardCoreEntity c = near(level, pos);
        if (c == null || !live(state(c)) || !lockBox(c).contains(Vec3.atCenterOf(pos))) return null;
        return c;
    }

    /** The vault plus its ceiling layer (the stair seal sits in it). */
    static AABB lockBox(StewardCoreEntity c) {
        return vault(c).box().expandTowards(0, 1.0, 0);
    }

    /** While STEWARD stands, the vault is held still, before the fight and between tries as well as during it. */
    @org.jetbrains.annotations.Nullable
    static StewardCoreEntity lockAt(ServerLevel level, BlockPos pos) {
        StewardCoreEntity c = near(level, pos);
        return c != null && state(c) != State.SPENT && lockBox(c).contains(Vec3.atCenterOf(pos)) ? c : null;
    }

    // While the fight runs the vault is held still: no digging through the seal, no dirt huts against the laser,
    // no pillars onto the tower. The relays stay cut across a missed disconnect, so the stairs are always enough.
    /** A vault (with its tower) holding this position, fight or no fight. */
    @org.jetbrains.annotations.Nullable
    static StewardCoreEntity vaultAt(ServerLevel level, BlockPos pos) {
        StewardCoreEntity c = near(level, pos);
        return c != null && lockBox(c).contains(Vec3.atCenterOf(pos)) ? c : null;
    }

    /** STEWARD's AE2 hardware in a vault: not loot. Its drives can't be opened or its blocks taken, ever. */
    static boolean guarded(ServerLevel level, BlockPos pos) {
        return MonolithHardware.hardware(level.getBlockState(pos)) && vaultAt(level, pos) != null;
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (event.getEntity().isCreative()) { creative(level, event.getPos()); return; }
        if (!guarded(level, event.getPos())) return;
        event.setCanceled(true);
        event.getEntity().displayClientMessage(Component.translatable("message.allclear.monolith.hardware").withStyle(ChatFormatting.GRAY), true);
    }

    private static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (event.getPlayer().isCreative()) { creative(level, event.getPos()); return; }
        if (guarded(level, event.getPos())) {
            event.setCanceled(true);
            event.getPlayer().displayClientMessage(Component.translatable("message.allclear.monolith.hardware").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        if (lockAt(level, event.getPos()) == null) return;
        event.setCanceled(true);
        event.getPlayer().displayClientMessage(Component.translatable("message.allclear.monolith.held").withStyle(ChatFormatting.GRAY), true);
    }

    private static void onPlace(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer p) || p.isCreative()) return;
        if (lockAt(level, event.getPos()) == null && !(MonolithHardware.hardware(event.getPlacedBlock()) && vaultAt(level, event.getPos()) != null)) return;
        event.setCanceled(true);
        p.displayClientMessage(Component.translatable("message.allclear.monolith.held").withStyle(ChatFormatting.GRAY), true);
        p.containerMenu.sendAllDataToRemote();   // the client already took the block out of the hand
    }

    /** Explosions (TNT, creepers, mods) leave a held vault alone, and the hardware always. */
    private static void onExplode(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        // One lookup for the blast, not one per block: nowhere near a vault, nothing to check.
        if (near(level, BlockPos.containing(event.getExplosion().center())) == null) return;
        event.getAffectedBlocks().removeIf(pos -> lockAt(level, pos) != null || guarded(level, pos));
    }

    /** Fell in the fight while others fought on: back to the pad, into the fight. */
    private static void onRespawn(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !event.isEndConquered()) respawned(p);
    }

    /** A respawn: back to the pad if this player fell in a running fight (or owns a paused one). Public for the tests. */
    public static boolean respawned(ServerPlayer p) {
        StewardCoreEntity c = PARTY.get(p.getUUID());
        // The tower may have been unloaded and loaded again (a solo owner quit on the death screen): find it anew.
        if (c != null && c.isRemoved() && c.level() instanceof ServerLevel was) {
            c = core(was, vault(c));
            if (c != null) PARTY.put(p.getUUID(), c);
        }
        if (c == null || c.isRemoved() || !(c.level() instanceof ServerLevel level)) { PARTY.remove(p.getUUID()); return false; }
        boolean waiting = state(c) == State.PAUSED && p.getUUID().equals(c.owner);
        if (!(live(state(c)) || waiting)) { PARTY.remove(p.getUUID()); return false; }
        Vault v = vault(c);
        BlockPos pad = v.world(PAD[0], PAD[1], PAD[2]);
        p.teleportTo(level, pad.getX() + 0.5, pad.getY(), pad.getZ() + 0.5, yaw(v.dir(0, 1)), 0F);
        p.displayClientMessage(Component.translatable(waiting ? "message.allclear.monolith.returned_solo" : "message.allclear.monolith.returned").withStyle(ChatFormatting.AQUA), true);
        if (!waiting) StewardFight.music(p);
        return true;
    }

    private static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        if (!p.level().getBlockState(event.getPos()).is(ModBlocks.RELAY_BREAKER.get())) return;
        // Never mined (creative would break it and leave the relay unstrikeable), and only within reach: this fires
        // before vanilla's own reach check (review r4).
        event.setCanceled(true);
        if (p.getEyePosition().distanceToSqr(Vec3.atCenterOf(event.getPos())) > 36) return;
        strikeBreaker(p, event.getPos(), false);
    }

    private static void onProjectile(ProjectileImpactEvent event) {
        if (event.getProjectile().level().isClientSide || !(event.getRayTraceResult() instanceof BlockHitResult hit)) return;
        if (!(event.getProjectile().getOwner() instanceof ServerPlayer p) || !StewardFight.countsAsShot(event.getProjectile())) return;
        BlockPos at = hit.getBlockPos();
        if (p.level().getBlockState(at).is(ModBlocks.RELAY_BREAKER.get())) { strikeBreaker(p, at, true); return; }
        // An arrow anywhere on an open relay's frame counts: the breaker itself is a small target from the floor.
        StewardCoreEntity c = near(p.serverLevel(), at);
        if (c == null) return;
        for (int i = 0; i < 4; i++) {
            BlockPos b = breaker(c, i);
            if (Math.max(Math.abs(b.getX() - at.getX()), Math.max(Math.abs(b.getY() - at.getY()), Math.abs(b.getZ() - at.getZ()))) <= 2
                    && relayState(c, i) == RelayBreakerBlock.State.OPEN) { strikeBreaker(p, b, true); return; }
        }
    }

    // ------------------------------------------------------------------ tests and dev

    /** Tests: puts the fight straight into a state (entering it as the fight would). */
    public static void testState(StewardCoreEntity c, State s) {
        run(c);
        to(c, s);
    }

    /** Tests: forgets every player's last counted hit, so the next one counts. */
    public static void rest(StewardCoreEntity c) {
        run(c).lastHit.clear();
    }

    /** Tests and dev: starts one attack ("laser", "purge", "seismic", "sector", "vent") on a player. */
    public static void testAttack(StewardCoreEntity c, String kind, ServerPlayer target) {
        Run r = run(c);
        if (r.players.isEmpty()) r.players = List.of(target);
        launch(c, r, Kind.valueOf(kind.toUpperCase(java.util.Locale.ROOT)), target);
    }

    public static boolean attacking(StewardCoreEntity c) {
        return !run(c).attacks.isEmpty();
    }

    /** For the music director: the score's phase while this player's fight runs (0 when none). */
    public static int musicPhase(ServerPlayer p) {
        if (!p.getPersistentData().getBoolean(MONOLITH_TAG)) return 0;
        StewardCoreEntity c = ownedBy(p);
        if (c == null || !live(state(c))) return 0;
        return Math.min(3, Math.max(1, phase(c) == 4 ? 3 : phase(c)));
    }
}
