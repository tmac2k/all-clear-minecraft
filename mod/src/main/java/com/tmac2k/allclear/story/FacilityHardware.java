package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.story.Monolith.Vault;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * STEWARD's hardware in the Facility's other rooms (build spec step 7, docs/facility-data-center.md "Room by
 * room"): the ground tier gets the same real, powered AE2 as the vault, so every room reads as a department of one
 * machine. Laid in at run time, once per Facility, so worlds made before get it too; AE2 stays a soft dependency
 * (only blocks are placed, as in {@link MonolithHardware}).
 *
 * <ul>
 *   <li>Map room: four controller pylons on the globe's diagonals, four drives on each, facing the door.</li>
 *   <li>Pod hall: a support rack on the wall by each of four pods (a controller bracket, four drives). A freed pod's
 *       rack drops to standby: its cell comes out. Pod 3 is fed by the preservation spine itself.</li>
 *   <li>Growth chambers: four small controller frames behind the rows, pattern providers and drives inside: the room
 *       reads as production.</li>
 *   <li>Entrance: two recessed controller spines by the inner door, four drives beside each.</li>
 * </ul>
 * Every network has one hidden Creative Energy Cell; when STEWARD's fight ends they all come out, as in the vault.
 * Nothing here can be mined, opened or blown up ("This equipment is allocated").
 */
public final class FacilityHardware {
    private FacilityHardware() {}

    static final ResourceLocation PROVIDER = ResourceLocation.parse("ae2:pattern_provider");

    /** One network: its cell (facility-local x, y, z) and, for a pod rack, the pod's crew variant (else 0). */
    record Net(int x, int y, int z, int pod) {}

    /** The ground tier's interior (facility-local), where the lock holds. */
    static final int REACH = com.tmac2k.allclear.worldgen.design.Facility.CORE;

    /** Facilities whose hardware is in: the lock checks these boxes before anything else. */
    static final List<AABB> SITES = new ArrayList<>();

    // ------------------------------------------------------------------ placing

    /** Facility-local to world: every Facility piece shares the vault piece's origin and rotation. */
    public static BlockPos at(Vault v, int x, int y, int z) {
        return v.origin().offset(new BlockPos(x, y, z).rotate(v.rot()));
    }

    static void set(ServerLevel level, Vault v, int x, int y, int z, BlockState s) {
        Monolith.put(level, at(v, x, y, z), s, 2);
    }

    static BlockState ctrl() { return MonolithHardware.block(MonolithHardware.CONTROLLER); }
    static BlockState cell() { return MonolithHardware.block(MonolithHardware.CELL); }

    /** A full drive facing {@code into} (a local direction). */
    static void drive(ServerLevel level, Vault v, int x, int y, int z, Direction into) {
        BlockPos p = at(v, x, y, z);
        Monolith.put(level, p, MonolithHardware.facing(MonolithHardware.block(MonolithHardware.DRIVE), v.rot().rotate(into)), 2);
        MonolithHardware.fill(level, p);
    }

    /** Every 3 s from {@link Facility#tick}, after the vault: the rooms' hardware goes in once per Facility. */
    static void ensure(ServerPlayer player) {
        Vault v = Monolith.locate(player);
        if (v == null) return;
        ServerLevel level = player.serverLevel();
        site(level, v);
        TutorialRelay.tick(level, v);
        for (int[] c : new int[][] {{-REACH, -REACH}, {REACH, REACH}, {-REACH, REACH}, {REACH, -REACH}})
            if (!level.hasChunkAt(at(v, c[0], 0, c[1]))) return;
        AllClearState state = AllClearState.get(level);
        if (state.firstTime("surge_cover:" + v.origin().asLong())) LatticeSurge.ensureCover(level, v);   // B7: somewhere to stand
        // The hex hall's damaged relay needs no AE2: it's our own breaker blocks.
        if (state.firstTime("hex_relay:" + v.origin().asLong())) TutorialRelay.install(level, v);
        if (!MonolithHardware.available()) return;
        remember(v);
        String key = "facility_hardware:" + v.origin().asLong();
        if (state.has(key)) return;
        state.firstTime(key);
        install(level, v);
    }

    /** Writes down where a Facility is (origin and rotation), so the lock can find it after a restart. */
    static void site(ServerLevel level, Vault v) {
        AllClearState.get(level).firstTime("facility_site:" + v.origin().asLong() + ":" + v.rot().ordinal());
    }

    static void remember(Vault v) {
        AABB box = new AABB(at(v, -REACH, -2, -REACH).getCenter(), at(v, REACH, 32, REACH).getCenter()).inflate(0.5);
        for (AABB b : SITES) if (b.equals(box)) return;
        SITES.add(box);
    }

    /** Lays every room's hardware in. Public for the tests and the dev command. */
    public static List<Net> install(ServerLevel level, Vault v) {
        List<Net> nets = new ArrayList<>();
        int drives = mapRoom(level, v, nets) + pods(level, v, nets) + growth(level, v, nets) + entrance(level, v, nets);
        AllClearState state = AllClearState.get(level);
        for (Net n : nets)
            if (state.isStewardDestroyed() || (n.pod() > 0 && state.has("crew_freed:" + n.pod()))) dark(level, v, n);
        remember(v);
        AllClear.LOGGER.info("[STORY] the Facility's room hardware at {}: {} networks, {} drives", v.origin(), nets.size(), drives);
        return nets;
    }

    /** The map room: a 7-high spine of controllers on each of the globe's diagonals, flush with the floor, four drives on top. */
    static int mapRoom(ServerLevel level, Vault v, List<Net> nets) {
        int gx = -23, gz = -3, n = 0;   // the globe (Facility.Halls.GLOBE_X / GLOBE_Z)
        for (int sx : new int[] {-1, 1})
            for (int sz : new int[] {-1, 1}) {
                int x = gx + sx * 9, z = gz + sz * 9;
                // The pylon nearest the door's corner stands low, so from the way in the globe reads first (art review).
                int top = sx > 0 && sz > 0 ? 1 : 5;
                // The cell is the pylon's foot, flush in the floor under it: hidden from the room (code review: under the
                // floor is the vault's open ceiling, so a cell at y -2 hung in plain sight there).
                for (int y = 0; y <= top; y++) set(level, v, x, y, z, ctrl());
                set(level, v, x, -1, z, cell());
                Direction into = Direction.EAST;   // all toward the door (east), so you walk in to their fronts
                for (int y = top + 1; y <= top + 4; y++) { drive(level, v, x, y, z, into); n++; }
                nets.add(new Net(x, -1, z, 0));
            }
        return n;
    }

    /**
     * Pod racks: wall row, the controller column's x (hugging a rib), the drives' x beside it, the pod it serves. Kept
     * clear of the hall's wall terminals at x 14, 20 and 26 ({@link FacilityLife#TERMINALS}).
     */
    static final int[][] POD_RACKS = {{-24, 16, 15, 1}, {-24, 28, 27, 2}, {-6, 28, 27, 4}, {-6, 16, 15, 5}};

    /**
     * The pod hall: on the long walls against a rib, a corner bracket (a controller column from the floor and a
     * bar over the drives) holding a column of four drives, its cell under the floor.
     */
    static int pods(ServerLevel level, Vault v, List<Net> nets) {
        int n = 0;
        for (int[] r : POD_RACKS) {
            int z = r[0], x0 = r[1], dx = r[2];
            // Block directions are Minecraft's (SOUTH is +z): the low wall's rack faces +z, the high wall's -z.
            Direction face = z < -15 ? Direction.SOUTH : Direction.NORTH;
            for (int y = 0; y <= 5; y++) set(level, v, x0, y, z, ctrl());
            set(level, v, dx, 5, z, ctrl());
            set(level, v, x0, -1, z, cell());   // flush in the floor under the column
            for (int y = 1; y <= 4; y++) { drive(level, v, dx, y, z, face); n++; }
            // A plinth under the drives, so they stand on the bracket's line rather than the bare floor.
            set(level, v, dx, 0, z, Monolith.gloss());
            nets.add(new Net(x0, -1, z, r[3]));
        }
        return n;
    }

    /** The growth chambers' frames: the wall row (z) and each frame's west edge (between the ribs at 11, 17, 23, 29). */
    static final int[][] FRAMES = {{6, 18}, {6, 24}, {34, 12}, {34, 24}};   // clear of the terminals at (14, 5) and (20, 35)

    /**
     * Growth: a 5 x 5 frame of controllers against each long wall behind the rows, seen through the chambers' glass;
     * inside, a row of pattern providers over a row of drives over a row of providers. Production, not a lab.
     */
    static int growth(ServerLevel level, Vault v, List<Net> nets) {
        int n = 0;
        for (int[] f : FRAMES) {
            int z = f[0], x0 = f[1], y0 = 1;
            Direction face = z < 20 ? Direction.SOUTH : Direction.NORTH;   // into the room
            for (int dx = 0; dx < 5; dx++)
                for (int dy = 0; dy < 5; dy++) {
                    int x = x0 + dx, y = y0 + dy;
                    boolean edge = dx == 0 || dx == 4 || dy == 0 || dy == 4;
                    if (edge) set(level, v, x, y, z, ctrl());
                    else if (dy == 2) { drive(level, v, x, y, z, face); n++; }
                    else set(level, v, x, y, z, MonolithHardware.block(PROVIDER));
                }
            int behind = z < 20 ? z - 1 : z + 1;
            set(level, v, x0, y0, behind, cell());
            nets.add(new Net(x0, y0, behind, 0));
        }
        return n;
    }

    /** The entrance hall: a controller spine recessed into the north wall either side of the inner door, four drives beside it. */
    static int entrance(ServerLevel level, Vault v, List<Net> nets) {
        int wall = -25, n = 0;   // the entry hall's north wall (Facility.ENTRY.z1() + 1)
        for (int s : new int[] {-1, 1}) {
            int sx = s * 5, dx = s * 6;
            // The hall's light strips stop short of the column and its drives (they ran across them: art review).
            for (int y = 0; y <= 11; y++)
                for (int x : new int[] {sx, dx})
                    if (level.getBlockState(at(v, x, y, wall - 1)).getBlock() instanceof com.tmac2k.allclear.block.LightStripBlock)
                        set(level, v, x, y, wall - 1, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            for (int y = 0; y <= 6; y++) set(level, v, sx, y, wall, ctrl());
            set(level, v, sx, 5, wall + 1, cell());   // in the wall above the sentry alcove behind (code review)
            for (int y = 1; y <= 4; y++) { drive(level, v, dx, y, wall, Direction.NORTH); n++; }   // -z, into the hall
            nets.add(new Net(sx, 5, wall + 1, 0));
        }
        return n;
    }

    // ------------------------------------------------------------------ power

    /** One network goes dark: its cell is swapped for a glossy panel. */
    static void dark(ServerLevel level, Vault v, Net n) {
        BlockPos p = at(v, n.x(), n.y(), n.z());
        Block cell = BuiltInRegistries.BLOCK.get(MonolithHardware.CELL);
        if (level.getBlockState(p).is(cell)) Monolith.put(level, p, Monolith.gloss(), 3);
    }

    /** Every network in the rooms, as {@link #install} lays them (for powering down without the install's list). */
    static List<Net> nets() {
        List<Net> out = new ArrayList<>();
        int gx = -23, gz = -3;
        for (int sx : new int[] {-1, 1}) for (int sz : new int[] {-1, 1}) out.add(new Net(gx + sx * 9, -1, gz + sz * 9, 0));
        for (int[] r : POD_RACKS) out.add(new Net(r[1], -1, r[0], r[3]));
        for (int[] f : FRAMES) out.add(new Net(f[1], 1, f[0] < 20 ? f[0] - 1 : f[0] + 1, 0));
        for (int s : new int[] {-1, 1}) out.add(new Net(s * 5, 5, -24, 0));
        return out;
    }

    /** STEWARD's fight is over: the rooms go dark with the vault. */
    public static void powerDown(ServerLevel level, Vault v) {
        if (!MonolithHardware.available()) return;
        for (Net n : nets()) dark(level, v, n);
    }

    /** A crew member is out of their pod: that pod's rack drops to standby. */
    public static void podFreed(ServerPlayer player, int variant) {
        if (!MonolithHardware.available()) return;
        Vault v = Monolith.locate(player);
        if (v == null) return;
        for (Net n : nets()) if (n.pod() == variant) dark(player.serverLevel(), v, n);
    }

    // ------------------------------------------------------------------ the lock

    /** STEWARD's AE2 hardware anywhere in a Facility's ground tier: never loot. */
    public static boolean guarded(Level level, BlockPos pos, BlockState s) {
        return MonolithHardware.hardware(s) && near(level, pos) && inFacility(level, pos);
    }

    /** Inside a known Facility's box (no structure lookup). Facilities are only in the overworld (code review). */
    static boolean near(Level level, BlockPos pos) {
        if (SITES.isEmpty() || level.dimension() != Level.OVERWORLD) return false;
        net.minecraft.world.phys.Vec3 c = net.minecraft.world.phys.Vec3.atCenterOf(pos);
        for (AABB b : SITES) if (b.contains(c)) return true;
        return false;
    }

    /** The structure check behind the box: a player's own AE2 base next to a Facility isn't caught. */
    static boolean inFacility(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl)) return false;
        var facility = sl.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Facility.FACILITY);
        return facility != null && sl.structureManager().getStructureWithPieceAt(pos, facility).isValid();
    }

    /**
     * From {@code LevelMixin}, through {@link Monolith#refuses}: a machine, bucket or fluid can't replace the hardware
     * either. Only after the cheap box check, so the world's other block changes pay one list scan.
     */
    static boolean refuses(Level level, BlockPos pos, BlockState next) {
        if (!near(level, pos)) return false;
        BlockState now = level.getBlockState(pos);
        return !now.is(next.getBlock()) && guarded(level, pos, now);
    }

    public static void register(IEventBus bus) {
        bus.addListener(FacilityHardware::onBreak);
        bus.addListener(FacilityHardware::onUse);
        bus.addListener(FacilityHardware::onExplode);
        bus.addListener(FacilityHardware::onDrops);
        bus.addListener(FacilityHardware::onPlace);
        bus.addListener(FacilityHardware::onLoad);
    }

    /**
     * No AE2 placed in the Facility in survival: a cable against an exposed controller would join STEWARD's network
     * and its creative power (code review), and the lock would hold the player's own block for ever.
     */
    private static void onPlace(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide() || !(event.getEntity() instanceof ServerPlayer p) || p.isCreative()) return;
        if (!guarded(level, event.getPos(), event.getPlacedBlock())) return;
        event.setCanceled(true);
        refuse(p);
        p.containerMenu.sendAllDataToRemote();   // the client already took the block out of the hand
    }

    /**
     * The overworld loads: the lock knows every Facility whose hardware is in, and every sealed locker, before any
     * player walks in again (machines in force-loaded chunks run without one: code review).
     */
    private static void onLoad(net.neoforged.neoforge.event.level.LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        AllClearState st = AllClearState.get(level);
        for (String k : st.keysStarting("facility_site:")) {
            String[] p = k.split(":");
            Vault v = new Vault(BlockPos.of(Long.parseLong(p[1])), net.minecraft.world.level.block.Rotation.values()[Integer.parseInt(p[2])]);
            if (st.has("facility_hardware:" + p[1])) remember(v);
            if (st.has("hex_relay:" + p[1]) && !st.has(TutorialRelay.key(v))) TutorialRelay.seal(v, true);
        }
    }

    static void refuse(net.minecraft.world.entity.player.Player p) {
        p.displayClientMessage(Component.translatable("message.allclear.facility.allocated").withStyle(ChatFormatting.GRAY), true);
    }

    private static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (event.getPlayer().isCreative() || !(event.getLevel() instanceof Level level)) return;
        if (!guarded(level, event.getPos(), event.getState())) return;
        event.setCanceled(true);
        refuse(event.getPlayer());
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity().isCreative() || event.getLevel().isClientSide()) return;
        if (!guarded(event.getLevel(), event.getPos(), event.getLevel().getBlockState(event.getPos()))) return;
        event.setCanceled(true);
        refuse(event.getEntity());
    }

    private static void onExplode(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate event) {
        if (SITES.isEmpty() || event.getLevel().isClientSide()) return;
        Level level = event.getLevel();
        event.getAffectedBlocks().removeIf(p -> guarded(level, p, level.getBlockState(p)));
    }

    private static void onDrops(net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        if (guarded(event.getLevel(), event.getPos(), event.getState())) event.setCanceled(true);
    }

    /** Dev: forgets the install so the next visit lays it in again (after clearing the rooms by hand). */
    public static void forget(ServerLevel level, Vault v) {
        AllClearState.get(level).forgetOnce("facility_hardware:" + v.origin().asLong());
    }
}
