package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.registry.ModSounds;
import com.tmac2k.allclear.story.Ambience;
import com.tmac2k.allclear.story.CradleStory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * How each level of CRADLE-01 sounds, the way {@link Ambience} does it: now and then, to the one player, on the Ambient
 * slider, quiet and never a loop. Each player is looked at once a second; nothing plays outside the lab, under a score,
 * or over a cinematic or a motif. Sounds that exist already only.
 */
public final class CradleSound {
    private CradleSound() {}

    public enum Zone { TERRACE, WORKS, HOT, REACTOR, DEEP }

    private record Later(int due, ServerPlayer player, Runnable play) {}

    private static final Map<UUID, Integer> NEXT = new HashMap<>();
    private static final List<Later> LATER = new ArrayList<>();
    /** Near the dam, in the lab's frame. */
    private static final BlockPos FALL = new BlockPos(-14, 96, 137);
    private static final int FALL_HEARD = 60;

    public static void register(IEventBus bus) {
        bus.addListener(CradleSound::tick);
    }

    /** The level a spot in the lab's own frame is on, or null: lift shafts, solid rock and everything outside. */
    @Nullable
    static Zone zone(BlockPos at) {
        for (var c : CradlePlan.CARDS.values()) for (var b : c.boxes()) {
            if (at.getX() < b.x0() || at.getX() > b.x1() || at.getY() < b.y0() || at.getY() > b.y1() || at.getZ() < b.z0() || at.getZ() > b.z1()) continue;
            return switch (c.id().charAt(0)) {
                case 'T' -> Zone.TERRACE;
                case 'W' -> Zone.WORKS;
                case 'H' -> c.id().equals("H3") ? Zone.REACTOR : Zone.HOT;
                default -> Zone.DEEP;
            };
        }
        return null;
    }

    /** In one of the lab's rooms below the terrace: where the lab's music plays. False wherever there is no lab. */
    public static boolean below(ServerLevel level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD) return false;
        var d = CradleSite.Data.get(level.getServer());
        if (d.origin() == null) return false;
        Zone z = zone(CradleStory.lab(d.origin(), d.rotation(), pos));
        return z != null && z != Zone.TERRACE;
    }

    private static void tick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        int now = server.getTickCount();
        if (!LATER.isEmpty()) LATER.removeIf(l -> {
            if (now < l.due && l.due - now < 200) return false;
            if (now >= l.due && !l.player.hasDisconnected()) l.play.run();
            return true;
        });
        CradleSite.Data d = null;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if ((now + p.getId()) % 20 != 0 || p.level().dimension() != Level.OVERWORLD) continue;
            if (d == null) d = CradleSite.Data.get(server);
            if (d.origin() == null) return;
            BlockPos at = CradleStory.lab(d.origin(), d.rotation(), p.blockPosition());
            Zone z = zone(at);
            // The open ground of the terrace belongs to it too, between the card boxes.
            if (z == null && at.getX() >= CradlePlan.X0 && at.getX() <= CradlePlan.X1 && at.getZ() >= CradlePlan.Z0 && at.getZ() <= CradlePlan.Z1
                    && at.getY() >= CradlePlan.TERRACE - 1 && at.getY() <= CradlePlan.TERRACE + 20 && p.serverLevel().canSeeSky(p.blockPosition().above()))
                z = Zone.TERRACE;
            if (z == null || Ambience.hushed(p)) continue;
            Integer next = NEXT.get(p.getUUID());
            // Not at the moment of walking in; and a count left from another world is forgotten.
            if (next == null || next - now > 1200) {
                NEXT.put(p.getUUID(), now + 40 + p.getRandom().nextInt(80));
                continue;
            }
            if (now < next) continue;
            NEXT.put(p.getUUID(), now + play(p, d, z, at));
        }
    }

    /** One thing heard on this level; returns the ticks until the next. */
    private static int play(ServerPlayer p, CradleSite.Data d, Zone z, BlockPos at) {
        RandomSource r = p.getRandom();
        switch (z) {
            case TERRACE -> {
                BlockPos fall = d.origin().offset(FALL.rotate(d.rotation()));
                double dx = fall.getX() - p.getX(), dz = fall.getZ() - p.getZ(), far = Math.max(1, Math.hypot(dx, dz));
                int pick = r.nextInt(3);
                if (pick == 0 && far < FALL_HEARD)
                    // Far water: placed ten blocks off toward the dam.
                    send(p, SoundEvents.WATER_AMBIENT, p.getX() + dx / far * 10, p.getY(), p.getZ() + dz / far * 10, 0.3F, 0.7F);
                else if (pick == 1 && !p.serverLevel().isNight()) {
                    around(p, SoundEvents.PARROT_AMBIENT, 6, 4, 0.14F, 1.4F + r.nextFloat() * 0.4F);
                    if (r.nextBoolean()) later(p, 14, () -> around(p, SoundEvents.PARROT_AMBIENT, 9, 4, 0.1F, 1.6F));
                } else around(p, ModSounds.AMBIENT_WIND.get(), 3, 2, 0.25F, 0.85F + r.nextFloat() * 0.25F);
                return 160 + r.nextInt(240);
            }
            case WORKS -> {
                if (!turning(p.serverLevel(), d, at)) return 100;
                if (r.nextBoolean()) around(p, ModSounds.AMBIENT_HUM.get(), 4, -1, 0.14F, 0.75F);
                else around(p, SoundEvents.MINECART_RIDING, 6, -1, 0.1F, 0.6F + r.nextFloat() * 0.1F);
                return 120 + r.nextInt(160);
            }
            case HOT -> {
                if (r.nextInt(3) != 0) around(p, SoundEvents.BEACON_AMBIENT, 5, 0, 0.12F, 0.6F);
                else {
                    around(p, SoundEvents.PISTON_EXTEND, 7, -1, 0.1F, 0.5F);
                    later(p, 18, () -> around(p, SoundEvents.PISTON_CONTRACT, 7, -1, 0.1F, 0.5F));
                }
                return 120 + r.nextInt(200);
            }
            case REACTOR -> {
                around(p, SoundEvents.COPPER_STEP, 6, 2, 0.2F, 0.5F + r.nextFloat() * 0.2F);
                return 300 + r.nextInt(400);
            }
            case DEEP -> {
                if (r.nextInt(5) == 0) around(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 12, 3, 0.1F, 0.5F);
                else {
                    float pitch = 0.8F + r.nextFloat() * 0.3F;
                    around(p, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, 5, 3, 0.35F, pitch);
                    later(p, 7, () -> around(p, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, 9, 3, 0.2F, pitch));
                }
                return 80 + r.nextInt(200);
            }
        }
        return 200;
    }

    /** Whether the hall's trunk is turning, read off the belt beside the player. */
    private static boolean turning(ServerLevel level, CradleSite.Data d, BlockPos at) {
        BlockPos belt = d.origin().offset(new BlockPos(Math.max(10, Math.min(148, at.getX())), 68, 114).rotate(d.rotation()));
        if (level.getChunkSource().getChunkNow(belt.getX() >> 4, belt.getZ() >> 4) == null) return false;
        var be = level.getBlockEntity(belt);
        return be != null && be.saveWithoutMetadata(level.registryAccess()).getFloat("Speed") != 0;
    }

    private static void later(ServerPlayer p, int ticks, Runnable play) {
        LATER.add(new Later(p.server.getTickCount() + ticks, p, play));
    }

    private static void around(ServerPlayer p, SoundEvent sound, double away, double up, float volume, float pitch) {
        double a = p.getRandom().nextDouble() * Math.PI * 2;
        send(p, sound, p.getX() + Math.cos(a) * away, p.getY() + up, p.getZ() + Math.sin(a) * away, volume, pitch);
    }

    private static void send(ServerPlayer p, SoundEvent sound, double x, double y, double z, float volume, float pitch) {
        p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.AMBIENT, x, y, z, volume, pitch, p.getRandom().nextLong()));
    }
}
