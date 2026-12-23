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
        this.entries = entries;
    }

    public static void register(IEventBus bus) {
        Net.clientOpen = () -> Minecraft.getInstance().execute(() -> Minecraft.getInstance().setScreen(new NetMapScreen(Net.clientEntries)));
        NetLights.register(bus);
    }

    static int color(int kind) {
        return switch (kind) {
            case Net.RESTORED, Net.AMBER, Net.LANDING -> AMBER;
            case Net.STEWARD -> CYAN;
            case Net.FOUND, Net.HORIZON -> GREY;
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

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        int listW = 150, side = Math.max(120, Math.min(height - 56, width - listW - 40));
        int panelW = side + listW + 18, x0 = (width - panelW) / 2, y0 = (height - side) / 2 + 6;
        // The sheet.
        g.fill(x0 - 8, y0 - 22, x0 + panelW + 8, y0 + side + 18, INK);
        frame(g, x0 - 8, y0 - 22, x0 + panelW + 8, y0 + side + 18, AMBER | 0x99000000);
        g.drawString(font, title, x0, y0 - 16, AMBER | 0xFF000000, false);
        int restored = 0, known = 0;
        for (Net.Entry e : entries) {
            if (e.kind() == Net.RESTORED) restored++;
            if (e.kind() == Net.RESTORED || e.kind() == Net.FOUND) known++;
        }
        String tally = I18n.get("net.allclear.map.tally", restored, Net.COUNT, known);
        g.drawString(font, tally, x0 + panelW - font.width(tally), y0 - 16, PAPER | 0xFF000000, false);

        // The chart: fit every place and the player, with the crash at the centre if there is one.
        double px = mc.player.getX(), pz = mc.player.getZ();
        double cx = px, cz = pz;
        for (Net.Entry e : entries) if (e.kind() == Net.CRASH) { cx = e.x(); cz = e.z(); }
        double span = 300;
        for (Net.Entry e : entries) if (e.kind() != Net.FAR_END) span = Math.max(span, Math.max(Math.abs(e.x() - cx), Math.abs(e.z() - cz)));
        span = Math.max(span, Math.max(Math.abs(px - cx), Math.abs(pz - cz)));
        span *= 1.2;
        double scale = (side / 2.0) / span;
        int mxc = x0 + side / 2, myc = y0 + side / 2;
        g.fill(x0, y0, x0 + side, y0 + side, 0xFF0B1014);
        frame(g, x0, y0, x0 + side, y0 + side, DIM | 0xFF000000);
        g.enableScissor(x0 + 1, y0 + 1, x0 + side - 1, y0 + side - 1);
        // Range rings from the crash, every 500 blocks (every 1000 when the chart is wide).
        int ringStep = span > 2600 ? 1000 : 500;
        for (int r = ringStep; r < span * 1.5; r += ringStep) {
            ring(g, mxc, myc, r * scale, 0x30FFB25A);
            String label = r >= 1000 && r % 1000 == 0 ? (r / 1000) + " km" : r + " m";
            g.drawString(font, label, mxc + 3, (int) (myc + r * scale) - 10, DIM | 0xFF000000, false);
        }
        g.fill(mxc, y0, mxc + 1, y0 + side, 0x18FFFFFF);
        g.fill(x0, myc, x0 + side, myc + 1, 0x18FFFFFF);
        // The net itself: an amber line from each restored station to the next one out, starting at the crash.
        List<Net.Entry> chain = new ArrayList<>();
        for (Net.Entry e : entries) if (e.kind() == Net.RESTORED) chain.add(e);
        int lx = mxc, ly = myc;
        for (Net.Entry e : chain) {
            int ex = mxc + (int) Math.round((e.x() - cx) * scale), ey = myc + (int) Math.round((e.z() - cz) * scale);
            line(g, lx, ly, ex, ey, 0x90FFB25A, 1);
            lx = ex;
            ly = ey;
        }
        List<int[]> taken = new ArrayList<>();
        for (Net.Entry e : entries) {
            if (e.kind() == Net.FAR_END) continue;
            int ex = mxc + (int) Math.round((e.x() - cx) * scale), ey = myc + (int) Math.round((e.z() - cz) * scale);
            int c = color(e.kind()) | 0xFF000000;
            switch (e.kind()) {
                case Net.RESTORED -> {
                    g.fill(ex - 5, ey - 5, ex + 6, ey + 6, 0x30FFB25A);
                    g.fill(ex - 3, ey - 3, ex + 4, ey + 4, 0x60FFB25A);
                    g.fill(ex - 2, ey - 2, ex + 3, ey + 3, c);
                }
                case Net.FOUND, Net.HORIZON -> frame(g, ex - 2, ey - 2, ex + 3, ey + 3, c);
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
                default -> g.fill(ex - 2, ey - 2, ex + 3, ey + 3, c);
            }
            if (e.kind() == Net.LANDING) continue;
            // The name goes beside its mark wherever it fits: right, left, below, above; never over another name.
            String name = name(e);
            int w = font.width(name);
            int[][] spots = {{ex + 7, ey - 4}, {ex - 7 - w, ey - 4}, {ex - w / 2, ey + 7}, {ex - w / 2, ey - 15}, {ex + 7, ey + 6}, {ex - 7 - w, ey + 6}, {ex + 7, ey - 14}, {ex - 7 - w, ey - 14}};
            int[] best = spots[0];
            for (int[] s : spots) {
                boolean ok = s[0] >= x0 + 2 && s[0] + w <= x0 + side - 2 && s[1] >= y0 + 2 && s[1] + 9 <= y0 + side - 2;
                for (int[] t : taken) if (s[0] < t[2] && s[0] + w > t[0] && s[1] < t[3] && s[1] + 9 > t[1]) ok = false;
                if (ok) { best = s; break; }
            }
            taken.add(new int[] {best[0], best[1], best[0] + w, best[1] + 9});
            g.drawString(font, name, best[0], best[1], c, false);
        }
        // You: a white chevron along your heading.
        int ux = mxc + (int) Math.round((px - cx) * scale), uy = myc + (int) Math.round((pz - cz) * scale);
        double yaw = Math.toRadians(mc.player.getYRot());
        double hx = -Math.sin(yaw), hz = Math.cos(yaw);
        line(g, ux, uy, ux + (int) Math.round(hx * 7), uy + (int) Math.round(hz * 7), 0xFFFFFFFF, 1);
        g.fill(ux - 1, uy - 1, ux + 2, uy + 2, 0xFFFFFFFF);
        g.disableScissor();
        g.drawString(font, "N", mxc - 2, y0 + 3, PAPER | 0xFF000000, false);

        // The list: nearest first.
        int tx = x0 + side + 12, ty = y0;
        g.drawString(font, I18n.get("net.allclear.map.from_here"), tx, ty, DIM | 0xFF000000, false);
        ty += 13;
        List<Net.Entry> sorted = new ArrayList<>(entries);
        sorted.removeIf(e -> e.kind() == Net.FAR_END || e.kind() == Net.LANDING);
        sorted.sort(java.util.Comparator.comparingDouble(e -> Math.hypot(e.x() - px, e.z() - pz)));
        for (Net.Entry e : sorted) {
            if (ty > y0 + side - 34) break;
            int c = color(e.kind()) | 0xFF000000;
            double dist = Math.hypot(e.x() - px, e.z() - pz);
            int b = bearing(e.x() - px, e.z() - pz);
            g.drawString(font, name(e), tx, ty, c, false);
            String where = dist < 12 ? I18n.get("net.allclear.map.here") : String.format("%03d° %s   %d m", b, compass(b), (int) Math.round(dist / 10) * 10);
            g.drawString(font, where, tx + 6, ty + 10, PAPER | 0xFF000000, false);
            String state = I18n.get("net.allclear.map.kind." + e.kind());
            g.drawString(font, state, x0 + panelW - font.width(state), ty, DIM | 0xFF000000, false);
            ty += 24;
        }
        // The key.
        int ky = y0 + side + 5, kx = x0;
        kx = key(g, kx, ky, AMBER, "net.allclear.map.key.restored");
        kx = key(g, kx, ky, GREY, "net.allclear.map.key.found");
        key(g, kx, ky, CYAN, "net.allclear.map.key.steward");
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
