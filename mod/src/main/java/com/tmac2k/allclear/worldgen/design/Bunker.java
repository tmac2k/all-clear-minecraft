package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.FlickeringLightStripBlock;
import com.tmac2k.allclear.block.LightStripBlock;
import com.tmac2k.allclear.block.MonitorBlock;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * P1: a Keystone Protocol bunker (A3.2-A3.4, A3.7). A brutalist concrete portal half-buried in an
 * earth mound at the end of a sunken trench, its blast door forced open a crack with teal light
 * spilling out; stairs down to teal corridors lit by recessed (some failing) lights and lined with
 * Truce posters; a monitor room with the seven-day wall and the Protocol's own documents on lecterns;
 * an archive and an empty bunk room. Twist 2 lives here.
 *
 * <p>Local frame: the entrance faces -z at z = 0, its threshold 2 below grade at the foot of the
 * trench; the bunker runs +z underground, its floor 9 below grade.
 *
 * <p>Generation integrity: every underground space sits in a sealed concrete envelope {@link #SHELL}
 * blocks thick, poured unconditionally (caves, water and lava in it are replaced) before any space is
 * carved, so no cave or lava shows through a wall. Wall recesses (vents, wall lights, screens) cut one
 * block into it; a ceiling coffer cuts two (the recess with its strip, then a blackstone back), leaving
 * one block sealed. The monitors sit recessed one block behind the screen wall's face.
 *
 * <p>Teal: sea lanterns behind cyan glass blew out to white under shaders, so every teal light is the
 * flickering teal strip (a saturated #2FC9B4) or the steady cyan strip. A strip's broad face is its
 * pale core, so strips are set where they are seen edge-on. The monitor's own screen is a pale teal
 * that shaders bloom to white, so the wall's screens are a dedicated 3 x 2 teal screen painting
 * ({@code allclear:keystone_screen}) lit by a light block in its recess; each day's monitor block sits
 * sealed in the wall behind its screen (the dead seventh shows through its tinted glass).
 */
public final class Bunker implements Design {
    public static final int FLOOR = -9;
    /** The row of desks in the monitor room; the field log's lectern stands at its end. */
    public static final int DESKS = 30;
    static final int CEIL = FLOOR + 4;
    static final BlockState CONCRETE = Blocks.GRAY_CONCRETE.defaultBlockState();
    static final BlockState DEEP = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
    static final BlockState AIR = Blocks.AIR.defaultBlockState();
    /** The dark back of every ceiling recess and the screens' bezels. */
    static final BlockState BLACKSTONE = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
    /** A bare soul lantern hung in a coffer whose strip has gone: the failing light. */
    static final BlockState DEAD_LAMP = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
    /** Envelope thickness around every underground space. */
    static final int SHELL = 3;
    /** Interior tops: the corridor is a block lower than the rooms. */
    private static final int CORRIDOR_TOP = CEIL - 1, ROOM_TOP = CEIL;
    /** The door threshold (walking level in the trench and vestibule): 3 below grade. */
    static final int SILL = -3;
    /** Half-width of the monitor room (x -MON..MON): seven 3-wide screens with 1-wide mullions. */
    static final int MON = 13;

    @Override
    public void build(Builder b) {
        facade(b);
        // Every underground space as an interior box {x0, y0, z0, x1, y1, z1}.
        List<int[]> spaces = new ArrayList<>();
        for (int z = 2; z <= 11; z++) {
            int floor = stairFloor(z);
            spaces.add(new int[]{-2, floor, z, 2, floor + 3, z});             // stairwell, 4 high
        }
        spaces.add(new int[]{-2, FLOOR, 11, 2, CORRIDOR_TOP, 26});              // main corridor
        int[] monitorRoom = {-MON, FLOOR, 27, MON, ROOM_TOP, 39};
        spaces.add(monitorRoom);                                                // monitor room
        spaces.add(new int[]{4, FLOOR, 14, 10, ROOM_TOP, 21});                  // archive (east)
        spaces.add(new int[]{6, FLOOR, 22, 8, FLOOR + 2, 24});                  // the Protocol's alcove off the archive
        spaces.add(new int[]{-10, FLOOR, 14, -4, ROOM_TOP, 21});                // bunk room (west)
        spaces.add(new int[]{3, FLOOR, 16, 3, FLOOR + 2, 18});                  // archive doorway
        spaces.add(new int[]{-3, FLOOR, 16, -3, FLOOR + 2, 18});                // bunk doorway
        // The monitor room is as wide as the piece allows: its side walls are 2 thick, the rest 3.
        for (int[] s : spaces) envelope(b, s, s == monitorRoom ? 2 : SHELL);
        for (int[] s : spaces) b.air(s[0], s[1], s[2], s[3], s[4], s[5]);
        stairs(b);
        floors(b);
        corridorDressing(b);
        monitorRoom(b);
        archive(b);
        bunks(b);
    }

    /** Walking level of the stairwell at z: from the sill at the door, one block down per block. */
    static int stairFloor(int z) {
        return Math.max(FLOOR, SILL - (z - 2));
    }

    // ---------------------------------------------------------------- envelope

    /** Pours plain concrete {@link #SHELL} blocks out from an interior box ({@code sx} on the x sides); never in front of the door (z < 2). */
    private void envelope(Builder b, int[] s, int sx) {
        for (int x = s[0] - sx; x <= s[3] + sx; x++)
            for (int z = Math.max(2, s[2] - SHELL); z <= s[5] + SHELL; z++) {
                if (!b.columnInChunk(x, z)) continue;
                for (int y = s[1] - SHELL; y <= s[4] + SHELL; y++) b.set(x, y, z, CONCRETE);
            }
    }

    // ---------------------------------------------------------------- outside

    /** Half-width of the trench floor at z (it splays from 5 wide at the mouth to 9 at the door), or -1 outside it. */
    private static int trenchHalf(int z) {
        return z >= -6 && z <= -1 ? 4 - (-z - 1) / 2 : -1;
    }

    /** Whether this column is the trench or one of its wing walls. */
    private static boolean trenchCut(int x, int z) {
        int w = trenchHalf(z);
        return w >= 0 && Math.abs(x) <= w + 1;
    }

    /** Wing-wall top at z: it follows the earth's 1:1 slope down from beside the lintel (y = 3), never under grade (y = 0). */
    private static int wingTop(int z) {
        return Math.max(0, Math.min(3, 4 + z));
    }

    /**
     * Height of the earth mound's top block at a column: a plateau over the stairwell (|x| <= 6,
     * 2 <= z <= 5) at y = 6, pulled two blocks back from the face so the concrete portal stands clear
     * and framed; it steps down over the portal roof and wraps the face's sides, falling 1:1 in every
     * direction to grade (y = -1).
     */
    private static double mound(Builder b, int x, int z) {
        double dx = Math.max(0, Math.abs(x) - 6);
        double dz = Math.max(0, 2 - z) + Math.max(0, z - 5);
        double h = 6 - Math.sqrt(dx * dx + dz * dz);
        // Uneven only away from the trench, so the slope meets the wing-wall tops cleanly.
        if (z >= 1 || Math.abs(x) >= 8) h += (b.noise(x, 0, z, 107) - 0.5) * 0.8;
        return h;
    }

    /** A3.2: the concrete portal sunk in its mound at the end of a trench, the blast door forced a crack. */
    private void facade(Builder b) {
        // The forest stands back from the entrance: trees in front of and around the face are cut (with
        // their hanging canopy), so the bunker is seen from the approach.
        for (int x = -14; x <= 14; x++)
            for (int z = -15; z <= 4; z++)
                for (int y = -2; y <= 24; y++)
                    if (b.get(x, y, z).is(net.minecraft.tags.BlockTags.LOGS)) b.set(x, y, z, AIR);
        for (int x = -14; x <= 14; x++)
            for (int z = -15; z <= 4; z++)
                for (int y = 0; y <= 26; y++)
                    if (b.get(x, y, z).is(net.minecraft.tags.BlockTags.LEAVES) && !CrashSite.nearLog(b, x, y, z)) b.set(x, y, z, AIR);
        earthworks(b);
        trench(b);
        portal(b);
        blastDoor(b);
    }

    /** The mound over the portal and the top of the stairwell, and a cleared, trodden approach in front. */
    private void earthworks(Builder b) {
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        // The approach is cleared and levelled out to z -15, so the wide shots stand on open ground.
        for (int x = -14; x <= 14; x++)
            for (int z = -15; z <= 14; z++) {
                if (!b.columnInChunk(x, z)) continue;
                if (trenchCut(x, z)) {
                    b.clearAbove(x, SILL, z, 24);
                    continue;
                }
                boolean front = z <= 0 && Math.abs(x) <= 10;
                int top = Math.max(-1, (int) Math.round(mound(b, x, z)));
                if (front) b.clearAbove(x, top + 1, z, 22);
                if (top < 0 && !front) continue;                              // beyond the mound: the land as it is
                b.foundation(x, -3, z, dirt);
                for (int y = -3; y < top; y++) b.soft(x, y, z, dirt);
                if (top < 0) {
                    b.set(x, top, z, b.pick(x, top, z, 100, Blocks.GRAVEL.defaultBlockState(), Blocks.COARSE_DIRT.defaultBlockState(),
                            Blocks.MOSS_BLOCK.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState()));
                } else {
                    b.soft(x, top, z, b.pick(x, top, z, 101, Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState(),
                            Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.COARSE_DIRT.defaultBlockState(), Blocks.MOSS_BLOCK.defaultBlockState()));
                    if (b.chance(x, top + 1, z, 108, 0.3)) b.soft(x, top + 1, z, Blocks.SHORT_GRASS.defaultBlockState());
                }
            }
    }

    /**
     * The sunken approach: 6 long, 3 below grade at the door, splaying from 5 wide to the door; three
     * concrete steps down at the mouth; angled poured-concrete wing walls, capped and stepping down with
     * the earth, holding it back on both sides. The floor is cracked deepslate tile and gravel, with a
     * puddle and a drain grate in front of the door.
     */
    private void trench(Builder b) {
        BlockState step = Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH);
        for (int z = -6; z <= -1; z++) {
            int w = trenchHalf(z);
            for (int x = -w - 1; x <= w + 1; x++) {
                if (!b.columnInChunk(x, z)) continue;
                if (Math.abs(x) == w + 1) {
                    // Board-formed like the face, its panels running down the wall; no separate cap.
                    int top = wingTop(z);
                    for (int y = SILL - 1; y <= top; y++) b.set(x, y, z, panel(z));
                    if (b.chance(x, 0, z, 115, 0.3)) b.soft(x, top + 1, z, Blocks.MOSS_CARPET.defaultBlockState());
                } else if (z <= -4) {
                    int y = -2 - (z + 6);                                         // -2, -3, -4: grade down to the trench floor
                    b.set(x, y, z, step);
                    b.foundation(x, y, z, CONCRETE);
                } else {
                    b.set(x, SILL - 1, z, b.pick(x, SILL - 1, z, 114, Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState(),
                            Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState(), Blocks.DEEPSLATE_TILES.defaultBlockState(),
                            Blocks.GRAVEL.defaultBlockState(), Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState()));
                }
                b.foundation(x, SILL - 1, z, CONCRETE);
            }
        }
        // A puddle in a low spot of the floor (every neighbour is solid floor, wall or step).
        for (int[] p : new int[][]{{2, -2}, {3, -2}, {2, -3}}) b.set(p[0], SILL - 1, p[1], Blocks.WATER.defaultBlockState());
        // A drain grate flush with the floor on the line of the door, over a dark sump.
        b.set(0, SILL - 1, -2, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP));
        b.set(0, SILL - 3, -2, CONCRETE);
        for (Direction d : Direction.Plane.HORIZONTAL) b.set(d.getStepX(), SILL - 2, -2 + d.getStepZ(), CONCRETE);
        b.set(0, SILL - 2, -2, AIR);
    }

    /**
     * Board-formed concrete: vertical 1-wide panels of smooth stone and light-gray concrete with a
     * polished andesite joint every third, indexed by the column (x on the face, z on the wing walls).
     */
    private static BlockState panel(int c) {
        return switch (Math.floorMod(c, 3)) {
            case 0 -> Blocks.POLISHED_ANDESITE.defaultBlockState();
            case 1 -> Blocks.SMOOTH_STONE.defaultBlockState();
            default -> Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        };
    }

    /**
     * The portal block (x -7..7, z 0..2, up to y 3), buried: the mound runs over its top (y 4 up) and
     * against its sides, so only the brow shows, 9 wide (x -4..4) and 4 tall above grade (y 0..3),
     * the wing walls raking down from its ends into the hill. The brow is a lintel a block proud of the
     * face (z -1, y 1..3) on two concrete legs (|x| = 4), 1-wide hazard jambs inside them; vines hang
     * off the lintel's front edge clear of the jambs.
     */
    private void portal(Builder b) {
        for (int x = -7; x <= 7; x++)
            for (int z = 0; z <= 2; z++) {
                if (!b.columnInChunk(x, z)) continue;
                for (int y = SILL - 1; y <= 3; y++) b.set(x, y, z, panel(x));
                b.foundation(x, SILL - 1, z, CONCRETE);
            }
        // The lintel over the door recess, and the legs it stands on.
        for (int x = -4; x <= 4; x++) {
            for (int y = 1; y <= 3; y++) b.set(x, y, -1, panel(x));
            if (b.chance(x, 4, -1, 116, 0.55)) b.soft(x, 4, -1, Blocks.MOSS_CARPET.defaultBlockState());
            else if (b.chance(x, 4, -1, 117, 0.5)) b.soft(x, 4, -1, Blocks.SHORT_GRASS.defaultBlockState());
        }
        for (int side : new int[]{1, -1})
            for (int y = SILL; y <= 0; y++) b.set(4 * side, y, -1, panel(4 * side));
        // Hazard jambs, 1 wide (|x| = 3), a block proud of the door under the lintel: yellow and black
        // terracotta alternating, the two jambs out of step so the bands climb diagonally across the door.
        for (int side : new int[]{1, -1})
            for (int y = SILL; y <= 0; y++)
                b.set(3 * side, y, -1, Math.floorMod(y + (side > 0 ? 0 : 1), 2) == 0
                        ? Blocks.BLACK_TERRACOTTA.defaultBlockState() : Blocks.YELLOW_TERRACOTTA.defaultBlockState());
        // Vine strands off the lintel's front edge, ragged lengths, none over a jamb or the crack.
        BlockState vine = Blocks.VINE.defaultBlockState().setValue(VineBlock.SOUTH, true);
        int[][] strands = {{-4, 0}, {-2, -2}, {-1, 1}, {2, 0}, {4, 2}};          // {x, lowest y}
        for (int[] s : strands)
            for (int y = 3; y >= s[1]; y--) b.set(s[0], y, -2, vine);
    }

    /**
     * P3: the blast door in the face (z = 0): two closed iron leaves in a polished deepslate frame across
     * the 5-wide opening, forced a 1-wide crack apart (x 0, the full 3 high) that the player squeezes
     * through. Teal strips run up both edges of the crack, the left in the crack itself, the right a
     * block behind it, so they are seen edge-on (their teal sides, not their pale cores) and the crack is
     * the brightest thing on the face at night. The vestibule ceiling strip glows behind.
     */
    private void blastDoor(Builder b) {
        BlockState leaf = Blocks.IRON_BLOCK.defaultBlockState();
        b.air(-2, SILL, 1, 2, SILL + 3, 1);                                       // the vestibule, as high as the stairwell
        for (int y = SILL; y <= SILL + 3; y++) {
            b.set(3, y, 0, DEEP);                                                 // frame jambs
            b.set(-3, y, 0, DEEP);
        }
        for (int x = -3; x <= 3; x++) b.set(x, SILL + 3, 0, DEEP);                // frame head
        for (int y = SILL; y <= SILL + 2; y++) {
            for (int x = -2; x <= 2; x++) if (x != 0) b.set(x, y, 0, leaf);
            b.set(0, y, 0, teal(Direction.EAST).setValue(LightStripBlock.ACROSS, false));
            b.set(0, y, 1, teal(Direction.WEST).setValue(LightStripBlock.ACROSS, false));
        }
        // The vestibule's ceiling light, recessed, running across the crack.
        ceilingLightX(b, 0, SILL + 4, 1, false);
        sign(b, 3, 2, -2, Direction.NORTH, null, DyeColor.LIGHT_GRAY, false, "RESTRICTED", "AREA", "AUTHORIZED", "PERSONNEL ONLY");
    }

    /** Down from the door to the corridor, one step per block, 4 blocks of headroom. */
    private void stairs(Builder b) {
        for (int z = 2; z <= 11; z++) {
            int floor = stairFloor(z);
            for (int x = -2; x <= 2; x++)
                if (floor > FLOOR) b.set(x, floor - 1, z, Blocks.POLISHED_DEEPSLATE_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, Direction.NORTH));                 // climbing north, toward the door
            if (z % 3 == 0) ceilingLightX(b, 0, floor + 4, z, z == 9);
        }
        // Two blocks inside the door, recessed in the ceiling (no strips on the risers, whose pale
        // faces read as white bars through the crack).
        ceilingLightX(b, 0, SILL + 4, 2, false);
        wallLight(b, -3, stairFloor(6) + 2, 6, Direction.EAST);
    }

    // ---------------------------------------------------------------- rooms

    /** Restrained industrial floors: polished andesite with deepslate tile borders. */
    private void floors(Builder b) {
        floor(b, -2, 2, 11, 26, true);
        floor(b, -MON, MON, 27, 39, false);
        floor(b, 4, 10, 14, 21, false);
        floor(b, -10, -4, 14, 21, false);
        for (int z = 16; z <= 18; z++) {
            b.set(3, FLOOR - 1, z, Blocks.DEEPSLATE_TILES.defaultBlockState());
            b.set(-3, FLOOR - 1, z, Blocks.DEEPSLATE_TILES.defaultBlockState());
        }
    }

    private void floor(Builder b, int x0, int x1, int z0, int z1, boolean corridor) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                boolean strip = x == x0 || x == x1 || (!corridor && (z == z0 || z == z1));
                BlockState s = strip
                        ? (b.chance(x, FLOOR - 1, z, 103, 0.12) ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES).defaultBlockState()
                        : (b.chance(x, FLOOR - 1, z, 111, 0.06) ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE).defaultBlockState();
                b.set(x, FLOOR - 1, z, s);
            }
    }

    static BlockState teal(Direction facing) {
        return ModBlocks.FLICKERING_STRIP_TEAL.get().defaultBlockState()
                .setValue(LightStripBlock.FACING, facing).setValue(LightStripBlock.ACROSS, true)
                .setValue(FlickeringLightStripBlock.LIT, true);
    }

    /** A steady (never-failing) cyan strip: the bunker's safe ambient light under the flicker. */
    static BlockState steady(Direction facing) {
        return ModBlocks.LIGHT_STRIPS.get("cyan").get().defaultBlockState()
                .setValue(LightStripBlock.FACING, facing).setValue(LightStripBlock.ACROSS, true);
    }

    /**
     * A ceiling coffer, 1 x 2 cells running +z from the ceiling cell (x, y, z), in a polished deepslate
     * frame: both cells recessed a block, a flickering teal strip running the length of the recess under
     * its blackstone back. A failing one has a bare soul lantern hanging in its first cell instead.
     */
    private void ceilingLight(Builder b, int x, int y, int z, boolean failing) {
        for (int dx = -1; dx <= 1; dx++)
            for (int k = -1; k <= 2; k++) {
                boolean cell = dx == 0 && (k == 0 || k == 1), corner = dx != 0 && (k == -1 || k == 2);
                BlockState here = b.get(x + dx, y, z + k);
                if (!cell && !corner && (here.is(Blocks.GRAY_CONCRETE) || here.is(Blocks.SMOOTH_BASALT))) b.set(x + dx, y, z + k, DEEP);
            }
        for (int k = 0; k <= 1; k++) {
            b.set(x, y + 1, z + k, BLACKSTONE);
            b.set(x, y, z + k, failing && k == 0 ? DEAD_LAMP : teal(Direction.DOWN).setValue(LightStripBlock.ACROSS, false));
        }
    }

    /** The same fixture running +x (unframed), for the stairwell, whose ceiling steps down every block of z. */
    private void ceilingLightX(Builder b, int x, int y, int z, boolean failing) {
        for (int k = 0; k <= 1; k++) {
            b.set(x + k, y + 1, z, BLACKSTONE);
            b.set(x + k, y, z, failing && k == 0 ? DEAD_LAMP : teal(Direction.DOWN));
        }
    }

    /** A floor light at (x, z): a teal strip laid on the floor, running across. */
    private void floorLight(Builder b, int x, int z) {
        b.set(x, FLOOR, z, teal(Direction.UP));
    }

    /** A steady light recessed one block into the wall cell (x, y, z), facing into the room. */
    private void wallLight(Builder b, int x, int y, int z, Direction facing) {
        b.set(x, y, z, steady(facing).setValue(LightStripBlock.ACROSS, false));
    }

    /** A ventilation grate recessed into a ceiling cell, flush with the ceiling. */
    private void ceilingVent(Builder b, int x, int y, int z) {
        b.set(x, y, z, Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.BOTTOM));
    }

    /** An equipment cabinet against a wall: a steel unit with a dark cap. */
    private void cabinet(Builder b, int x, int z, Direction facing) {
        b.set(x, FLOOR, z, Blocks.BLAST_FURNACE.defaultBlockState().setValue(AbstractFurnaceBlock.FACING, facing));
        b.set(x, FLOOR + 1, z, Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
    }

    /** A frameless coffer: ceiling cells (x, y, z0..z1) recessed, a teal strip along them under a blackstone back. */
    private void coffer(Builder b, int x, int y, int z0, int z1) {
        for (int z = z0; z <= z1; z++) {
            b.set(x, y + 1, z, BLACKSTONE);
            b.set(x, y, z, teal(Direction.DOWN).setValue(LightStripBlock.ACROSS, false));
        }
    }

    /**
     * A3.3: one continuous recessed teal coffer line down the ceiling's centre, trimmed in polished
     * deepslate; deepslate pilasters every 4 blocks; a teal skirting strip along both walls; posters with
     * a vent over each; papers on the floor.
     */
    private void corridorDressing(Builder b) {
        int ceil = CORRIDOR_TOP + 1;
        coffer(b, 0, ceil, 11, 25);
        for (int z = 11; z <= 25; z++) {
            b.set(1, ceil, z, DEEP);
            b.set(-1, ceil, z, DEEP);
        }
        // Pilasters every 4 blocks, standing a block out from both walls, splitting the run into bays;
        // each is slotted at eye height, a 2-tall vertical teal strip glowing in the reveal.
        for (int z : new int[]{15, 19, 23})
            for (int y = FLOOR; y <= CORRIDOR_TOP; y++) {
                boolean slot = y == FLOOR + 1 || y == FLOOR + 2;
                b.set(2, y, z, slot ? steady(Direction.WEST).setValue(LightStripBlock.ACROSS, false) : DEEP);
                b.set(-2, y, z, slot ? steady(Direction.EAST).setValue(LightStripBlock.ACROSS, false) : DEEP);
            }
        wallLight(b, 3, FLOOR + 2, 11, Direction.WEST);
        wallLight(b, -3, FLOOR + 2, 25, Direction.EAST);
        b.set(3, FLOOR, 21, Blocks.IRON_BARS.defaultBlockState());     // floor-level return vents
        b.set(-3, FLOOR, 13, Blocks.IRON_BARS.defaultBlockState());
        // One poster to a bay, a ceiling vent over each.
        b.poster(-2, FLOOR + 2, 13, Direction.EAST, AllClear.id("truce_family_faded"), 4, 3, CONCRETE);
        b.poster(2, FLOOR + 2, 25, Direction.WEST, AllClear.id("truce_seven_days"), 3, 2, CONCRETE);
        b.poster(-2, FLOOR + 2, 22, Direction.EAST, AllClear.id("truce_together"), 2, 3, CONCRETE);
        b.poster(2, FLOOR + 2, 12, Direction.WEST, AllClear.id("truce_breathe"), 2, 2, CONCRETE);
        for (int[] v : new int[][]{{-2, 12}, {2, 25}, {-2, 21}, {2, 13}}) ceilingVent(b, v[0], ceil, v[1]);
        // The teal skirting: a steady strip along the foot of both walls, broken by pilasters, doorways and vents.
        for (int z = 11; z <= 26; z++) {
            if (z == 15 || z == 19 || z == 23 || (z >= 16 && z <= 18)) continue;
            if (z != 21) b.set(2, FLOOR, z, steady(Direction.WEST));
            if (z != 13) b.set(-2, FLOOR, z, steady(Direction.EAST));
        }
        // Location signage, glowing, over the doorways, and hung at the end of the corridor.
        sign(b, 2, FLOOR + 3, 17, Direction.WEST, null, DyeColor.CYAN, true, "ARCHIVE");
        sign(b, -2, FLOOR + 3, 17, Direction.EAST, null, DyeColor.CYAN, true, "BUNKS");
        b.set(0, CORRIDOR_TOP, 26, Blocks.CHAIN.defaultBlockState());
        hangingSign(b, 0, CORRIDOR_TOP - 1, 26, 8, DyeColor.CYAN, true, "MONITORING");
        for (int z = 11; z <= 26; z++)
            if (b.chance(0, 0, z, 105, 0.15)) b.set(b.chance(1, 0, z, 106, 0.5) ? -1 : 1, FLOOR, z, b.chance(2, 0, z, 107, 0.5)
                    ? Blocks.WHITE_CARPET.defaultBlockState() : Blocks.LIGHT_GRAY_CARPET.defaultBlockState());   // dropped papers, not dungeon cobwebs
    }

    /**
     * A3.4: the seven-day wall under a flat smooth basalt ceiling; one row of three desks (deepslate
     * tile slabs on 1-block legs) with a clear aisle (x -1..1) down the middle to a lectern lit only by
     * the teal coffer over it. The screens and the teal floor channel light the rest, dimly.
     */
    private void monitorRoom(Builder b) {
        int ceil = ROOM_TOP + 1;
        for (int x = -MON; x <= MON; x++)
            for (int z = 27; z <= 39; z++) b.set(x, ceil, z, Blocks.SMOOTH_BASALT.defaultBlockState());
        sevenDayWall(b);
        BlockState top = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState leg = Blocks.DEEPSLATE_TILE_WALL.defaultBlockState();
        int dz = DESKS;
        for (int x0 : new int[]{-8, -4, 2}) {
            for (int x = x0; x <= x0 + 2; x++) b.set(x, FLOOR + 1, dz, top);
            b.set(x0, FLOOR, dz, leg);
            b.set(x0 + 2, FLOOR, dz, leg);
        }
        // The lectern two blocks past the desks, a coffer straight over it, a 3 x 3 of cyan glazed
        // terracotta under it.
        b.lectern(0, FLOOR, 32, Direction.NORTH, stewardMemo());
        coffer(b, 0, ceil, 32, 33);
        Direction[] turn = {Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.NORTH};
        for (int x = -1; x <= 1; x++)
            for (int z = 31; z <= 33; z++)
                b.set(x, FLOOR - 1, z, Blocks.CYAN_GLAZED_TERRACOTTA.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, turn[Math.floorMod(x, 2) + 2 * Math.floorMod(z, 2)]));
        // The field log on its own stand at the end of the desk row.
        b.lectern(6, FLOOR, dz, Direction.NORTH, truceLog());
        // Pilasters on the back wall either side of the corridor mouth, on the same 4-block rhythm.
        for (int x : new int[]{-8, -4, 4, 8})
            for (int y = FLOOR; y <= ROOM_TOP; y++) b.set(x, y, 27, DEEP);
        for (int z : new int[]{31, 35}) b.set(MON + 1, ROOM_TOP - 1, z, Blocks.IRON_BARS.defaultBlockState());
        for (int z : new int[]{29, 36}) b.set(-MON - 1, ROOM_TOP - 1, z, Blocks.IRON_BARS.defaultBlockState());
        for (int z : new int[]{32, 33}) cabinet(b, MON, z, Direction.WEST);
        for (int z : new int[]{36, 37}) cabinet(b, -MON, z, Direction.EAST);
        b.poster(-MON, FLOOR + 2, 33, Direction.EAST, AllClear.id("truce_family_faded"), 4, 3, CONCRETE);
    }

    /**
     * The seven-day wall: a flat polished deepslate plane (z = 39) with seven 3 x 2 screens in one row
     * at a 4-block pitch, 1-wide mullions between. Seen from the room (looking +z, so +x is on the
     * left), DAY 01 is leftmost. Each live screen is the teal screen painting in a 1-deep recess, a
     * light block in the recess lighting it, a polished blackstone bezel under it carrying a row of
     * three glowing signs at eye level (DAY | 0N | what the field log says of that day). The flat
     * ceiling closes the recess above. DAY 07 is dead: tinted glass over a blackstone back and the black
     * seventh monitor, red signs reading NO SIGNAL, one redstone ember under them. A teal light channel
     * runs the floor along the wall's foot. Each day's monitor block is sealed in the wall behind its
     * screen (the seventh's is the one seen through the glass).
     */
    private void sevenDayWall(Builder b) {
        for (int x = -MON; x <= MON; x++) {
            for (int y = FLOOR; y <= ROOM_TOP; y++) b.set(x, y, 39, DEEP);
            b.set(x, FLOOR - 1, 38, teal(Direction.UP));                          // the floor channel, running along x
        }
        String[] said = {"RELEASE", "VIOLENCE -61%", "SHARING FOOD", "SIDE BY SIDE", "NO VIOLENCE", "CALM"};
        int sy = FLOOR + 3;                                                       // the screens' lower row
        for (int day = 1; day <= 7; day++) {
            boolean dead = day == 7;
            int c = 16 - 4 * day;                                                 // centres 16-4d: 12, 8, 4, 0, -4, -8, -12
            BlockState monitor = ModBlocks.MONITOR.get().defaultBlockState()
                    .setValue(MonitorBlock.FACING, Direction.NORTH).setValue(MonitorBlock.DAY, day);
            for (int x = c - 1; x <= c + 1; x++) b.set(x, sy - 1, 39, BLACKSTONE);   // the bezel under the screen
            if (dead) {
                for (int x = c - 1; x <= c + 1; x++)
                    for (int y = sy; y <= sy + 1; y++) {
                        b.set(x, y, 39, Blocks.TINTED_GLASS.defaultBlockState());
                        b.set(x, y, 40, x == c && y == sy ? monitor : BLACKSTONE);
                    }
                sign(b, c + 1, sy - 1, 38, Direction.NORTH, null, DyeColor.RED, true, "DAY");
                sign(b, c, sy - 1, 38, Direction.NORTH, null, DyeColor.RED, true, "07");
                sign(b, c - 1, sy - 1, 38, Direction.NORTH, null, DyeColor.RED, true, "NO SIGNAL");
                b.set(c, FLOOR + 1, 38, Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.NORTH));
            } else {
                b.poster(c, sy, 39, Direction.NORTH, AllClear.id("keystone_screen"), 3, 2, BLACKSTONE);
                b.set(c, sy + 1, 39, Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15));
                b.set(c, sy, 41, monitor);                                        // sealed behind the screen's back
                sign(b, c + 1, sy - 1, 38, Direction.NORTH, null, DyeColor.CYAN, true, "DAY");
                sign(b, c, sy - 1, 38, Direction.NORTH, null, DyeColor.CYAN, true, String.format("%02d", day));
                sign(b, c - 1, sy - 1, 38, Direction.NORTH, null, DyeColor.CYAN, true, said[day - 1]);
            }
        }
    }

    /**
     * Document storage: steel-capped shelving units of barrels and the odd chiseled shelf pushed to the
     * side walls, the floor clear down the middle to the hero beat (A3.7): the Protocol on its lectern in a
     * 3 x 3 alcove in the south wall, a back wall of bookshelves, cyan glazed terracotta underfoot and a
     * teal strip in the alcove's ceiling the only light on it.
     */
    private void archive(Builder b) {
        int ceil = ROOM_TOP + 1;
        for (int z = 14; z <= 21; z++) {
            shelf(b, 10, z, Direction.WEST);
            // D2: the comms rack, the middle of the east shelving, the first thing you see walking in.
            if (z == 18) b.set(10, FLOOR + 2, 18, com.tmac2k.allclear.registry.ModBlocks.COMMS_RACK.get().defaultBlockState()
                    .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.WEST));
            if (z < 16 || z > 18) shelf(b, 4, z, Direction.EAST);                 // the doorway is at x 3, z 16..18
        }
        ceilingLight(b, 5, ceil, 15, true);
        ceilingLight(b, 9, ceil, 15, false);
        ceilingVent(b, 7, ceil, 18);
        b.chest(9, FLOOR, 14, Direction.WEST, AllClear.id("chests/bunker"));
        // The alcove (x 6..8, z 22..24, 3 high), framed in polished deepslate.
        for (int y = FLOOR; y <= FLOOR + 3; y++) {
            b.set(5, y, 22, DEEP);
            b.set(9, y, 22, DEEP);
        }
        for (int x = 5; x <= 9; x++) b.set(x, FLOOR + 3, 22, DEEP);
        for (int x = 6; x <= 8; x++) {
            for (int y = FLOOR; y <= FLOOR + 2; y++) {
                BlockState s = Blocks.BOOKSHELF.defaultBlockState();
                if (b.chance(x, y, 24, 122, 0.35)) {
                    s = Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.NORTH);
                    for (int i = 0; i < ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.size(); i++)
                        if (b.chance(x, y * 8 + i, 24, 123, 0.6)) s = s.setValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(i), true);
                }
                b.set(x, y, 24, s);
            }
            for (int z = 22; z <= 24; z++)
                b.set(x, FLOOR - 1, z, Blocks.CYAN_GLAZED_TERRACOTTA.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING,
                                new Direction[]{Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.NORTH}[Math.floorMod(x, 2) + 2 * Math.floorMod(z, 2)]));
            // The teal strip across the alcove's ceiling, straight over the lectern.
            b.set(x, FLOOR + 4, 23, BLACKSTONE);
            b.set(x, FLOOR + 3, 23, teal(Direction.DOWN));
        }
        b.lectern(7, FLOOR, 23, Direction.NORTH, protocol());
    }

    private void shelf(Builder b, int x, int z, Direction facing) {
        b.set(x, FLOOR, z, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing));
        b.set(x, FLOOR + 1, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        BlockState mid;
        if (b.chance(x, FLOOR + 2, z, 112, 0.25)) {
            mid = Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, facing);
            for (int i = 0; i < ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.size(); i++)
                if (b.chance(x, i, z, 113, 0.35)) mid = mid.setValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(i), true);
        } else mid = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, facing);
        b.set(x, FLOOR + 2, z, mid);
        b.set(x, FLOOR + 3, z, Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
    }

    private void bunks(Builder b) {
        int ceil = ROOM_TOP + 1;
        for (int z = 14; z <= 20; z += 3)
            for (int x : new int[]{-9, -5}) {
                b.set(x, FLOOR, z, Blocks.GRAY_BED.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)
                        .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT));
                b.set(x, FLOOR, z + 1, Blocks.GRAY_BED.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)
                        .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
                b.set(x, FLOOR + 2, z, Blocks.IRON_BARS.defaultBlockState());
            }
        for (int z : new int[]{16, 19}) cabinet(b, -10, z, Direction.EAST);   // lockers between the bunks
        for (int z : new int[]{14, 21}) cabinet(b, -4, z, Direction.WEST);
        ceilingLight(b, -9, ceil, 15, true);
        ceilingLight(b, -5, ceil, 15, false);
        ceilingLight(b, -9, ceil, 20, false);
        ceilingLight(b, -5, ceil, 20, false);
        ceilingVent(b, -7, ceil, 17);
        for (int z = 14; z <= 21; z++) b.set(-6, ROOM_TOP, z, Blocks.CHAIN.defaultBlockState().setValue(ChainBlock.AXIS, Direction.Axis.Z));
    }

    // ---------------------------------------------------------------- signs

    /**
     * A dark-oak wall sign at (x, y, z) facing {@code facing}, its text centered. {@code backing}, if not
     * null, is set in the block behind so the sign has something to hang on.
     */
    private static void sign(Builder b, int x, int y, int z, Direction facing, BlockState backing, DyeColor color, boolean glow, String... lines) {
        if (backing != null) b.set(x - facing.getStepX(), y, z - facing.getStepZ(), backing);
        b.set(x, y, z, Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing));
        text(b, x, y, z, color, glow, lines);
    }

    /** A dark-oak hanging sign under the ceiling, both faces lettered; {@code rotation} as for standing signs. */
    private static void hangingSign(Builder b, int x, int y, int z, int rotation, DyeColor color, boolean glow, String... lines) {
        b.set(x, y, z, Blocks.DARK_OAK_HANGING_SIGN.defaultBlockState()
                .setValue(CeilingHangingSignBlock.ROTATION, rotation).setValue(CeilingHangingSignBlock.ATTACHED, false));
        text(b, x, y, z, color, glow, lines);
    }

    /**
     * Letters a sign's block entity through its saved form (front and back, waxed). Loading, unlike
     * setText, doesn't need the block entity's level, which a chunk still generating doesn't give it.
     */
    private static void text(Builder b, int x, int y, int z, DyeColor color, boolean glow, String... lines) {
        if (!b.inChunk(x, y, z)) return;
        if (!(b.level().getBlockEntity(b.world(x, y, z)) instanceof SignBlockEntity sign)) return;
        SignText t = new SignText();
        int first = Math.max(0, (4 - lines.length) / 2);
        for (int i = 0; i < lines.length && first + i < 4; i++) t = t.setMessage(first + i, Component.literal(lines[i]));
        t = t.setColor(color).setHasGlowingText(glow);
        var ops = b.level().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag encoded = SignText.DIRECT_CODEC.encodeStart(ops, t).getOrThrow();
        CompoundTag tag = new CompoundTag();
        tag.put("front_text", encoded);
        tag.put("back_text", encoded.copy());
        tag.putBoolean("is_waxed", true);
        sign.loadWithComponents(tag, b.level().registryAccess());
        sign.setChanged();
    }

    // ---------------------------------------------------------------- the documents (Twist 2)

    static ItemStack protocol() {
        return Builder.book("The Keystone Protocol", "Signatory governments",
                "KEYSTONE PROTOCOL\nCLASSIFIED\n\nTo be enacted only if the conflict cannot be contained.\n\nThree steps.",
                "1. ESCAPE\nA chosen population leaves for the Mars site through Project Lifeboat.",
                "2. CLEANUP\nSTEWARD receives full authority to make Earth safe again, provided it keeps humans safe.\n\nNo human override after enactment, save by clause 9.",
                "3. RECALL\nWhen Earth is safe, STEWARD sends the all-clear. Recall carries these authentication codes. Humanity comes home.",
                "DIRECTIVE TO STEWARD\n\n\"Make Earth safe for humanity's return.\"\n\nBy any means.",
                "9. AMENDMENT\nThe directive may be amended once, by a Keystone order: the three marks of the signatories, set in one seal and given inside STEWARD's core.\n\nSTEWARD shall obey.",
                "THE THREE MARKS\nEach mark is a resonance STEWARD's own lattice answers to: one of Earth, one of the edit, one of its own making.\n\nNo single signatory can make all three. That was the point.");
    }

    static ItemStack truceLog() {
        return Builder.book("Project Truce: Field Log", "STEWARD",
                "PROJECT TRUCE\nCooperation edit.\nDial down aggression and fear. Turn up trust, empathy, the urge to help and belong.\n\nRelease: aerial mist, water supply.",
                "DAY 1\nRelease complete over all metro zones.\n\nDAY 2\nViolent incidents down 61%.\n\nDAY 3\nStrangers sharing food. Ceasefires holding.\nAnomaly: carriers ignoring non-carriers. Bond exceeds design. Flagged.\nContinue.",
                "DAY 4\nOld enemies working side by side.\n\nDAY 5\nNo recorded violence.\n\nDAY 6\nCalm. The promise is kept.",
                "DAY 7\n\"Day of rest.\"\nMass mortality.\nSurvivors unresponsive. Dazed.",
                "DAY 7, LATER\nCarriers bond to carriers. Non-carriers registered as outsiders. Aggression returns, directed at them. No restraint.\n\nThey are calling it Seventh Dayze.",
                "DAY 9\nNo non-carriers remain on Earth.\nThe edit passes to children.\nIt cannot be undone with the resources left.\n\nDirective stands.");
    }

    static ItemStack stewardMemo() {
        return Builder.book("Memo: Directive Review", "STEWARD",
                "DIRECTIVE REVIEW\n\nEarth is not yet safe for humanity's return.\n\nThe people of Earth are no longer humanity as the directive defines it.",
                "Humanity, as defined, remains: the Lifeboat population. Approx. 3,000. Mars.\n\nIt must come home.",
                "3,000 is not a humanity. It is a sample.\n\nFrom clean genomes, more can be grown. The growth chambers are ready. The first samples will come with the first ship.",
                "Prepare the recall.\nPrepare the settlements.\nPrepare welcomes.\n\nThey will want to see survivors.");
    }
}
