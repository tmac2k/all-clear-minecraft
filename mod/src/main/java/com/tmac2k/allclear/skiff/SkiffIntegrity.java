package com.tmac2k.allclear.skiff;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.Anchors;
import com.tmac2k.allclear.worldgen.BuildPiece;
import com.tmac2k.allclear.worldgen.design.ScoutLander;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Puts the parked survey skiff right once, after the ground round it has finished generating (owner, Dec 6: on
 * one world it had blocks in the wrong place, wrong physics, and wouldn't fly).
 *
 * <p>The skiff is built as a set piece, chunk by chunk, but worldgen keeps writing after it:
 * <ul>
 *   <li>Snow and ice freeze on top of it: they come after structures in the same step.</li>
 *   <li>Trees in neighbouring chunks that generate later drop leaves into its box.</li>
 *   <li>Other structures can overlap the deck.</li>
 * </ul>
 * Anything left inside the glue box is glued to the craft. A full-weight block on a hull of 0.25-mass plates
 * moves the centre of mass and eats the lift. So once the box's chunks and every chunk next to them are fully
 * generated (nothing can reach in after that), the skiff is checked against its model and rebuilt if anything
 * is off. The same pass clears the air over the whole deck ({@link ScoutLander#clearAirspace}), so no stray crown or
 * trail flag stands over the survey flyer or the Kestrel either (owner, Dec 9).
 *
 * <p>Only for worlds made with this version (flagged at spawn creation): on an older save the player may have
 * changed their skiff on purpose. {@code /allclear skiff repair} does it by hand.
 */
public final class SkiffIntegrity {
    private SkiffIntegrity() {}

    /** Set when a world is made; the pass runs while it's set and {@link #DONE} isn't. */
    public static final String PENDING = "skiff_check_pending", DONE = "skiff_checked";

    public static void register(IEventBus bus) {
        bus.addListener(SkiffIntegrity::onTick);
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 40 != 0) return;
        ServerLevel level = event.getServer().overworld();
        AllClearState state = AllClearState.get(level);
        if (!state.has(PENDING) || state.has(DONE)) return;
        BuildPiece piece = piece(level, false);
        if (piece == null) {
            if (Anchors.get(level.getSeed(), Anchors.CRASH_SITE).isEmpty()) state.firstTime(DONE);   // no crash site on this world
            return;
        }
        var box = ScoutLander.airspace(piece.origin(), piece.rot());   // holds the glue box too
        int cx0 = SectionPos.blockToSectionCoord(box.minX()) - 1, cx1 = SectionPos.blockToSectionCoord(box.maxX()) + 1;
        int cz0 = SectionPos.blockToSectionCoord(box.minZ()) - 1, cz1 = SectionPos.blockToSectionCoord(box.maxZ()) + 1;
        for (int cx = cx0; cx <= cx1; cx++)
            for (int cz = cz0; cz <= cz1; cz++)
                if (level.getChunkSource().getChunkNow(cx, cz) == null) return;   // not all generated yet
        state.firstTime(DONE);
        int cleared = ScoutLander.clearAirspace(level, piece.origin(), piece.rot());
        if (cleared > 0) AllClear.LOGGER.info("[SKIFF] cleared {} blocks of trees and markers over the deck", cleared);
        if (!ScoutLander.parked(level, piece.origin(), piece.rot())) {
            AllClear.LOGGER.info("[SKIFF] integrity pass skipped: the skiff has already flown");
            return;
        }
        var before = ScoutLander.repair(level, piece.origin(), piece.rot());
        if (before.clean()) AllClear.LOGGER.info("[SKIFF] integrity pass: the skiff is as built ({})", before.summary());
        else AllClear.LOGGER.warn("[SKIFF] integrity pass repaired the skiff: {}; now {}", before.summary(),
                ScoutLander.check(level, piece.origin(), piece.rot()).summary());
    }

    /**
     * The skiff's piece on this world's crash site, or null. With {@code generate}, the crash site's chunk is
     * generated if it has to be. Without it, null until that chunk is loaded.
     */
    @Nullable
    public static BuildPiece piece(ServerLevel level, boolean generate) {
        var chunk = Anchors.get(level.getSeed(), Anchors.CRASH_SITE);
        Structure crash = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceKey.create(Registries.STRUCTURE, AllClear.id("crash_site")));
        if (chunk.isEmpty() || crash == null) return null;
        var c = generate ? level.getChunk(chunk.get().x, chunk.get().z) : level.getChunkSource().getChunkNow(chunk.get().x, chunk.get().z);
        if (c == null) return null;
        var start = c.getStartForStructure(crash);
        if (start == null || !start.isValid()) return null;
        return start.getPieces().stream().filter(p -> p instanceof BuildPiece b && b.design().equals("scout_lander"))
                .map(p -> (BuildPiece) p).findFirst().orElse(null);
    }
}
