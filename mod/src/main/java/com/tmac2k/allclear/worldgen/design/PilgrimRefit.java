package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.skiff.SkiffPilot;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Turning the Pilgrim wreck into a Create Aeronautics craft (docs/lander-flight-analysis.md).
 *
 * <p>The refit ({@link #refit}): every block of the hull, with its block entity, is lifted out of the wreck
 * and set down again with the four cars in line (the crash knocked them to different heights and kinked the
 * rear two sideways, {@link CrashSite#dy}, {@link CrashSite#zoff}). The torn port flank and the roof holes
 * are plated over, with a hatch and a ladder where the breach was; the earth packed round the hull is dug
 * out and the old splayed legs, ramp and wreckage cleared. Then the machines go in:
 * <ul>
 *   <li>Lattice Keels along the roof spine, above the centre of mass, so the lift holds her upright like a
 *       pendulum; enough of them to carry about {@link #KEEL_SHARE} of her weight;</li>
 *   <li>sixteen belly thrusters (fore and aft of the centre of mass) for the rest of the lift, four roof thrusters
 *       to push her down, eighteen main thrusters filling the two stern bells, two retros in the nose, and
 *       side thrusters at the nose and tail that turn her with the engines;</li>
 *   <li>a dash on the flight deck laid out like the skiff's, so {@link SkiffPilot} flies her from the same keys:
 *       the typewriter, four throttles to its right (port, lift, starboard, descent), the retro throttle behind
 *       it, the lattice throttle behind the starboard end, a seat and the Physics Assembler;</li>
 *   <li>four short landing legs, one Super Glue box round all of it.</li>
 * </ul>
 * Her links and keys use their own band ({@link #BAND}, {@link #MARK}), so a skiff flown nearby never answers
 * her throttles. Players' own blocks inside the hull move with it.
 *
 * <p>Local frame as in {@link CrashSite}: x along the ship, nose at +x; y up from the crash site's origin; z
 * across, port at -z. The refitted ship is drawn in the straight frame: sy up from the cabin car's keel, lz
 * across with no kink.
 */
public final class PilgrimRefit {
    /** The wreck's box in the crash site's frame: hull, engines, couplings, legs and their pads. */
    public static final int X0 = CrashSite.LEN0 - 4, X1 = CrashSite.LEN1 + 2, Y0 = 0, Y1 = CrashSite.BASE + 17, Z0 = -15, Z1 = 16;
    /** Where the calibration assembler stands: on the cabin deck, a step aft of where the player wakes. */
    public static final BlockPos CALIBRATION_ASSEMBLER = CrashSite.WAKE.offset(-2, 0, 0);

    /** Mass one powered Lattice Keel holds up: lift_strength in data/allclear/floating_materials/lattice.json. */
    public static final double KEEL_LIFT = 250;
    /**
     * Keel lift against her weight: just under 1. At or past neutral Sable's prevent_self_lift clamp holds her and
     * swallows the belly thrust too (Dec 10: 18 keels, full belly, not a block of climb); just under, the keels carry
     * nearly all of her and the belly thrusters lift the rest and climb.
     */
    public static final double KEEL_SHARE = 0.97;
    /** Lift of one levitite trim crystal (aeronautics:levitite): the refit tops the keels up to KEEL_SHARE with these. */
    public static final double TRIM_LIFT = 10;
    /**
     * Sable's weight for her against the block-by-block survey: 3590 assembled against 3660 surveyed (Dec 10, sixteen
     * belly thrusters, crater bed left behind). Better under than over: keel lift past her weight is clamped to neutral
     * and takes the belly thrust with it, while a shortfall the thrusters make up (a turpentine thruster lifts about 54).
     */
    public static final double MASS_FACTOR = 0.98;
    /** Sable puts her centre of mass this far ahead of the survey's: sx 4.30 measured against 4.20 surveyed (Dec 11, dressed, on the launch pad). Dec 10's -0.3, from before the dress, set the keels 0.4 aft of her centre and she flew nose-down. */
    public static final double COM_SHIFT = 0.1;
    /** Fewest keels a refit takes, whatever she weighs. */
    public static final int MIN_KEELS = 6;
    /** The first item of every frequency on her (links and keys): the skiff's is orange. */
    public static final String BAND = "minecraft:light_blue_dye";
    /** The second item her typewriter's keys are bound with, which tells {@link SkiffPilot} to fly her as the Pilgrim. */
    public static final String MARK = "minecraft:cyan_dye";
    /** The saved-state flag set once a world's Pilgrim has been refitted. */
    public static final String DONE = "pilgrim_refit";

    /** Her feet: the leg pads stand this many rows under the cabin keel (sy), on the old ground at local y 1. */
    static final int FEET = -3;
    /** The ship's glue box in the straight frame (sy, lz). */
    public static final int GX0 = CrashSite.LEN0 - 4, GX1 = CrashSite.LEN1 + 3,   // the prow reaches two past the hull (PilgrimDress.hood)
            GSY0 = FEET, GSY1 = 15, GZ0 = -9, GZ1 = 9;

    /** The dash on the flight deck (straight frame): typewriter facing aft, throttles in a row to its starboard side. */
    public static final int DASH_X = 19, DASH_SY = 5;
    public static final BlockPos TYPEWRITER = new BlockPos(DASH_X, DASH_SY, -2), SEAT = new BlockPos(DASH_X - 1, DASH_SY, 0),
            ASSEMBLER = new BlockPos(DASH_X - 1, DASH_SY, 1), KEEL_LEVER = new BlockPos(DASH_X - 1, DASH_SY, 2);
    /** The boarding hatch where the breach was, and its ladder outside. */
    static final int HATCH_X = 1, HATCH_LZ = -7;

    /** Throttle channels: the second item of each link's frequency. */
    public enum Channel {
        PORT("minecraft:red_dye"), LIFT("minecraft:white_dye"), STARBOARD("minecraft:green_dye"), DOWN("minecraft:blue_dye"),
        RETRO("minecraft:yellow_dye"), KEEL("minecraft:purple_dye");

        public final String dye;

        Channel(String dye) {
            this.dye = dye;
        }
    }

    /** One machine in the straight frame. {@code facing} is the way a thruster pushes, or the way a block faces. */
    public record Machine(Kind kind, int sx, int sy, int lz, Direction facing, Channel channel) {}

    public enum Kind { THRUSTER, RECEIVER, TRANSMITTER, LEVER, KEEL, TRIM, TYPEWRITER, SEAT, ASSEMBLER }

    private PilgrimRefit() {}

    // ---------------------------------------------------------------- frames

    /** The wreck's box in the world. */
    public static BoundingBox box(BlockPos origin, Rotation rot) {
        BlockPos a = origin.offset(new BlockPos(X0, Y0, Z0).rotate(rot)), c = origin.offset(new BlockPos(X1, Y1, Z1).rotate(rot));
        return BoundingBox.fromCorners(a, c);
    }

    /** The refitted ship's glue box in the world. */
    public static BoundingBox glueBox(BlockPos origin, Rotation rot) {
        BlockPos a = origin.offset(straight(GX0, GSY0, GZ0).rotate(rot)), c = origin.offset(straight(GX1, GSY1, GZ1).rotate(rot));
        return BoundingBox.fromCorners(a, c);
    }

    /** A straight-frame cell in the crash site's local frame. */
    static BlockPos straight(int sx, int sy, int lz) {
        return new BlockPos(sx, CrashSite.BASE + sy, lz);
    }

    /** A wreck cell (hull frame sy, crash-site sz) in the crash site's local frame. */
    static BlockPos wreck(int sx, int sy, int sz) {
        return new BlockPos(sx, CrashSite.y(sx, sy, sz), sz);
    }

    static BlockPos world(BlockPos origin, Rotation rot, BlockPos local) {
        return origin.offset(local.rotate(rot));
    }

    /** Inside the straightened hull. */
    static boolean in(int sx, int sy, int lz) {
        int hw = CrashSite.hwAt(sx, sy);
        return hw >= 0 && Math.abs(lz) <= hw;
    }

    static boolean shell(int sx, int sy, int lz) {
        if (!in(sx, sy, lz)) return false;
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++)
                    if (!in(sx + dx, sy + dy, lz + dz)) return true;
        return false;
    }

    /** The engine code ({@link CrashSite#engine}) of a straight-frame cell. */
    static int engine(int sx, int sy, int lz) {
        return CrashSite.engine(sx, sy, lz + CrashSite.zoff(sx));
    }

    /** Part of the ship: hull or engine. */
    static boolean ship(int sx, int sy, int lz) {
        return in(sx, sy, lz) || engine(sx, sy, lz) > 0;
    }

    /** Just outside the ship: a neighbour (of 26) is part of it. */
    static boolean near(int sx, int sy, int lz) {
        if (ship(sx, sy, lz)) return false;
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++)
                    if (ship(sx + dx, sy + dy, lz + dz)) return true;
        return false;
    }

    // ---------------------------------------------------------------- calibration (stage 0)

    /** Ground, not ship: what the crash left packed round the hull. */
    static boolean terrain(BlockState s) {
        if (!s.getFluidState().isEmpty()) return true;
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.LEAVES) || s.is(Blocks.COBBLED_DEEPSLATE) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.MOSSY_COBBLESTONE)
                || s.is(BlockTags.LOGS) || s.is(BlockTags.REPLACEABLE) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS)
                || s.is(BlockTags.SNOW) || s.is(Blocks.GRAVEL) || s.is(Blocks.MUD) || s.is(Blocks.PACKED_MUD) || s.is(Blocks.CLAY)
                || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.BAMBOO) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.MUDDY_MANGROVE_ROOTS) || s.is(Blocks.MANGROVE_ROOTS) || s.is(Blocks.POINTED_DRIPSTONE)
                || s.is(Blocks.VINE) || s.is(Blocks.GLOW_LICHEN) || s.is(Blocks.MUD_BRICKS) || s.is(Blocks.MUSHROOM_STEM)
                || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK);
    }

    /** What the crash strewed round the wreck: hull scraps, the old legs and pads, the ramp, smoke fires. */
    public static boolean wreckage(BlockState s) {
        String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
        return id.startsWith("allclear:hull_plate") || id.startsWith("allclear:torn_hull_plate") || s.is(Blocks.CHAIN) || s.is(Blocks.IRON_BARS)
                || s.is(Blocks.POLISHED_BLACKSTONE) || s.is(Blocks.POLISHED_BLACKSTONE_SLAB) || s.is(Blocks.POLISHED_BASALT)
                || s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.OCHRE_FROGLIGHT) || s.is(Blocks.CAMPFIRE) || s.is(Blocks.HAY_BLOCK)
                || s.is(Blocks.BLACKSTONE) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.MOSSY_COBBLESTONE) || s.is(Blocks.LIGHT);
    }

    /** Clears the terrain in the wreck's box. Returns the blocks cleared. */
    public static int strip(ServerLevel level, BlockPos origin, Rotation rot) {
        BoundingBox b = box(origin, rot);
        int cleared = 0;
        for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !terrain(s)) continue;
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            cleared++;
        }
        return cleared;
    }

    /** Non-air blocks in a box. */
    public static int blocks(ServerLevel level, BoundingBox b) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()))
            if (!level.getBlockState(p).isAir()) n++;
        return n;
    }

    /** Wraps the wreck's box, as it lies, in one Super Glue box with an assembler on the cabin deck. False without the pack's mods. */
    public static boolean glueAsIs(ServerLevel level, BlockPos origin, Rotation rot) {
        BlockState assembler = Builder.foreign("simulated:physics_assembler", "face=floor,facing=north");
        if (assembler == null) return false;
        Builder b = Builder.live(level, box(origin, rot).inflatedBy(2), origin, rot);
        b.glue(X0, Y0, Z0, X1, Y1, Z1);
        b.set(CALIBRATION_ASSEMBLER.getX(), CALIBRATION_ASSEMBLER.getY(), CALIBRATION_ASSEMBLER.getZ(), assembler);
        return true;
    }

    // ---------------------------------------------------------------- mass

    private static final TagKey<Block> SUPER_LIGHT = TagKey.create(Registries.BLOCK, ResourceLocation.parse("sable:super_light"));
    private static final TagKey<Block> HULL_DRESS = TagKey.create(Registries.BLOCK, ResourceLocation.parse("allclear:hull_dress"));
    private static final TagKey<Block> LIGHT = TagKey.create(Registries.BLOCK, ResourceLocation.parse("sable:light"));
    private static final TagKey<Block> HEAVY = TagKey.create(Registries.BLOCK, ResourceLocation.parse("sable:heavy"));
    private static final TagKey<Block> SUPER_HEAVY = TagKey.create(Registries.BLOCK, ResourceLocation.parse("sable:super_heavy"));

    /** Sable's mass for a block, near enough: its weight tags, and thin blocks at about nothing (the skiff's flight tests). */
    static double mass(BlockState s) {
        if (s.isAir() || !s.getFluidState().isEmpty() && s.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) return 0;
        Block b = s.getBlock();
        if (b instanceof IronBarsBlock || b instanceof ChainBlock || b instanceof TrapDoorBlock || b instanceof LadderBlock
                || b instanceof net.minecraft.world.level.block.CarpetBlock || b instanceof net.minecraft.world.level.block.LightningRodBlock
                || b instanceof net.minecraft.world.level.block.ButtonBlock || b instanceof net.minecraft.world.level.block.TorchBlock) return 0;
        if (s.is(HULL_DRESS)) return 0.03125;                                   // slopes, bevels, panels: physics_block_properties/hull_dress.json
        double m = s.is(SUPER_LIGHT) ? 0.25 : s.is(LIGHT) ? 0.5 : s.is(HEAVY) ? 2 : s.is(SUPER_HEAVY) ? 4 : 1;
        if (b instanceof SlabBlock && s.getValue(SlabBlock.TYPE) == SlabType.DOUBLE) m *= 2;
        return m;
    }

    /** Mass and centre along x (straight frame) of what the refit will lift, before its machines. */
    public record Survey(double mass, double comX, double comSy, int blocks, int keels) {}

    /** Weighs the hull as it stands in the wreck, players' blocks included. */
    public static Survey survey(ServerLevel level, BlockPos origin, Rotation rot) {
        double m = 0, mx = 0, my = 0;
        int n = 0;
        for (int sx = X0; sx <= X1; sx++)
            for (int sy = -1; sy <= 16; sy++)
                for (int lz = -12; lz <= 12; lz++) {
                    if (!ship(sx, sy, lz)) continue;
                    BlockState s = level.getBlockState(world(origin, rot, wreck(sx, sy, lz + CrashSite.zoff(sx))));
                    double w = mass(s);
                    if (w <= 0) continue;
                    m += w;
                    mx += w * sx;
                    my += w * sy;
                    n++;
                }
        // The machines, legs and plating the refit adds (about 120, spread along her, so at the hull's centre), and her
        // dress, which is not: the chin and the raked prow put it forward, and her centre with it. Leaving it out set the
        // keels aft of her real centre and she flew nose-heavy (Dec 11).
        double hullX = m > 0 ? mx / m : 0;
        double dress = PilgrimDress.mass(), spread = 120 + PilgrimDress.UNDERSIDE_MASS, outside = dress - PilgrimDress.UNDERSIDE_MASS;
        double comX = m > 0 ? (mx + PilgrimDress.momentX() + spread * hullX) / (m + outside + spread) : 0;
        double total = (m + 120 + dress) * MASS_FACTOR;
        int keels = Math.max(MIN_KEELS, (int) Math.floor(total * KEEL_SHARE / KEEL_LIFT));
        return new Survey(total, comX + COM_SHIFT, m > 0 ? my / m : 5, n, keels);
    }

    // ---------------------------------------------------------------- the refit

    record Saved(BlockState state, CompoundTag data) {}

    public record Result(boolean ok, String message, int moved, int keels, double mass, double comX) {}

    /** True once this world's Pilgrim has been refitted. */
    public static boolean refitted(ServerLevel level) {
        return com.tmac2k.allclear.world.AllClearState.get(level).has(DONE);
    }

    /**
     * Refits the Pilgrim at a crash site at {@code origin} turned {@code rot}. Without the pack's mods (Create,
     * Simulated, Create Propulsion, Aeronautics) the hull is still straightened, plated and given legs, with dark
     * plate for thrusters and no controls: so the dev environment's GameTests can check the shape. Returns what it did.
     */
    public static Result refit(ServerLevel level, BlockPos origin, Rotation rot) {
        Survey survey = survey(level, origin, rot);

        // 1. Lift every hull block out of the wreck, block entities and all.
        Map<BlockPos, Saved> hull = new HashMap<>();
        for (int sx = X0; sx <= X1; sx++)
            for (int sy = -1; sy <= 17; sy++)
                for (int lz = -12; lz <= 12; lz++) {
                    boolean part = ship(sx, sy, lz);
                    if (!part && !near(sx, sy, lz)) continue;
                    BlockPos at = world(origin, rot, wreck(sx, sy, lz + CrashSite.zoff(sx)));
                    BlockState s = level.getBlockState(at);
                    // Beside the hull, only what is fixed to it (running lights, antennas, players' fittings) goes with it:
                    // not the earth, nor the old legs and scraps.
                    if (!part && (s.isAir() || terrain(s) || wreckage(s))) continue;
                    // Under her floor nothing beside the hull is a fitting: it is the crater bed, and it would ride under her belly thrusters.
                    if (!part && sy < 0) continue;
                    BlockEntity be = level.getBlockEntity(at);
                    CompoundTag data = be == null ? null : be.saveWithFullMetadata(level.registryAccess());
                    hull.put(new BlockPos(sx, sy, lz), new Saved(s, data));
                }
        // 2. Clear the wreck's box: the old hull, its wreckage and the earth round it. Containers are emptied first
        //    (their contents are saved above), so nothing spills.
        BoundingBox wbox = box(origin, rot);
        Set<BlockPos> oldHull = new HashSet<>();
        for (BlockPos k : hull.keySet()) oldHull.add(world(origin, rot, wreck(k.getX(), k.getY(), k.getZ() + CrashSite.zoff(k.getX()))));
        for (BlockPos p : BlockPos.betweenClosed(wbox.minX(), wbox.minY() + 1, wbox.minZ(), wbox.maxX(), wbox.maxY(), wbox.maxZ())) {
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            if (!oldHull.contains(p) && !terrain(s) && !wreckage(s)) continue;
            clear(level, p);
        }
        // 2b. Her flight envelope: the crash buried her nose in the hillside and trees lean over her, and she can't
        //     rise through either (she stuck three blocks up, Dec 10). Earth, stone, plants and crash debris go from
        //     deck level up to well over her roof, two blocks round her glue box; anything built stays.
        BoundingBox gbox = glueBox(origin, rot);
        for (BlockPos p : BlockPos.betweenClosed(gbox.minX() - 2, gbox.minY(), gbox.minZ() - 2, gbox.maxX() + 2,
                Math.min(gbox.maxY() + 25, level.getMaxBuildHeight() - 1), gbox.maxZ() + 2)) {
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !(terrain(s) || wreckage(s))) continue;
            // Under deck level only inside her footprint: the earth she would carry, which chokes her belly thrusters.
            if (p.getY() < gbox.minY() + 3 && !gbox.isInside(p)) continue;
            clear(level, p);
        }
        // 2c. Her launch pad: the plough berm round the bow stands three or four blocks high a few blocks off her chin, and
        //     she caught it lifting off nose-heavy (Dec 11 play test). Round her, wider still ahead of the bow, the natural
        //     ground is levelled to the plane her feet stand on and burnt black, so nothing low is left to catch.
        int pad = launchPad(level, origin, rot);
        // 3. Set the hull down straight. Doors and double blocks go in as saved, so no half is lost.
        int moved = 0;
        for (var e : hull.entrySet()) {
            BlockPos k = e.getKey();
            Saved saved = e.getValue();
            if (saved.state().isAir()) continue;
            BlockPos at = world(origin, rot, straight(k.getX(), k.getY(), k.getZ()));
            BlockState state = repairOf(saved.state());
            level.setBlock(at, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (saved.data() != null && state.getBlock() == saved.state().getBlock()) {
                BlockEntity be = level.getBlockEntity(at);
                if (be != null) {
                    try {
                        be.loadWithComponents(saved.data(), level.registryAccess());
                        be.setChanged();
                    } catch (RuntimeException ex) {
                        AllClear.LOGGER.warn("[PILGRIM] could not restore the block entity at {}", at, ex);
                    }
                }
            }
            moved++;
        }
        Builder b = Builder.live(level, glueBox(origin, rot).inflatedBy(3), origin, rot);
        // 4. Plate the hull: every shell cell left open by the crash (the breach, the smoke holes) gets a plate.
        plate(b);
        // 4b. Her dress: chamfers, ledges, ribs, plates and vents on the outside (docs/pilgrim-detail-plan.md). Machines win any cell after.
        int dressed = PilgrimDress.dress(b);
        // 5. The machines, the dash, the legs, the hatch.
        List<Machine> machines = machines(survey);
        for (Machine m : machines) place(b, m);
        legs(b);
        dressed += PilgrimDress.underside(b, machines);              // shrouds and leg brackets, round what is now there
        hatch(b);
        // 5b. Her doorways: straightening the tilted wreck cell by cell leaves a door sunk into its deck here, a stair
        //     step or a hull plate against one there (Dec 10 play test). Sunk doors come up a block; the rest are cleared.
        clearDoorways(level, glueBox(origin, rot));
        // 6. The keels on, and the ground under the feet firm.
        for (Machine m : machines)
            if (m.kind() == Kind.LEVER && m.channel() == Channel.KEEL) setLever(level, world(origin, rot, straight(m.sx(), m.sy(), m.lz())), 15);
        for (int[] leg : LEGS)
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos under = world(origin, rot, straight(leg[0] + dx, FEET - 1, leg[1] + dz));
                    if (level.getBlockState(under).isAir()) level.setBlock(under, Blocks.COARSE_DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
        // 7. One glue box round all of it.
        b.glue(GX0, CrashSite.BASE + GSY0, GZ0, GX1, CrashSite.BASE + GSY1, GZ1);
        com.tmac2k.allclear.world.AllClearState.get(level).firstTime(DONE);
        int keels = (int) machines.stream().filter(m -> m.kind() == Kind.KEEL).count();
        machines.stream().filter(x -> x.kind() == Kind.KEEL).mapToInt(Machine::sx).average()
                .ifPresent(a -> AllClear.LOGGER.info("[PILGRIM] keel lift centred at sx {}", String.format(java.util.Locale.ROOT, "%.2f", a)));
        AllClear.LOGGER.info("[PILGRIM] refitted at {}: {} blocks moved, {} dress pieces, about {} mass, centre at x {}, {} keels, {} pad cells", origin,
                moved, dressed, Math.round(survey.mass()), String.format(java.util.Locale.ROOT, "%.1f", survey.comX()), keels, pad);
        return new Result(true, "refitted", moved, keels, survey.mass(), survey.comX());
    }

    // ---------------------------------------------------------------- setting a new Pilgrim down in her berth (/allclear pilgrim place)

    /**
     * What stands in the Pilgrim's berth (the wreck's box and the refitted ship's glue box together): hull blocks (the
     * wreck's or a parked ship's), flight machines (only a refitted ship has them), and whatever is neither ground,
     * wreckage nor ship, a few of those by name.
     */
    public record Berth(int hull, int machines, int other, List<String> sample) {}

    public static Berth surveyBerth(ServerLevel level, BlockPos origin, Rotation rot) {
        BoundingBox w = box(origin, rot), g = glueBox(origin, rot);
        int hull = 0, machines = 0, other = 0;
        List<String> sample = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(Math.min(w.minX(), g.minX()), Math.min(w.minY(), g.minY()), Math.min(w.minZ(), g.minZ()),
                Math.max(w.maxX(), g.maxX()), Math.max(w.maxY(), g.maxY()), Math.max(w.maxZ(), g.maxZ()))) {
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
            if (id.equals("simulated:physics_assembler") || id.equals("simulated:linked_typewriter") || id.equals("createpropulsion:thruster")
                    || id.equals("allclear:lattice_keel")) machines++;
            else if (id.startsWith("allclear:hull_p") || id.startsWith("allclear:torn_hull")) hull++;
            else if (!terrain(s) && !wreckage(s) && g.isInside(p)) {
                other++;
                String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
                if (sample.size() < 5 && !sample.contains(path)) sample.add(path);
            }
        }
        return new Berth(hull, machines, other, sample);
    }

    /** Fewest hull blocks in the berth that mean the wreck (or a ship) still lies there: loose scraps round the crater are far fewer. */
    public static final int WRECK_HULL = 400;

    /**
     * Sets a new Pilgrim down in an empty berth: the hull is built again as the crash left it (interior, lockers and all),
     * then refitted on the spot, which straightens, plates, dresses and equips her as a new world's refit would. With the
     * wreck still lying there, {@link #refit} alone does it. The caller checks the berth first ({@link #surveyBerth}).
     */
    public static Result place(ServerLevel level, BlockPos origin, Rotation rot) {
        new CrashSite().ship(Builder.live(level, box(origin, rot).inflatedBy(6), origin, rot));
        return refit(level, origin, rot);
    }

    /**
     * Puts the Pilgrim back as the crash left her, unrefitted, and forgets this world's refit, so Lattice Keels at her
     * console refit her again (the story's way, for testing it). An empty berth gets the wreck built again; a wreck
     * still lying there is left as it is. The caller checks the berth first ({@link #surveyBerth}): a refitted ship
     * parked in it is not touched here. True if the wreck was built again.
     */
    public static boolean reset(ServerLevel level, BlockPos origin, Rotation rot) {
        boolean build = surveyBerth(level, origin, rot).hull() < WRECK_HULL;
        if (build) new CrashSite().ship(Builder.live(level, box(origin, rot).inflatedBy(6), origin, rot));
        com.tmac2k.allclear.world.AllClearState.get(level).forgetOnce(DONE);
        AllClear.LOGGER.info("[PILGRIM] reset at {}: wreck {}, refit forgotten", origin, build ? "built again" : "kept");
        return build;
    }

    /** How far the launch pad reaches past her glue box: aft, ahead of the bow (over the plough berm), and to either side. */
    public static final int PAD_AFT = 6, PAD_AHEAD = 14, PAD_SIDE = 9;
    /** How far past the cleared pad its edge is feathered: cut hillsides ramp back up, and the burn thins out into the meadow. */
    public static final int PAD_FEATHER = 9;

    /**
     * Levels the natural ground round her to the plane her feet stand on and burns it, out past the plough berm ahead of
     * the bow. Only ground, rock, plants, trees and crash debris go: anything a player built stays. Her own footprint is
     * left to the envelope pass. The burn is the dark crater bed's mix (deepslate, cobbled deepslate, tuff, mud, char) in
     * patches, densest round her and thinning out raggedly past the cleared ground, where cut hillsides ramp back up, so
     * from above it reads as a scorch mark, not a rectangle. Returns the columns it touched.
     */
    static int launchPad(ServerLevel level, BlockPos origin, Rotation rot) {
        int x0 = GX0 - PAD_AFT, x1 = GX1 + PAD_AHEAD, z0 = GZ0 - PAD_SIDE, z1 = GZ1 + PAD_SIDE;
        int top = Math.min(GSY1 + 30, level.getMaxBuildHeight() - 1 - origin.getY() - CrashSite.BASE);
        int plane = FEET - 2, columns = 0;
        for (int sx = x0 - PAD_FEATHER; sx <= x1 + PAD_FEATHER; sx++)
            for (int lz = z0 - PAD_FEATHER; lz <= z1 + PAD_FEATHER; lz++) {
                if (sx >= GX0 && sx <= GX1 && lz >= GZ0 && lz <= GZ1) continue;   // her footprint
                BlockPos ground = world(origin, rot, straight(sx, plane, lz));
                long h = net.minecraft.util.Mth.getSeed(ground.getX(), 7, ground.getZ());
                double d = burnDistance(sx, lz, ground.getX(), ground.getZ(), x0, x1, z0, z1);
                boolean inside = sx >= x0 && sx <= x1 && lz >= z0 && lz <= z1;
                if (inside ? padColumn(level, origin, rot, sx, lz, top, d, h) : featherColumn(level, origin, rot, sx, lz, top, d, h,
                        Math.hypot(Math.max(0, Math.max(x0 - sx, sx - x1)), Math.max(0, Math.max(z0 - lz, lz - z1))))) columns++;
            }
        return columns;
    }

    /** A column of the cleared pad: everything natural above the plane goes, the plane is burnt, or meadow past the burn. */
    private static boolean padColumn(ServerLevel level, BlockPos origin, Rotation rot, int sx, int lz, int top, double d, long h) {
        int plane = FEET - 2;
        boolean cut = false;
        for (int sy = plane + 1; sy <= top; sy++) {
            BlockPos p = world(origin, rot, straight(sx, sy, lz));
            BlockState s = level.getBlockState(p);
            if (s.isAir() || !(natural(s) || wreckage(s))) continue;
            clear(level, p);
            cut = true;
        }
        BlockPos ground = world(origin, rot, straight(sx, plane, lz));
        BlockState g = level.getBlockState(ground);
        boolean hole = g.isAir() || g.canBeReplaced() || !g.getFluidState().isEmpty();
        if (!hole && !natural(g)) return cut;                          // someone's floor
        BlockState burnt = scorch(d, h, ground.getX(), ground.getZ());
        if (burnt != null) level.setBlock(ground, burnt, Block.UPDATE_CLIENTS);
        else if (hole || cut || !g.is(Blocks.GRASS_BLOCK) && g.is(BlockTags.DIRT)) level.setBlock(ground, s(Blocks.GRASS_BLOCK), Block.UPDATE_CLIENTS);
        // A dip under the plane is filled a few blocks down, so the crust isn't a lid over a hole.
        for (int k = 1; k <= 3 && hole; k++) {
            BlockPos under = ground.below(k);
            BlockState u = level.getBlockState(under);
            if (!(u.isAir() || u.canBeReplaced() || !u.getFluidState().isEmpty())) break;
            level.setBlock(under, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    /**
     * A column just past the pad ({@code dist} blocks out): ground standing higher than a ramp up from the plane is cut
     * down to it (not under a tree), so a cut hillside slopes instead of standing as a wall; then the burn's ragged edge.
     */
    private static boolean featherColumn(ServerLevel level, BlockPos origin, Rotation rot, int sx, int lz, int top, double d, long h, double dist) {
        int plane = FEET - 2;
        int surface = Integer.MIN_VALUE;
        boolean tree = false;
        for (int sy = top; sy >= plane - 4; sy--) {
            BlockState s = level.getBlockState(world(origin, rot, straight(sx, sy, lz)));
            if (s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES)) { tree = true; continue; }
            if (s.isAir() || s.canBeReplaced() || !s.getFluidState().isEmpty()) continue;
            if (!natural(s)) return false;                               // something built: leave the column be
            surface = sy;
            break;
        }
        if (surface == Integer.MIN_VALUE) return false;
        boolean touched = false;
        int ramp = plane + (int) Math.round(dist * 0.7 + noise(sx * 3, lz * 3, 7, 53) * 2);
        if (surface > ramp && !tree) {
            for (int sy = ramp + 1; sy <= Math.min(top, surface + 2); sy++) {
                BlockPos p = world(origin, rot, straight(sx, sy, lz));
                BlockState s = level.getBlockState(p);
                if (!s.isAir() && (natural(s) || wreckage(s))) clear(level, p);
            }
            BlockPos q = world(origin, rot, straight(sx, ramp, lz));
            if (level.getBlockState(q).is(BlockTags.DIRT)) level.setBlock(q, s(Blocks.GRASS_BLOCK), Block.UPDATE_CLIENTS);
            surface = ramp;
            touched = true;
        }
        BlockPos q = world(origin, rot, straight(sx, surface, lz));
        if (!level.getBlockState(q).is(BlockTags.DIRT)) return touched;   // only turf burns out here, not rock or sand
        BlockState burnt = scorch(d, h, q.getX(), q.getZ());
        if (burnt == null) return touched;
        level.setBlock(q, burnt, Block.UPDATE_CLIENTS);
        BlockPos above = q.above();
        BlockState plant = level.getBlockState(above);
        if (!plant.isAir() && plant.canBeReplaced() && plant.getFluidState().isEmpty()) clear(level, above);
        return true;
    }

    /**
     * How far out in the burn a column is: under 1 on the pad, past 1 beyond it. A rounded box over the pad, its edge
     * pushed in and out by broad noise and roughened by fine noise, so the scorch's outline wanders.
     */
    static double burnDistance(int sx, int lz, int wx, int wz, int x0, int x1, int z0, int z1) {
        double cx = (x0 + x1) / 2.0, cz = (z0 + z1) / 2.0, rx = (x1 - x0) / 2.0 + 2, rz = (z1 - z0) / 2.0 + 2;
        double ex = Math.abs(sx - cx) / rx, ez = Math.abs(lz - cz) / rz;
        double box = Math.cbrt(ex * ex * ex + ez * ez * ez);
        return box + (noise(wx, wz, 9, 41) - 0.5) * 0.45 + (noise(wx, wz, 3, 43) - 0.5) * 0.16;
    }

    /**
     * The burn at distance {@code d} (see {@link #burnDistance}), or null for unburnt ground. The heart is the crater
     * bed's dark mix in patches; toward the edge it breaks up into baked earth and grass, then into scattered patches.
     */
    @org.jetbrains.annotations.Nullable
    static BlockState scorch(double d, long h, int wx, int wz) {
        // Clumped, not speckled: mostly broad noise, a little per block.
        double r = noise(wx, wz, 2, 51) * 0.75 + ((h >>> 20) & 1023) / 1023.0 * 0.25;
        if (d < 0.75) return dark(h, wx, wz);
        if (d <= 1.0) {                                                 // the pad's outer band: char giving way to earth and grass
            double t = (d - 0.75) / 0.25;
            return r > t * 0.9 ? dark(h, wx, wz) : r > t * 0.9 - 0.3 ? earth(h) : null;
        }
        double p = Math.max(0, (1.45 - d) / 0.45);                      // the ragged rim, out into the meadow
        return r < p * 0.6 ? dark(h, wx, wz) : r < p * 0.8 ? earth(h) : null;
    }

    /** The crater bed's dark mix, in patches: deepslate, cobbled deepslate, tuff, mud, baked mud and black char. */
    static BlockState dark(long h, int wx, int wz) {
        double n = noise(wx, wz, 3, 45) + ((((h >>> 8) & 255) / 255.0) - 0.5) * 0.25;
        return s(n < 0.22 ? Blocks.MUD : n < 0.38 ? Blocks.COBBLED_DEEPSLATE : n < 0.58 ? Blocks.DEEPSLATE : n < 0.72 ? Blocks.TUFF
                : n < 0.84 ? Blocks.PACKED_MUD : n < 0.94 ? Blocks.BLACKSTONE : Blocks.COARSE_DIRT);
    }

    /** Baked earth where the burn thins out. */
    static BlockState earth(long h) {
        int k = (int) ((h >>> 4) & 99);
        return s(k < 45 ? Blocks.COARSE_DIRT : k < 65 ? Blocks.ROOTED_DIRT : k < 85 ? Blocks.PACKED_MUD : Blocks.TUFF);
    }

    /** Smooth value noise, 0..1, over world x and z at the given cell size. */
    static double noise(int wx, int wz, int cell, int salt) {
        int gx = Math.floorDiv(wx, cell), gz = Math.floorDiv(wz, cell);
        double fx = (wx - gx * (double) cell) / cell, fz = (wz - gz * (double) cell) / cell;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        double a = corner(gx, gz, salt), b = corner(gx + 1, gz, salt), c = corner(gx, gz + 1, salt), e = corner(gx + 1, gz + 1, salt);
        return net.minecraft.util.Mth.lerp(fz, net.minecraft.util.Mth.lerp(fx, a, b), net.minecraft.util.Mth.lerp(fx, c, e));
    }

    private static double corner(int gx, int gz, int salt) {
        return ((net.minecraft.util.Mth.getSeed(gx, salt, gz) >>> 16) & 1023) / 1023.0;
    }

    /**
     * Natural ground and growth, for the launch pad: {@link #terrain} without the cobbles, mud bricks and mushroom blocks a
     * player might have built with (the crater's rubble lies under her, inside the envelope pass).
     */
    public static boolean natural(BlockState s) {
        if (!s.getFluidState().isEmpty()) return true;
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.LEAVES)
                || s.is(BlockTags.LOGS) || s.is(BlockTags.REPLACEABLE) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS)
                || s.is(BlockTags.SNOW) || s.is(Blocks.GRAVEL) || s.is(Blocks.MUD) || s.is(Blocks.PACKED_MUD) || s.is(Blocks.CLAY)
                || s.is(Blocks.MOSS_CARPET) || s.is(Blocks.SUGAR_CANE) || s.is(Blocks.BAMBOO) || s.is(Blocks.SWEET_BERRY_BUSH)
                || s.is(Blocks.VINE) || s.is(Blocks.GLOW_LICHEN) || s.is(Blocks.POINTED_DRIPSTONE);
    }

    /** Clears a block without drops or spills. */
    static void clear(ServerLevel level, BlockPos p) {
        BlockEntity be = level.getBlockEntity(p);
        if (be instanceof Container c) c.clearContent();
        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
    }

    /** What a block becomes in the refit: torn plates mended, the smoke fires out. */
    static BlockState repairOf(BlockState s) {
        if (s.is(ModBlocks.TORN_HULL_PLATE.get())) return ModBlocks.HULL_PLATE.get().defaultBlockState();
        if (s.is(ModBlocks.TORN_HULL_PLATE_ORANGE.get())) return ModBlocks.HULL_PLATE_ORANGE.get().defaultBlockState();
        if (s.is(Blocks.CAMPFIRE) || s.is(Blocks.HAY_BLOCK) || s.is(Blocks.MAGMA_BLOCK)) return Blocks.AIR.defaultBlockState();
        return s;
    }

    static BlockState s(Block block) {
        return block.defaultBlockState();
    }

    /** Plates every open shell cell (the breach, the smoke holes) and clears the crushed starboard bell. */
    static void plate(Builder b) {
        for (int sx = GX0; sx <= GX1; sx++)
            for (int sy = 0; sy <= 15; sy++)
                for (int lz = -9; lz <= 9; lz++) {
                    int eng = engine(sx, sy, lz);
                    int bell = bellCell(sx, sy, lz);
                    if (bell > 0) {
                        b.set(sx, CrashSite.BASE + sy, lz, bell == 2 ? s(Blocks.AIR) : s(ModBlocks.HULL_PLATE_DARK.get()));
                        continue;
                    }
                    if (eng > 0 || !shell(sx, sy, lz)) continue;
                    BlockState here = b.get(sx, CrashSite.BASE + sy, lz);
                    if (!here.isAir()) continue;
                    b.set(sx, CrashSite.BASE + sy, lz, sy <= 1 ? s(ModBlocks.HULL_PLATE_DARK.get()) : s(ModBlocks.HULL_PLATE.get()));
                }
    }

    /** The two stern bells, rebuilt round and open (the crash crushed the starboard one): 1 casing, 2 open, 0 not a bell cell. */
    static int bellCell(int sx, int sy, int lz) {
        int len0 = CrashSite.LEN0;
        if (sx < len0 - 3 || sx > len0 - 2) return 0;
        for (int c : new int[]{-3, 3}) {
            int dz = Math.abs(lz - c), dv = Math.abs(sy - 4);
            if (dz <= 1 && dv <= 1) return 2;
            if (dz <= 2 && dv <= 2 && !(dz == 2 && dv == 2)) return 1;
        }
        return 0;
    }

    /** The legs: four short struts on wide pads (straight frame sx, lz). */
    static final int[][] LEGS = {{19, -5}, {19, 5}, {-20, -5}, {-20, 5}};

    static void legs(Builder b) {
        BlockState dark = s(ModBlocks.HULL_PLATE_DARK.get()), pad = s(ModBlocks.HULL_PLATE_DARK_SLAB.get());
        BlockState rod = Builder.foreign("create:piston_extension_pole", "facing=up");
        for (int[] leg : LEGS) {
            int sx = leg[0], lz = leg[1];
            b.set(sx, CrashSite.BASE - 1, lz, dark);
            b.set(sx, CrashSite.BASE - 2, lz, rod != null ? rod : dark);
            b.set(sx, CrashSite.BASE + FEET, lz, dark);
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if (dx != 0 || dz != 0) b.set(sx + dx, CrashSite.BASE + FEET, lz + dz, pad);
        }
    }

    /** A hull hatch where the breach was, and a ladder down the outside of the hull from it to the ground. */
    static void hatch(Builder b) {
        BlockState door = s(StoryItems.HULL_HATCH.get()).setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.OPEN, false);
        b.set(HATCH_X, CrashSite.BASE + 2, HATCH_LZ, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        b.set(HATCH_X, CrashSite.BASE + 3, HATCH_LZ, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        // The sill inside, and the hatch's frame either side.
        for (int sy = 2; sy <= 4; sy++)
            for (int dx : new int[]{-1, 1})
                b.set(HATCH_X + dx, CrashSite.BASE + sy, HATCH_LZ, s(ModBlocks.HULL_PLATE_DARK.get()));
        b.set(HATCH_X, CrashSite.BASE + 4, HATCH_LZ, s(ModBlocks.HULL_PLATE_DARK.get()));
        b.set(HATCH_X, CrashSite.BASE + 1, HATCH_LZ + 1, s(Blocks.POLISHED_DEEPSLATE));
        BlockState ladder = Builder.foreign("create:andesite_ladder", "facing=north");
        if (ladder == null) ladder = s(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.NORTH);
        for (int sy = FEET; sy <= 1; sy++) {
            b.set(HATCH_X, CrashSite.BASE + sy, HATCH_LZ, s(ModBlocks.HULL_PLATE_DARK.get()));
            b.set(HATCH_X, CrashSite.BASE + sy, HATCH_LZ - 1, ladder);
        }
    }

    // ---------------------------------------------------------------- the machines

    /** Every machine for a survey's mass and centre (straight frame). */
    public static List<Machine> machines(Survey survey) {
        List<Machine> m = new ArrayList<>();
        int c = (int) Math.round(survey.comX());
        // Belly lift: fore and aft pairs either side of the centre of mass, hung under the keel, nozzles down.
        for (int dx : new int[]{-21, -15, -9, -3, 3, 9, 15, 21})
            for (int lz : new int[]{-2, 2}) {
                int sx = clear(c + dx);
                m.add(new Machine(Kind.THRUSTER, sx, Math.min(-1, PilgrimDress.keelRow(sx)), lz, Direction.UP, Channel.LIFT));   // in the chin's bottom row under the bow
            }
        // Descent: on the roof over the centre of mass, nozzles up.
        for (int dx : new int[]{-3, 3})
            for (int lz : new int[]{-2, 2}) {
                int sx = clear(c + dx);
                m.add(new Machine(Kind.THRUSTER, sx, CrashSite.roofTop(sx) + 1, lz, Direction.DOWN, Channel.DOWN));
            }
        // Main engines: the throat of each stern bell filled with thrusters, three by three.
        int len0 = CrashSite.LEN0;
        for (int bell : new int[]{-3, 3})
            for (int sy = 3; sy <= 5; sy++)
                for (int lz = bell - 1; lz <= bell + 1; lz++)
                    m.add(new Machine(Kind.THRUSTER, len0 - 1, sy, lz, Direction.EAST, bell < 0 ? Channel.PORT : Channel.STARBOARD));
        // Retros: low in the nose, under the slit, nozzles forward.
        for (int lz : new int[]{-2, 2}) m.add(new Machine(Kind.THRUSTER, CrashSite.LEN1 - 1, 5, lz, Direction.WEST, Channel.RETRO));
        // Turning: side thrusters at the nose and tail on the engine channels, so the starboard engine running
        // harder also pushes the nose to port and the tail to starboard.
        for (int sx : new int[]{30, 31}) {
            int hw = CrashSite.hwAt(sx, 8);
            m.add(new Machine(Kind.THRUSTER, sx, 8, hw, Direction.NORTH, Channel.STARBOARD));
            m.add(new Machine(Kind.THRUSTER, sx, 8, -hw, Direction.SOUTH, Channel.PORT));
        }
        for (int sx : new int[]{-25, -26}) {
            int hw = CrashSite.hwAt(sx, 6);
            m.add(new Machine(Kind.THRUSTER, sx, 6, -hw, Direction.SOUTH, Channel.STARBOARD));
            m.add(new Machine(Kind.THRUSTER, sx, 6, hw, Direction.NORTH, Channel.PORT));
        }
        // A receiver for every thruster, on the side it pushes toward (inside the hull), facing away from it.
        int thrusters = m.size();
        for (int i = 0; i < thrusters; i++) {
            Machine t = m.get(i);
            m.add(new Machine(Kind.RECEIVER, t.sx() + t.facing().getStepX(), t.sy() + t.facing().getStepY(), t.lz() + t.facing().getStepZ(),
                    t.facing(), t.channel()));
        }
        // The keels: along the roof spine centred on the centre of mass, then rows either side; each with a receiver under it.
        // The keels: along the roof spine, each placed on whichever side keeps their lift centred on her centre of
        // mass (an off-centre keel row tips her onto one leg: Dec 10), each with a receiver under it.
        int want = survey.keels(), placed = 0;
        double target = survey.comX(), sum = 0;
        List<int[]> spots = new ArrayList<>();
        for (int lz : new int[]{0, -1, 1, -2, 2})
            for (int sx = -26; sx <= 24; sx++) {
                if (CrashSite.seam(sx)) continue;
                int top = CrashSite.roofTop(sx);
                if (!shell(sx, top, lz) || !in(sx, top - 1, lz) || shell(sx, top - 1, lz)) continue;
                if (taken(m, sx, top, lz) || taken(m, sx, top - 1, lz) || taken(m, sx, top + 1, lz)) continue;
                spots.add(new int[]{sx, lz, top});
            }
        while (placed < want && !spots.isEmpty()) {
            int[] best = null;
            double bestScore = Double.MAX_VALUE;
            for (int[] s : spots) {
                double score = Math.abs((sum + s[0]) / (placed + 1) - target) * 100 + Math.abs(s[0] - target) + Math.abs(s[1]) * 4;
                if (score < bestScore) { bestScore = score; best = s; }
            }
            spots.remove(best);
            m.add(new Machine(Kind.KEEL, best[0], best[2], best[1], Direction.UP, Channel.KEEL));
            m.add(new Machine(Kind.RECEIVER, best[0], best[2] - 1, best[1], Direction.DOWN, Channel.KEEL));
            sum += best[0];
            placed++;
        }
        // Levitite trim crystals beside the keels make up the last of her weight the keel count can't hit (one keel is 6% of her).
        int trim = Math.max(0, (int) Math.round((survey.mass() * KEEL_SHARE - placed * KEEL_LIFT) / TRIM_LIFT)), trimmed = 0;
        for (int lz : new int[]{-3, 3}) {
            for (int k = 0; trimmed < trim && k < 40; k++) {
                int sx = c + (k % 2 == 0 ? k / 2 : -(k / 2 + 1));
                if (sx < -26 || sx > 24 || CrashSite.seam(sx)) continue;
                int top = CrashSite.roofTop(sx);
                if (!shell(sx, top, lz) || taken(m, sx, top, lz) || taken(m, sx, top + 1, lz)) continue;
                m.add(new Machine(Kind.TRIM, sx, top, lz, Direction.UP, null));
                trimmed++;
            }
        }
        // The dash, laid out like the skiff's so SkiffPilot finds the throttles from the typewriter.
        Channel[] row = {Channel.PORT, Channel.LIFT, Channel.STARBOARD, Channel.DOWN};
        m.add(new Machine(Kind.TYPEWRITER, TYPEWRITER.getX(), TYPEWRITER.getY(), TYPEWRITER.getZ(), Direction.WEST, null));
        for (int k = 0; k < 4; k++) {
            int lz = TYPEWRITER.getZ() + 1 + k;
            m.add(new Machine(Kind.LEVER, DASH_X, DASH_SY, lz, Direction.EAST, row[k]));
            m.add(new Machine(Kind.TRANSMITTER, DASH_X + 1, DASH_SY - 1, lz, Direction.EAST, row[k]));
        }
        m.add(new Machine(Kind.LEVER, DASH_X - 1, DASH_SY, TYPEWRITER.getZ(), Direction.EAST, Channel.RETRO));
        m.add(new Machine(Kind.TRANSMITTER, DASH_X - 2, DASH_SY - 1, TYPEWRITER.getZ(), Direction.WEST, Channel.RETRO));
        m.add(new Machine(Kind.LEVER, KEEL_LEVER.getX(), KEEL_LEVER.getY(), KEEL_LEVER.getZ(), Direction.EAST, Channel.KEEL));
        m.add(new Machine(Kind.TRANSMITTER, KEEL_LEVER.getX() - 1, KEEL_LEVER.getY() - 1, KEEL_LEVER.getZ(), Direction.WEST, Channel.KEEL));
        m.add(new Machine(Kind.SEAT, SEAT.getX(), SEAT.getY(), SEAT.getZ(), Direction.EAST, null));
        m.add(new Machine(Kind.ASSEMBLER, ASSEMBLER.getX(), ASSEMBLER.getY(), ASSEMBLER.getZ(), Direction.EAST, null));
        return m;
    }

    /** A column for a thruster: off the couplings. */
    private static int clear(int sx) {
        return CrashSite.seam(sx) ? sx + 1 : sx;
    }

    private static boolean taken(List<Machine> m, int sx, int sy, int lz) {
        for (Machine x : m) if (x.sx() == sx && x.sy() == sy && x.lz() == lz) return true;
        return false;
    }

    private static CompoundTag item(String id) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putInt("count", 1);
        return tag;
    }

    /** Turpentine in each thruster: a full tank, as the skiff's. */
    static final int FUEL = ScoutLander.FUEL;

    static void place(Builder b, Machine m) {
        int x = m.sx(), y = CrashSite.BASE + m.sy(), z = m.lz();
        String f = m.facing().getName();
        switch (m.kind()) {
            case THRUSTER -> {
                BlockState thruster = Builder.foreign("createpropulsion:thruster", "facing=" + f);
                b.set(x, y, z, thruster != null ? thruster : s(ModBlocks.HULL_PLATE_DARK.get()));
                if (thruster == null) return;
                b.data(x, y, z, tag -> {
                    CompoundTag fuel = new CompoundTag();
                    fuel.putString("id", "createpropulsion:turpentine");
                    fuel.putInt("amount", FUEL);
                    tag.put("FuelTankSync", fuel);
                    tag.putString("DyeId", "light_blue");
                });
            }
            case RECEIVER, TRANSMITTER -> {
                BlockState link = Builder.foreign("create:redstone_link", "facing=" + f + ",receiver=" + (m.kind() == Kind.RECEIVER));
                if (link == null) return;
                b.set(x, y, z, link);
                b.data(x, y, z, tag -> {
                    tag.put("FrequencyFirst", item(BAND));
                    tag.put("FrequencyLast", item(m.channel().dye));
                    tag.putBoolean("Transmitter", m.kind() == Kind.TRANSMITTER);
                });
            }
            case LEVER -> setIf(b, x, y, z, Builder.foreign("simulated:throttle_lever", "face=floor,facing=" + f));
            case KEEL -> b.set(x, y, z, s(ModBlocks.LATTICE_KEEL.get()).setValue(com.tmac2k.allclear.block.LatticeKeelBlock.POWERED, true));
            case TRIM -> {
                BlockState lev = Builder.foreign("aeronautics:levitite", "");
                if (lev != null) b.set(x, y, z, lev);
            }
            case TYPEWRITER -> {
                BlockState tw = Builder.foreign("simulated:linked_typewriter", "facing=" + f);
                if (tw == null) return;
                b.set(x, y, z, tw);
                b.data(x, y, z, tag -> {
                    ListTag keys = new ListTag();
                    for (int glfwKey : SkiffPilot.KEYS) {
                        CompoundTag key = new CompoundTag();
                        key.put("FirstItem", item(BAND));
                        key.put("SecondItem", item(MARK));
                        key.putInt("GLFWKey", glfwKey);
                        keys.add(key);
                    }
                    tag.put("Keys", keys);
                });
            }
            case SEAT -> {
                BlockState seat = Builder.foreign("create:light_blue_seat", null);
                b.set(x, y, z, seat != null ? seat : s(ModBlocks.CRASH_SEAT.get()));
            }
            case ASSEMBLER -> setIf(b, x, y, z, Builder.foreign("simulated:physics_assembler", "face=floor,facing=" + f));
        }
    }

    private static void setIf(Builder b, int x, int y, int z, @org.jetbrains.annotations.Nullable BlockState state) {
        if (state != null) b.set(x, y, z, state);
    }

    /** Sets a throttle lever's signal (Simulated's block entity, by reflection). */
    static void setLever(ServerLevel level, BlockPos at, int signal) {
        BlockEntity be = level.getBlockEntity(at);
        if (be == null) return;
        try {
            be.getClass().getMethod("setSignal", int.class).invoke(be, signal);
        } catch (ReflectiveOperationException | RuntimeException e) {
            AllClear.LOGGER.warn("[PILGRIM] could not set the throttle at {}", at, e);
        }
    }

    /** The refitted ship's assembler in the world. */
    public static BlockPos assemblerAt(BlockPos origin, Rotation rot) {
        return world(origin, rot, straight(ASSEMBLER.getX(), ASSEMBLER.getY(), ASSEMBLER.getZ()));
    }

    /** The refitted ship's typewriter in the world (while parked). */
    public static BlockPos typewriterAt(BlockPos origin, Rotation rot) {
        return world(origin, rot, straight(TYPEWRITER.getX(), TYPEWRITER.getY(), TYPEWRITER.getZ()));
    }

    /** A throttle lever of the parked ship in the world, by channel. */
    public static BlockPos leverAt(BlockPos origin, Rotation rot, Channel channel) {
        return switch (channel) {
            case PORT, LIFT, STARBOARD, DOWN -> world(origin, rot, straight(DASH_X, DASH_SY, TYPEWRITER.getZ() + 1 + channel.ordinal()));
            case RETRO -> world(origin, rot, straight(DASH_X - 1, DASH_SY, TYPEWRITER.getZ()));
            case KEEL -> world(origin, rot, straight(KEEL_LEVER.getX(), KEEL_LEVER.getY(), KEEL_LEVER.getZ()));
        };
    }

    /** The calibration assembler in the world. */
    public static BlockPos calibrationAssemblerAt(BlockPos origin, Rotation rot) {
        return world(origin, rot, CALIBRATION_ASSEMBLER);
    }

    /**
     * After she lifts off as a body: what the assembler left behind in her old glue box (lightning rods, the hidden
     * light blocks, loose light strips) goes, or she meets it climbing (Dec 10: two mast rods held her 3 blocks up).
     * Only those kinds, and only once her assembler has gone from its parked spot, so a player's later builds at the
     * crash site are never touched. Returns how many went.
     */
    public static int sweepLeftovers(ServerLevel level, BlockPos origin, Rotation rot) {
        if (BuiltInRegistries.BLOCK.getKey(level.getBlockState(assemblerAt(origin, rot)).getBlock()).toString().equals("simulated:physics_assembler")) return 0;
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(glueBox(origin, rot).minX(), glueBox(origin, rot).minY(), glueBox(origin, rot).minZ(),
                glueBox(origin, rot).maxX(), glueBox(origin, rot).maxY(), glueBox(origin, rot).maxZ())) {
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            if (!(s.is(Blocks.LIGHT) || s.is(Blocks.LIGHTNING_ROD) || BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().startsWith("light_strip"))) continue;
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            n++;
        }
        if (n > 0) AllClear.LOGGER.info("[PILGRIM] swept {} blocks the assembler left at the crash site", n);
        return n;
    }

    /** Frees every door in her glue box: a door sunk into its deck rises a block, then whatever solid stands against either face of either half goes (never ladders or other doors). */
    static void clearDoorways(ServerLevel level, BoundingBox box) {
        List<BlockPos> doors = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            BlockState s = level.getBlockState(q);
            if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) doors.add(q.immutable());
        }
        for (BlockPos q : doors) {
            BlockState lower = level.getBlockState(q), upper = level.getBlockState(q.above());
            Direction f = lower.getValue(DoorBlock.FACING);
            BlockPos a = q.relative(f), c = q.relative(f.getOpposite());
            if (blocks(level, a) && blocks(level, c) && !blocks(level, a.above()) && !blocks(level, c.above()) && !blocks(level, a.above(2)) && !blocks(level, c.above(2))
                    && !(level.getBlockState(q.above(2)).getBlock() instanceof DoorBlock)) {   // the frame header over it becomes its top half
                BlockState floor = level.getBlockState(a);
                int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;   // no shape updates: a half alone for a moment pops off
                level.setBlock(q.above(2), upper, quiet);
                level.setBlock(q.above(), lower, quiet);
                level.setBlock(q, floor, quiet);
                q = q.above();
            }
            for (Direction side : new Direction[]{f, f.getOpposite()})
                for (int up = 0; up <= 1; up++) {
                    BlockPos p = q.relative(side).above(up);
                    if (blocks(level, p)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
        }
    }

    private static boolean blocks(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof LadderBlock) return false;
        return !s.getCollisionShape(level, p).isEmpty();
    }
}
