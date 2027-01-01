package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.block.LabCaseBlock;
import com.tmac2k.allclear.cradle.rooms.Plant;
import com.tmac2k.allclear.test.CradleViews;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * What a player is given back. {@code crate}: the sealed container comes down full. {@code gate-lamps}: the gate is lit while the
 * reactor runs. {@code refuel}: an empty reactor says so once, waits with its rods up, and burns the next fuel by itself.
 */
final class CradleRoomGifts implements CradleLab.Check {
    static void add(Map<String, Supplier<CradleLab.Check>> to) {
        for (String s : new String[]{"crate", "gate-lamps", "refuel"}) to.put(s, () -> new CradleRoomGifts(s));
    }

    private final String what;
    private CradleLab lab;
    private BlockPos origin;
    private int from = -1, said = -1;

    private CradleRoomGifts(String what) { this.what = what; }

    private BlockPos at(int x, int y, int z) { return origin.offset(x, y, z); }

    @Override
    public void start(CradleLab lab) {
        this.lab = lab;
        origin = lab.at.atY(0);
        if (what.equals("refuel")) lab.hold(20, 130, 122, 182);
        else lab.hold(-10, 99, 47, 132);
    }

    private void draw(int x0, int z0, int x1, int z1, java.util.function.Consumer<Builder> how) {
        how.accept(Builder.live(lab.level, BoundingBox.fromCorners(at(x0, lab.level.getMinBuildHeight(), z0), at(x1, lab.level.getMaxBuildHeight() - 1, z1)), origin, Rotation.NONE));
    }

    @Override
    public String tick(CradleLab lab, int t) throws Exception {
        return switch (what) {
            case "crate" -> crate(t);
            case "gate-lamps" -> lamps(t);
            default -> refuel(t);
        };
    }

    private void look(String name, BlockPos a, BlockPos b, CradleViews.Eye... eyes) throws java.io.IOException { CradleViews.eyes(lab.level, name, a, b, java.util.List.of(eyes), java.nio.file.Path.of("views")); }

    private String crate(int t) throws java.io.IOException {
        BlockPos p = at(13, 70, 118);
        if (t == 1) {
            CradleRooms.SPECS.get("P1").then.forEach(CradleControls::hears);                  // as the site does when the game starts
            CradleControls.turn(lab.level, "P1:crane", false, BlockPos.ZERO, null);
            draw(0, 100, 47, 131, b -> CradleRooms.room(b, "P1"));
            return lab.level.getBlockState(p).isAir() ? null : "FAIL something is under the crane: " + lab.level.getBlockState(p);
        }
        if (t == 20) CradleControls.turn(lab.level, "P1:crane", true, at(11, 71, 119), null);
        if (t < 40) return null;
        if (!(lab.level.getBlockEntity(p) instanceof LabCaseBlock.Case c)) return "FAIL no case: " + lab.level.getBlockState(p);
        look("crate", at(0, 66, 100), at(46, 84, 130), new CradleViews.Eye("crane", at(18, 71, 122), at(12, 72, 117)), new CradleViews.Eye("map", at(13, 71, 117), at(11, 72, 121)), new CradleViews.Eye("west", at(22, 72, 116), at(6, 72, 116)));
        StringBuilder in = new StringBuilder();
        int n = 0;
        for (int i = 0; i < 9; i++) if (!c.getItem(i).isEmpty()) {
            n++;
            in.append(' ').append(c.getItem(i));
        }
        // From the front, with the floor to stand on, as a player has to reach it.
        boolean open = lab.level.getBlockState(p.south()).getCollisionShape(lab.level, p.south()).isEmpty();
        return (n == 9 && open ? "PASS" : "FAIL") + " front open " + open + ":" + in;
    }

    private String lamps(int t) throws java.io.IOException {
        if (t == 1) draw(-10, 100, 20, 130, b -> CradleRooms.room(b, "T9"));
        int lit = 0;
        for (int z : new int[]{111, 114, 116, 118, 121}) if (lab.level.getBlockState(at(1, 108, z)).getLightEmission(lab.level, at(1, 108, z)) > 10) lit++;
        if (t == 20 && lit != 0) return "FAIL lit before the reactor runs: " + lit;
        // The lever's own answer needs the plant; here only the lamps.
        if (t == 20) CradleControls.turn(lab.level, CradlePlant.START, true, BlockPos.ZERO, null);
        if (t == 40 && lit != 5) return "FAIL only " + lit + " of 5 lit";
        if (t == 40) look("gate", at(-9, 96, 100), at(20, 116, 130), new CradleViews.Eye("road", at(-8, 102, 116), at(4, 105, 116)), new CradleViews.Eye("signs", at(8, 102, 115), at(5, 102, 112)), new CradleViews.Eye("back", at(12, 102, 117), at(2, 106, 115)));
        if (t == 40) CradleControls.turn(lab.level, CradlePlant.START, false, BlockPos.ZERO, null);
        return t < 60 ? null : lit == 0 ? "PASS dark, lit, dark" : "FAIL stays lit: " + lit;
    }

    private String refuel(int t) throws Exception {
        if (t == 1) draw(20, 90, 120, 180, b -> Plant.wholes().forEach(w -> { if (!w.id().equals("X3:works")) w.draw().accept(b); }));
        if (t < 300) return null;
        Object m = CradlePlant.whole(lab.level, at(37, 15, 153));
        if (m == null) return "FAIL no reactor";
        if (t == 300) {
            if (!CradlePlant.fill(lab.level, origin, Rotation.NONE, 200)) return "FAIL would not fill";
            CradlePlant.lever(lab.level, origin, Rotation.NONE, at(36, 16, 159), true, null);
        }
        String stop = t % 5 == 0 ? CradlePlant.mind(lab.level, origin, Rotation.NONE) : null;
        if (stop != null) return "FAIL it stopped for " + stop;
        if (said < 0 && CradlePlant.empty(lab.level)) said = t;
        if (said < 0) return t > 1_200 ? "FAIL never said it is empty; fuel " + CradlePlant.stored(CradlePlant.get(m, "fuelTank")) : null;
        if (from < 0 && t == said + 60) {
            from = t;
            CradlePlant.fuel(lab.level, m, 4_000);
        }
        if (from < 0 || t < from + 40) return null;
        double burn = (double) CradlePlant.get(m, "lastBurnRate");
        return (burn > 0 ? "PASS" : "FAIL") + " said empty " + (said - 300) + " ticks after the lever, with 100 ticks of fuel; burning by itself again: " + burn;
    }
}
