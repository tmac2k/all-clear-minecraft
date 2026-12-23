package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The parts the net's five stations are built from (Line of Sight, slice C): the crew band's ground stations are
 * old human work, forty years quiet. Concrete that has cracked, steel that has gone dark, cable runs, unlit lamps.
 *
 * <p>Two blocks carry the "comes back to life" beat, and {@code Net.light} swaps them wherever they stand inside a
 * station: an unlit copper bulb (a lamp) and a dark light strip (a cable run). Draw those and nothing else needs
 * telling which cells are lamps.
 */
public final class NetKit {
    private NetKit() {}

    public static final BlockState AIR = Blocks.AIR.defaultBlockState();
    /** A lamp, dead until the station is restored. */
    public static final BlockState LAMP = Blocks.WAXED_EXPOSED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, false);
    /** The mast-top beacon: a cleaner, brighter bulb. */
    public static final BlockState BEACON = Blocks.WAXED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, false);
    public static final BlockState CONCRETE = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
    public static final BlockState DARK = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    public static final BlockState SLAB = Blocks.SMOOTH_STONE.defaultBlockState();
    public static final BlockState BARS = Blocks.IRON_BARS.defaultBlockState();
    public static final BlockState POST = Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState();
    public static final BlockState ROD = Blocks.LIGHTNING_ROD.defaultBlockState();

    public static BlockState mod(String id, BlockState or) {
        return Porchlight.mod(id, or);
    }

    /** Steel framing: a girder in the pack, a dark post without it. */
    public static BlockState girder() {
        return mod("create:metal_girder", POST);
    }

    /** Old poured concrete: mostly sound, stained and cracked in patches. */
    public static BlockState concrete(Builder b, int x, int y, int z) {
        double n = b.noise(x, y, z, 71);
        return n < 0.07 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : n < 0.16 ? Blocks.STONE.defaultBlockState()
                : n < 0.22 ? Blocks.ANDESITE.defaultBlockState() : CONCRETE;
    }

    /** A pad or floor of concrete, with a few mossy and broken cells. */
    public static BlockState paving(Builder b, int x, int y, int z) {
        double n = b.noise(x, y, z, 72);
        return n < 0.08 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : n < 0.2 ? Blocks.COBBLESTONE.defaultBlockState()
                : n < 0.32 ? Blocks.ANDESITE.defaultBlockState() : SLAB;
    }

    /** A cable run on the floor (or up a wall: {@code face} is the way the strip looks out). Lights amber when restored. */
    public static BlockState cable(Direction face, boolean across) {
        return ModBlocks.LIGHT_STRIP_DARK.get().defaultBlockState()
                .setValue(com.tmac2k.allclear.block.LightStripBlock.FACING, face)
                .setValue(com.tmac2k.allclear.block.LightStripBlock.ACROSS, across);
    }

    public static BlockState stairs(BlockState base, Direction ascend) {
        return base.setValue(StairBlock.FACING, ascend);
    }

    public static BlockState topSlab(BlockState slab) {
        return slab.setValue(SlabBlock.TYPE, SlabType.TOP);
    }

    public static BlockState ladder(Direction away) {
        return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, away);
    }

    /** A flat steel plate standing on edge, fixed to the block behind it: a sector antenna, a cabinet door. */
    public static BlockState plate(Direction away) {
        return Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, away);
    }

    /** Steel grating underfoot: a catwalk in the pack. */
    public static BlockState grating() {
        return mod("createdeco:industrial_iron_catwalk", Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP));
    }

    public static BlockState lever(Direction away, boolean on) {
        return Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, away)
                .setValue(LeverBlock.POWERED, on);
    }

    public static BlockState floorLever(Direction along, boolean on) {
        return Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, along)
                .setValue(LeverBlock.POWERED, on);
    }

    /** An enamel plate on the wall behind (x, y, z): capitals, black on pale. */
    public static void sign(Builder b, int x, int y, int z, Direction facing, String... lines) {
        b.set(x, y, z, Blocks.BIRCH_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing));
        b.data(x, y, z, tag -> tag.put("front_text", signText(lines)));
    }

    public static CompoundTag signText(String... lines) {
        CompoundTag text = new CompoundTag();
        ListTag messages = new ListTag();
        int pad = lines.length < 3 ? 1 : 0;
        for (int i = 0; i < 4; i++) {
            int k = i - pad;
            messages.add(StringTag.valueOf("\"" + (k >= 0 && k < lines.length ? lines[k] : "") + "\""));
        }
        text.put("messages", messages);
        text.putString("color", "black");
        text.putBoolean("has_glowing_text", false);
        return text;
    }

    /** A crate (a barrel) holding stacks written as {@code "minecraft:bread*4"}. */
    public static void crate(Builder b, int x, int y, int z, Direction facing, String... stacks) {
        b.set(x, y, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing));
        if (stacks.length == 0) return;
        b.data(x, y, z, tag -> {
            ListTag items = new ListTag();
            int slot = 9;
            for (String s : stacks) {
                int star = s.indexOf('*');
                String id = star < 0 ? s : s.substring(0, star);
                if (!net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(net.minecraft.resources.ResourceLocation.parse(id))) continue;
                CompoundTag stack = new CompoundTag();
                stack.putByte("Slot", (byte) slot);
                slot += 2;
                stack.putString("id", id);
                stack.putInt("count", star < 0 ? 1 : Integer.parseInt(s.substring(star + 1)));
                items.add(stack);
            }
            tag.put("Items", items);
        });
    }

    /** A cot: the head at (x, y, z), the foot one block toward {@code foot}. */
    public static void cot(Builder b, int x, int y, int z, Direction foot, BlockState bed) {
        b.set(x, y, z, bed.setValue(BedBlock.FACING, foot.getOpposite()).setValue(BedBlock.PART, BedPart.HEAD));
        b.set(x + foot.getStepX(), y, z + foot.getStepZ(), bed.setValue(BedBlock.FACING, foot.getOpposite()).setValue(BedBlock.PART, BedPart.FOOT));
    }

    /** The kettle every station has somewhere: a pot on a cold stove. Stands two blocks high from (x, y, z). */
    public static void kettle(Builder b, int x, int y, int z) {
        b.set(x, y, z, mod("farmersdelight:stove", Blocks.SMOKER.defaultBlockState()));
        b.set(x, y + 1, z, mod("farmersdelight:cooking_pot", Blocks.CAULDRON.defaultBlockState()));
    }

    /** A camp kettle on a dead fire. */
    public static void campKettle(Builder b, int x, int y, int z) {
        b.set(x, y, z, Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false));
        b.set(x, y + 1, z, mod("farmersdelight:cooking_pot", Blocks.CAULDRON.defaultBlockState()));
    }

    /** A bank of equipment {@code h} high: what the pack has for racks, cells and drives, or weathered metal without it. */
    public static void rack(Builder b, int x, int y, int z, int h, Direction face, int salt) {
        BlockState[] kinds = {
            mod("ae2:drive", Blocks.CHISELED_BOOKSHELF.defaultBlockState()),
            mod("mekanism:basic_energy_cube", Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState()),
            mod("factory_blocks:circuit", Blocks.WAXED_EXPOSED_CHISELED_COPPER.defaultBlockState()),
            mod("powah:energy_cell_starter", Blocks.WAXED_EXPOSED_COPPER_GRATE.defaultBlockState()),
            mod("factory_blocks:old_vents", Blocks.WAXED_WEATHERED_COPPER_GRATE.defaultBlockState()),
            mod("factory_blocks:cables", Blocks.WAXED_OXIDIZED_CHISELED_COPPER.defaultBlockState())};
        for (int dy = 0; dy < h; dy++)
            b.set(x, y + dy, z, Porchlight.turned(kinds[Math.floorMod(salt + dy * 2 + (int) (b.noise(x, y + dy, z, 73) * 2), kinds.length)], face));
    }

    /** A chain-link run round a compound: bars two high following the ground, with torn-out lengths. */
    public static void fence(Builder b, int x0, int z0, int x1, int z1, int gateX, int gateZ) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                boolean edgeX = x == x0 || x == x1, edgeZ = z == z0 || z == z1;
                if (!edgeX && !edgeZ) continue;
                if (!b.columnInChunk(x, z)) continue;
                if (Math.abs(x - gateX) + Math.abs(z - gateZ) <= 0) continue;
                int g = b.ground(x, z);
                if (Math.abs(g) > 3 || !b.get(x, g - 1, z).getFluidState().isEmpty()) continue;
                boolean corner = edgeX && edgeZ, gatePost = Math.abs(x - gateX) + Math.abs(z - gateZ) == 1;
                if (corner || gatePost) {
                    for (int dy = 0; dy < 3; dy++) b.soft(x, g + dy, z, POST);
                    continue;
                }
                // Torn lengths come in runs, not single cells: a run of three every so often.
                if (b.noise((x + 100) / 3, 0, (z + 100) / 3, 74) < 0.2) {
                    if (b.chance(x, 0, z, 75, 0.4)) b.soft(x, g, z, BARS);   // a stump of it
                    continue;
                }
                b.soft(x, g, z, BARS);
                b.soft(x, g + 1, z, BARS);
            }
    }

    /** Clears plants, leaves and logs (trees) over a column from y up; never stone or soil. */
    public static void clearGrowth(Builder b, int x, int y, int z, int height) {
        for (int yy = y; yy < y + height; yy++) {
            BlockState s = b.get(x, yy, z);
            if (s.isAir()) continue;
            if (s.canBeReplaced() || s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(net.minecraft.tags.BlockTags.LOGS)) b.set(x, yy, z, AIR);
        }
    }

    // ---------------------------------------------------------------- the dish

    /** One cell of a dish head, relative to its pivot. {@code kind}: 0 face, 1 rim, 2 strut, 3 the feed's lamp, 4 a back rib. */
    public record DishCell(int x, int y, int z, int kind) {}

    /** How many steps the hand wheel has round the compass. */
    public static final int DISH_STEPS = 32;
    /** How far a dish head reaches from its pivot, in blocks, each way. */
    public static final int DISH_R = 6;

    /**
     * The cells of a dish 11 across looking along azimuth step {@code step} (0 north, clockwise, {@link #DISH_STEPS}
     * to the turn), tipped up a little. A paraboloid cut into blocks: the face, a darker rim, a feed arm to the lamp.
     */
    public static List<DishCell> dish(int step) {
        double a = Math.toRadians(step * 360.0 / DISH_STEPS);
        double dx = Math.sin(a), dz = -Math.cos(a);
        List<DishCell> out = new ArrayList<>();
        for (int x = -DISH_R; x <= DISH_R; x++)
            for (int y = -DISH_R; y <= DISH_R; y++)
                for (int z = -DISH_R; z <= DISH_R; z++) {
                    if (x == 0 && z == 0 && y < 0) continue;                 // the yoke stands there
                    double u = x * dx + z * dz, v = -x * dz + z * dx, w = y;
                    double r = Math.sqrt(v * v + w * w);
                    double face = 0.07 * r * r - 1.4;
                    if (r <= 5.6 && Math.abs(u - face) <= 0.55) out.add(new DishCell(x, y, z, r > 4.7 ? 1 : 0));
                    // Four ribs behind the face, and the hub they meet at.
                    else if (r <= 4.2 && u < face - 0.55 && u >= face - 1.55 && (Math.abs(v) < 0.5 || Math.abs(w) < 0.5)) out.add(new DishCell(x, y, z, 4));
                    else if (r < 0.55 && u > face + 0.55 && u <= 3.6) out.add(new DishCell(x, y, z, u > 2.9 ? 3 : 2));
                }
        return out;
    }

    /** The block for a dish cell: weathered white panels, a grey rim, a strut, and the lamp at the focus. */
    public static BlockState dishBlock(DishCell c, boolean lit) {
        int h = (c.x() * 31 + c.y() * 17 + c.z() * 7) & 15;
        return switch (c.kind()) {
            case 0 -> h < 3 ? Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState() : h == 3 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : Blocks.WHITE_CONCRETE.defaultBlockState();
            case 1 -> h < 4 ? Blocks.CYAN_TERRACOTTA.defaultBlockState() : Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
            case 2 -> BARS;
            case 4 -> DARK;
            default -> BEACON.setValue(CopperBulbBlock.LIT, lit);
        };
    }
}
