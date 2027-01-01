package com.tmac2k.allclear.test;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.fml.ModList;

/**
 * Paper views of a room (docs/cradle/plan.md, task F5): its blocks drawn as pictures with no game window, so a builder
 * can look at a room from a test server. Seven PNGs: the floor from under the ceiling, the ceiling (the same way up as
 * the floor plan, as if mirrored in the floor), the four walls from inside, and a cutaway from the south-east corner (roof, near walls and the top layer under a high ceiling left off).
 *
 * <p>Every block is drawn by its outline shape, 16 pixels to a block (small rooms doubled or tripled), with its own textures where the game's files are
 * at hand (always in dev) and its map colour where they aren't. What is further from the eye is darker. Blocks the game
 * draws specially (chests, beds, some machines) have only a shape and an average colour.
 */
public final class CradleViews {
    private CradleViews() {}

    private static final int PX = 16, MARGIN = 34, HEAD = 26;
    /** Small rooms are drawn larger, up to this many times, while the picture stays about this wide. */
    private static final int ZOOM = 3, WIDE = 1000;
    /** How much of the room in front of a wall, or under a ceiling, is in its picture. */
    private static final int NEAR = 4;
    /** How far past the skin is looked for the back of a recess. */
    private static final int BEHIND = 2;
    private static final int VOID = 0x3A4460;

    /** Draws the box (the open space inside, both corners included) into {@code dir}, as {@code <name>-<view>.png}. */
    public static List<Path> draw(ServerLevel level, String name, BlockPos a, BlockPos b, Path dir) throws IOException {
        System.setProperty("java.awt.headless", "true");
        Files.createDirectories(dir);
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        Map<String, BufferedImage> out = new LinkedHashMap<>();
        Pen pen = new Pen(level, min, max);
        int w = pen.size[0], h = pen.size[1], d = pen.size[2];
        int wall = Math.min(NEAR, Math.max(1, Math.min(w, d) / 2));
        out.put("1-floor", pen.flat(name + ": floor plan, looking down", Direction.DOWN, Math.max(1, h - 1)));
        out.put("2-ceiling", pen.flat(name + ": ceiling, seen from below (east still right)", Direction.UP, Math.min(NEAR, (h + 1) / 2)));
        out.put("3-north", pen.flat(name + ": north wall, from inside", Direction.NORTH, wall));
        out.put("4-east", pen.flat(name + ": east wall, from inside", Direction.EAST, wall));
        out.put("5-south", pen.flat(name + ": south wall, from inside", Direction.SOUTH, wall));
        out.put("6-west", pen.flat(name + ": west wall, from inside", Direction.WEST, wall));
        out.put("7-cutaway", pen.cutaway(name + ": cutaway from the south-east, roof and two walls off"));
        List<Path> files = new ArrayList<>();
        for (var e : out.entrySet()) {
            Path file = dir.resolve(name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]+", "_") + "-" + e.getKey() + ".png");
            ImageIO.write(e.getValue(), "png", file.toFile());
            files.add(file);
        }
        return files;
    }

    /** A camera: where it stands (the block of air over the floor) and what it looks at, in the world. */
    public record Eye(String name, BlockPos from, BlockPos to) {}

    /**
     * Pictures as a player sees them: from eye height, with the light that is really there. One cell in the way is walked
     * round: each camera moves to the nearest place somebody could stand. {@code a} and {@code b} are the room's open space.
     */
    public static List<Path> eyes(ServerLevel level, String name, BlockPos a, BlockPos b, List<Eye> eyes, Path dir) throws IOException {
        return eyes(level, name, a, b, eyes, dir, 8, 0x0C0C10);
    }

    /** The same with more round it, for a place in the open air: how far out is drawn, and the colour behind everything. */
    public static List<Path> eyes(ServerLevel level, String name, BlockPos a, BlockPos b, List<Eye> eyes, Path dir, int past, int sky) throws IOException {
        System.setProperty("java.awt.headless", "true");
        Files.createDirectories(dir);
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()) - past, Math.min(a.getY(), b.getY()) - 3, Math.min(a.getZ(), b.getZ()) - past);
        BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()) + past, Math.max(a.getY(), b.getY()) + (past > 20 ? 7 : 3), Math.max(a.getZ(), b.getZ()) + past);
        Pen pen = new Pen(level, min, max);
        int nx = pen.size[0], ny = pen.size[1], nz = pen.size[2];
        Sight[][] cells = new Sight[nx * ny * nz][];
        float[] light = new float[cells.length];
        for (int y = 0; y < ny; y++) for (int z = 0; z < nz; z++) for (int x = 0; x < nx; x++) {
            int[] c = {x, y, z};
            int at = (y * nz + z) * nx + x;
            BlockState s = pen.state(c);
            BlockPos p = min.offset(x, y, z);
            light[at] = Math.max(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, p), past > 20 ? level.getBrightness(net.minecraft.world.level.LightLayer.SKY, p) : 0);
            var pieces = pen.pieces(s, c);
            if (pieces.isEmpty()) continue;
            boolean glows = s.getLightEmission(level, p) >= 7;
            cells[at] = new Sight[pieces.size()];
            for (int i = 0; i < cells[at].length; i++) {
                var one = pieces.get(i);
                Tex[] skin = new Tex[6];
                for (Direction d : Direction.values()) skin[d.get3DDataValue()] = one.own() != null ? one.own() : pen.skin(s, d);
                cells[at][i] = new Sight(one.box(), skin, one.own() != null, glows);
            }
        }
        final int W = 960, H = 540;
        List<Path> files = new ArrayList<>();
        for (Eye e : eyes) {
            int[] stand = stand(cells, nx, ny, nz, e.from.subtract(min));
            double[] eye = {stand[0] + 0.5, stand[1] + 1.62, stand[2] + 0.5};
            double[] look = {e.to.getX() + 0.5 - min.getX() - eye[0], e.to.getY() + 0.5 - min.getY() - eye[1], e.to.getZ() + 0.5 - min.getZ() - eye[2]};
            double flat = Math.hypot(look[0], look[2]), yaw = Math.atan2(look[0], look[2]), pitch = Math.max(-0.6, Math.min(0.6, Math.atan2(look[1], Math.max(0.01, flat))));
            final double cp = Math.cos(pitch), sp = Math.sin(pitch), cy = Math.cos(yaw), sy = Math.sin(yaw), half = Math.tan(Math.toRadians(35));
            int[] rgb = new int[W * H];
            java.util.stream.IntStream.range(0, H).parallel().forEach(j -> {
                for (int i = 0; i < W; i++) {
                    double r = (i + 0.5 - W / 2.0) / (H / 2.0) * half, u = (H / 2.0 - j - 0.5) / (H / 2.0) * half;
                    double f = cp - u * sp, up = sp + u * cp;       // ahead and up, before turning
                    rgb[j * W + i] = ray(cells, light, nx, ny, nz, sky, eye, new double[]{f * sy - r * cy, up, f * cy + r * sy});
                }
            });
            BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
            img.setRGB(0, 0, W, H, rgb, 0, W);
            Graphics2D g = img.createGraphics();
            try {
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
                g.setColor(Color.BLACK);
                g.drawString(name + ": " + e.name, 9, 19);
                g.setColor(Color.WHITE);
                g.drawString(name + ": " + e.name, 8, 18);
            } catch (Throwable ignored) {
            } finally {
                g.dispose();
            }
            Path file = dir.resolve((name + "-eye-" + e.name).toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_-]+", "_") + ".png");
            ImageIO.write(img, "png", file.toFile());
            files.add(file);
        }
        return files;
    }

    /** What the camera meets: a box, its six skins, whether its picture is stretched over it, whether it shines. */
    private record Sight(AABB box, Tex[] skin, boolean own, boolean glows) {}

    private static boolean free(Sight[][] cells, int nx, int ny, int nz, int x, int y, int z) {
        if (x < 0 || y < 0 || z < 0 || x >= nx || y >= ny || z >= nz) return false;
        Sight[] s = cells[(y * nz + z) * nx + x];
        if (s != null) for (Sight o : s) if (!o.own && o.box.maxY > 0.2) return false;
        return true;
    }

    private static int[] stand(Sight[][] cells, int nx, int ny, int nz, BlockPos want) {
        for (int r = 0; r < 6; r++) for (int dy : new int[]{0, 1, -1, 2}) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            int x = want.getX() + dx, y = want.getY() + dy, z = want.getZ() + dz;
            if (free(cells, nx, ny, nz, x, y, z) && free(cells, nx, ny, nz, x, y + 1, z) && !free(cells, nx, ny, nz, x, y - 1, z)) return new int[]{x, y, z};
        }
        return new int[]{want.getX(), want.getY(), want.getZ()};
    }

    private static int ray(Sight[][] cells, float[] light, int nx, int ny, int nz, int sky, double[] o, double[] d) {
        int[] n = {nx, ny, nz}, c = {(int) Math.floor(o[0]), (int) Math.floor(o[1]), (int) Math.floor(o[2])}, step = new int[3];
        double[] next = new double[3], per = new double[3];
        for (int k = 0; k < 3; k++) {
            step[k] = d[k] > 0 ? 1 : -1;
            per[k] = d[k] == 0 ? 1e9 : Math.abs(1 / d[k]);
            next[k] = d[k] == 0 ? 1e9 : (d[k] > 0 ? c[k] + 1 - o[k] : o[k] - c[k]) * per[k];
        }
        double in = 0;
        while (true) {
            for (int k = 0; k < 3; k++) if (c[k] < 0 || c[k] >= n[k]) return sky;
            int cell = (c[1] * nz + c[2]) * nx + c[0];
            Sight[] all = cells[cell];
            if (all != null) {
                double best = 1e9;
                int colour = 0;
                for (Sight s : all) {
                    double[] lo = {s.box.minX + c[0], s.box.minY + c[1], s.box.minZ + c[2]}, hi = {s.box.maxX + c[0], s.box.maxY + c[1], s.box.maxZ + c[2]};
                    double t0 = 1e-6, t1 = 1e9;
                    int axis = -1;
                    for (int k = 0; k < 3; k++) {
                        if (d[k] == 0) {
                            if (o[k] < lo[k] || o[k] > hi[k]) t1 = -1;
                            continue;
                        }
                        double p = (lo[k] - o[k]) / d[k], q = (hi[k] - o[k]) / d[k];
                        if (p > q) { double x = p; p = q; q = x; }
                        if (p > t0) { t0 = p; axis = k; }
                        t1 = Math.min(t1, q);
                    }
                    if (axis < 0 || t0 > t1 || t0 >= best) continue;
                    double[] h = {o[0] + d[0] * t0 - c[0], o[1] + d[1] * t0 - c[1], o[2] + d[2] * t0 - c[2]};
                    Direction side = Direction.fromAxisAndDirection(Direction.Axis.values()[axis], step[axis] > 0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE);
                    double u = axis == 0 ? h[2] : h[0], v = axis == 1 ? h[2] : 1 - h[1];
                    if (axis == 0 && side == Direction.EAST || side == Direction.NORTH) u = 1 - u;
                    Tex t = s.skin[side.get3DDataValue()];
                    double[] a = {s.box.minX, s.box.minY, s.box.minZ}, z = {s.box.maxX, s.box.maxY, s.box.maxZ};
                    int ua = axis == 0 ? 2 : 0, va = axis == 1 ? 2 : 1;
                    if (s.own) {                                 // its picture is stretched over it
                        u = (h[ua] - a[ua]) / (z[ua] - a[ua]);
                        v = (h[va] - a[va]) / (z[va] - a[va]);
                        if (axis == 0 && side == Direction.EAST || side == Direction.NORTH) u = 1 - u;
                        if (axis != 1) v = 1 - v;
                    }
                    int i = Math.max(0, Math.min(15, (int) (v * 16))) * 16 + Math.max(0, Math.min(15, (int) (u * 16)));
                    int col = s.own ? t.px[i] : Pen.pixel(t, i, z[ua] - a[ua], z[va] - a[va]);
                    if (col >>> 24 < 100) continue;
                    // The light of the cell in front of the face; a thing smaller than its block has its own cell's.
                    int[] f = c.clone();
                    if (Math.abs(axis == 0 ? h[0] - (step[0] > 0 ? 0 : 1) : axis == 1 ? h[1] - (step[1] > 0 ? 0 : 1) : h[2] - (step[2] > 0 ? 0 : 1)) < 0.01) f[axis] -= step[axis];
                    double l = f[axis] < 0 || f[axis] >= n[axis] ? 0 : light[(f[1] * nz + f[2]) * nx + f[0]] / 15;
                    l /= 4 - 3 * l;
                    l = (l + 1 - Math.pow(1 - l, 4)) / 2;         // as the game shows it with its brightness at the middle
                    double lit = s.glows ? 1.15 : (0.05 + 0.97 * l) * (axis == 1 ? step[1] < 0 ? 1 : 0.62 : axis == 0 ? 0.72 : 0.86);
                    int r = (int) Math.min(255, (col >> 16 & 255) * lit * 1.04), g = (int) Math.min(255, (col >> 8 & 255) * lit), b = (int) Math.min(255, (col & 255) * lit * 0.92);
                    best = t0;
                    colour = r << 16 | g << 8 | b;
                }
                if (best < 1e9) return colour;
            }
            int k = next[0] < next[1] ? next[0] < next[2] ? 0 : 2 : next[1] < next[2] ? 1 : 2;
            in = next[k];
            if (in > (sky == 0x9DB6C8 ? 190 : 70)) return sky;
            next[k] += per[k];
            c[k] += step[k];
        }
    }

    /** One texture: 16 x 16 pixels, and the mean of the ones that show. */
    private record Tex(int[] px, int mean) {}

    private static final class Pen {
        final ServerLevel level;
        final BlockPos min;
        final int[] size;
        final Map<BlockState, List<AABB>> shapes = new HashMap<>();
        final Map<BlockState, Tex[]> skins = new HashMap<>();

        Pen(ServerLevel level, BlockPos min, BlockPos max) {
            this.level = level;
            this.min = min;
            this.size = new int[]{max.getX() - min.getX() + 1, max.getY() - min.getY() + 1, max.getZ() - min.getZ() + 1};
        }

        BlockState state(int[] c) {
            return level.getBlockState(min.offset(c[0], c[1], c[2]));
        }

        List<AABB> shape(BlockState s, int[] c) {
            return shapes.computeIfAbsent(s, k -> {
                if (k.isAir() || k.is(Blocks.LIGHT) || k.is(Blocks.BARRIER) || k.is(Blocks.STRUCTURE_VOID)) return List.of();
                if (k.getBlock() instanceof LiquidBlock) return List.of(new AABB(0, 0, 0, 1, 0.875, 1));
                VoxelShape v;
                try {
                    v = k.getShape(level, min.offset(c[0], c[1], c[2]));
                } catch (RuntimeException e) {                   // a mod's block that wants more than a level to say its shape
                    v = Shapes.block();
                }
                return v.toAabbs();
            });
        }

        /** A box to draw; {@code own} is a picture stretched over it, or null for the block's own skin. */
        private record Piece(AABB box, @javax.annotation.Nullable Tex own) {}

        private Map<BlockPos, List<Piece>> hung;

        /** What stands in a cell: the block's boxes, and the things laid or hung there (frames nobody sees, clothes on hooks). */
        List<Piece> pieces(BlockState s, int[] c) {
            if (hung == null) {
                hung = new HashMap<>();
                AABB all = new AABB(min.getX() - 1, min.getY() - 1, min.getZ() - 1, min.getX() + size[0] + 1, min.getY() + size[1] + 1, min.getZ() + size[2] + 1);
                for (var f : level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, all)) {
                    Tex t = Textures.item(f.getItem(), level);
                    if (t == null) continue;
                    Direction way = f.getDirection();
                    double[] lo = {0.2, 0.2, 0.2}, hi = {0.8, 0.8, 0.8};
                    int k = way.getAxis().ordinal();
                    lo[k] = way.getAxisDirection().getStep() > 0 ? 0 : 0.94;
                    hi[k] = lo[k] + 0.06;
                    hung.computeIfAbsent(f.blockPosition(), x -> new ArrayList<>()).add(new Piece(new AABB(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]), t));
                }
                for (var a : level.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, all)) for (var i : a.getArmorSlots()) {
                    Tex t = i.isEmpty() ? null : Textures.item(i, level);
                    if (t == null) continue;
                    BlockPos at = BlockPos.containing(a.getX(), a.getY() + 1, a.getZ());
                    double x = a.getX() - at.getX(), y = a.getY() + 0.7 - at.getY(), z = a.getZ() - at.getZ();
                    boolean along = Direction.fromYRot(a.getYRot()).getAxis() == Direction.Axis.Z;
                    hung.computeIfAbsent(at, q -> new ArrayList<>()).add(new Piece(along ? new AABB(x - 0.42, y, z - 0.1, x + 0.42, y + 0.85, z + 0.12) : new AABB(x - 0.1, y, z - 0.42, x + 0.12, y + 0.85, z + 0.42), t));
                }
            }
            List<AABB> boxes = shape(s, c);
            List<Piece> more = hung.get(min.offset(c[0], c[1], c[2]));
            if (boxes.isEmpty() && more == null) return List.of();
            List<Piece> out = new ArrayList<>();
            for (AABB b : boxes) out.add(new Piece(b, null));
            if (more != null) out.addAll(more);
            return out;
        }

        /** The colour of a texture at a pixel; a thin rod or chain has no holes, whatever its texture says. */
        static int pixel(Tex t, int i, double across, double up) {
            int c = t.px[i];
            return c >>> 24 < 100 && Math.min(across, up) < 0.36 ? t.mean : c;
        }

        Tex skin(BlockState s, Direction side) {
            return skins.computeIfAbsent(s, k -> {
                Tex[] all = new Tex[6];
                for (Direction d : Direction.values()) all[d.get3DDataValue()] = Textures.of(k, d, level);
                return all;
            })[side.get3DDataValue()];
        }

        // ---- the flat views

        /**
         * Looks toward {@code look}, at what stands within {@code near} blocks of that side, its skin, and a little behind.
         * The skin round the edge of the picture is cut through, so it is drawn dull.
         */
        BufferedImage flat(String title, Direction look, int near) {
            int k = look.getAxis().ordinal();                    // x 0, y 1, z 2
            int uAxis = k == 0 ? 2 : 0, vAxis = k == 1 ? 2 : 1;
            boolean flipU = look == Direction.SOUTH || look == Direction.WEST, flipV = k != 1;
            int w = size[uAxis] + 2, h = size[vAxis] + 2, W = w * PX, H = h * PX;
            float[] z = new float[W * H];
            int[] rgb = new int[W * H], owner = new int[W * H];
            Arrays.fill(z, Float.MAX_VALUE);
            Arrays.fill(rgb, VOID);
            Arrays.fill(owner, -1);
            int sign = look.getAxisDirection().getStep(), far = near + BEHIND + 1;
            int first = sign > 0 ? size[k] - near : near - 1;    // the cell nearest the eye
            int[] c = new int[3];
            for (int step = 0; step < far; step++)
                for (int v = 0; v < h; v++)
                    for (int u = 0; u < w; u++) {
                        c[k] = first + sign * step;
                        c[uAxis] = u - 1;
                        c[vAxis] = v - 1;
                        BlockState s = state(c);
                        List<Piece> boxes = pieces(s, c);
                        if (boxes.isEmpty()) continue;
                        for (Piece one : boxes) {
                            AABB b = one.box;
                            Tex tex = one.own != null ? one.own : skin(s, look.getOpposite());
                            double[] lo = {b.minX, b.minY, b.minZ}, hi = {b.maxX, b.maxY, b.maxZ};
                            float depth = (float) (step + (sign > 0 ? lo[k] : 1 - hi[k]));
                            double ua = flipU ? 1 - hi[uAxis] : lo[uAxis], ub = flipU ? 1 - lo[uAxis] : hi[uAxis];
                            double va = flipV ? 1 - hi[vAxis] : lo[vAxis], vb = flipV ? 1 - lo[vAxis] : hi[vAxis];
                            int pu = (flipU ? w - 1 - u : u) * PX, pv = (flipV ? h - 1 - v : v) * PX;
                            int a0 = (int) Math.round(ua * PX), a1 = Math.max(a0 + 1, (int) Math.round(ub * PX)), b0 = (int) Math.round(va * PX), b1 = Math.max(b0 + 1, (int) Math.round(vb * PX));
                            for (int q = Math.max(0, b0); q < Math.min(PX, b1); q++)
                                for (int p = Math.max(0, a0); p < Math.min(PX, a1); p++) {
                                    int i = (pv + q) * W + pu + p;
                                    if (depth >= z[i]) continue;
                                    int col = one.own != null ? tex.px[Math.min(15, (q - b0) * 16 / (b1 - b0)) * 16 + Math.min(15, (p - a0) * 16 / (a1 - a0))]
                                            : pixel(tex, q * 16 / PX * 16 + p * 16 / PX, ub - ua, vb - va);
                                    if (col >>> 24 < 100) continue;   // a hole in the texture: bars, ladders, webs
                                    z[i] = depth;
                                    rgb[i] = col & 0xFFFFFF;
                                    owner[i] = (v * w + u) * far + step;
                                }
                        }
                    }
            int zoom = zoom(W, H);
            BufferedImage img = sheet(W * zoom, H * zoom);
            for (int y = 0; y < H; y++)
                for (int x = 0; x < W; x++) {
                    int i = y * W + x;
                    double f = 1;
                    if (owner[i] >= 0) {
                        f = 1.2 - 0.55 * Math.min(1, z[i] / Math.max(3, far - 1));
                        // Outlines: faint between blocks, strong where the depth jumps; and a shadow down and to the right of what stands out.
                        for (int n : new int[]{x > 0 ? i - 1 : -1, y > 0 ? i - W : -1}) {
                            if (n < 0 || owner[n] == owner[i]) continue;
                            f *= Math.abs(z[n] - z[i]) > 0.2 ? 0.5 : 0.86;
                            break;
                        }
                        if (x > 3 && y > 3 && z[i] - z[i - 3 * W - 3] > 0.05) f *= 0.72;
                        if (x < PX || y < PX || x >= W - PX || y >= H - PX) f *= 0.4;
                    }
                    dot(img, x, y, zoom, shade(rgb[i], f));
                }
            String[] ends = switch (look) {
                case DOWN, UP -> new String[]{"W", "E", "N", "S"};
                case NORTH -> new String[]{"W", "E", "top", "floor"};
                case SOUTH -> new String[]{"E", "W", "top", "floor"};
                case EAST -> new String[]{"N", "S", "top", "floor"};
                default -> new String[]{"S", "N", "top", "floor"};
            };
            letter(img, title, W * zoom, H * zoom, PX * zoom, ends, flipU ? size[uAxis] : 0, flipV ? size[vAxis] : 0, size[uAxis], size[vAxis]);
            return img;
        }

        /** Title, which way is which, block numbers from the box's corner every five, and a five-block scale. */
        static int zoom(int W, int H) {
            return Math.max(1, Math.min(ZOOM, Math.min(WIDE / W, WIDE / H)));
        }

        static BufferedImage sheet(int W, int H) {
            return new BufferedImage(Math.max(460, W + 2 * MARGIN + 8), H + HEAD + MARGIN + 18, BufferedImage.TYPE_INT_RGB);
        }

        static void dot(BufferedImage img, int x, int y, int zoom, int rgb) {
            for (int b = 0; b < zoom; b++) for (int a = 0; a < zoom; a++) img.setRGB(MARGIN + x * zoom + a, HEAD + y * zoom + b, rgb);
        }

        void letter(BufferedImage img, String title, int W, int H, int PX, String[] ends, int uTop, int vTop, int nu, int nv) {
            Graphics2D g = img.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setColor(Color.WHITE);
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
                g.drawString(title, 6, 17);
                g.setColor(new Color(0xFFC070));
                if (ends != null) {
                    g.drawString(ends[0], 4, HEAD + H / 2);
                    g.drawString(ends[1], MARGIN + W + 6, HEAD + H / 2);
                    g.drawString(ends[2], MARGIN + W + 4, HEAD + 12);
                    g.drawString(ends[3], MARGIN + W + 2, HEAD + H - 4);
                    g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
                    g.setColor(Color.LIGHT_GRAY);
                    for (int i = 0; i < nu; i += 5) g.drawString("+" + i, MARGIN + (uTop > 0 ? uTop - i : i + 1) * PX, HEAD + H + 12);
                    for (int i = 0; i < nv; i += 5) if (Math.abs((vTop > 0 ? vTop - i : i + 1) * PX + 12 - H / 2) > 14) g.drawString("+" + i, 6, HEAD + (vTop > 0 ? vTop - i : i + 1) * PX + 12);
                }
                int y = HEAD + H + 24;
                g.setColor(Color.WHITE);
                g.fillRect(MARGIN, y, 5 * PX, 3);
                for (int i = 0; i <= 5; i++) g.fillRect(MARGIN + i * PX, y - 3, 1, 6);
                g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
                g.drawString(ends == null ? "5 blocks along a wall" : "5 blocks", MARGIN + 5 * PX + 6, y + 5);
            } catch (Throwable noFonts) {                        // a bare server may have no fonts: the picture is still good
                com.tmac2k.allclear.AllClear.LOGGER.warn("[CRADLE] no lettering: {}", noFonts.toString());
            } finally {
                g.dispose();
            }
        }

        // ---- the cutaway

        /** From above the south-east corner: floor, north and west walls and what stands in the room. 16 pixels up a block, 14 across and 7 down each way along the floor. */
        BufferedImage cutaway(String title) {
            int w = size[0], h = size[1], d = size[2], A = 14, B = 7, C = PX;
            int W = (w + d + 2) * A, H = (w + d + 2) * B + (h + 1) * C;
            int ox = (d + 0) * A + A, oy = h * C + B * 2;         // where the box's corner lands
            float[] z = new float[W * H];
            int[] rgb = new int[W * H], owner = new int[W * H];
            Arrays.fill(z, -Float.MAX_VALUE);
            Arrays.fill(rgb, VOID);
            Arrays.fill(owner, -1);
            Direction[] seen = {Direction.UP, Direction.SOUTH, Direction.EAST};
            double[] lit = {1.08, 0.86, 0.68};
            int top = h < 5 ? h : h - Math.max(1, h / 6);         // beams and ducts would hide the room
            for (int y = -1; y < top; y++)
                for (int cz = -1; cz < d; cz++)
                    for (int x = -1; x < w; x++) {
                        int[] c = {x, y, cz};
                        BlockState s = state(c);
                        for (Piece one : pieces(s, c))
                            for (int f = 0; f < 3; f++) {
                                AABB b = one.box;
                                Tex tex = one.own != null ? one.own : skin(s, seen[f]);
                                // Walk the face finely enough that no screen pixel is missed.
                                double p0 = f == 2 ? b.minZ : b.minX, p1 = f == 2 ? b.maxZ : b.maxX, q0 = f == 0 ? b.minZ : b.minY, q1 = f == 0 ? b.maxZ : b.maxY;
                                int np = Math.max(1, (int) Math.ceil((p1 - p0) * 40)), nq = Math.max(1, (int) Math.ceil((q1 - q0) * 40));
                                for (int i = 0; i < np; i++)
                                    for (int j = 0; j < nq; j++) {
                                        double p = p0 + (p1 - p0) * (i + 0.5) / np, q = q0 + (q1 - q0) * (j + 0.5) / nq;
                                        double X = x + (f == 2 ? b.maxX : p), Y = y + (f == 0 ? b.maxY : q), Z = cz + (f == 0 ? q : f == 1 ? b.maxZ : p);
                                        int sx = (int) Math.floor(ox + (X - Z) * A), sy = (int) Math.floor(oy + (X + Z) * B - Y * C);
                                        if (sx < 0 || sy < 0 || sx >= W || sy >= H) continue;
                                        int tu = Math.min(15, Math.max(0, (int) ((f == 2 ? 1 - p : p) * 16))), tv = Math.min(15, Math.max(0, (int) ((f == 0 ? q : 1 - q) * 16)));
                                        if (one.own != null) {   // its picture is stretched over it
                                            tu = Math.min(15, (int) ((f == 2 ? np - 1 - i : i) * 16 / np));
                                            tv = Math.min(15, (int) ((f == 0 ? j : nq - 1 - j) * 16 / nq));
                                        }
                                        int col = one.own != null ? tex.px[tv * 16 + tu] : pixel(tex, tv * 16 + tu, p1 - p0, q1 - q0);
                                        if (col >>> 24 < 100) continue;
                                        float near = (float) (X + Y * 0.875 + Z);   // along the line of sight of this projection
                                        int at = sy * W + sx;
                                        if (near <= z[at]) continue;
                                        z[at] = near;
                                        rgb[at] = shade(col & 0xFFFFFF, lit[f]);
                                        owner[at] = (((y + 1) * (d + 1) + cz + 1) * (w + 1) + x + 1) * 3 + f;
                                    }
                            }
                    }
            int zoom = zoom(W, H);
            BufferedImage img = sheet(W * zoom, H * zoom);
            for (int y = 0; y < H; y++)
                for (int x = 0; x < W; x++) {
                    int i = y * W + x;
                    double f = 1;
                    for (int n : new int[]{x > 0 ? i - 1 : -1, y > 0 ? i - W : -1}) {
                        if (owner[i] < 0 || n < 0 || owner[n] == owner[i]) continue;
                        f = Math.abs(z[n] - z[i]) > 0.35 ? 0.5 : 0.86;
                        if (f == 0.5) break;
                    }
                    dot(img, x, y, zoom, shade(rgb[i], f));
                }
            letter(img, title, W * zoom, H * zoom, A * zoom, null, 0, 0, 0, 0);
            Graphics2D g = img.createGraphics();
            try {
                g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
                g.setColor(new Color(0xFFC070));
                g.drawString("N wall", MARGIN + W * zoom - 48, HEAD + 14);
                g.drawString("W wall", 6, HEAD + 14);
            } catch (Throwable ignored) {
            } finally {
                g.dispose();
            }
            return img;
        }
    }

    private static int shade(int rgb, double f) {
        int r = (int) Math.min(255, (rgb >> 16 & 255) * f), g = (int) Math.min(255, (rgb >> 8 & 255) * f), b = (int) Math.min(255, (rgb & 255) * f);
        return r << 16 | g << 8 | b;
    }

    // ---------------------------------------------------------------- textures

    /** Reads block textures the short way: blockstate file, first matching model, the texture named for that side. */
    private static final class Textures {
        private static final Map<String, Tex> READ = new HashMap<>();

        /** An item's own picture, dyed if it is; a block's item shows the block's side. */
        @javax.annotation.Nullable
        static Tex item(net.minecraft.world.item.ItemStack stack, ServerLevel level) {
            if (stack.isEmpty()) return null;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            Tex t = null;
            try {
                var json = json(id.getNamespace(), "models/item/" + id.getPath() + ".json");
                if (json != null && json.has("textures")) {
                    String n = GsonHelper.getAsString(json.getAsJsonObject("textures"), "layer0", null);
                    if (n != null) t = read(n);
                }
                if (t == null) t = read(id.getNamespace() + ":item/" + id.getPath());
                if (t == null && stack.getItem() instanceof net.minecraft.world.item.BlockItem b) t = of(b.getBlock().defaultBlockState(), Direction.SOUTH, level);
            } catch (RuntimeException ignored) {}
            var dye = stack.get(net.minecraft.core.component.DataComponents.DYED_COLOR);
            if (t != null && dye != null) t = tint(t, dye.rgb());
            return t != null ? t : plain(0xFFB0A080);
        }

        static Tex of(BlockState s, Direction side, ServerLevel level) {
            int map = 0xFF000000 | s.getMapColor(level, BlockPos.ZERO).col;
            if (s.getBlock() instanceof LiquidBlock) return plain(s.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) ? 0xFFE8771E : 0xFF4A78C8);
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(s.getBlock());
            // Padded chairs name planks as their dust; what you see is the cloth.
            if (id.getPath().endsWith("_chair")) {
                var dye = net.minecraft.world.item.DyeColor.byName(id.getPath().substring(0, id.getPath().length() - 6), null);
                Tex cloth = dye == null ? null : read("minecraft:block/" + dye.getName() + "_wool");
                if (cloth != null) return cloth;
            }
            Tex t = null;
            try {
                Map<String, String> names = new HashMap<>();
                String model = model(id, s);
                for (int i = 0; model != null && i < 12; i++) {  // child first, so its names win
                    ResourceLocation m = ResourceLocation.parse(model);
                    var json = json(m.getNamespace(), "models/" + m.getPath() + ".json");
                    if (json == null) break;
                    if (json.has("textures")) for (var e : json.getAsJsonObject("textures").entrySet())
                        names.putIfAbsent(e.getKey(), e.getValue().isJsonPrimitive() ? e.getValue().getAsString() : GsonHelper.getAsString(e.getValue().getAsJsonObject(), "sprite", ""));
                    model = GsonHelper.getAsString(json, "parent", null);
                }
                for (String k : keys(s, side)) {
                    String n = names.get(k);
                    for (int i = 0; n != null && n.startsWith("#") && i < 8; i++) n = names.get(n.substring(1));
                    if (n != null && !n.startsWith("#") && (t = read(n)) != null) break;
                }
                if (t == null) for (String n : names.values()) if (!n.startsWith("#") && (t = read(n)) != null) break;
            } catch (RuntimeException ignored) {}                // a file we can't make sense of: the map colour will do
            if (t == null) return plain(map);
            // Beds, chests and the like: their real skin isn't a block texture, so the one named is only the dust they
            // break into. The map colour tells one bed from the next.
            if (s.getRenderShape() != net.minecraft.world.level.block.RenderShape.MODEL) return plain((map & 0xFFFFFF) == 0 ? t.mean : map);
            return grey(t.mean) && leafy(s) ? tint(t, map) : t;
        }

        private static String[] keys(BlockState s, Direction side) {
            Direction.Axis axis = s.hasProperty(BlockStateProperties.AXIS) ? s.getValue(BlockStateProperties.AXIS) : Direction.Axis.Y;
            Direction face = s.hasProperty(BlockStateProperties.FACING) ? s.getValue(BlockStateProperties.FACING)
                    : s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? s.getValue(BlockStateProperties.HORIZONTAL_FACING) : null;
            if (s.hasProperty(BlockStateProperties.AXIS) && axis != Direction.Axis.Y && side.getAxis() != axis) return new String[]{"side", "all", "texture", "end", "particle"};
            if (s.hasProperty(BlockStateProperties.AXIS) && side.getAxis() == axis) return new String[]{"end", "top", "up", "all", "side", "particle"};
            if (face == side) return new String[]{"front", "north", "face", "texture", "side", "all", "particle"};
            if (side == Direction.UP) return new String[]{"top", "up", "end", "wool", "all", "texture", "cross", "plant", "side", "particle"};
            if (side == Direction.DOWN) return new String[]{"bottom", "down", "end", "wool", "all", "texture", "cross", "plant", "side", "particle"};
            return new String[]{"side", side.getName(), "wall", "wool", "all", "texture", "cross", "plant", "crop", "pane", "bars", "lantern", "particle"};
        }

        /** The first model of the variant (or part) whose properties match. */
        private static String model(ResourceLocation id, BlockState s) {
            var json = json(id.getNamespace(), "blockstates/" + id.getPath() + ".json");
            if (json == null) return "block/" + id.getPath();
            com.google.gson.JsonElement got = null;
            if (json.has("variants")) {
                for (var e : json.getAsJsonObject("variants").entrySet()) {
                    boolean match = true;
                    if (!e.getKey().isEmpty()) for (String kv : e.getKey().split(",")) {
                        int eq = kv.indexOf('=');
                        var p = eq < 0 ? null : s.getBlock().getStateDefinition().getProperty(kv.substring(0, eq));
                        match &= p != null && value(s, p).equals(kv.substring(eq + 1));
                    }
                    if (match) { got = e.getValue(); break; }
                }
            } else if (json.has("multipart")) got = json.getAsJsonArray("multipart").get(0).getAsJsonObject().get("apply");
            if (got == null) return null;
            if (got.isJsonArray()) got = got.getAsJsonArray().get(0);
            return GsonHelper.getAsString(got.getAsJsonObject(), "model", null);
        }

        private static <T extends Comparable<T>> String value(BlockState s, net.minecraft.world.level.block.state.properties.Property<T> p) {
            return p.getName(s.getValue(p));
        }

        private static Tex read(String name) {
            return READ.computeIfAbsent(name, n -> {
                ResourceLocation id = ResourceLocation.parse(n);
                try (InputStream in = open(id.getNamespace(), "textures/" + id.getPath() + ".png")) {
                    BufferedImage img = in == null ? null : ImageIO.read(in);
                    if (img == null) return new Tex(null, 0);
                    int w = img.getWidth(), frame = Math.min(w, img.getHeight());   // the first frame of an animated one
                    int[] px = new int[256];
                    for (int i = 0; i < 256; i++) px[i] = img.getRGB(i % 16 * w / 16, i / 16 * frame / 16);
                    long r = 0, g = 0, b = 0, c = 0;
                    for (int p : px) if (p >>> 24 >= 100) { r += p >> 16 & 255; g += p >> 8 & 255; b += p & 255; c++; }
                    return c == 0 ? new Tex(null, 0) : new Tex(px, 0xFF000000 | (int) (r / c) << 16 | (int) (g / c) << 8 | (int) (b / c));
                } catch (IOException e) {
                    return new Tex(null, 0);
                }
            }).px == null ? null : READ.get(name);
        }

        private static com.google.gson.JsonObject json(String space, String path) {
            try (InputStream in = open(space, path)) {
                return in == null ? null : GsonHelper.parse(new InputStreamReader(in, StandardCharsets.UTF_8));
            } catch (IOException e) {
                return null;
            }
        }

        /** A file under assets, from the mod's own jar, or anything on the class path (the client's jar in dev). */
        private static InputStream open(String space, String path) throws IOException {
            var mod = ModList.get().getModFileById(space);
            if (mod != null) {
                Path p = mod.getFile().findResource("assets", space, path);
                if (Files.exists(p)) return Files.newInputStream(p);
            }
            String full = "assets/" + space + "/" + path;
            InputStream in = BlockState.class.getClassLoader().getResourceAsStream(full);
            return in != null ? in : ClassLoader.getSystemResourceAsStream(full);
        }

        private static Tex plain(int argb) {
            int[] px = new int[256];
            Arrays.fill(px, argb);
            return new Tex(px, argb);
        }

        private static boolean grey(int c) {
            int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
            return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) < 14;
        }

        private static boolean leafy(BlockState s) {
            var sound = s.getSoundType();
            return sound == net.minecraft.world.level.block.SoundType.GRASS || sound == net.minecraft.world.level.block.SoundType.VINE
                    || s.is(net.minecraft.tags.BlockTags.LEAVES) || s.is(Blocks.GRASS_BLOCK);
        }

        private static Tex tint(Tex t, int by) {
            int[] px = t.px.clone();
            for (int i = 0; i < 256; i++)
                px[i] = px[i] & 0xFF000000 | Math.min(255, (px[i] >> 16 & 255) * (by >> 16 & 255) / 200) << 16 | Math.min(255, (px[i] >> 8 & 255) * (by >> 8 & 255) / 170) << 8 | Math.min(255, (px[i] & 255) * (by & 255) / 200);
            return new Tex(px, by);
        }
    }
}
