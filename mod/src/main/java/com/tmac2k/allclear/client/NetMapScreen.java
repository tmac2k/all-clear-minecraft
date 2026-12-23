package com.tmac2k.allclear.client;

import com.tmac2k.allclear.world.Net;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;

/**
 * The net map (Line of Sight, slice C): the county net as its own operators drew it. North up, the crash at the
 * centre of the range rings; stations grey where found and amber where restored, joined by amber lines as the net
 * comes back; STEWARD's sites in cyan. Down the side, each place with its bearing and distance from where you stand.
 */
public final class NetMapScreen extends Screen {
    static final int AMBER = 0xFFB25A, GREY = 0x8A949B, CYAN = 0x8FF4FF, PAPER = 0xD8E6EE, DIM = 0x55616A, INK = 0xF0101418;
    private final List<Net.Entry> entries;

    NetMapScreen(List<Net.Entry> entries) {
        super(Component.translatable("net.allclear.map.title"));
        this.entries = entries.stream().filter(e -> e.kind() != Net.LISTED).toList();
    }

    public static void register(IEventBus bus) {
        Net.clientOpen = () -> Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(new NetMapScreen(Net.clientEntries)));
        NetLights.register(bus);
    }

    static int color(int kind) {
        return switch (kind) {
            case Net.RESTORED, Net.AMBER, Net.LANDING, Net.FAR_END -> AMBER;
            case Net.STEWARD -> CYAN;
            case Net.FOUND, Net.HORIZON, Net.HEARD, Net.FAR_FAINT -> GREY;
            default -> PAPER;
        };
    }

    static String name(Net.Entry e) {
        String key = "net.allclear.site." + e.name();
        return I18n.exists(key) ? I18n.get(key) : e.name();
    }

    /** Bearing in degrees clockwise from north. */
    static int bearing(double dx, double dz) {
        return Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz))), 360);
    }

    static String compass(int bearing) {
        String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return dirs[Math.floorMod(Math.round(bearing / 45f), 8)];
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0x90000000);
    }

    /** What the chart showed the last time it was open (name and kind), so what is new this time can be seen arriving. */
    private static final java.util.Set<String> SEEN = new java.util.HashSet<>();
    private final java.util.Set<String> fresh = new java.util.HashSet<>();
    private long opened = -1;

    private static boolean station(Net.Entry e) {
        return e.name().startsWith("station_") && e.kind() != Net.FAR_END;
    }

    @Override
    protected void init() {
        super.init();
        if (opened >= 0) return;
        opened = System.currentTimeMillis();
        for (Net.Entry e : entries) {
            if (e.kind() == Net.UNHEARD || e.kind() == Net.FAR_FAINT || e.kind() == Net.CRASH) continue;
            if (!SEEN.isEmpty() && !SEEN.contains(e.name() + ":" + e.kind())) fresh.add(e.name());
        }
        boolean first = SEEN.isEmpty();
        for (Net.Entry e : entries) SEEN.add(e.name() + ":" + e.kind());
        if (first) for (Net.Entry e : entries) if (e.kind() == Net.RESTORED) fresh.add(e.name());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float age = (System.currentTimeMillis() - opened) / 1000F;
        int listW = 150, side = Math.max(120, Math.min(height - 56, width - listW - 40));
        int panelW = side + listW + 18, x0 = (width - panelW) / 2, y0 = (height - side) / 2 + 6;
        // The sheet.
        g.fill(x0 - 8, y0 - 22, x0 + panelW + 8, y0 + side + 18, INK);
        frame(g, x0 - 8, y0 - 22, x0 + panelW + 8, y0 + side + 18, AMBER | 0x99000000);
        // What the big dish found is the headline for as long as it is news.
        boolean found = age < 12F && entries.stream().anyMatch(e -> e.kind() == Net.STEWARD && (e.name().equals("ring") || e.name().equals("CANOPY")) && fresh.contains(e.name()));
        g.drawString(font, found ? I18n.get("net.allclear.map.fix") : title.getString(), x0, y0 - 16, (found ? 0x7FE8F0 : AMBER) | 0xFF000000, false);
        int restored = 0, known = 0;
        for (Net.Entry e : entries) {
            if (e.kind() == Net.RESTORED) restored++;
            if (e.kind() == Net.RESTORED || e.kind() == Net.FOUND) known++;
        }
        String tally = I18n.get("net.allclear.map.tally", restored, Net.COUNT, known);
        g.drawString(font, tally, x0 + panelW - font.width(tally), y0 - 16, PAPER | 0xFF000000, false);

        // The chart is of the net and nothing else: the crash and the stations set its scale. Anything further out is an arrow on the frame.
        double px = mc.player.getX(), pz = mc.player.getZ();
        double cx = px, cz = pz;
        for (Net.Entry e : entries) if (e.kind() == Net.CRASH) { cx = e.x(); cz = e.z(); }
        double span = 400;
        for (Net.Entry e : entries)
            if (station(e) && e.kind() != Net.UNHEARD) span = Math.max(span, Math.max(Math.abs(e.x() - cx), Math.abs(e.z() - cz)));
        span *= 1.2;
        double scale = (side / 2.0) / span;
        int mxc = x0 + side / 2, myc = y0 + side / 2;
        g.fill(x0, y0, x0 + side, y0 + side, 0xFF0B1014);
        frame(g, x0, y0, x0 + side, y0 + side, DIM | 0xFF000000);
        g.enableScissor(x0 + 1, y0 + 1, x0 + side - 1, y0 + side - 1);
        // Range rings from the crash: about four across the sheet, whatever its scale.
        int ringStep = span > 3600 ? 1000 : span > 1500 ? 500 : span > 700 ? 250 : 100;
        List<int[]> rings = new ArrayList<>();
        for (int r = ringStep; r < span * 1.5; r += ringStep) {
            ring(g, mxc, myc, r * scale, 0x30FFB25A);
            String label = r >= 1000 && r % 1000 == 0 ? (r / 1000) + " km" : r + " m";
            int ly = (int) (myc + r * scale) - 10;
            rings.add(new int[] {mxc + 3, ly, mxc + 3 + font.width(label), ly + 9});
            g.drawString(font, label, mxc + 3, ly, DIM | 0xFF000000, false);
        }
        g.fill(mxc, y0, mxc + 1, y0 + side, 0x18FFFFFF);
        g.fill(x0, myc, x0 + side, myc + 1, 0x18FFFFFF);
        // The fix: once what the big dish found is on the chart, a baseline from every restored station to the dish, and the dish's own line to it.
        Net.Entry dish = null, fix = null;
        for (Net.Entry e : entries) {
            if (e.kind() == Net.HORIZON) dish = e;
            if (e.kind() == Net.STEWARD && (e.name().equals("ring") || e.name().equals("CANOPY"))) fix = e;
        }
        if (dish != null && fix != null) {
            int dx = mxc + (int) Math.round((dish.x() - cx) * scale), dy = myc + (int) Math.round((dish.z() - cz) * scale);
            for (Net.Entry e : entries)
                if (station(e) && e.kind() == Net.RESTORED) line(g, mxc + (int) Math.round((e.x() - cx) * scale), myc + (int) Math.round((e.z() - cz) * scale), dx, dy, 0x60FFB25A, 1);
            line(g, dx, dy, mxc + (int) Math.round((fix.x() - cx) * scale), myc + (int) Math.round((fix.z() - cz) * scale), 0xC08FF4FF, 1);
        }
        // The net itself: an amber line from each restored station to the next, starting at the first of them.
        int lx = Integer.MIN_VALUE, ly = 0, hopX = Integer.MIN_VALUE, hopY = 0;
        for (Net.Entry e : entries) {
            if (!station(e) || e.kind() == Net.UNHEARD) continue;
            int ex = mxc + (int) Math.round((e.x() - cx) * scale), ey = myc + (int) Math.round((e.z() - cz) * scale);
            if (e.name().equals("station_4")) { hopX = ex; hopY = ey; }
            if (e.kind() != Net.RESTORED) continue;
            if (lx != Integer.MIN_VALUE) line(g, lx, ly, ex, ey, 0x90FFB25A, 1);
            lx = ex;
            ly = ey;
        }
        // A station heard and not yet seen: a broken grey line out to it from the last one that answers (or from the Pilgrim).
        int fromX = lx == Integer.MIN_VALUE ? mxc : lx, fromY = lx == Integer.MIN_VALUE ? myc : ly;
        for (Net.Entry e : entries) {
            if (e.kind() != Net.HEARD) continue;
            int ex = mxc + (int) Math.round((e.x() - cx) * scale), ey = myc + (int) Math.round((e.z() - cz) * scale);
            dashed(g, fromX, fromY, ex, ey, 0x808A949B);
        }
        // The sweep: one turn of a radar line when the sheet opens on something new.
        if (!fresh.isEmpty() && age < 3F) {
            double a = age / 3F * Math.PI * 2 - Math.PI / 2;
            int sx = fromX, sy = fromY;
            for (int k = 0; k < 6; k++) {
                double ak = a - k * 0.035;
                line(g, sx, sy, sx + (int) (Math.cos(ak) * side * 1.5), sy + (int) (Math.sin(ak) * side * 1.5), ((int) (0x70 * (6 - k) / 6F) << 24) | AMBER, 1);
            }
        }
        List<int[]> taken = new ArrayList<>(rings);                                // a name never prints over a distance
        List<Net.Entry> off = new ArrayList<>();
        // The one live carrier: a bearing and no distance, so a ray from the repeater that heard it out to the edge of the sheet, and its name there.
        for (Net.Entry e : entries) {
            if (e.kind() != Net.AMBER) continue;
            double ox = cx, oz = cz;
            for (Net.Entry s : entries) if (s.name().equals("station_1") && s.kind() != Net.UNHEARD) { ox = s.x(); oz = s.z(); }
            double dx = e.x() - ox, dz = e.z() - oz, un = Math.max(1, Math.hypot(dx, dz));
            int sx = mxc + (int) Math.round((ox - cx) * scale), sy = myc + (int) Math.round((oz - cz) * scale);
            int reach = side * 2;
            float beat = 0.55F + 0.45F * (float) Math.sin(age * 3.2);
            int alpha = (int) (0xE0 * (fresh.contains(e.name()) && age < 12F ? beat : 0.6F));
            dashed(g, sx, sy, sx + (int) Math.round(dx / un * reach), sy + (int) Math.round(dz / un * reach), (alpha << 24) | AMBER);
            // Its name where the ray leaves the sheet.
            double edge = Double.MAX_VALUE;
            if (dx != 0) edge = Math.min(edge, ((dx > 0 ? x0 + side - 8 : x0 + 8) - sx) / (dx / un));
            if (dz != 0) edge = Math.min(edge, ((dz > 0 ? y0 + side - 8 : y0 + 8) - sy) / (dz / un));
            String label = I18n.get("net.allclear.map.bearing", name(e));
            int w = font.width(label);
            int lx0 = Math.max(x0 + 3, Math.min(x0 + side - 3 - w, sx + (int) Math.round(dx / un * (edge - 10)) - w / 2));
            int ly0 = Math.max(y0 + 3, Math.min(y0 + side - 12, sy + (int) Math.round(dz / un * (edge - 10)) - 12));
            taken.add(new int[] {lx0, ly0, lx0 + w, ly0 + 9});
            g.drawString(font, label, lx0, ly0, AMBER | 0xFF000000, false);
        }
        for (Net.Entry e : entries) {
            if (e.kind() == Net.UNHEARD || e.kind() == Net.AMBER) continue;
            int ex = mxc + (int) Math.round((e.x() - cx) * scale), ey = myc + (int) Math.round((e.z() - cz) * scale);
            if (ex < x0 + 4 || ex > x0 + side - 5 || ey < y0 + 4 || ey > y0 + side - 5) {
                if (e.kind() != Net.LANDING && e.kind() != Net.FAR_END && e.kind() != Net.FAR_FAINT) off.add(e);
                continue;
            }
            int c = color(e.kind()) | 0xFF000000;
            // New since the sheet was last open: it pulses for five seconds.
            if (fresh.contains(e.name()) && age < 5F) {
                int r = 5 + (int) (age * 6 % 8);
                ring(g, ex, ey, r, ((int) (0xB0 * (1 - (age * 6 % 8) / 8F)) << 24) | (color(e.kind()) & 0xFFFFFF));
            }
            switch (e.kind()) {
                case Net.RESTORED -> {
                    g.fill(ex - 5, ey - 5, ex + 6, ey + 6, 0x30FFB25A);
                    g.fill(ex - 3, ey - 3, ex + 4, ey + 4, 0x60FFB25A);
                    g.fill(ex - 2, ey - 2, ex + 3, ey + 3, c);
                }
                case Net.FOUND, Net.HORIZON -> frame(g, ex - 2, ey - 2, ex + 3, ey + 3, c);
                case Net.HEARD -> {
                    // A hollow broken diamond: where the bearing put it, not where anybody has stood.
                    for (int k = 0; k <= 4; k += 2) {
                        g.fill(ex - 4 + k, ey - k, ex - 3 + k, ey - k + 1, c);
                        g.fill(ex + 4 - k, ey + k, ex + 5 - k, ey + k + 1, c);
                        g.fill(ex + k, ey - 4 + k, ex + k + 1, ey - 3 + k, c);
                        g.fill(ex - k, ey + 4 - k, ex - k + 1, ey + 5 - k, c);
                    }
                }
                case Net.STEWARD -> {
                    g.fill(ex, ey - 3, ex + 1, ey + 4, c);
                    g.fill(ex - 1, ey - 2, ex + 2, ey + 3, c);
                    g.fill(ex - 2, ey - 1, ex + 3, ey + 2, c);
                    g.fill(ex - 3, ey, ex + 4, ey + 1, c);
                }
                case Net.AMBER -> {
                    g.fill(ex - 3, ey, ex + 4, ey + 1, c);
                    g.fill(ex, ey - 3, ex + 1, ey + 4, c);
                }
                case Net.LANDING -> frame(g, ex - 1, ey - 1, ex + 2, ey + 2, c);
                case Net.FAR_END, Net.FAR_FAINT -> {
                    // The hop's far dish: a small mark joined to Hop 4, amber once the hop carries.
                    int fc = e.kind() == Net.FAR_END ? AMBER | 0xFF000000 : GREY | 0xFF000000;
                    if (hopX != Integer.MIN_VALUE) {
                        if (e.kind() == Net.FAR_END) line(g, hopX, hopY, ex, ey, 0x90FFB25A, 1);
                        else dashed(g, hopX, hopY, ex, ey, 0x808A949B);
                    }
                    g.fill(ex - 1, ey - 1, ex + 2, ey + 2, fc);
                }
                default -> g.fill(ex - 2, ey - 2, ex + 3, ey + 3, c);
            }
            if (e.kind() == Net.LANDING || e.kind() == Net.FAR_END || e.kind() == Net.FAR_FAINT) continue;
            // The name goes beside its mark wherever it fits: right, left, below, above; never over another name.
            String name = name(e);
            int w = font.width(name);
            int[][] spots = {{ex + 7, ey - 4}, {ex - 7 - w, ey - 4}, {ex - w / 2, ey + 7}, {ex - w / 2, ey - 15}, {ex + 7, ey + 6}, {ex - 7 - w, ey + 6}, {ex + 7, ey - 14}, {ex - 7 - w, ey - 14}};
            int[] best = null;
            for (int[] s : spots) {
                boolean ok = s[0] >= x0 + 2 && s[0] + w <= x0 + side - 2 && s[1] >= y0 + 2 && s[1] + 9 <= y0 + side - 2;
                for (int[] t : taken) if (s[0] < t[2] && s[0] + w > t[0] && s[1] < t[3] && s[1] + 9 > t[1]) ok = false;
                if (ok) { best = s; break; }
            }
            // Nowhere clear of the other names: the roll beside the sheet names it. Better no label than two printed over each other.
            if (best == null) continue;
            taken.add(new int[] {best[0], best[1], best[0] + w, best[1] + 9});
            g.drawString(font, name, best[0], best[1], c, false);
        }
        // Off the sheet: an arrow on the frame, with its name and how far.
        for (Net.Entry e : off) {
            double dx = e.x() - cx, dz = e.z() - cz, len = Math.max(Math.abs(dx), Math.abs(dz));
            int half = side / 2 - 6;
            int ax = mxc + (int) Math.round(dx / len * half), ay = myc + (int) Math.round(dz / len * half);
            int c = color(e.kind()) | 0xFF000000;
            double un = Math.hypot(dx, dz);
            int ux1 = (int) Math.round(dx / un * 4), uy1 = (int) Math.round(dz / un * 4);
            line(g, ax - ux1, ay - uy1, ax + ux1, ay + uy1, c, 1);
            g.fill(ax + ux1 - 1, ay + uy1 - 1, ax + ux1 + 2, ay + uy1 + 2, c);
            String label = I18n.get("net.allclear.map.off", name(e), (int) Math.round(Math.hypot(e.x() - cx, e.z() - cz) / 10) * 10);
            int w = font.width(label);
            int tx0 = Math.max(x0 + 3, Math.min(x0 + side - 3 - w, ax - w / 2 - ux1 * 3)), ty0 = Math.max(y0 + 3, Math.min(y0 + side - 12, ay - 4 - uy1 * 3));
            boolean ok = true;
            for (int[] t : taken) if (tx0 < t[2] && tx0 + w > t[0] && ty0 < t[3] && ty0 + 9 > t[1]) ok = false;
            if (!ok) continue;
            taken.add(new int[] {tx0, ty0, tx0 + w, ty0 + 9});
            g.drawString(font, label, tx0, ty0, (c & 0xFFFFFF) | 0xB0000000, false);
        }
        // You: a white chevron along your heading (held at the frame when you have walked off the sheet).
        int ux = mxc + (int) Math.round((px - cx) * scale), uy = myc + (int) Math.round((pz - cz) * scale);
        ux = Math.max(x0 + 5, Math.min(x0 + side - 6, ux));
        uy = Math.max(y0 + 5, Math.min(y0 + side - 6, uy));
        double yaw = Math.toRadians(mc.player.getYRot());
        double hx = -Math.sin(yaw), hz = Math.cos(yaw);
        line(g, ux, uy, ux + (int) Math.round(hx * 7), uy + (int) Math.round(hz * 7), 0xFFFFFFFF, 1);
        g.fill(ux - 1, uy - 1, ux + 2, uy + 2, 0xFFFFFFFF);
        g.disableScissor();
        g.drawString(font, "N", mxc - 2, y0 + 3, PAPER | 0xFF000000, false);
        // Printed forty years ago; revised the day anything on it last came back.
        String sheet = restored == 0 || mc.level == null ? I18n.get("net.allclear.map.sheet") : I18n.get("net.allclear.map.revised", mc.level.getDayTime() / 24000 + 1);
        g.drawString(font, sheet, x0 + panelW - font.width(sheet), y0 + side - 9, DIM | 0xFF000000, false);

        // The roll: all five, in the order the net lists them, answered or not. Then whatever else is on the sheet, nearest first.
        int tx = x0 + side + 12, ty = y0;
        g.drawString(font, I18n.get("net.allclear.map.from_here"), tx, ty, DIM | 0xFF000000, false);
        ty += 13;
        List<Net.Entry> roll = new ArrayList<>(), rest = new ArrayList<>();
        for (Net.Entry e : entries) {
            if (e.kind() == Net.FAR_END || e.kind() == Net.FAR_FAINT || e.kind() == Net.LANDING) continue;
            (station(e) ? roll : rest).add(e);
        }
        roll.sort(java.util.Comparator.comparing(Net.Entry::name));
        rest.sort(java.util.Comparator.comparingDouble(e -> Math.hypot(e.x() - px, e.z() - pz)));
        roll.addAll(rest);
        int row = side < 190 ? 20 : 24, shown = 0;
        for (Net.Entry e : roll) {
            if (ty > y0 + side - row - 22) break;
            shown++;
            boolean unheard = e.kind() == Net.UNHEARD;
            int c = unheard ? DIM | 0xFF000000 : color(e.kind()) | 0xFF000000;
            g.drawString(font, name(e), tx, ty, c, false);
            if (!unheard) {
                double dist = Math.hypot(e.x() - px, e.z() - pz);
                int b = bearing(e.x() - px, e.z() - pz);
                String where = dist < 12 ? I18n.get("net.allclear.map.here") : e.kind() == Net.AMBER ? String.format("%03d° %s", b, compass(b))
                        : String.format("%03d° %s   %d m", b, compass(b), (int) Math.round(dist / 10) * 10);
                g.drawString(font, where, tx + 6, ty + 10, (e.kind() == Net.HEARD ? GREY : PAPER) | 0xFF000000, false);
            }
            String state = I18n.get("net.allclear.map.kind." + e.kind());
            g.drawString(font, state, x0 + panelW - font.width(state), ty, DIM | 0xFF000000, false);
            ty += row;
        }
        if (shown < roll.size()) g.drawString(font, I18n.get("net.allclear.map.more", roll.size() - shown), tx, ty, DIM | 0xFF000000, false);
        // The key.
        int ky = y0 + side + 5, kx = x0;
        kx = key(g, kx, ky, AMBER, "net.allclear.map.key.restored");
        kx = key(g, kx, ky, GREY, "net.allclear.map.key.found");
        if (width > 520) kx = key(g, kx, ky, DIM, "net.allclear.map.key.heard");
        key(g, kx, ky, CYAN, "net.allclear.map.key.steward");
    }

    private static void dashed(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        int n = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= n; i++) {
            if (i % 6 >= 3) continue;
            int x = x0 + (x1 - x0) * i / n, y = y0 + (y1 - y0) * i / n;
            g.fill(x, y, x + 1, y + 1, c);
        }
    }

    private int key(GuiGraphics g, int x, int y, int color, String key) {
        g.fill(x, y + 2, x + 5, y + 7, color | 0xFF000000);
        String s = I18n.get(key);
        g.drawString(font, s, x + 8, y, PAPER | 0xFF000000, false);
        return x + 8 + font.width(s) + 12;
    }

    private static void frame(GuiGraphics g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0, y0, x1, y0 + 1, c);
        g.fill(x0, y1 - 1, x1, y1, c);
        g.fill(x0, y0, x0 + 1, y1, c);
        g.fill(x1 - 1, y0, x1, y1, c);
    }

    private static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int c, int w) {
        int n = Math.max(1, Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
        for (int i = 0; i <= n; i++) {
            int x = x0 + (x1 - x0) * i / n, y = y0 + (y1 - y0) * i / n;
            g.fill(x, y, x + w, y + w, c);
        }
    }

    private static void ring(GuiGraphics g, int cx, int cy, double r, int c) {
        int n = Math.max(24, (int) (r * 3));
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            int x = cx + (int) Math.round(Math.cos(a) * r), y = cy + (int) Math.round(Math.sin(a) * r);
            g.fill(x, y, x + 1, y + 1, c);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
