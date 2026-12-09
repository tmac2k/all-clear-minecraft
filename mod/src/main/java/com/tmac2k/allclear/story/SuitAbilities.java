package com.tmac2k.allclear.story;

import com.tmac2k.allclear.entity.RestlessEntity;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * D7: one story ability per full suit set, by its weakest piece; a higher set has the lower ones.
 * <ul>
 *   <li><b>Cradle</b>: quiet hands (your digging makes half the noise) and ore sense (underground, a soft chime at
 *   the nearest Cradlite, Vigilite or diamond ore within 16 blocks, every 3 s).</li>
 *   <li><b>Vigil</b>: the lens in the visor (sneaking shows the Restless through walls) and hush (a Restless that
 *   lands a hit can't call its pack for 10 s).</li>
 *   <li><b>Sovereign</b>: misread (STEWARD's watchers take 3 s longer, and a squad member holds fire for 2 s on
 *   first sight), only once the perimeter is down and never in STEWARD's fights.</li>
 * </ul>
 * Cradle and Vigil act only on the Restless and ore; Sovereign starts after the perimeter: none weakens the gate.
 */
public final class SuitAbilities {
    public static final String HUSHED = "allclear_hushed_until", PARITY = "allclear_quiet_parity";
    public static final int ORE_RANGE = 16, ORE_PERIOD = 60, HUSH_TICKS = 200, MISREAD_TICKS = 60, HOLD_FIRE = 40;

    private SuitAbilities() {}

    public static void register(IEventBus bus) {
        bus.addListener(SuitAbilities::onDamage);
    }

    public static int tier(Player p) { return SuitGates.suitTier(p); }

    /** Cradle: every other block broken makes no noise. True when this one should be heard. */
    public static boolean quietHands(ServerPlayer p) {
        if (tier(p) < SuitGates.CRADLE) return true;
        var d = p.getPersistentData();
        boolean heard = d.getBoolean(PARITY);
        d.putBoolean(PARITY, !heard);
        if (Story.award(p, "ability_cradle")) Thoughts.think(p, "ability_cradle");
        return heard;
    }

    static final Set<ResourceLocation> ORES = Set.of(ResourceLocation.parse("allclear:cradlite_ore"), ResourceLocation.parse("allclear:vigilite_ore"),
            ResourceLocation.parse("minecraft:diamond_ore"), ResourceLocation.parse("minecraft:deepslate_diamond_ore"));

    static boolean target(BlockState s) {
        return ORES.contains(BuiltInRegistries.BLOCK.getKey(s.getBlock()));
    }

    /** Cradle, underground: the nearest target ore within {@link #ORE_RANGE}, chimed at the ore. Every 3 s, from the player tick. */
    static void oreSense(ServerPlayer p, ServerLevel level) {
        if (p.tickCount % ORE_PERIOD != 0 || p.getY() >= 0 || tier(p) < SuitGates.CRADLE) return;
        if (p.isShiftKeyDown() && p.getMainHandItem().is(com.tmac2k.allclear.registry.StoryItems.MULTITOOL.get())) return;
        BlockPos ore = nearestOre(level, p.blockPosition(), ORE_RANGE);
        if (ore == null) return;
        level.playSound(null, ore, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 1.6F);
    }

    /** The nearest target ore within {@code range} (a cube, then by distance); sections without one are skipped by palette. */
    @Nullable
    public static BlockPos nearestOre(ServerLevel level, BlockPos at, int range) {
        BlockPos best = null;
        double bestD = (double) range * range + 1;
        int minS = SectionPos.blockToSectionCoord(at.getY() - range), maxS = SectionPos.blockToSectionCoord(at.getY() + range);
        for (int cx = SectionPos.blockToSectionCoord(at.getX() - range); cx <= SectionPos.blockToSectionCoord(at.getX() + range); cx++)
            for (int cz = SectionPos.blockToSectionCoord(at.getZ() - range); cz <= SectionPos.blockToSectionCoord(at.getZ() + range); cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (int sy = minS; sy <= maxS; sy++) {
                    int idx = level.getSectionIndexFromSectionY(sy);
                    if (idx < 0 || idx >= chunk.getSectionsCount()) continue;
                    LevelChunkSection sec = chunk.getSection(idx);
                    if (sec.hasOnlyAir() || !sec.maybeHas(SuitAbilities::target)) continue;
                    for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                        if (!target(sec.getBlockState(x, y, z))) continue;
                        BlockPos p = new BlockPos(cx * 16 + x, sy * 16 + y, cz * 16 + z);
                        double d = p.distSqr(at);
                        if (d < bestD && Math.abs(p.getX() - at.getX()) <= range && Math.abs(p.getY() - at.getY()) <= range && Math.abs(p.getZ() - at.getZ()) <= range) {
                            bestD = d;
                            best = p;
                        }
                    }
                }
            }
        return best != null && bestD <= (double) range * range ? best : null;
    }

    /** Vigil: sneaking is as good as holding the lens. */
    public static boolean visorLens(Player p) {
        return p.isShiftKeyDown() && tier(p) >= SuitGates.VIGIL;
    }

    /** Vigil: a Restless that just hit you can't call its pack. */
    public static boolean hushed(RestlessEntity r) {
        return r.getPersistentData().getLong(HUSHED) > r.level().getGameTime();
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getSource().getEntity() instanceof RestlessEntity r && tier(p) >= SuitGates.VIGIL) {
            r.getPersistentData().putLong(HUSHED, r.level().getGameTime() + HUSH_TICKS);
            if (Story.award(p, "ability_vigil")) Thoughts.think(p, "ability_vigil");
        }
    }

    /** Sovereign: STEWARD's figures misread you, but only once the perimeter is down and outside its fights. */
    public static boolean misread(Player p) {
        if (!(p instanceof ServerPlayer sp) || tier(p) < SuitGates.SOVEREIGN) return false;
        ServerLevel ow = sp.server.overworld();
        if (FacilityDefenses.cutCount(ow) < FacilityDefenses.RELAYS) return false;
        if (Endings.defending(sp) || StewardFight.active(sp) || Monolith.near(sp.serverLevel(), sp.blockPosition()) != null) return false;
        if (Story.award(sp, "ability_sovereign")) Thoughts.think(sp, "ability_sovereign");
        return true;
    }
}
