package com.tmac2k.allclear.client;

import com.tmac2k.allclear.AllClear;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.function.DoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * Development only, for {@link ShotDirector}: camera moves and video capture for the trailer (docs/trailer.md).
 *
 * <p>While a move runs (and after it, until {@code release}), the camera is pinned on the client every rendered
 * frame, so it glides instead of stepping at 20 Hz. Moves run on game time (client ticks plus the partial tick), so
 * they keep their length when recording slows the world down.
 *
 * <p>Recording pipes raw frames into ffmpeg. The world is slowed with {@code /tick rate}, and a frame is written each
 * time game time crosses the next point of an exact {@code fps} grid, with the camera placed exactly at that point.
 * The video is smooth even when shaders render slower than real time. Frames the renderer was too slow for are
 * written twice (counted in the log as "repeated").
 */
public final class ShotCamera {
    private ShotCamera() {}

    /** A camera position and the point it looks at, in world coordinates. */
    public record Pose(Vec3 eye, Vec3 target) {
        Pose lerp(Pose o, double t) {
            return new Pose(eye.lerp(o.eye, t), target.lerp(o.target, t));
        }
    }

    private static long ticks;
    /** The pose the camera holds when no move is running. */
    private static Pose current;
    /** The running move: pose as a function of 0..1, its start (in ticks) and length. */
    private static DoubleFunction<Pose> path;
    private static double pathStart, pathTicks;
    private static String ease = "inout";
    private static boolean pinned;

    private static Recorder recorder;

    public static void register(IEventBus bus) {
        bus.addListener((ClientTickEvent.Pre e) -> ticks++);
        bus.addListener(ShotCamera::onFramePre);
        bus.addListener(ShotCamera::onFramePost);
    }

    /** Remembers where a {@code look} put the camera, so a following move starts there. */
    public static void setCurrent(Pose pose) {
        current = pose;
        path = null;
        chaseFrom = null;
    }

    /** Glides from the current pose along {@code to} (0..1) over {@code durationTicks} of game time. */
    public static void move(DoubleFunction<Pose> to, double durationTicks, String easing) {
        if (current == null) current = to.apply(0);
        path = to;
        pathStart = ticks;
        pathTicks = Math.max(1, durationTicks);
        ease = easing == null ? "inout" : easing;
        pinned = true;
    }

    public static Pose current() {
        return current;
    }

    /** The player's view as a pose: the target is what the view ray hits (within 128 blocks), else 24 blocks out. */
    public static Pose fromPlayer(Minecraft mc) {
        var pl = mc.player;
        Vec3 eye = pl.getEyePosition(1);
        Vec3 look = pl.getViewVector(1);
        var hit = pl.pick(128, 1, false);
        double dist = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? 24 : Math.max(4, hit.getLocation().distanceTo(eye));
        return new Pose(eye, eye.add(look.scale(dist)));
    }

    /** Camera-relative axes of a pose: forward (level, toward the target), up, right. */
    public static Vec3 offset(Pose p, double forward, double up, double right) {
        Vec3 d = p.target.subtract(p.eye);
        Vec3 f = new Vec3(d.x, 0, d.z);
        f = f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize();
        Vec3 r = new Vec3(-f.z, 0, f.x);
        return f.scale(forward).add(0, up, 0).add(r.scale(right));
    }

    /** {@code track}: camera and target move together. {@code aim}: the camera moves, the target stays. */
    public static void relative(boolean keepTarget, double ticks, double forward, double up, double right, String easing) {
        Pose from = current;
        if (from == null) return;
        Vec3 o = offset(from, forward, up, right);
        Pose to = new Pose(from.eye.add(o), keepTarget ? from.target : from.target.add(o));
        move(t -> from.lerp(to, t), ticks, easing);
    }

    /** Orbits the target by {@code degrees} (positive = counter-clockwise seen from above), keeping distance and height. */
    public static void circle(double ticks, double degrees, String easing) {
        Pose from = current;
        if (from == null) return;
        Vec3 rel = from.eye.subtract(from.target);
        move(t -> {
            double a = Math.toRadians(degrees * t), c = Math.cos(a), s = Math.sin(a);
            Vec3 r = new Vec3(rel.x * c - rel.z * s, rel.y, rel.x * s + rel.z * c);
            return new Pose(from.target.add(r), from.target);
        }, ticks, easing);
    }

    /** Lets a teleport from the script take the camera (it keeps the pose a following move starts from). */
    public static void unpin() {
        pinned = false;
        path = null;
        chaseFrom = null;
        watching = false;
    }

    public static void release() {
        pinned = false;
        path = null;
        chaseFrom = null;
        watching = false;
    }

    private static double now(float partial) {
        return ticks + partial;
    }

    private static double eased(double t) {
        t = Math.max(0, Math.min(1, t));
        return switch (ease) {
            case "linear" -> t;
            case "in" -> t * t;
            case "out" -> 1 - (1 - t) * (1 - t);
            default -> t * t * (3 - 2 * t);
        };
    }

    private static Pose poseAt(double time) {
        if (path == null) return current;
        double t = (time - pathStart) / pathTicks;
        Pose p = path.apply(eased(t));
        if (t >= 1) {
            current = path.apply(1);
            path = null;
        }
        return p;
    }

    private static void onFramePre(RenderFrameEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        double time = now(partial);
        if (recorder != null) time = recorder.frameTime(time);
        if (!pinned || current == null) return;
        Pose p = poseAt(time);
        if (p == null) return;
        if (chaseFrom != null || watching) {
            // The craft where it is drawn this frame (Sable's interpolated render pose), so the framing holds exactly.
            Vec3 craft = craftCenter(mc, partial);
            if (craft != null) {
                if (chaseFrom != null) {
                    double t = eased(Math.min(1, Math.max(0, (time - chaseStart) / chaseTicks)));
                    p = new Pose(craft.add(chaseFrom.lerp(chaseTo, t)), craft);
                } else p = new Pose(p.eye(), craft);
            }
        }
        place(mc, p);
    }

    // ------------------------------------------------------------------ following the skiff (a Sable physics body)

    private static boolean watching;
    private static Vec3 chaseFrom, chaseTo;
    private static double chaseStart, chaseTicks = 1;

    /** Keep aiming at the craft while the camera itself moves (or holds). */
    public static void watch(boolean on) {
        watching = on;
    }

    /**
     * Fly with the craft: the camera keeps its present offset from it, drifting by f/u/r (camera-relative, blocks)
     * over {@code ticks}. The target is the craft.
     */
    public static void chase(Minecraft mc, double ticks, double f, double u, double r, String easing) {
        Vec3 craft = craftCenter(mc, 1);
        if (craft == null || current == null) {
            AllClear.LOGGER.warn("[SHOTS] chase: no craft or no camera");
            return;
        }
        chaseFrom = current.eye.subtract(craft);
        chaseTo = chaseFrom.add(offset(new Pose(current.eye, craft), f, u, r));
        chaseStart = ticks();
        chaseTicks = Math.max(1, ticks);
        ease = easing == null ? "inout" : easing;
        pinned = true;
    }

    public static void unchase() {
        if (chaseFrom != null) {
            Minecraft mc = Minecraft.getInstance();
            Vec3 craft = craftCenter(mc, 1);
            if (craft != null) current = new Pose(craft.add(chaseTo), craft);
        }
        chaseFrom = null;
    }

    private static double ticks() {
        return ticks;
    }

    /**
     * Places the camera relative to the craft: f along its nose (level), u up, r to its right, looking at it.
     * {@code noseLocal} is the nose as a direction in the anchored piece's frame (the skiff's +x).
     */
    public static Pose craftPose(Minecraft mc, Vec3 noseWorld, double f, double u, double r) {
        Vec3 craft = craftCenter(mc, 1);
        if (craft == null) return null;
        Vec3 n = craftDirection(mc, noseWorld);
        Vec3 fl = new Vec3(n.x, 0, n.z);
        fl = fl.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : fl.normalize();
        Vec3 right = new Vec3(-fl.z, 0, fl.x);
        return new Pose(craft.add(fl.scale(f)).add(0, u, 0).add(right.scale(r)), craft);
    }

    private static java.lang.reflect.Method getContainer, getAll;

    /** The skiff's client body: the Sable sub-level whose plot is small enough to be a craft. */
    private static Object craftBody(Minecraft mc) {
        if (mc.level == null) return null;
        try {
            if (getContainer == null) {
                Class<?> c = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
                getContainer = c.getMethod("getContainer", net.minecraft.client.multiplayer.ClientLevel.class);
            }
            Object container = getContainer.invoke(null, mc.level);
            if (container == null) return null;
            if (getAll == null) getAll = container.getClass().getMethod("getAllSubLevels");
            for (Object sub : (List<?>) getAll.invoke(container)) {
                int[] b = plotBox(sub);
                if (b != null && (long) (b[3] - b[0] + 1) * (b[4] - b[1] + 1) * (b[5] - b[2] + 1) <= 200_000) return sub;
            }
        } catch (ReflectiveOperationException | RuntimeException ex) {
            AllClear.LOGGER.warn("[SHOTS] no craft: {}", ex.toString());
        }
        return null;
    }

    private static int[] plotBox(Object sub) throws ReflectiveOperationException {
        Object box = call(call(sub, "getPlot"), "getBoundingBox");
        if (box == null) return null;
        return new int[] {(int) call(box, "minX"), (int) call(box, "minY"), (int) call(box, "minZ"),
                (int) call(box, "maxX"), (int) call(box, "maxY"), (int) call(box, "maxZ")};
    }

    private static Object call(Object target, String method) throws ReflectiveOperationException {
        var m = target.getClass().getMethod(method);
        m.setAccessible(true);
        return m.invoke(target);
    }

    private static Object renderPose(Object sub, float partial) throws ReflectiveOperationException {
        var m = sub.getClass().getMethod("renderPose", float.class);
        m.setAccessible(true);
        return m.invoke(sub, partial);
    }

    /**
     * An ordinary entity type to follow instead of the skiff (a Kestrel, a survey flyer: {@code follow <type id>} in a
     * shot script), or null for the Sable craft. The nearest one of that type to the camera is the craft.
     */
    private static net.minecraft.world.entity.EntityType<?> followType;

    public static void follow(net.minecraft.world.entity.EntityType<?> type) {
        followType = type;
    }

    private static net.minecraft.world.entity.Entity followed(Minecraft mc) {
        if (followType == null || mc.level == null || mc.player == null) return null;
        net.minecraft.world.entity.Entity best = null;
        double bestD = Double.MAX_VALUE;
        for (var e : mc.level.entitiesForRendering()) {
            if (e.getType() != followType) continue;
            double d = e.distanceToSqr(mc.player);
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    /** The middle of the craft's blocks, where it is drawn at this partial tick. */
    public static Vec3 craftCenter(Minecraft mc, float partial) {
        if (followType != null) {
            var e = followed(mc);
            return e == null ? null : e.getPosition(partial).add(0, e.getBbHeight() / 2, 0);
        }
        Object sub = craftBody(mc);
        if (sub == null) return null;
        try {
            int[] b = plotBox(sub);
            Vec3 mid = new Vec3((b[0] + b[3] + 1) / 2.0, (b[1] + b[4] + 1) / 2.0, (b[2] + b[5] + 1) / 2.0);
            Object pose = renderPose(sub, partial);
            var m = pose.getClass().getMethod("transformPosition", Vec3.class);
            m.setAccessible(true);
            return (Vec3) m.invoke(pose, mid);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null;
        }
    }

    /** A direction of the craft as built (world axes at assembly), turned with it. */
    private static Vec3 craftDirection(Minecraft mc, Vec3 built) {
        if (followType != null) {
            var e = followed(mc);
            return e == null ? built : Vec3.directionFromRotation(0, e.getYRot());   // an entity's nose is where it faces
        }
        Object sub = craftBody(mc);
        if (sub == null) return built;
        try {
            Object pose = renderPose(sub, 1);
            var m = pose.getClass().getMethod("transformNormal", Vec3.class);
            m.setAccessible(true);
            return (Vec3) m.invoke(pose, built);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return built;
        }
    }

    private static void onFramePost(RenderFrameEvent.Post e) {
        if (recorder != null) recorder.afterFrame();
    }

    /** Puts the local player's eye at the pose, with no interpolation left over from the last tick. */
    private static void place(Minecraft mc, Pose p) {
        var pl = mc.player;
        Vec3 d = p.target.subtract(p.eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        double x = p.eye.x, y = p.eye.y - pl.getEyeHeight(), z = p.eye.z;
        pl.setPos(x, y, z);
        pl.xo = pl.xOld = x;
        pl.yo = pl.yOld = y;
        pl.zo = pl.zOld = z;
        pl.setDeltaMovement(Vec3.ZERO);
        pl.setYRot(yaw);
        pl.setXRot(pitch);
        pl.yRotO = yaw;
        pl.xRotO = pitch;
        pl.yHeadRot = pl.yHeadRotO = yaw;
        pl.yBodyRot = pl.yBodyRotO = yaw;
    }

    // ------------------------------------------------------------------ recording

    /** Starts recording to {@code <game dir>/trailer/<name>.mp4}; the world runs {@code slow} times slower meanwhile. */
    public static void record(String name, int fps, double slow) {
        if (recorder != null) stopRecording();
        String ffmpeg = findFfmpeg();
        if (ffmpeg == null) {
            AllClear.LOGGER.error("[SHOTS] record {}: ffmpeg not found (set ALLCLEAR_FFMPEG)", name);
            return;
        }
        try {
            recorder = new Recorder(ffmpeg, name, fps, ticks);
            ShotDirector.serverCommand("tick rate " + (float) (20 / slow));
            // No hurt tilt in a clip: a camera that's hit (STEWARD's beams, a boss's swipe) would jolt the frame.
            var tilt = Minecraft.getInstance().options.damageTiltStrength();
            if (savedTilt < 0) savedTilt = tilt.get();
            tilt.set(0.0);
            AllClear.LOGGER.info("[SHOTS] recording {} at {} fps, world {}x slower", name, fps, slow);
        } catch (IOException ex) {
            AllClear.LOGGER.error("[SHOTS] record {} failed", name, ex);
        }
    }

    public static void stopRecording() {
        if (recorder == null) return;
        ShotDirector.serverCommand("tick rate 20");
        recorder.finish();
        recorder = null;
        if (savedTilt >= 0) Minecraft.getInstance().options.damageTiltStrength().set(savedTilt);
        savedTilt = -1;
    }

    /** The player's own hurt tilt, put back when a clip ends (-1: not changed). */
    private static double savedTilt = -1;

    public static boolean recording() {
        return recorder != null;
    }

    private static String findFfmpeg() {
        String env = System.getenv("ALLCLEAR_FFMPEG");
        if (env != null && Files.isRegularFile(Path.of(env))) return env;
        String path = System.getenv("PATH");
        if (path != null) for (String dir : path.split(java.io.File.pathSeparator)) {
            Path p = Path.of(dir.trim(), "ffmpeg.exe");
            if (Files.isRegularFile(p)) return p.toString();
            p = Path.of(dir.trim(), "ffmpeg");
            if (Files.isRegularFile(p)) return p.toString();
        }
        String local = System.getenv("LOCALAPPDATA");
        if (local != null) {
            Path links = Path.of(local, "Microsoft", "WinGet", "Links", "ffmpeg.exe");
            if (Files.isRegularFile(links)) return links.toString();
            Path pkgs = Path.of(local, "Microsoft", "WinGet", "Packages");
            if (Files.isDirectory(pkgs)) try (var s = Files.walk(pkgs, 5)) {
                return s.filter(p -> p.getFileName().toString().equalsIgnoreCase("ffmpeg.exe")).map(Path::toString).findFirst().orElse(null);
            } catch (IOException ignored) {}
        }
        return null;
    }

    /** One video being written: the fps grid, the ffmpeg process and a writer thread fed through a short queue. */
    private static final class Recorder {
        private final String name;
        private final double start, step;
        private final Process proc;
        private final OutputStream pipe;
        /** A frame and how many times to write it (more than once when the renderer fell behind the grid). */
        private record Frame(byte[] data, int times) {}
        private final BlockingQueue<Frame> queue = new ArrayBlockingQueue<>(6);
        /** Frame buffers the writer has finished with. */
        private final BlockingQueue<byte[]> free = new ArrayBlockingQueue<>(16);
        private final ByteBuffer direct;
        private final Thread writer;
        private final List<String> errors = new ArrayList<>();
        private long next;
        private int written, repeated;
        /** How many times the frame now rendering is written: 0 while between grid points. */
        private int copies;
        private int width, height;
        private volatile boolean failed;
        private static final Frame END = new Frame(new byte[0], 0);

        Recorder(String ffmpeg, String name, int fps, long startTick) throws IOException {
            this.name = name;
            this.start = startTick;
            this.step = 20.0 / fps;
            Minecraft mc = Minecraft.getInstance();
            var target = mc.getMainRenderTarget();
            width = target.width;
            height = target.height;
            direct = org.lwjgl.system.MemoryUtil.memAlloc(width * height * 4);
            Path dir = mc.gameDirectory.toPath().resolve("trailer");
            Files.createDirectories(dir);
            Path out = dir.resolve(name + ".mp4");
            proc = new ProcessBuilder(ffmpeg, "-hide_banner", "-loglevel", "error", "-y",
                    "-f", "rawvideo", "-pix_fmt", "rgba", "-s", width + "x" + height, "-r", Integer.toString(fps), "-i", "-",
                    "-vf", "vflip,crop=trunc(iw/2)*2:trunc(ih/2)*2",
                    "-c:v", "libx264", "-preset", "medium", "-crf", "14", "-pix_fmt", "yuv420p", "-movflags", "+faststart",
                    out.toString())
                    .redirectErrorStream(true).redirectOutput(dir.resolve(name + ".ffmpeg.log").toFile()).start();
            pipe = proc.getOutputStream();
            writer = new Thread(() -> {
                try {
                    while (true) {
                        Frame f = queue.take();
                        if (f == END) break;
                        for (int i = 0; i < f.times(); i++) pipe.write(f.data());
                        free.offer(f.data());
                    }
                    pipe.close();
                } catch (IOException | InterruptedException ex) {
                    failed = true;
                    errors.add(ex.toString());
                }
            }, "allclear-recorder");
            writer.setDaemon(true);
            writer.start();
        }

        /** The time to place the camera at for this frame: the grid point, if the frame is one to write. */
        double frameTime(double now) {
            double due = start + next * step;
            if (now < due) {
                copies = 0;
                return now;
            }
            copies = 1 + (int) Math.floor((now - due) / step);
            return due;
        }

        void afterFrame() {
            if (copies == 0 || failed) return;
            Minecraft mc = Minecraft.getInstance();
            var target = mc.getMainRenderTarget();
            if (target.width != width || target.height != height) {
                AllClear.LOGGER.warn("[SHOTS] record {}: the window changed size, frame skipped", name);
                next += copies;
                return;
            }
            // Straight from the framebuffer into a reused buffer (ffmpeg flips it): no per-frame garbage.
            byte[] bytes = free.poll();
            if (bytes == null) bytes = new byte[width * height * 4];
            com.mojang.blaze3d.platform.GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_FRAMEBUFFER, target.frameBufferId);
            org.lwjgl.opengl.GL11.glPixelStorei(org.lwjgl.opengl.GL11.GL_PACK_ALIGNMENT, 1);
            direct.clear();
            org.lwjgl.opengl.GL11.glReadPixels(0, 0, width, height, org.lwjgl.opengl.GL11.GL_RGBA, org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE, direct);
            direct.get(0, bytes);
            try {
                queue.put(new Frame(bytes, copies));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            }
            written += copies;
            repeated += copies - 1;
            next += copies;
        }

        void finish() {
            try {
                queue.put(END);
                writer.join(60_000);
                proc.waitFor(5, java.util.concurrent.TimeUnit.MINUTES);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            org.lwjgl.system.MemoryUtil.memFree(direct);
            AllClear.LOGGER.info("[SHOTS] recorded {}: {} frames ({} repeated){}{}", name, written, repeated,
                    proc.isAlive() ? "" : ", ffmpeg exit " + proc.exitValue(), errors.isEmpty() ? "" : ", errors " + errors);
        }
    }
}
