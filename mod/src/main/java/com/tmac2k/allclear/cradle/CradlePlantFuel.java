package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.rooms.Plant;
import com.tmac2k.allclear.test.CradleViews;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * {@code fuel-line}: a player sets the four missing machines on their places in the Fuel Works, and nothing else. The uranium and
 * fluorite that lie in the two drawers have to come out at the reactor as one pellet's fuel. {@code fuel-line-turned}: the same, turned.
 */
public final class CradlePlantFuel implements CradleLab.Check {
    static void add(Map<String, Supplier<CradleLab.Check>> to) {
        to.put("fuel-line", () -> new CradlePlantFuel(Rotation.NONE));
        to.put("fuel-line-turned", () -> new CradlePlantFuel(Rotation.CLOCKWISE_90));
    }

    private static final String[] MACHINES = {"chemical_oxidizer", "chemical_dissolution_chamber", "chemical_infuser", "isotopic_centrifuge"};
    private static final int[] AT = {17, 23, 29, 35};
    private final Rotation site;
    private CradleLab lab;
    private BlockPos origin;
    private int first = -1;
    private long before;

    private CradlePlantFuel(Rotation site) { this.site = site; }

    private BlockPos at(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(site)); }

    private String tag(int x, int y, int z) {
        var be = lab.level.getBlockEntity(at(x, y, z));
        return "; " + lab.level.getBlockState(at(x, y, z)) + " " + (be == null ? "" : be.saveWithoutMetadata(lab.level.registryAccess()).toString());
    }

    private String state() {
        StringBuilder s = new StringBuilder();
        for (int x : new int[]{12, 15, 17, 18, 20, 22, 23, 25, 29, 30, 33, 35}) s.append(tag(x, 21, 95).replaceAll("component_config:\\{[^}]*\\},?", ""));
        return s + tag(12, 20, 95);
    }

    @Override
    public void start(CradleLab lab) {
        this.lab = lab;
        origin = lab.at.atY(0);
        BlockPos a = at(4, 0, 80).subtract(lab.at), b = at(122, 0, 182).subtract(lab.at);
        lab.hold(Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ()));
    }

    @Override
    public String tick(CradleLab lab, int t) throws Exception {
        if (t == 1) {
            int lo = lab.level.getMinBuildHeight(), hi = lab.level.getMaxBuildHeight() - 1;
            var all = BoundingBox.fromCorners(at(5, 0, 82).atY(lo), at(120, 0, 180).atY(hi));
            var b = Builder.live(lab.level, all, origin, site);
            for (String r : new String[]{"H5", "H6"}) CradleRooms.room(b, r);
            for (var w : Plant.wholes()) w.draw().accept(b);
            return null;
        }
        if (t < 200) return null;
        Object m = CradlePlant.whole(lab.level, at(37, 15, 153));
        if (t == 200) {
            if (m == null || CradlePlant.whole(lab.level, at(76, 20, 133)) == null) return "FAIL no reactor or no turbine";
            if (!CradlePlant.fill(lab.level, origin, site, CradlePlant.CUPFUL)) return "FAIL would not fill";
            CradlePlant.call(m, "setActive", boolean.class, true);
        }
        // Ten seconds of the real reactor fill the turbine's store; then it is off, and the line lives on that.
        if (t == 400) {
            CradlePlant.call(m, "setActive", boolean.class, false);
            before = CradlePlant.stored(CradlePlant.get(m, "fuelTank"));
            for (int i = 0; i < 4; i++) {
                var p = at(AT[i], 21, 95);
                if (!lab.level.getBlockState(p).isAir()) return "FAIL something stands on step " + (i + 2) + ": " + lab.level.getBlockState(p);
                lab.level.setBlock(p, com.tmac2k.allclear.cradle.kit.Kit.state("mekanism:" + MACHINES[i] + "[facing=south]").rotate(lab.level, p, site), 3);
                lab.level.getBlockEntity(p).applyComponentsFromItemStack(CradleLab.item("mekanism:" + MACHINES[i], 1));
            }
            // Without the drawers' mod, what would lie in them goes straight into the hoppers.
            if (!net.neoforged.fml.ModList.get().isLoaded("functionalstorage")) {
                ((net.minecraft.world.Container) lab.level.getBlockEntity(at(12, 22, 95))).setItem(0, CradleLab.item("mekanism:ingot_uranium", 10));
                ((net.minecraft.world.Container) lab.level.getBlockEntity(at(23, 22, 95))).setItem(0, CradleLab.item("mekanism:fluorite_gem", 5));
            }
            return null;
        }
        if (t < 400) return null;
        long fuel = CradlePlant.stored(CradlePlant.get(m, "fuelTank")) - before;
        if (fuel > 0 && first < 0) first = t - 400;
        if (fuel >= 9_500) {
            CradleViews.eyes(lab.level, "fuel", at(9, 16, 91), at(49, 30, 110), List.of(new CradleViews.Eye("door", at(29, 20, 108), at(26, 22, 94)), new CradleViews.Eye("west", at(14, 20, 101), at(21, 22, 94)),
                    new CradleViews.Eye("east", at(38, 20, 102), at(30, 22, 94))), java.nio.file.Path.of("views"));
            return "PASS four machines set down: first fuel after " + first + " ticks, " + fuel + " mB after " + (t - 400);
        }
        if (t == 1_400) CradleLab.say("NOTE after a minute: " + state());
        return t > 2_500 && first < 0 || t > 14_000 ? "FAIL only " + fuel + " mB of fuel" + state() : null;
    }
}
