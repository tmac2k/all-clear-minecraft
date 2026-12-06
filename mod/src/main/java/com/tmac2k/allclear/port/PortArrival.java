package com.tmac2k.allclear.port;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.Thoughts;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The descent (design rules A1 to A8). Ad Astra puts an arriving player in a lander high above wherever
 * they launched from. When that lander appears in the port's dimension it is moved over a free stand at
 * Lifeboat Field, if the rules say so, and every lander over the port is kept from blowing up on touchdown.
 *
 * <ul>
 *   <li>A first arrival is always brought to the port.</li>
 *   <li>After that the port transponder decides (carried in the inventory or the off hand), except that a
 *       lander coming down within {@link #OWN_BASE} blocks of where the player last stood on this world,
 *       outside the port, is left alone: that is their own base.</li>
 *   <li>Any lander already inside the port's column gets a stand of its own.</li>
 * </ul>
 */
public final class PortArrival {
    private PortArrival() {}

    private static final ResourceLocation LANDER = ResourceLocation.fromNamespaceAndPath("ad_astra", "lander");
    /** Saved on a lander: the stand it was given (0 for the open apron). */
    static final String STAND = "allclear_stand";
    /** Saved on a test stand-in so the rules can be run without Ad Astra. */
    public static final String TEST_LANDER = "allclear_test_lander";
    static final int OWN_BASE = 64, RESERVED_TICKS = 6000;
    /** How high over the pad a redirected lander starts, and the height under which its fall is slowed. */
    static final int START_HEIGHT = 500, BRAKE_HEIGHT = 40;
    static final double BRAKE_SPEED = -0.35;

    /** Landers being watched: those given a stand, and any seen in the port's column. */
    private static final java.util.Map<UUID, Entity> WATCHED = new java.util.HashMap<>();

    static void register(IEventBus bus) {
        bus.addListener(PortArrival::onJoin);
        bus.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> {
            WATCHED.clear();
            PortLedger.forget();
        });
    }

    public static boolean isLander(Entity e) {
        return LANDER.equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())) || e.getPersistentData().getBoolean(TEST_LANDER);
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity lander = event.getEntity();
        if (!isLander(lander)) return;
        PortData d = PortData.get(level.getServer());
        if (!d.isHere(level)) return;
        WATCHED.put(lander.getUUID(), lander);
        if (event.loadedFromDisk() || lander.getPersistentData().contains(STAND)) return;
        // Ad Astra moves the player to the arrival point first, then adds the lander there, then seats them.
        ServerPlayer player = null;
        for (ServerPlayer p : level.players())
            if (!p.isPassenger() && p.distanceToSqr(lander) < 16 && (player == null || p.distanceToSqr(lander) < player.distanceToSqr(lander))) player = p;
        if (player == null || !shouldRedirect(d, player, lander.getX(), lander.getZ())) return;
        redirect(level, d, lander, player);
    }

    /** A2 to A4: whether a lander arriving at (x, z) with this player is brought to the port. */
    public static boolean shouldRedirect(PortData d, ServerPlayer player, double x, double z) {
        BlockPos o = d.origin();
        if (PortSite.inColumn(x - o.getX(), z - o.getZ())) return true;
        if (!Story.has(player, "port_arrived")) return true;
        if (!hasTransponder(player)) return false;
        CompoundTag pd = Port.data(player);
        if (pd.contains("GroundX")) {
            double dx = x - pd.getDouble("GroundX"), dz = z - pd.getDouble("GroundZ");
            if (dx * dx + dz * dz < OWN_BASE * OWN_BASE) return false;
        }
        return true;
    }

    /** A3: the transponder counts in the main inventory or the off hand, not in a backpack or the rocket's hold. */
    public static boolean hasTransponder(ServerPlayer player) {
        var item = com.tmac2k.allclear.registry.ModItems.PORT_TRANSPONDER.get();
        if (player.getOffhandItem().is(item)) return true;
        for (var stack : player.getInventory().items) if (stack.is(item)) return true;
        return false;
    }

    static void redirect(ServerLevel level, PortData d, Entity lander, ServerPlayer player) {
        ensureBuilt(level, d);
        PortSite.Stand stand = pickStand(level, d, lander.getUUID());
        BlockPos o = d.origin();
        double x = o.getX() + stand.x() + 0.5, z = o.getZ() + stand.z() + 0.5, y = o.getY() + stand.y() + START_HEIGHT;
        lander.getPersistentData().putInt(STAND, stand.id());
        lander.setPos(x, y, z);
        lander.setDeltaMovement(Vec3.ZERO);
        player.connection.teleport(x, y, z, player.getYRot(), player.getXRot());
        d.reserve(stand.id(), lander.getUUID(), level.getGameTime());
        AllClear.LOGGER.info("[PORT] {} brought down on stand {} at {}", player.getGameProfile().getName(), stand.id(), BlockPos.containing(x, o.getY() + stand.y(), z).toShortString());
        approach(player, level, d, 0);
    }

    /** A8: a world made before the port existed has plain Mars where the port should be. Build it there now. */
    static void ensureBuilt(ServerLevel level, PortData d) {
        if (d.built()) return;
        // Reading the blocks generates the chunks if they are new, port and all; old ground has no port on it.
        if (!looksBuilt(level, d)) {
            AllClear.LOGGER.info("[PORT] no port on the ground at {}: building it in place", d.origin().toShortString());
            Port.buildNow(level, d);
        } else d.setBuilt(true);
    }

    /** The plinth of pad 2 and the wing's floor are there. */
    public static boolean looksBuilt(ServerLevel level, PortData d) {
        BlockPos plinth = d.origin().offset(PortSite.PLINTH_HALF - 1, 0, 0), room = d.origin().offset(43, PortSite.FLOOR_Y, 0);
        return !level.getBlockState(plinth).isAir() && !level.getBlockState(room).isAir()
                && level.getBlockState(room.above()).isAir() && !level.getBlockState(room.above(5)).isAir();
    }

    private static int apronSpot;

    /** A5: the first free stand, pads from the middle out, then overflow, then the open apron. */
    public static PortSite.Stand pickStand(ServerLevel level, PortData d, @Nullable UUID lander) {
        long now = level.getGameTime();
        // A booking lapses only where the stand can be seen: a lander parked in unloaded chunks keeps its stand.
        BlockPos at = d.origin();
        d.reservations().entrySet().removeIf(e -> now - e.getValue().time() > RESERVED_TICKS
                && level.isLoaded(at.offset(PortSite.stand(e.getKey()).x(), 0, PortSite.stand(e.getKey()).z())));
        for (int id : PortSite.STAND_ORDER) {
            var held = d.reservations().get(id);
            if (held != null && !held.lander().equals(lander)) continue;
            if (occupied(level, d, PortSite.stand(id), lander)) continue;
            return PortSite.stand(id);
        }
        // Everything taken: open apron between the overflow stands, a spot per waiting lander.
        int n = Math.floorMod(apronSpot++, 3);
        return new PortSite.Stand(0, -24, 1, -8 + n * 8, false);
    }

    /** A lander anywhere over the stand, or a rocket (or lander) parked on it. */
    static boolean occupied(ServerLevel level, PortData d, PortSite.Stand stand, @Nullable UUID except) {
        BlockPos o = d.origin();
        AABB column = new AABB(o.getX() + stand.x() - 3, o.getY() - 2, o.getZ() + stand.z() - 3,
                o.getX() + stand.x() + 4, o.getY() + START_HEIGHT + 200, o.getZ() + stand.z() + 4);
        for (Entity e : level.getEntities((Entity) null, column, e -> !(e instanceof net.minecraft.world.entity.player.Player) && !(e instanceof net.minecraft.world.entity.item.ItemEntity))) {
            if (e.getUUID().equals(except)) continue;
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
            if (isLander(e) || id.getNamespace().equals("ad_astra") && id.getPath().contains("rocket")) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- every tick

    static void tick(ServerLevel level, PortData d) {
        BlockPos o = d.origin();
        for (Iterator<Entity> it = WATCHED.values().iterator(); it.hasNext(); ) {
            Entity lander = it.next();
            if (lander.isRemoved() || lander.level() != level) {
                if (lander.getRemovalReason() != null && lander.getRemovalReason().shouldDestroy()) {
                        AllClear.LOGGER.info("[PORT] lander lost at {}: {}", lander.blockPosition().toShortString(), lander.getRemovalReason());
                    if (lander.getPersistentData().contains(STAND)) d.release(lander.getPersistentData().getInt(STAND));
                }
                it.remove();
                continue;
            }
            if (!PortSite.inColumn(lander.getX() - o.getX(), lander.getZ() - o.getZ())) continue;
            // A6: a lander over the port never falls far enough to blow up, whoever flies it and however badly.
            lander.fallDistance = 0;
            double height = lander.getY() - (o.getY() + 1);
            if (lander.onGround() && !lander.getPersistentData().getBoolean("allclear_down")) {
                lander.getPersistentData().putBoolean("allclear_down", true);
                AllClear.LOGGER.info("[PORT] lander down at {}", lander.blockPosition().toShortString());
            }
            if (height < BRAKE_HEIGHT && !lander.onGround()) brake(lander);
            if (lander.getFirstPassenger() instanceof ServerPlayer rider && level.getGameTime() % 10 == 0) descent(rider, lander, level, d, height);
        }
    }

    private static java.lang.reflect.Field speedField;
    private static boolean speedFieldTried;

    /** Under the brake height the fall is held to a walking pace. Ad Astra keeps its own speed, so that is held too. */
    private static void brake(Entity lander) {
        Vec3 v = lander.getDeltaMovement();
        if (v.y < BRAKE_SPEED) lander.setDeltaMovement(v.x, BRAKE_SPEED, v.z);
        if (!speedFieldTried) {
            speedFieldTried = true;
            try {
                Class<?> c = Class.forName("earth.terrarium.adastra.common.entities.vehicles.Lander");
                speedField = c.getDeclaredField("speed");
                speedField.setAccessible(true);
            } catch (ReflectiveOperationException | RuntimeException e) {
                speedField = null;
            }
        }
        if (speedField != null && speedField.getDeclaringClass().isInstance(lander)) {
            try {
                if (speedField.getFloat(lander) < (float) BRAKE_SPEED) speedField.setFloat(lander, (float) BRAKE_SPEED);
            } catch (IllegalAccessException ignored) {
            }
        }
    }

    /** The descent's beats by height over the pad: 500 (said on redirect), 300, 150: seven seconds apart on a free fall, the pace the lines are read at. Each once per lander. */
    private static void descent(ServerPlayer rider, Entity lander, ServerLevel level, PortData d, double height) {
        CompoundTag t = lander.getPersistentData();
        int beat = height < 150 ? 2 : height < 300 ? 1 : 0;
        if (beat > t.getInt("allclear_approach")) {
            t.putInt("allclear_approach", beat);
            approach(rider, level, d, beat);
        }
    }

    /**
     * The voice on the way down. Beat 0 at the top (the recall tone, then Noor with no delay), 1 at the
     * beacon, 2 when the pad's rings are plain. A colony that has launched leaves a recording.
     */
    static void approach(ServerPlayer player, ServerLevel level, PortData d, int beat) {
        int state = PortState.state(level.getServer());
        boolean first = !Story.has(player, "port_arrived");
        if (beat == 0) level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.VOICE, 1.0F, 0.5F);
        String who = state == PortSite.LAUNCHED ? "port_auto" : first ? "noor_approach" : "noor_return";
        String suffix = state == PortSite.HOLDING && who.startsWith("noor") ? "_holding" : "";
        // Stage 16: the flight home. A returning crew member's one line at the top is the homecoming's own.
        if (!first && beat == 0 && who.equals("noor_return") && com.tmac2k.allclear.story.FlightHome.cleared(player)) suffix = "_home";
        // First arrivals hear all three beats; a returning crew gets one short line at the top.
        if (!first && state != PortSite.LAUNCHED && beat > 0) return;
        // A crew member who never raised Marian from Earth doesn't know the voice.
        if (beat == 0 && first && who.startsWith("noor") && !Story.has(player, "marian_contact")) suffix = "_silent";
        Thoughts.speak(player, who + "_" + (beat + 1) + suffix, Thoughts.MARIAN);
    }

    /** Dev: come down on a stand as a lander would, without one (for worlds with no Ad Astra). */
    static boolean simulate(ServerPlayer player) {
        PortData d = PortData.get(player.server);
        if (!d.hasSite()) return false;
        ServerLevel level = player.server.getLevel(d.dimension());
        if (level == null) return false;
        PortSite.Stand stand = pickStand(level, d, null);
        BlockPos o = d.origin();
        player.teleportTo(level, o.getX() + stand.x() + 0.5, o.getY() + stand.y() + 1, o.getZ() + stand.z() + 0.5, -90F, 0F);
        approach(player, level, d, 0);
        return true;
    }
}
