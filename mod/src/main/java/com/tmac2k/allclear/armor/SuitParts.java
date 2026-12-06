package com.tmac2k.allclear.armor;

import java.util.ArrayList;
import java.util.List;

/**
 * The 3D parts that turn each ore armour set into an upgraded survey suit (docs/suit-armor-spec.md):
 * pauldrons, backpacks, chest units, visor frames, crystal clusters. Plain Java with no Minecraft types,
 * so the client model ({@code SuitArmorModels}) and the texture painter (tools/textures/PaintOreGear.java,
 * run with this class on the classpath) read the same table and the UVs always agree.
 *
 * Coordinates are model pixels in the parent part's space (vanilla humanoid: head box -4..4, -8..0, -4..4;
 * body -4..4, 0..12, -2..2; right arm -3..1, -2..10, -2..2; right leg -2..2, 0..12, -2..2). The armour
 * shell is inflated by 1 (outer) or 0.5 (leggings), so parts sit just outside it. Arm and leg parts are
 * given for the right limb and mirrored onto the left.
 */
public final class SuitParts {
    private SuitParts() {}

    /** Texture size of every suit armour layer. The vanilla 64x32 layout sits in the top-left quarter. */
    public static final int TEX_W = 128, TEX_H = 64;

    public enum Slot { HEAD, CHEST, LEGS, FEET }

    public enum Parent { HEAD, BODY, ARM, LEG }

    /** How the painter colours a part: the set decides the actual colours. */
    public enum Role { PLATE, DARK, WHITE, PANEL, BAND, GLOW, VISOR, CRYSTAL }

    /**
     * One cube. The pose (px,py,pz + rotation in degrees) places a pivot in the parent's space; the box
     * (bx,by,bz, size w,h,d) is relative to that pivot. u,v is filled in by {@link #layout}.
     */
    public static final class Part {
        public final String name;
        public final Slot slot;
        public final Parent parent;
        public final float px, py, pz, bx, by, bz, rx, ry, rz;
        public final int w, h, d;
        public final Role role;
        public int u, v;

        Part(String name, Slot slot, Parent parent, float px, float py, float pz, float bx, float by, float bz,
             int w, int h, int d, float rx, float ry, float rz, Role role) {
            this.name = name; this.slot = slot; this.parent = parent;
            this.px = px; this.py = py; this.pz = pz; this.bx = bx; this.by = by; this.bz = bz;
            this.w = w; this.h = h; this.d = d; this.rx = rx; this.ry = ry; this.rz = rz; this.role = role;
        }

        /** True for the leggings, which use the inner model and the second texture layer. */
        public boolean inner() { return slot == Slot.LEGS; }
    }

    private static final class Builder {
        final List<Part> parts = new ArrayList<>();

        /** An unrotated box, given directly in the parent's space. */
        Builder box(String name, Slot slot, Parent parent, float x, float y, float z, int w, int h, int d, Role role) {
            parts.add(new Part(name, slot, parent, 0, 0, 0, x, y, z, w, h, d, 0, 0, 0, role));
            return this;
        }

        /** A crystal or other tilted box: it grows up from its base at (x,y,z), tilted by rx/ry/rz degrees. */
        Builder tilt(String name, Slot slot, Parent parent, float x, float y, float z, int w, int h, int d,
                     float rx, float ry, float rz, Role role) {
            parts.add(new Part(name, slot, parent, x, y, z, -w / 2f, -h, -d / 2f, w, h, d, rx, ry, rz, role));
            return this;
        }
    }

    /** The parts for one set ("cradlium", "vigilite" or "hexium"), with UVs assigned. */
    public static List<Part> forSet(String set) {
        Builder b = new Builder();
        Slot H = Slot.HEAD, C = Slot.CHEST, L = Slot.LEGS, F = Slot.FEET;
        Parent HD = Parent.HEAD, BD = Parent.BODY, AR = Parent.ARM, LG = Parent.LEG;
        switch (set) {
            case "cradlium" -> b
                    // The survey suit itself, as in the key art (2026-12-02): scuffed white shell, raised orange
                    // bands, a boxy helmet with an orange-rimmed amber visor, a grey chest unit and a white pack.
                    // helmet: orange comms pods, a grey air valve; the visor and its rim are painted on the shell
                    .box("pod_r", H, HD, -6.5f, -6, -1, 1, 3, 2, Role.PLATE)
                    .box("pod_l", H, HD, 5.5f, -6, -1, 1, 3, 2, Role.PLATE)
                    .box("valve", H, HD, -1, -5, 5, 2, 2, 1, Role.PANEL)
                    // chest: the grey chest unit with its amber light, and a white life-support pack
                    .box("chest_unit", C, BD, -2.5f, 2.5f, -4, 4, 3, 1, Role.PANEL)
                    .box("pack", C, BD, -3.5f, 1, 3, 7, 9, 3, Role.WHITE)
                    .box("pack_vent", C, BD, -2, 3, 6, 4, 3, 1, Role.PANEL)
                    .box("pack_band", C, BD, -3.5f, 8, 3, 7, 1, 3, Role.PLATE)
                    // arms: a raised orange shoulder pad and forearm band
                    .box("shoulder", C, AR, -4.5f, -3.5f, -3.5f, 7, 2, 7, Role.PLATE)
                    .box("forearm", C, AR, -4.5f, 4.5f, -3.5f, 7, 2, 7, Role.PLATE)
                    // leggings: a raised orange knee pad
                    .box("knee", L, LG, -2.5f, 4.5f, -3.5f, 5, 2, 1, Role.PLATE)
                    // boots: an orange ankle band and dark toe caps
                    .box("ankle", F, LG, -3.5f, 8.5f, -3.5f, 7, 1, 7, Role.PLATE)
                    .box("toe", F, LG, -3, 11, -4, 6, 1, 1, Role.DARK);
            case "vigilite" -> b
                    // helmet: crystal grown over the crown and cheeks; the visor stays open
                    .box("cheek_r", H, HD, -6, -8, -3, 1, 4, 6, Role.CRYSTAL)
                    .box("cheek_l", H, HD, 5, -8, -3, 1, 4, 6, Role.CRYSTAL)
                    .tilt("crown_a", H, HD, -2.5f, -9, 1, 2, 3, 2, -10, 0, 30, Role.CRYSTAL)
                    .tilt("crown_b", H, HD, 2, -9, 2, 2, 3, 2, 25, 0, -30, Role.CRYSTAL)
                    .tilt("crown_c", H, HD, 0.5f, -9, -2.5f, 2, 2, 2, -30, 0, 10, Role.CRYSTAL)
                    .box("pod_r", H, HD, -6.5f, -5, -1, 1, 2, 2, Role.DARK)
                    .box("pod_l", H, HD, 5.5f, -5, -1, 1, 2, 2, Role.DARK)
                    // chest: crystal plates either side of the chest unit; a crystal-grown pack
                    .box("plate_r", C, BD, -4.5f, 1.5f, -4, 3, 6, 1, Role.CRYSTAL)
                    .box("plate_l", C, BD, 1.5f, 1.5f, -4, 3, 6, 1, Role.CRYSTAL)
                    .box("chest_unit", C, BD, -1.5f, 3, -4, 3, 3, 1, Role.PANEL)
                    .box("pack", C, BD, -3, 1, 3, 6, 8, 3, Role.CRYSTAL)
                    .box("pack_vent", C, BD, -2, 5, 6, 4, 1, 1, Role.GLOW)
                    .tilt("pack_crystal_a", C, BD, -1.5f, 1.5f, 4.5f, 3, 5, 3, -20, 0, -15, Role.CRYSTAL)
                    .tilt("pack_crystal_b", C, BD, 1.5f, 1.5f, 5, 2, 4, 2, -30, 0, 20, Role.CRYSTAL)
                    // arms: a crystal shoulder plate with a chunky cluster, a crystal forearm plate with a shard
                    .box("shoulder", C, AR, -4.5f, -3.5f, -3.5f, 7, 2, 7, Role.CRYSTAL)
                    .tilt("shoulder_a", C, AR, -2.5f, -3.5f, 0.5f, 3, 4, 3, 10, 0, 25, Role.CRYSTAL)
                    .tilt("shoulder_b", C, AR, -0.5f, -3.5f, -2, 2, 3, 2, -25, 0, 10, Role.CRYSTAL)
                    .tilt("shoulder_c", C, AR, -3.5f, -3.5f, -2, 2, 3, 2, -15, 0, 35, Role.CRYSTAL)
                    .box("forearm", C, AR, -4.5f, 6.5f, -3.5f, 7, 2, 7, Role.CRYSTAL)
                    .tilt("forearm_a", C, AR, -3.5f, 6.5f, 0, 3, 3, 3, 0, 0, 35, Role.CRYSTAL)
                    .tilt("forearm_b", C, AR, -2.5f, 6.5f, -2, 2, 2, 2, -30, 0, 20, Role.CRYSTAL)
                    // leggings: knee crystal plates, an outer thigh plate and a shard
                    .box("knee", L, LG, -2.5f, 5.5f, -3.5f, 5, 3, 1, Role.CRYSTAL)
                    .box("thigh", L, LG, -3.5f, 1, -2, 1, 4, 4, Role.CRYSTAL)
                    .tilt("thigh_a", L, LG, -3.5f, 2.5f, 0, 2, 3, 2, 0, 0, 40, Role.CRYSTAL)
                    // boots: crystal shin caps
                    .box("shin", F, LG, -2.5f, 8, -4, 5, 3, 1, Role.CRYSTAL);
            case "hexium" -> b
                    // helmet: white composite; brow and chin plates frame an inset cyan visor band at eye level
                    .box("brow", H, HD, -5, -9.5f, -6, 10, 3, 1, Role.PLATE)
                    .box("chin", H, HD, -5, -3.5f, -6, 10, 4, 1, Role.PLATE)
                    .box("crest", H, HD, -1, -10, -3, 2, 1, 7, Role.PLATE)
                    .box("light_r", H, HD, -6, -6, -1, 1, 2, 2, Role.GLOW)
                    .box("light_l", H, HD, 5, -6, -1, 1, 2, 2, Role.GLOW)
                    // chest: two stepped plates, the chest unit with a cyan light, a module with a hex core
                    .box("plate_r", C, BD, -4.5f, 1, -4, 4, 6, 1, Role.PLATE)
                    .box("plate_l", C, BD, 0.5f, 1, -4, 4, 6, 1, Role.PLATE)
                    .box("chest_unit", C, BD, -1.5f, 3, -4.5f, 3, 3, 1, Role.PANEL)
                    .box("pack", C, BD, -3, 1, 3, 6, 9, 3, Role.PLATE)
                    .box("pack_core", C, BD, -1.5f, 4, 6, 3, 3, 1, Role.GLOW)
                    // arms: stepped pauldrons, a raised cyan forearm ring
                    .box("pauldron", C, AR, -4.5f, -3.5f, -3.5f, 7, 3, 7, Role.PLATE)
                    .box("pauldron_top", C, AR, -3.5f, -4.5f, -2.5f, 5, 1, 5, Role.PLATE)
                    .box("forearm_ring", C, AR, -4.5f, 6, -3.5f, 7, 1, 7, Role.DARK)
                    .box("forearm", C, AR, -4.5f, 7, -3.5f, 7, 2, 7, Role.PLATE)
                    // leggings: thigh and knee plates, a cyan knee line
                    .box("thigh", L, LG, -2.5f, 0.5f, -3.5f, 5, 3, 1, Role.PLATE)
                    .box("knee", L, LG, -2, 4, -3.5f, 4, 3, 1, Role.PLATE)
                    .box("knee_line", L, LG, -2, 7, -3.5f, 4, 1, 1, Role.GLOW)
                    // boots: a cyan ankle ring and toe plates
                    .box("ankle", F, LG, -3.5f, 9, -3.5f, 7, 1, 7, Role.PLATE)
                    .box("toe", F, LG, -2.5f, 10, -4, 5, 2, 1, Role.PLATE);
            default -> throw new IllegalArgumentException("unknown set " + set);
        }
        layout(b.parts);
        return b.parts;
    }

    /**
     * Packs each part's box unwrap (2*(w+d) wide, d+h tall) into the space the vanilla layout leaves free:
     * first x 64-127 (all rows), then x 0-63 below row 32. Outer and inner (leggings) parts pack separately,
     * since they live on different texture layers.
     */
    static void layout(List<Part> parts) {
        for (boolean inner : new boolean[] {false, true}) {
            int[][] regions = {{64, 0, 128, 64}, {0, 32, 64, 64}};
            int r = 0, x = regions[0][0], y = regions[0][1], shelf = 0;
            for (Part p : parts) {
                if (p.inner() != inner) continue;
                int pw = 2 * (p.w + p.d), ph = p.d + p.h;
                while (true) {
                    int[] reg = regions[r];
                    if (x + pw > reg[2]) { x = reg[0]; y += shelf; shelf = 0; }
                    if (y + ph <= reg[3]) break;
                    if (++r >= regions.length) throw new IllegalStateException("suit parts don't fit the texture");
                    x = regions[r][0]; y = regions[r][1]; shelf = 0;
                }
                p.u = x; p.v = y;
                x += pw;
                shelf = Math.max(shelf, ph);
            }
        }
    }
}
