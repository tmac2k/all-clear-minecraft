package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.cradle.rooms.Plant;
import com.tmac2k.allclear.test.CradleViews;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * {@code plant}: the real rooms with the real plant in them. One pull of the lever runs it on the cupful; then a player's fuel, at
 * nearly full burn, until a pellet lies in the chamber; then a pipe is broken, and it has to stop by itself unhurt.
 * {@code plant-turned}: the same, turned. {@code plant-views}: pictures only.
 */
public final class CradlePlantCheck implements CradleLab.Check {
    static void add(Map<String, Supplier<CradleLab.Check>> to) {
        to.put("plant", () -> new CradlePlantCheck(Rotation.NONE, false));
        to.put("plant-turned", () -> new CradlePlantCheck(Rotation.CLOCKWISE_90, false));
        to.put("plant-turned-back", () -> new CradlePlantCheck(Rotation.COUNTERCLOCKWISE_90, false));
        to.put("plant-views", () -> new CradlePlantCheck(Rotation.NONE, true));
    }

    private static final String[] ROOMS = {"P2", "H1", "H2", "H3", "H4", "H5", "H6", "H8", "T10"};
    private static final double HARD = 50;

    private final Rotation site;
    private final boolean look;
    private CradleLab lab;
    private BlockPos origin;
    private double water, heat;
    private int pellet = -1, broken;
    private long flow, before;
    private String gentle = "";

    private CradlePlantCheck(Rotation site, boolean look) {
        this.site = site;
        this.look = look;
    }

    private BlockPos at(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(site)); }

    private BlockPos at(BlockPos p) { return at(p.getX(), p.getY(), p.getZ()); }

    @Override
    public void start(CradleLab lab) {
        this.lab = lab;
        origin = lab.at.atY(0);
        BlockPos a = at(4, 0, 68).subtract(lab.at), b = at(122, 0, 182).subtract(lab.at);
        lab.hold(Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ()));
    }

    private Builder in(BoundingBox box) { return Builder.live(lab.level, box, origin, site); }

    private void draw() {
        for (String s : CradleControls.allOn(lab.level, "")) CradleControls.turn(lab.level, s, false, BlockPos.ZERO, null);
        int lo = lab.level.getMinBuildHeight(), hi = lab.level.getMaxBuildHeight() - 1;
        BoundingBox all = BoundingBox.fromCorners(at(5, 0, 70).atY(lo), at(120, 0, 180).atY(hi));
        for (int cx = all.minX() >> 4; cx <= all.maxX() >> 4; cx++) for (int cz = all.minZ() >> 4; cz <= all.maxZ() >> 4; cz++)
            for (String room : ROOMS) CradleRooms.room(in(new BoundingBox(cx << 4, lo, cz << 4, (cx << 4) + 15, hi, (cz << 4) + 15)), room);
        for (String room : ROOMS) for (var w : CradleRooms.SPECS.get(room).whole) w.draw().accept(in(all));
        for (var w : com.tmac2k.allclear.cradle.rooms.Joins.wholes()) if (w.id().equals("X1b:sun_riser")) w.draw().accept(in(all));
        for (var w : Plant.wholes()) w.draw().accept(in(all));
    }

    private Object reactor() { return CradlePlant.whole(lab.level, at(Plant.REACTOR)); }

    private Object turbine() { return CradlePlant.whole(lab.level, at(Plant.TURBINE)); }

    private long energy(BlockPos p) {
        var e = lab.level.getCapability(Capabilities.EnergyStorage.BLOCK, at(p), null);
        return e == null ? -1 : e.getEnergyStored();
    }

    private int pellets() {
        var be = lab.level.getBlockEntity(at(Plant.CHAMBER));
        return be != null && be.saveWithoutMetadata(lab.level.registryAccess()).toString().contains("pellet_polonium") ? 1 : 0;
    }

    private String tag(BlockPos p) {
        var be = lab.level.getBlockEntity(at(p));
        return be == null ? "nothing" : be.saveWithoutMetadata(lab.level.registryAccess()).toString();
    }

    private String why() {
        return "; chamber " + tag(Plant.CHAMBER) + "; barrel " + tag(Plant.BARREL) + "; activator " + tag(Plant.ACTIVATORS.getFirst())
                + "; riser foot " + tag(new BlockPos(75, 21, 94)) + "; polonium pipe " + tag(new BlockPos(76, 101, 81));
    }

    @Override
    public String tick(CradleLab lab, int t) throws Exception {
        lab.level.setDayTime(6000);
        if (t == 1) {
            lab.level.setWeatherParameters(1_000_000, 0, false, false);
            draw();
        }
        if (t == 250 && look) CradleControls.turn(lab.level, CradlePlant.START, true, BlockPos.ZERO, null);
        if (t == 300 && look) {
            CradleLab.say("NOTE over an activator: " + lab.level.getBlockState(at(73, 103, 81)) + "; machines " + lab.level.getBlockState(at(74, 21, 102)));
            return views();
        }
        if (t < 300) return null;
        if (t == 300) {
            if (reactor() == null || turbine() == null) return "FAIL did not form: reactor " + (reactor() != null) + ", turbine " + (turbine() != null);
            if (!CradlePlant.fill(lab.level, origin, site, CradlePlant.CUPFUL)) return "FAIL would not fill";
            CradlePlant.lever(lab.level, origin, site, at(Plant.REACTOR), true, null);
            return null;
        }
        Object m = reactor(), tb = turbine();
        if (m == null || tb == null) return "FAIL it came apart at " + t + ": reactor " + (m != null) + ", turbine " + (tb != null);
        heat = Math.max(heat, CradlePlant.heat(m));
        flow = Math.max(flow, (long) CradlePlant.get(tb, "clientFlow"));
        if (t == 500) water = CradlePlant.cold(m);
        if (t == 900) {
            // A player's own centrifuge at machine 5, with fuel made in it: it has to find its way.
            var p = at(Plant.CENTRIFUGE);
            lab.level.setBlock(p, com.tmac2k.allclear.cradle.kit.Kit.state("mekanism:isotopic_centrifuge[facing=south]").rotate(lab.level, p, site), 3);
            var be = lab.level.getBlockEntity(p);
            be.applyComponentsFromItemStack(CradleLab.item("mekanism:isotopic_centrifuge", 1));
            var tag = be.saveWithoutMetadata(lab.level.registryAccess());
            var tank = new net.minecraft.nbt.CompoundTag();
            var held = new net.minecraft.nbt.CompoundTag();
            held.putString("id", "mekanism:fissile_fuel");
            held.putLong("amount", 5_000);
            tank.put("stored", held);
            tank.putByte("tank", (byte) 1);
            var all = new net.minecraft.nbt.ListTag();
            all.add(tank);
            tag.put("chemical_tanks", all);
            be.loadWithComponents(tag, lab.level.registryAccess());
            before = CradlePlant.stored(CradlePlant.get(m, "fuelTank"));
        }
        if (t == 1400 && CradlePlant.stored(CradlePlant.get(m, "fuelTank")) < before + 4_000)
            return "FAIL fuel from the Fuel Works does not arrive: " + before + " then " + CradlePlant.stored(CradlePlant.get(m, "fuelTank")) + "; " + tag(Plant.CENTRIFUGE);
        String stop = t % 5 == 0 ? CradlePlant.mind(lab.level, origin, site) : null;
        double hurt = (double) CradlePlant.get(m, "reactorDamage");
        if (hurt > 0) return "FAIL it was hurt: " + hurt + " at " + t;
        if (broken == 0 && stop != null) return "FAIL it stopped itself for " + stop + " at " + t + ", " + CradlePlant.heat(m) + " K, water " + CradlePlant.cold(m) + why();
        if (t == 1500) {
            gentle = String.format("gently: %.1f mB a tick, %d steam through the turbine, %.0f K, water %.3f then %.3f, bank %d, fuel left %d",
                    (double) CradlePlant.get(m, "lastBurnRate"), (long) CradlePlant.get(tb, "clientFlow"), heat, water, CradlePlant.cold(m), energy(new BlockPos(97, 21, 130)), CradlePlant.stored(CradlePlant.get(m, "fuelTank")));
            if ((long) CradlePlant.get(tb, "clientFlow") <= 0) return "FAIL the turbine stands still; " + gentle;
            if (CradlePlant.cold(m) < water - 0.05) return "FAIL the water does not come back; " + gentle;
            heat = 0;
            if (!net.neoforged.fml.ModList.get().isLoaded("functionalstorage") && lab.level.getBlockEntity(at(74, 22, 102)) instanceof net.minecraft.world.Container hopper) hopper.setItem(0, CradleLab.item("mekanism:dust_fluorite", 8));
            CradlePlant.fuel(lab.level, m, 30_000);
            CradlePlant.call(m, "setRateLimit", double.class, HARD);
        }
        if (t > 1500 && broken == 0 && t % 20 == 0) {
            if (pellets() > 0 && pellet < 0) pellet = t;
            if (pellet > 0 && t >= pellet + 200) {
                broken = t;
                gentle += String.format("; a pellet %d ticks into a hard run, %.0f K, %d steam, power at the bank %d, spent waste in the barrel %b, cable at the matrix %b", pellet - 1500, heat, flow, energy(new BlockPos(97, 21, 130)), tag(Plant.BARREL).contains("spent_nuclear_waste"), energy(new BlockPos(112, 20, 133)) >= 0);
                if (!tag(Plant.BARREL).contains("spent_nuclear_waste")) return "FAIL the chamber keeps its waste; " + gentle + why();
                // Somebody takes out a length of the water's way back.
                CradlePlant.fuel(lab.level, m, 200_000);
                lab.level.setBlock(at(64, 22, 155), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            } else if (t > 9_000) return "FAIL no pellet; " + gentle + why();
        }
        if (broken > 0 && stop != null) {
            String s = gentle + "; pipe broken: stopped itself for \"" + stop + "\" after " + (t - broken) + " ticks, " + String.format("%.0f K", CradlePlant.heat(m)) + ", unhurt";
            return "PASS " + s;
        }
        if (broken > 0 && t > broken + 20_000) return "FAIL it ran on with a broken pipe; water " + CradlePlant.cold(m);
        return null;
    }

    private static CradleViews.Eye eye(String name, BlockPos from, BlockPos to) { return new CradleViews.Eye(name, from, to); }

    private String views() throws Exception {
        var dir = java.nio.file.Path.of("views");
        CradleViews.eyes(lab.level, "plant-h3", at(19, 9, 135), at(63, 43, 179), List.of(
                eye("bridge", at(23, 14, 157), at(41, 19, 157)), eye("door", at(23, 20, 138), at(41, 19, 157)), eye("east", at(60, 24, 176), at(45, 20, 157)), eye("north", at(45, 24, 137), at(43, 19, 157))), dir);
        CradleViews.eyes(lab.level, "plant-h4", at(65, 18, 120), at(93, 40, 152), List.of(
                eye("door", at(79, 20, 121), at(79, 28, 140)), eye("west", at(70, 20, 133), at(74, 24, 145)), eye("walk", at(89, 20, 124), at(79, 26, 137)), eye("gallery", at(68, 29, 147), at(79, 29, 136))), dir);
        CradleViews.eyes(lab.level, "plant-h6", at(51, 18, 91), at(77, 30, 110), List.of(
                eye("door", at(64, 20, 108), at(68, 22, 95)), eye("chamber", at(68, 20, 102), at(74, 22, 102)), eye("riser", at(68, 20, 101), at(75, 23, 93))), dir);
        CradleViews.eyes(lab.level, "plant-t10", at(64, 98, 70), at(94, 110, 90), List.of(
                eye("steps", at(73, 101, 89), at(79, 102, 78)), eye("air", at(70, 111, 92), at(79, 101, 80)), eye("court", at(79, 102, 75), at(79, 102, 84))), dir);
        CradleViews.eyes(lab.level, "plant-h5", at(9, 18, 91), at(49, 30, 110), List.of(eye("fuel", at(36, 20, 101), at(36, 23, 94))), dir);
        CradleViews.eyes(lab.level, "plant-p2", at(8, 18, 111), at(119, 27, 119), List.of(eye("waste", at(53, 20, 116), at(60, 24, 114))), dir);
        return "NOTE drawn";
    }
}
