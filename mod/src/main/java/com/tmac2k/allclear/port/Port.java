package com.tmac2k.allclear.port;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.PortFixtureBlock;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Lifeboat Field, Marian's surface port on Mars: the hub the blocks, the world generator and the game
 * bus call. The port stands wherever {@link PortData} says (Mars in the pack; anywhere a developer
 * raises it with {@code /allclear_port build}), and every rule reads the site from there.
 *
 * <ul>
 *   <li>{@link PortArrival}: landers are brought down on a pad.</li>
 *   <li>{@link PortState}: the lights, the ship and Noor follow the story.</li>
 *   <li>{@link PortProtection}: nothing in the port breaks; the garden takes plants; the rooms hold air.</li>
 *   <li>{@link PortTalk}: Noor, the intercom, the manifest and the locker.</li>
 *   <li>{@link PortLedger}: the hatch, the board, the colony's requests.</li>
 * </ul>
 */
public final class Port {
    private Port() {}

    public static final ResourceLocation MARS = ResourceLocation.fromNamespaceAndPath("ad_astra", "mars");
    public static final String ANCHOR = "mars_port";
    private static final String PLAYER_DATA = "allclear_port";
    /** The port's origin by world seed, for the world generator (which can't read saved data from its threads). */
    private static final Map<Long, BlockPos> SITE_BY_SEED = new ConcurrentHashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener(Port::onLevelLoad);
        bus.addListener(Port::onServerTick);
        bus.addListener(Port::onClone);
        bus.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent e) -> registerCommand(e.getDispatcher()));
        PortArrival.register(bus);
        PortProtection.register(bus);
        PortTalk.register(bus);
    }

    // ---------------------------------------------------------------- the site

    /** The port's origin for the world with this seed, or null when it has none on Mars. */
    @Nullable
    public static BlockPos siteFor(long seed) {
        return SITE_BY_SEED.get(seed);
    }

    /** Local position (the port's own frame) of a world position. */
    public static BlockPos local(PortData d, BlockPos world) {
        return world.subtract(d.origin());
    }

    public static BlockPos world(PortData d, BlockPos local) {
        return d.origin().offset(local);
    }

    /** True when {@code pos} in {@code level} is inside the port's protected box. */
    public static boolean inPort(net.minecraft.world.level.Level level, BlockPos pos) {
        if (level.isClientSide || level.getServer() == null) return false;
        PortData d = PortData.get(level.getServer());
        if (!d.isHere(level)) return false;
        BlockPos l = local(d, pos);
        return PortSite.inBounds(l.getX(), l.getY(), l.getZ());
    }

    /** When Mars loads: find (or read back) the port's site before any chunk there is generated. */
    private static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().location().equals(MARS)) return;
        PortData d = PortData.get(level.getServer());
        if (!d.hasSite()) {
            BlockPos site = findSite(level);
            d.setSite(level.dimension(), site);
            AllClear.LOGGER.info("Lifeboat Field: site chosen at {} on Mars", site);
        }
        if (d.isHere(level)) {
            SITE_BY_SEED.put(level.getSeed(), d.origin());
            Anchors.put(level.getSeed(), ANCHOR, new ChunkPos(d.origin()));
        }
    }

    /**
     * A1: 500 to 900 blocks from Mars's (0, 0), the flattest of 24 spots picked from the seed. Flatness is
     * the spread of the surface height sampled across the apron's footprint.
     */
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> WASTELANDS = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("ad_astra", "martian_wastelands"));

    static BlockPos findSite(ServerLevel level) {
        java.util.Random r = new java.util.Random(level.getSeed() ^ 0x11FEB0A7F1E1DL);
        var gen = level.getChunkSource().getGenerator();
        var rs = level.getChunkSource().randomState();
        BlockPos best = null;
        double bestSpread = Double.MAX_VALUE;
        for (int i = 0; i < 24; i++) {
            double angle = r.nextDouble() * Math.PI * 2, dist = 500 + r.nextDouble() * 400;
            int cx = (int) Math.round(Math.cos(angle) * dist), cz = (int) Math.round(Math.sin(angle) * dist);
            double sum = 0, sum2 = 0;
            int n = 0, rough = 0;
            try {
                for (int x = PortSite.APRON_X0; x <= PortSite.APRON_X1; x += 26)
                    for (int z = PortSite.APRON_Z0; z <= PortSite.APRON_Z1; z += 26) {
                        int h = gen.getBaseHeight(cx + x, cz + z, Heightmap.Types.WORLD_SURFACE_WG, level, rs);
                        sum += h;
                        // Open wasteland is wanted: ice fields and the canyon count against a spot.
                        var biome = gen.getBiomeSource().getNoiseBiome((cx + x) >> 2, h >> 2, (cz + z) >> 2, rs.sampler());
                        if (!biome.is(WASTELANDS)) rough++;
                        sum2 += (double) h * h;
                        n++;
                    }
            } catch (RuntimeException e) {
                AllClear.LOGGER.warn("Lifeboat Field: could not sample the Mars surface", e);
                return new BlockPos(cx, 80, cz);
            }
            double mean = sum / n, spread = Math.sqrt(Math.max(0, sum2 / n - mean * mean)) + rough * 4.0;
            if (spread < bestSpread) {
                bestSpread = spread;
                best = new BlockPos(cx, (int) Math.round(mean), cz);
            }
        }
        return best;
    }

    /** Dev and old worlds: raises the whole port on a live level at the saved site. */
    public static void buildNow(ServerLevel level, PortData d) {
        Builder.buildNow(level, "lifeboat_field", d.origin(), Rotation.NONE, PortSite.SEED, 0, 112);
        d.setBuilt(true);
        PortProtection.air(level, d);
    }

    // ---------------------------------------------------------------- per-player data

    /** This player's port data: arrivals, visits, Noor's lines, locker draws. Kept through death. */
    public static CompoundTag data(ServerPlayer p) {
        CompoundTag d = p.getPersistentData().getCompound(PLAYER_DATA);
        p.getPersistentData().put(PLAYER_DATA, d);
        return d;
    }

    private static void onClone(PlayerEvent.Clone event) {
        CompoundTag d = event.getOriginal().getPersistentData().getCompound(PLAYER_DATA);
        if (!d.isEmpty()) event.getEntity().getPersistentData().put(PLAYER_DATA, d.copy());
    }

    // ---------------------------------------------------------------- ticking

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        PortData d = PortData.get(server);
        if (!d.hasSite()) return;
        ServerLevel level = server.getLevel(d.dimension());
        if (level == null) return;
        PortArrival.tick(level, d);
        long t = server.getTickCount();
        if (t % 20 == 0) {
            PortState.tick(level, d);
            PortLedger.tick(level, d);
            for (ServerPlayer p : level.players()) PortTalk.presence(p, level, d);
            PortEpilogue.tick(level, d);
        }
        if (t % 100 == 7) PortProtection.airTick(level, d);
    }

    // ---------------------------------------------------------------- fixtures

    public static void use(PortFixtureBlock.Kind kind, ServerPlayer player, BlockPos pos) {
        switch (kind) {
            case INTERCOM -> PortTalk.talk(player);
            case BOARD -> PortLedger.board(player);
            case HATCH -> PortLedger.deliver(player);
            case LOCKER -> PortTalk.locker(player);
            case MANIFEST -> PortTalk.manifest(player);
            case BERTH -> PortEpilogue.berth(player);
        }
    }

    public static void tell(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(Component.translatable("message.allclear.port." + key, args).withStyle(ChatFormatting.GOLD));
    }

    // ---------------------------------------------------------------- commands

    /**
     * {@code /allclear_port report|truth}: what the intercom's chat buttons run. The rest is for operators:
     * {@code build} raises the port where you stand, {@code state} shows or forces the world state,
     * {@code ledger <n>} sets the count of filled requests, {@code land} brings you down on a pad as a
     * lander would, {@code goto} puts you in the arrivals room.
     */
    static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("allclear_port")
                .then(Commands.literal("report").then(Commands.argument("choice", StringArgumentType.word()).executes(ctx ->
                        PortTalk.report(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "choice")) ? 1 : 0)))
                .then(Commands.literal("truth").executes(ctx -> PortTalk.truth(ctx.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("build").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    PortData d = PortData.get(p.server);
                    // On the ground under the player: y = 0 of the port is the first free block there.
                    BlockPos at = p.blockPosition();
                    int y = p.serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
                    d.clearSite();
                    d.setSite(p.level().dimension(), new BlockPos(at.getX(), y, at.getZ()));
                    buildNow(p.serverLevel(), d);
                    ctx.getSource().sendSuccess(() -> Component.literal("Lifeboat Field raised at " + d.origin().toShortString()), true);
                    return 1;
                }))
                .then(Commands.literal("where").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    PortData d = PortData.get(ctx.getSource().getServer());
                    ctx.getSource().sendSuccess(() -> Component.literal(d.hasSite()
                            ? "Lifeboat Field: " + d.dimension().location() + " " + d.origin().toShortString() + ", state "
                                    + PortState.name(PortState.state(ctx.getSource().getServer())) + ", ledger " + d.ledger()
                            : "Lifeboat Field has no site in this world."), false);
                    return 1;
                }))
                .then(Commands.literal("state").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("state", StringArgumentType.word()).executes(ctx -> {
                            AllClearState st = AllClearState.get(ctx.getSource().getServer());
                            String want = StringArgumentType.getString(ctx, "state");
                            st.forgetOnce("launched");
                            st.forgetOnce(PortState.WARNED);
                            if (want.equals("holding")) st.firstTime(PortState.WARNED);
                            else if (want.equals("launched")) st.firstTime("launched");
                            ctx.getSource().sendSuccess(() -> Component.literal("Port state: " + PortState.name(PortState.state(ctx.getSource().getServer()))), true);
                            return 1;
                        })))
                .then(Commands.literal("ledger").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("count", IntegerArgumentType.integer(0, 99)).executes(ctx -> {
                            PortData d = PortData.get(ctx.getSource().getServer());
                            d.setLedger(IntegerArgumentType.getInteger(ctx, "count"));
                            ctx.getSource().sendSuccess(() -> Component.literal("Ledger: " + d.ledger() + " lots, stage " + PortSite.stageFor(d.ledger())), true);
                            return 1;
                        })))
                .then(Commands.literal("land").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    return PortArrival.simulate(p) ? 1 : 0;
                }))
                .then(Commands.literal("goto").requires(s -> s.hasPermission(2)).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    PortData d = PortData.get(p.server);
                    ServerLevel level = d.hasSite() ? p.server.getLevel(d.dimension()) : null;
                    if (level == null) return 0;
                    BlockPos at = world(d, new BlockPos(43, 0, 0));
                    p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, -90F, 0F);
                    return 1;
                })));
    }
}
