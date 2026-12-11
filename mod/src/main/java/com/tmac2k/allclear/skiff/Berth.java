package com.tmac2k.allclear.skiff;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * Whether a craft's berth (the skiff's pad, the Pilgrim's crater) is free of flying craft, for the commands that set a
 * new one down there ({@code /allclear skiff place}, {@code /allclear pilgrim place}). An assembled craft's blocks live
 * in a Sable plot far away, so a block scan of the berth reads air under a ship standing right on it: its physics body's
 * bounds in the world are what tell.
 */
public final class Berth {
    private Berth() {}

    /** A craft hovering this far above the berth still counts as in the way: it has to come down somewhere. */
    private static final int HEADROOM = 24;

    /**
     * The physics bodies whose bounds reach into {@code box} grown by {@code margin}, each as a line for the player
     * ("a craft of mass 224 at 120, 71, -340"). Empty when the berth is clear or the pack has no physics; null when
     * the bodies couldn't be read (then nothing should be built).
     */
    @Nullable
    public static List<String> bodiesIn(ServerLevel level, BoundingBox box, int margin) {
        List<String> found = new ArrayList<>();
        try {
            Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
        } catch (ClassNotFoundException e) {
            return found;                                                       // no Sable: nothing flies
        }
        try {
            for (Object sub : SkiffPilot.subLevels(level)) {
                Object b = SkiffPilot.call(sub, "boundingBox");
                double x0 = num(b, "minX"), y0 = num(b, "minY"), z0 = num(b, "minZ"), x1 = num(b, "maxX"), y1 = num(b, "maxY"), z1 = num(b, "maxZ");
                if (x1 < box.minX() - margin || x0 > box.maxX() + 1 + margin) continue;
                if (y1 < box.minY() - margin || y0 > box.maxY() + 1 + margin + HEADROOM) continue;
                if (z1 < box.minZ() - margin || z0 > box.maxZ() + 1 + margin) continue;
                double mass = ((Number) SkiffPilot.call(SkiffPilot.call(sub, "getMassTracker"), "getMass")).doubleValue();
                found.add(String.format(Locale.ROOT, "a craft of mass %.0f at %.0f, %.0f, %.0f", mass, (x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
        return found;
    }

    private static double num(Object box, String method) throws ReflectiveOperationException {
        return ((Number) SkiffPilot.call(box, method)).doubleValue();
    }
}
