package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.block.LightStripBlock;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import com.tmac2k.allclear.worldgen.design.ScoutModel.Cell;
import com.tmac2k.allclear.worldgen.design.ScoutModel.Channel;
import com.tmac2k.allclear.worldgen.design.ScoutModel.Pos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.tmac2k.allclear.skiff.SkiffPilot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * L1b: the Pilgrim's survey skiff, parked on an old concrete landing deck off the wreck's port bow.
 *
 * <p>The skiff is a working Create Aeronautics craft ({@link ScoutModel} explains how it flies). It is
 * generated as ordinary blocks standing on the deck, wrapped in one Super Glue box, with a Physics
 * Assembler on the cockpit floor: pulling its lever turns the skiff into a physics body and leaves the
 * deck behind. Its seven thrusters hold {@link #FUEL} mB of turpentine each, over an hour at full throttle.
 *
 * <p>Local frame: the deck is centred on the origin, {@link #DECK} blocks above the meadow; the skiff's
 * nose points to +x and its hatch is on the -z side, where the stair comes up. Outside the full pack
 * (no Create) the machines fall back to hull blocks, so the dev environment still shows the shape.
 */
public class ScoutLander implements Design {
    /** The deck's block layer (local y); the skiff's feet stand on the layer above. */
    public static final int DECK = 3;
    /** Local y of the skiff's y = 0. */
    public static final int CRAFT_Y = DECK + 1;
    /** Half-size of the deck: about five times the area of the first 23 x 17 deck (owner, Dec 4), room for the survey flyer aft of the skiff. */
    public static final int HX = 25, HZ = 18;
    /** How far beyond the deck trees are cut back. */
    public static final int CLEAR = 6;
    /**
     * Turpentine in each thruster's own tank: a full one. The pack raises the tank from Create Propulsion's
     * 1000 mB to this (fuelTankCapacityMb in pack/config/createpropulsion-common.toml; keep the two equal,
     * a thruster trims anything over its capacity). Full throttle burns 20 mB a second.
     */
    public static final int FUEL = 100_000;
    /** Where the piece's bounding box reaches (local), for the layout. */
    public static final int MIN_X = -HX - CLEAR, MIN_Y = -12, MIN_Z = -HZ - 9, MAX_X = HX + CLEAR, MAX_Y = CRAFT_Y + 23, MAX_Z = HZ + CLEAR;
    /** The physics assembler (local), for tests. */
    public static final BlockPos ASSEMBLER = new BlockPos(4, CRAFT_Y + 3, 2);

    @Override
    public void build(Builder b) {
        deck(b);
        stair(b);
        overgrowth(b);
        boarding(b);
        flyerPad(b);
        kestrel(b);
        skiff(b);
        checklist(b);
    }

    static BlockState s(Block block) {
        return block.defaultBlockState();
    }

    // ---------------------------------------------------------------- the deck

    /** Whether the deck has a slab at this column: a rectangle with clipped corners, one corner broken away. */
    static boolean onDeck(Builder b, int x, int z) {
        if (Math.abs(x) > HX || Math.abs(z) > HZ) return false;
        if (Math.abs(x) + Math.abs(z) > HX + HZ - 6) return false;                    // clipped corners
        double broken = Math.hypot(x - HX, z - HZ);                                    // the starboard bow corner fell in
        return broken > 9.5 + (CrashSite.smooth(b, x, z, 3, 41) - 0.5) * 5;
    }

    static boolean rim(Builder b, int x, int z) {
        return onDeck(b, x, z) && !(onDeck(b, x + 1, z) && onDeck(b, x - 1, z) && onDeck(b, x, z + 1) && onDeck(b, x, z - 1));
    }

    private void deck(Builder b) {
        BlockState concrete = s(Blocks.LIGHT_GRAY_CONCRETE), curb = s(Blocks.STONE_BRICKS);
        for (int x = -HX - CLEAR; x <= HX + CLEAR; x++)
            for (int z = -HZ - CLEAR; z <= HZ + CLEAR; z++) {
                if (!b.columnInChunk(x, z)) continue;
                // No trees over or against the pad: a crown cut flat by the deck reads as a bug, and leaves
                // inside the skiff's glue box would fly off with it.
                for (int y = DECK - 6; y <= DECK + 26; y++) {
                    BlockState here = b.get(x, y, z);
                    if (here.is(BlockTags.LEAVES) || here.is(BlockTags.LOGS) || here.is(Blocks.VINE)) b.set(x, y, z, s(Blocks.AIR));
                }
                if (Math.abs(x) > HX + 2 || Math.abs(z) > HZ + 2) continue;
                b.clearAbove(x, DECK + 1, z, 22);
                if (!onDeck(b, x, z)) continue;
                boolean rim = rim(b, x, z);
                // One base block; weathered patches of smooth stone, never a third tone (it reads as camouflage).
                boolean patch = CrashSite.smooth(b, x, z, 4, 42) > 0.72;
                b.set(x, DECK, z, rim ? curb : patch ? s(Blocks.SMOOTH_STONE) : concrete);
                // The old marking: a faded yellow ring, mostly worn away, hidden under the skiff amidships.
                double r = Math.hypot(x, z * 1.0);
                if (!rim && r > 6.6 && r < 7.6 && b.chance(x, DECK, z, 43, 0.7)) b.set(x, DECK, z, s(Blocks.YELLOW_TERRACOTTA));
                // An edge beam under the rim, so the deck has some depth.
                if (rim) b.set(x, DECK - 1, z, curb);
            }
        // Fifteen square columns down to the ground, those under the broken corner snapped short.
        for (int cx : new int[]{-20, -10, 0, 10, 20})
            for (int cz : new int[]{-13, 0, 13})
                for (int dx = 0; dx <= 1; dx++)
                    for (int dz = 0; dz <= 1; dz++) {
                        int x = cx + dx - (cx > 0 ? 1 : 0), z = cz + dz - (cz > 0 ? 1 : 0);
                        if (!b.columnInChunk(x, z)) continue;
                        boolean under = onDeck(b, x, z);
                        for (int y = under ? DECK - 1 : DECK - 3; y > DECK - 14; y--) {
                            BlockState here = b.get(x, y, z);
                            if (!here.isAir() && !here.canBeReplaced() && here.getFluidState().isEmpty()) break;
                            b.set(x, y, z, curb);
                        }
                        if (!under) b.set(x, DECK - 2, z, s(Blocks.IRON_BARS));            // rebar out of the stump
                    }
    }

    /** A concrete stair up the port side, aft of the hatch: three wide, down until it meets the ground. */
    private void stair(Builder b) {
        BlockState step = s(Blocks.STONE_BRICK_STAIRS).setValue(StairBlock.FACING, Direction.SOUTH);
        for (int k = 1; k <= 8; k++) {
            int z = -HZ - k, y = DECK - k + 1;
            for (int x = -6; x <= -4; x++) {
                if (!b.columnInChunk(x, z)) continue;
                BlockState here = b.get(x, y, z);
                if (!here.isAir() && !here.canBeReplaced()) continue;                  // below the ground from here on
                b.set(x, y, z, step);
                b.foundation(x, y, z, s(Blocks.STONE_BRICKS));
                b.clearAbove(x, y + 1, z, 4);
            }
        }
    }

    /** Vines over the rim and moss on the slab, kept clear of the skiff (anything inside its glue box would fly off with it). */
    private void overgrowth(Builder b) {
        for (int x = -HX - 1; x <= HX + 1; x++)
            for (int z = -HZ - 1; z <= HZ + 1; z++) {
                if (!b.columnInChunk(x, z)) continue;
                if (onDeck(b, x, z)) {
                    // Clear of the whole glue box (it reaches further aft than forward: moss at x -10 and -11 flew with the skiff).
                    boolean clear = x >= ScoutModel.X0 - 1 && x <= ScoutModel.X1 + 1 && z >= ScoutModel.Z0 - 1 && z <= ScoutModel.Z1 + 1 || x >= -7 && x <= -3 && z < 0 || onFlyerPad(x, z)
                            || onKestrelLane(x, z);
                    if (!clear && !rim(b, x, z) && b.chance(x, DECK + 1, z, 44, 0.16)) b.set(x, DECK + 1, z, s(Blocks.MOSS_CARPET));
                    continue;
                }
                // A strand hangs from the rim block beside this column, on the face toward the deck.
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    if (!rim(b, x + d.getStepX(), z + d.getStepZ()) || !b.chance(x, 0, z, 45 + d.get2DDataValue(), 0.4)) continue;
                    if (x >= -7 && x <= -3 && z < 0) continue;                          // not across the stair
                    int len = 1 + (int) (b.noise(x, 1, z, 46) * 5);
                    BlockState vine = s(Blocks.VINE).setValue(VineBlock.getPropertyForFace(d), true);
                    for (int y = DECK; y > DECK - len; y--) {
                        if (!b.get(x, y, z).isAir()) break;
                        b.set(x, y, z, vine);
                    }
                    break;
                }
            }
    }

    /**
     * Two steps on the deck under the hatch, up to the graphite sill at the foot of the door frame: the hatch
     * floor is three blocks above the deck. They are deck, not skiff (outside its glue box), so they stay behind.
     */
    private void boarding(Builder b) {
        BlockState step = s(ModBlocks.HULL_PLATE_DARK_STAIRS.get()).setValue(StairBlock.FACING, Direction.SOUTH);   // pad equipment, not masonry
        int z0 = ScoutModel.Z0 - 1;                                                    // just outside the glue box
        if (b.columnInChunk(2, z0 - 1)) b.set(2, CRAFT_Y, z0 - 1, step);
        if (b.columnInChunk(2, z0)) {
            b.set(2, CRAFT_Y, z0, s(ModBlocks.HULL_PLATE_DARK.get()));
            b.set(2, CRAFT_Y + 1, z0, step);
        }
    }


    // ---------------------------------------------------------------- the survey flyer's pad

    /** Centre of the survey flyer's pad (local), aft of the skiff; half-size of its painted square. */
    public static final int FLYER_X = -20, FLYER_Z = 0, FLYER_H = 4;

    static boolean onFlyerPad(int x, int z) {
        return Math.abs(x - FLYER_X) <= FLYER_H && Math.abs(z - FLYER_Z) <= FLYER_H;
    }

    /** A white square with an H and orange corners on the deck, and the survey flyer (VTOL) on it, nose to +x like the skiff. */
    private void flyerPad(Builder b) {
        for (int x = FLYER_X - FLYER_H; x <= FLYER_X + FLYER_H; x++)
            for (int z = FLYER_Z - FLYER_H; z <= FLYER_Z + FLYER_H; z++) {
                if (!b.columnInChunk(x, z)) continue;
                int dx = Math.abs(x - FLYER_X), dz = Math.abs(z - FLYER_Z);
                BlockState paint = null;
                if (dx == FLYER_H && dz == FLYER_H) paint = s(Blocks.ORANGE_CONCRETE);
                else if (dx == FLYER_H || dz == FLYER_H) paint = s(Blocks.WHITE_CONCRETE);
                else if (dz == 2 && dx <= 2 || dx == 0 && dz < 2) paint = s(Blocks.WHITE_CONCRETE);   // the H, its bars across the deck
                if (paint != null) b.set(x, DECK, z, paint);
            }
        b.entity(FLYER_X + 0.5, CRAFT_Y, FLYER_Z + 0.5, level -> new com.tmac2k.allclear.flyer.SurveyFlyerEntity(
                        com.tmac2k.allclear.registry.ModEntities.SURVEY_FLYER.get(), level),
                e -> StarterAircraft.park(e, b.rotation().rotate(Direction.EAST).toYRot()));
        fuelBox(b, FLYER_FUEL_X, FLYER_FUEL_Z, "Survey Flyer Fuel");
    }

    // ---------------------------------------------------------------- the Kestrel

    /**
     * Where the Kestrel stands (block centre, local): on the deck's port side, nose aft (-x), so its takeoff roll
     * runs the deck's full length (about 44 blocks; it lifts off in about 42 pulling back) and over the stern edge.
     * The owner moved it here from its own strip and had the strip taken out (Dec 4). Its 5-block wings clear the
     * skiff's boarding steps and the checklist lectern (z -8); the port wingtip overhangs the deck's rim (z -18).
     */
    public static final double KESTREL_X = 19.5, KESTREL_Z = -14.5;   // three to port of where it first stood (Mk II skiff: sponsons to z -6, steps at -7 and -8)
    /** Half-width of the Kestrel's lane, kept clear of moss. */
    static final int KESTREL_LANE = 4;

    static boolean onKestrelLane(int x, int z) {
        return Math.abs(z - (int) Math.floor(KESTREL_Z)) <= KESTREL_LANE && x <= (int) KESTREL_X + 4;
    }

    /** A dashed white centre line down the lane, an orange stop bar behind the tail, and the Kestrel, boiler empty, engine off, its fuel in a shulker box behind its tail. */
    private void kestrel(Builder b) {
        int cz = (int) Math.floor(KESTREL_Z), cx = (int) Math.floor(KESTREL_X);
        for (int x = -HX; x <= cx + 4; x++) {
            if (!b.columnInChunk(x, cz) || !onDeck(b, x, cz) || rim(b, x, cz)) continue;
            if (x == cx + 4) {
                for (int z = cz - 2; z <= cz + 2; z++) if (b.columnInChunk(x, z) && onDeck(b, x, z) && !rim(b, x, z)) b.set(x, DECK, z, s(Blocks.ORANGE_CONCRETE));
            } else if (x < cx && Math.floorMod(cx - x, 6) < 3) b.set(x, DECK, cz, s(Blocks.WHITE_CONCRETE));
        }
        b.entity(KESTREL_X, CRAFT_Y, KESTREL_Z, level -> new com.tmac2k.allclear.flyer.KestrelEntity(
                        com.tmac2k.allclear.registry.ModEntities.KESTREL.get(), level),
                e -> StarterAircraft.park(e, b.rotation().rotate(Direction.WEST).toYRot()));
        fuelBox(b, KESTREL_FUEL_X, KESTREL_FUEL_Z, "Kestrel Fuel");
    }

    // ---------------------------------------------------------------- fuel

    /** Where each starter aircraft's shulker box of coal stands (local, on the deck): beside the flyer's pad, behind the Kestrel's tail. */
    public static final int FLYER_FUEL_X = FLYER_X, FLYER_FUEL_Z = FLYER_Z - FLYER_H - 1;
    public static final int KESTREL_FUEL_X = 24, KESTREL_FUEL_Z = -12;

    /**
     * A named orange shulker box full of coal on the deck. The starter aircraft stand with empty boilers (0.0.160):
     * an aircraft with fuel aboard is one the Forgotten can fly off in, and they never rummage in a shulker box.
     */
    private void fuelBox(Builder b, int x, int z, String name) {
        if (!b.columnInChunk(x, z)) return;
        b.set(x, CRAFT_Y, z, s(Blocks.ORANGE_SHULKER_BOX));
        b.data(x, CRAFT_Y, z, tag -> {
            var items = new net.minecraft.nbt.ListTag();
            for (int slot = 0; slot < StarterAircraft.FUEL_BOX_STACKS; slot++) {
                CompoundTag s = new CompoundTag();
                s.putByte("Slot", (byte) slot);
                s.putString("id", "minecraft:coal");
                s.putInt("count", 64);
                items.add(s);
            }
            tag.put("Items", items);
            tag.putString("CustomName", "\"" + name + "\"");
        });
    }

    // ---------------------------------------------------------------- the skiff

    private void skiff(Builder b) {
        var model = ScoutModel.build();
        for (var e : model.entrySet()) {
            Pos p = e.getKey();
            Cell c = e.getValue();
            int x = p.x(), y = CRAFT_Y + p.y(), z = p.z();
            if (!b.inChunk(x, y, z)) continue;
            b.set(x, y, z, state(c));
            switch (c.part()) {
                case LIFT_THRUSTER, MAIN_THRUSTER, DOWN_THRUSTER, RETRO_THRUSTER -> b.data(x, y, z, tag -> {
                    CompoundTag fuel = new CompoundTag();
                    fuel.putString("id", "createpropulsion:turpentine");
                    fuel.putInt("amount", FUEL);
                    tag.put("FuelTankSync", fuel);
                    // Dyed orange: an amber plume (thrusterDyeColors.orange in createpropulsion-common.toml)
                    // rather than a white mass of smoke that outshines the engine housings.
                    tag.putString("DyeId", "orange");
                });
                case LINK -> b.data(x, y, z, tag -> {
                    // A link's channel is a pair of items: orange dye for the skiff, then one per throttle
                    // (red for port and green for starboard, as on navigation lights).
                    tag.put("FrequencyFirst", item("minecraft:orange_dye"));
                    tag.put("FrequencyLast", item(dye(c.channel())));
                    tag.putBoolean("Transmitter", !c.flag());
                });
                case TYPEWRITER -> b.data(x, y, z, tag -> {
                    // The flight keys, bound to a frequency nothing receives: SkiffPilot reads which are down.
                    ListTag keys = new ListTag();
                    for (int glfwKey : SkiffPilot.KEYS) {
                        CompoundTag key = new CompoundTag();
                        key.put("FirstItem", item("minecraft:orange_dye"));
                        key.put("SecondItem", item(SkiffPilot.MARK));
                        key.putInt("GLFWKey", glfwKey);
                        keys.add(key);
                    }
                    tag.put("Keys", keys);
                });
                default -> { }
            }
        }
        // One glue box round the whole craft and nothing else: the deck under its feet stays where it is.
        b.glue(ScoutModel.X0, CRAFT_Y + ScoutModel.Y0, ScoutModel.Z0, ScoutModel.X1, CRAFT_Y + ScoutModel.Y1, ScoutModel.Z1);
    }

    // ---------------------------------------------------------------- checking and repairing the parked skiff

    /** The skiff's glue box in the world, for a deck at {@code origin} turned {@code rot}. */
    public static net.minecraft.world.level.levelgen.structure.BoundingBox glueBox(BlockPos origin, net.minecraft.world.level.block.Rotation rot) {
        BlockPos a = origin.offset(new BlockPos(ScoutModel.X0, CRAFT_Y + ScoutModel.Y0, ScoutModel.Z0).rotate(rot));
        BlockPos c = origin.offset(new BlockPos(ScoutModel.X1, CRAFT_Y + ScoutModel.Y1, ScoutModel.Z1).rotate(rot));
        return net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(a, c);
    }

    /**
     * How the parked skiff compares with {@link ScoutModel}:
     * <ul>
     *   <li>model cells holding the wrong block;</li>
     *   <li>stray blocks in the glue box's other cells (snow, leaves, a neighbouring structure), which would be glued
     *       to the craft and fly with it;</li>
     *   <li>the glue entities over the box, against the one expected (none without Create).</li>
     * </ul>
     */
    public record Check(int cells, java.util.List<String> wrong, java.util.List<BlockPos> stray, java.util.List<String> strayBlocks,
                        int glue, int expectedGlue) {
        public boolean clean() {
            return wrong.isEmpty() && stray.isEmpty() && glue == expectedGlue;
        }

        public String summary() {
            return cells + " cells: " + wrong.size() + " wrong, " + stray.size() + " stray, " + glue + " glue box(es) (expected " + expectedGlue + ")"
                    + (wrong.isEmpty() ? "" : "; wrong: " + String.join(", ", wrong.subList(0, Math.min(8, wrong.size()))))
                    + (strayBlocks.isEmpty() ? "" : "; stray: " + String.join(", ", strayBlocks.subList(0, Math.min(8, strayBlocks.size()))));
        }
    }

    public static Check check(net.minecraft.server.level.ServerLevel level, BlockPos origin, net.minecraft.world.level.block.Rotation rot) {
        var model = ScoutModel.build();
        java.util.List<String> wrong = new java.util.ArrayList<>(), strayBlocks = new java.util.ArrayList<>();
        java.util.List<BlockPos> stray = new java.util.ArrayList<>();
        int cells = 0;
        for (int x = ScoutModel.X0; x <= ScoutModel.X1; x++)
            for (int y = ScoutModel.Y0; y <= ScoutModel.Y1; y++)
                for (int z = ScoutModel.Z0; z <= ScoutModel.Z1; z++) {
                    BlockPos at = origin.offset(new BlockPos(x, CRAFT_Y + y, z).rotate(rot));
                    BlockState here = level.getBlockState(at);
                    Cell c = model.get(new Pos(x, y, z));
                    if (c != null) {
                        cells++;
                        Block expected = state(c).getBlock();
                        if (!here.is(expected))
                            wrong.add(x + "," + y + "," + z + " " + c.part() + " is " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(here.getBlock()).getPath());
                    } else if (!here.isAir()) {
                        stray.add(at.immutable());
                        strayBlocks.add(x + "," + y + "," + z + " " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(here.getBlock()).getPath());
                    }
                }
        return new Check(cells, wrong, stray, strayBlocks, glue(level, origin, rot).size(), hasGlue() ? 1 : 0);
    }

    /** Puts the parked skiff right: clears the strays, and if anything else is off builds it again with a fresh glue box. Returns the check from before. */
    public static Check repair(net.minecraft.server.level.ServerLevel level, BlockPos origin, net.minecraft.world.level.block.Rotation rot) {
        Check before = check(level, origin, rot);
        if (before.clean()) return before;
        for (BlockPos p : before.stray()) level.setBlock(p, s(Blocks.AIR), Block.UPDATE_CLIENTS);
        if (!before.wrong().isEmpty() || before.glue() != before.expectedGlue()) {
            glue(level, origin, rot).forEach(e -> e.discard());
            new ScoutLander().skiff(Builder.live(level, glueBox(origin, rot), origin, rot));
        }
        return before;
    }

    // ---------------------------------------------------------------- setting a new skiff down on the pad (/allclear skiff place)

    /** What stands in the skiff's berth: the blocks in the way (pad clutter and the old pad furniture don't count), whether they look like a craft, a few of them by name. */
    public record Pad(int blocks, boolean craft, java.util.List<String> sample) {
        public boolean clear() {
            return blocks == 0;
        }
    }

    /**
     * Pad furniture from before the Mk II (craft frame) that her wider glue box now takes in: the first boarding steps and
     * the checklist lectern. {@link #place} takes them away and sets the new ones further out.
     */
    private static boolean oldFurniture(int x, int y, int z, BlockState s) {
        if (x == 2 && (y == 0 && (z == -6 || z == -5) || y == 1 && z == -5)) return s.is(ModBlocks.HULL_PLATE_DARK_STAIRS.get()) || s.is(ModBlocks.HULL_PLATE_DARK.get());
        return x == -7 && y == 0 && z == -6 && s.is(Blocks.LECTERN);
    }

    /** What may lie on the pad and is simply swept away: moss, snow, plants, fallen leaves. */
    private static boolean clutter(BlockState s) {
        return s.canBeReplaced() || s.is(Blocks.MOSS_CARPET) || s.is(BlockTags.SNOW) || inTheWay(s);
    }

    /** Looks over the berth (the Mk II's glue box on the deck at {@code origin} turned {@code rot}) for anything a new skiff would be built into. */
    public static Pad surveyPad(net.minecraft.server.level.ServerLevel level, BlockPos origin, net.minecraft.world.level.block.Rotation rot) {
        int blocks = 0;
        boolean craft = false;
        java.util.List<String> sample = new java.util.ArrayList<>();
        for (int x = ScoutModel.X0; x <= ScoutModel.X1; x++)
            for (int y = ScoutModel.Y0; y <= ScoutModel.Y1; y++)
                for (int z = ScoutModel.Z0; z <= ScoutModel.Z1; z++) {
                    BlockState here = level.getBlockState(origin.offset(new BlockPos(x, CRAFT_Y + y, z).rotate(rot)));
                    if (here.isAir() || clutter(here) || oldFurniture(x, y, z, here)) continue;
                    blocks++;
                    var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(here.getBlock());
                    String path = id.getPath();
                    if (path.startsWith("hull_plate") || path.equals("physics_assembler") || path.equals("thruster") || path.equals("levitite")) craft = true;
                    if (sample.size() < 5 && !sample.contains(path)) sample.add(path);
                }
        return new Pad(blocks, craft, sample);
    }

    /**
     * Builds a new skiff on the pad, as a new world has it: sweeps the pad's clutter and the old furniture from the berth,
     * sets the skiff down with a fresh glue box, the boarding steps and the checklist beside it, and moves a Kestrel still
     * standing on its old mark to the new one (its wingtip would pass over the new steps). The berth must be clear
     * ({@link #surveyPad}, and no flying craft over it): nothing else is removed. Returns the check of what now stands there.
     */
    public static Check place(net.minecraft.server.level.ServerLevel level, BlockPos origin, net.minecraft.world.level.block.Rotation rot) {
        for (int x = ScoutModel.X0; x <= ScoutModel.X1; x++)
            for (int y = ScoutModel.Y0; y <= ScoutModel.Y1; y++)
                for (int z = ScoutModel.Z0; z <= ScoutModel.Z1; z++) {
                    BlockPos at = origin.offset(new BlockPos(x, CRAFT_Y + y, z).rotate(rot));
                    BlockState here = level.getBlockState(at);
                    if (here.isAir() || !(clutter(here) || oldFurniture(x, y, z, here))) continue;
                    if (level.getBlockEntity(at) instanceof net.minecraft.world.Clearable c) c.clearContent();
                    level.setBlock(at, s(Blocks.AIR), Block.UPDATE_CLIENTS);
                }
        glue(level, origin, rot).forEach(e -> e.discard());
        ScoutLander pad = new ScoutLander();
        Builder b = Builder.live(level, glueBox(origin, rot).inflatedBy(4), origin, rot);
        pad.skiff(b);
        pad.boarding(b);
        pad.checklist(b);
        // The Kestrel, if it still stands where older worlds parked it (three blocks nearer the skiff).
        BlockPos oldMark = origin.offset(new BlockPos((int) Math.floor(KESTREL_X), CRAFT_Y, (int) Math.floor(KESTREL_Z) + KESTREL_MOVED).rotate(rot));
        BlockPos shift = new BlockPos(0, 0, -KESTREL_MOVED).rotate(rot);
        for (var k : level.getEntitiesOfClass(com.tmac2k.allclear.flyer.KestrelEntity.class, new net.minecraft.world.phys.AABB(oldMark).inflate(1.5, 2, 1.5)))
            if (k.getPassengers().isEmpty()) k.moveTo(k.getX() + shift.getX(), k.getY(), k.getZ() + shift.getZ(), k.getYRot(), k.getXRot());
        return check(level, origin, rot);
    }

    /** How far to port the Kestrel's mark moved with the Mk II skiff. */
    static final int KESTREL_MOVED = 3;

    /** How far past the deck's edge {@link #clearAirspace} sweeps. */
    static final int AIRSPACE_MARGIN = 2;

    /** The columns over the deck (and {@link #AIRSPACE_MARGIN} past it) in the world, from the deck up, for a deck at {@code origin} turned {@code rot}. */
    public static net.minecraft.world.level.levelgen.structure.BoundingBox airspace(BlockPos origin, net.minecraft.world.level.block.Rotation rot) {
        int m = AIRSPACE_MARGIN;
        BlockPos a = origin.offset(new BlockPos(-HX - m, DECK + 1, -HZ - m).rotate(rot));
        BlockPos c = origin.offset(new BlockPos(HX + m, DECK + 32, HZ + m).rotate(rot));
        return net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(a, c);
    }

    /**
     * Clears what worldgen left over the deck after it was built, so nothing hangs over the skiff, the survey flyer or the
     * Kestrel (owner, Dec 9): leaves, logs, vines and giant mushrooms from neighbouring chunks, and any crew-trail flag
     * (spruce stake, orange liner, candles). The skiff's own glue box is left to {@link #repair}. Returns the blocks cleared.
     */
    public static int clearAirspace(net.minecraft.server.level.ServerLevel level, BlockPos origin, net.minecraft.world.level.block.Rotation rot) {
        var box = airspace(origin, rot);
        var glue = glueBox(origin, rot);
        int cleared = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = box.minX(); x <= box.maxX(); x++)
            for (int z = box.minZ(); z <= box.maxZ(); z++)
                for (int y = box.minY(); y <= box.maxY(); y++) {
                    p.set(x, y, z);
                    if (glue.isInside(p)) continue;
                    BlockState here = level.getBlockState(p);
                    if (here.isAir() || !inTheWay(here)) continue;
                    level.setBlock(p, s(Blocks.AIR), Block.UPDATE_CLIENTS);
                    cleared++;
                }
        return cleared;
    }

    private static boolean inTheWay(BlockState s) {
        return s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.is(Blocks.VINE)
                || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.MUSHROOM_STEM)
                || s.is(Blocks.SPRUCE_FENCE) || s.is(Blocks.ORANGE_WOOL) || s.is(Blocks.ORANGE_CANDLE);
    }

    private static boolean hasGlue() {
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(net.minecraft.resources.ResourceLocation.parse("create:super_glue"));
    }

    private static java.util.List<net.minecraft.world.entity.Entity> glue(net.minecraft.server.level.ServerLevel level, BlockPos origin, net.minecraft.world.level.block.Rotation rot) {
        var box = net.minecraft.world.phys.AABB.of(glueBox(origin, rot)).inflate(0.5);
        return level.getEntities((net.minecraft.world.entity.Entity) null, box,
                e -> net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("create:super_glue"));
    }

    /** True when the physics assembler still stands on the cockpit floor (or there is none to stand, without the pack): the skiff hasn't flown. */
    public static boolean parked(net.minecraft.server.level.ServerLevel level, BlockPos origin, net.minecraft.world.level.block.Rotation rot) {
        BlockState assembler = Builder.foreign("simulated:physics_assembler", null);
        return assembler == null || level.getBlockState(origin.offset(ASSEMBLER.rotate(rot))).is(assembler.getBlock());
    }

    /** The second item of a channel's frequency (the first is always orange dye). */
    private static String dye(Channel channel) {
        return switch (channel) {
            case LIFT -> "minecraft:white_dye";
            case PORT -> "minecraft:red_dye";
            case STARBOARD -> "minecraft:green_dye";
            case DOWN -> "minecraft:blue_dye";
            case RETRO -> "minecraft:yellow_dye";
        };
    }

    private static CompoundTag item(String id) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        tag.putInt("count", 1);
        return tag;
    }

    /** The block for a model cell. Machines from the pack fall back to a hull block (or nothing) without it. */
    static BlockState state(Cell c) {
        Direction facing = c.facing() == null ? null : Direction.byName(c.facing());
        return switch (c.part()) {
            case HULL -> s(ModBlocks.HULL_PLATE.get());
            case HULL_ORANGE -> s(ModBlocks.HULL_PLATE_ORANGE.get());
            case HULL_DARK -> s(ModBlocks.HULL_PLATE_DARK.get());
            case BALLAST -> s(net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE);
            case HULL_SLAB -> s(ModBlocks.HULL_PLATE_SLAB.get());
            case HULL_GRIMY -> s(ModBlocks.HULL_PLATE_GRIMY.get());
            case HULL_SCORCHED -> s(ModBlocks.HULL_PLATE_SCORCHED.get());
            case HULL_DARK_SLAB -> s(ModBlocks.HULL_PLATE_DARK_SLAB.get()).setValue(SlabBlock.TYPE, c.flag() ? SlabType.TOP : SlabType.BOTTOM);
            case HULL_STAIRS, HULL_DARK_STAIRS -> s((c.part() == ScoutModel.Part.HULL_STAIRS ? ModBlocks.HULL_PLATE_STAIRS : ModBlocks.HULL_PLATE_DARK_STAIRS).get())
                    .setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, c.flag() ? Half.TOP : Half.BOTTOM);
            // A piston rod for each leg's strut (a chain without Create).
            case STRUT -> or(Builder.foreign("create:piston_extension_pole", "facing=" + c.facing()),
                    s(Blocks.CHAIN).setValue(net.minecraft.world.level.block.ChainBlock.AXIS, facing.getAxis()));
            case HULL_SLOPE, HULL_DARK_SLOPE -> s((c.part() == ScoutModel.Part.HULL_SLOPE ? ModBlocks.HULL_PLATE_SLOPE : ModBlocks.HULL_PLATE_DARK_SLOPE).get())
                    .setValue(com.tmac2k.allclear.block.HullSlopeBlock.FACING, facing).setValue(com.tmac2k.allclear.block.HullSlopeBlock.HALF, c.flag() ? Half.TOP : Half.BOTTOM);
            case HULL_BEVEL, HULL_DARK_BEVEL -> s((c.part() == ScoutModel.Part.HULL_BEVEL ? ModBlocks.HULL_PLATE_BEVEL : ModBlocks.HULL_PLATE_DARK_BEVEL).get())
                    .setValue(com.tmac2k.allclear.block.HullBevelBlock.FACING, facing);
            case PANEL, PANEL_DARK -> s((c.part() == ScoutModel.Part.PANEL ? ModBlocks.HULL_PANEL : ModBlocks.HULL_PANEL_DARK).get())
                    .setValue(com.tmac2k.allclear.block.HullPanelBlock.FACING, facing);
            case VENT -> s(ModBlocks.HULL_VENT.get()).setValue(com.tmac2k.allclear.block.HullVentBlock.FACING, facing);
            // Iron trapdoors: shut in the top of the cell for a roof grille, open against the hull for a side vent.
            case GRILLE -> s(Blocks.IRON_TRAPDOOR).setValue(TrapDoorBlock.FACING, facing)
                    .setValue(TrapDoorBlock.HALF, c.flag() ? Half.TOP : Half.BOTTOM).setValue(TrapDoorBlock.OPEN, !c.flag());
            case ANTENNA -> s(Blocks.LIGHTNING_ROD);
            // Smoked glass panes (thin, so they add no weight), joined along the run of the window.
            case WINDSHIELD -> s(Blocks.TINTED_GLASS);
            case GLASS -> "north".equals(c.facing())
                    ? s(Blocks.GRAY_STAINED_GLASS_PANE).setValue(IronBarsBlock.NORTH, true).setValue(IronBarsBlock.SOUTH, true)
                    : s(Blocks.GRAY_STAINED_GLASS_PANE).setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true);
            case LEVITITE -> or(Builder.foreign("aeronautics:levitite", null), s(ModBlocks.HULL_PLATE.get()));
            case LIFT_THRUSTER, MAIN_THRUSTER, DOWN_THRUSTER, RETRO_THRUSTER -> or(Builder.foreign("createpropulsion:thruster", "facing=" + c.facing()),
                    s(ModBlocks.HULL_PLATE_DARK.get()));
            case LINK -> or(Builder.foreign("create:redstone_link", "facing=" + c.facing() + ",receiver=" + c.flag()), s(Blocks.AIR));
            case LEVER -> or(Builder.foreign("simulated:throttle_lever", "face=floor,facing=" + c.facing()), s(Blocks.AIR));
            case ASSEMBLER -> or(Builder.foreign("simulated:physics_assembler", "face=floor,facing=" + c.facing()), s(Blocks.AIR));
            case PILOT_SEAT -> or(Builder.foreign("create:orange_seat", null),
                    s(ModBlocks.CRASH_SEAT.get()).setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
            case CRASH_SEAT -> s(ModBlocks.CRASH_SEAT.get()).setValue(HorizontalDirectionalBlock.FACING, facing);
            case CASE -> s(ModBlocks.SUPPLY_CASE.get()).setValue(HorizontalDirectionalBlock.FACING, facing);
            case CONSOLE -> s(ModBlocks.FLIGHT_CONSOLE.get()).setValue(HorizontalDirectionalBlock.FACING, facing);
            case STRIP -> s(ModBlocks.LIGHT_STRIPS.get("orange").get()).setValue(LightStripBlock.FACING, facing)
                    .setValue(LightStripBlock.ACROSS, c.flag());
            // A sliding door, its panel on the outer edge of the wall (a door faces the way it was placed from).
            case TYPEWRITER -> or(Builder.foreign("simulated:linked_typewriter", "facing=" + c.facing()), s(Blocks.AIR));
            case DOOR -> or(Builder.foreign("create:train_door", "facing=south,hinge=left,half=" + (c.flag() ? "upper" : "lower")), s(Blocks.AIR));
        };
    }

    private static BlockState or(BlockState state, BlockState fallback) {
        return state != null ? state : fallback;
    }

    // ---------------------------------------------------------------- the checklist

    /** A lectern at the head of the stair with the skiff's pre-flight card: how to free it and fly it. */
    private void checklist(Builder b) {
        b.lectern(-7, DECK + 1, ScoutModel.Z0 - 2, Direction.NORTH, Builder.book("Skiff Pre-Flight", "Pilgrim Flight Ops",
                "SURVEY SKIFF 2\nPRE-FLIGHT CARD\n\n1. Board by the port hatch and take the pilot's seat.\n\n"
                        + "2. Assembly lever, on the floor to the right of the seat: hold right-click and drag it over. The skiff comes free of the deck.",
                "3. Centre throttle: belly thrusters. About a fifth holds her level. More climbs, less sinks. She settles slowly with it closed.\n\n"
                        + "4. Throttles either side of it: port and starboard engines. Both to go ahead. One more than the other to turn.",
                "5. Rightmost throttle: descent thruster. Close the centre one and open this to come down.\n\n"
                        + "6. Throttle at your left hand: retro thrusters in the nose. They push her back: the brake.",
                "7. Keyboard, once she is free: right-click the typewriter left of the throttles. Shift lets go of it and stands you up.\n\n"
                        + "KEYS\nW: engines up a notch.\nS: tap for a notch less. HOLD TO BRAKE: she stops and holds. Keep holding to back up.",
                "A, D: turn.\nSpace: lift off, climb while held.\nCtrl: descend while held.\nX: close all throttles.\n\n"
                        + "LANDING: hold S until she stops, then Ctrl down. Engines idle and low, the retros take her way off for you.",
                "8. To park: set her down level, close all the throttles, pull the assembly lever again.\n\n"
                        + "FUEL: none needed. A closed fuel loop keeps all seven thrusters topped up: the tanks never run dry."));
    }
}
