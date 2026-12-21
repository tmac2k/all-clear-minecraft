package com.tmac2k.allclear.worldgen.design;

import com.tmac2k.allclear.worldgen.Builder;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Pilgrim's stores console: a small working AE2 network let into the starboard wall of the flight deck, so a
 * new game starts with ship's storage and the plant that runs it (owner, Dec 21). Along the wall from aft
 * (ship frame, the wall line is {@link #LZ}; every front faces the room):
 *
 * <pre>
 *   sy 6                                               terminal
 *   sy 5   lava drawer - fluid pipe - magmator - energy pipe   controller  drive
 *   sy 4   (deck)                              energy pipe  -  acceptor
 * </pre>
 *
 * A Functional Storage fluid drawer with three Dripping Upgrades makes lava; a Pipez fluid pipe pulls it into a
 * basic (second tier) Powah Magmator; a Pipez energy pipe carries the power down into the deck and along to an
 * Energy Acceptor flush with the floor; the controller stands on the acceptor, a drive with four 1k cells beside
 * it and a smart cable with a crafting terminal on top. The energy pipe passes the controller's flank without
 * joining it, so the power visibly goes round through the acceptor.
 *
 * <p>Everything is another mod's block, placed by id with its saved data ({@link Builder#foreign}): with any of
 * the four mods missing (the dev environment runs without the pack) the wall is left as plain lining.
 */
public final class PilgrimStation {
    private PilgrimStation() {}

    /** The wall line: the hull lining, one in from the starboard skin. */
    public static final int LZ = 6;
    /** Along the wall (sx). */
    public static final int DRAWER = 14, FLUID_PIPE = 15, MAGMATOR = 16, ENERGY_PIPE = 17, CONTROLLER = 18, DRIVE = 19;
    /** Rows (sy): the acceptor in the deck, the machines standing on it, the terminal at eye height, the cove light. */
    public static final int FLOOR = 4, ROW = 5, TERMINAL = 6, COVE = 7;
    /** Lava in the drawer to start with, so the plant is running when the crew wake (mB). */
    static final int LAVA = 8000;
    /** A single fluid drawer's tank with no storage upgrades (mB). */
    static final int DRAWER_CAPACITY = 32000;
    static final String CELL = "ae2:item_storage_cell_1k", DRIPPER = "functionalstorage:dripping_upgrade";

    /** Local: toward the room. */
    static final Direction FRONT = Direction.NORTH;

    static boolean available() {
        for (String id : new String[]{"ae2:controller", "ae2:drive", "ae2:energy_acceptor", "ae2:cable_bus", "powah:magmator_basic",
                "pipez:energy_pipe", "pipez:fluid_pipe", "functionalstorage:fluid_1"})
            if (Builder.foreign(id, null) == null) return false;
        return true;
    }

    /** Builds the console (after the interior, whose lining it replaces). */
    static void build(Builder b) {
        if (!available()) return;
        String front = b.face(FRONT).getName();

        // The frame: a dark equipment bank round the terminal, like the locker bank aft.
        for (int sx = DRAWER; sx <= DRIVE; sx++)
            if (sx != CONTROLLER) b.set(sx, y(sx, TERMINAL), LZ, CrashSite.dark());

        // Stores: acceptor in the deck, controller on it, drive beside it, cable and terminal on top.
        raw(b, CONTROLLER, FLOOR, Builder.foreign("ae2:energy_acceptor", null));
        raw(b, CONTROLLER, ROW, Builder.foreign("ae2:controller", null));
        raw(b, DRIVE, ROW, Builder.foreign("ae2:drive", "facing=" + front));
        b.data(DRIVE, y(DRIVE, ROW), LZ, tag -> {
            CompoundTag inv = new CompoundTag();
            for (int i = 0; i < 4; i++) inv.put("item" + i, stack(CELL));
            tag.put("inv", inv);
        });
        raw(b, CONTROLLER, TERMINAL, Builder.foreign("ae2:cable_bus", null));
        b.data(CONTROLLER, y(CONTROLLER, TERMINAL), LZ, tag -> {
            tag.put("cable", id("ae2:fluix_smart_cable"));
            tag.put(front, id("ae2:crafting_terminal"));
        });

        // Plant: the lava drawer, the magmator it feeds.
        raw(b, DRAWER, ROW, Builder.foreign("functionalstorage:fluid_1", "subfacing=" + front + ",facing=down"));
        // Loaded, not edited: a Titanium block entity can't be saved while its chunk is still generating.
        CompoundTag drawer = new CompoundTag(), upgrades = new CompoundTag(), handler = new CompoundTag(), tank = new CompoundTag(), lava = id("minecraft:lava");
        ListTag items = new ListTag();
        for (int i = 0; i < 3; i++) {
            CompoundTag item = stack(DRIPPER);
            item.putInt("Slot", i);
            items.add(item);
        }
        upgrades.put("Items", items);
        upgrades.putInt("Size", 3);
        drawer.put("utilityUpgrades", upgrades);
        lava.putInt("amount", LAVA);
        tank.put("Fluid", lava);
        handler.put("0", tank);
        handler.put("Locked0", new CompoundTag());
        handler.putInt("Capacity", DRAWER_CAPACITY);
        drawer.put("fluidHandler", handler);
        b.load(DRAWER, y(DRAWER, ROW), LZ, drawer);
        raw(b, MAGMATOR, ROW, Builder.foreign("powah:magmator_basic", "facing=" + front));

        // Pipes. Each end that takes from a machine is set to extract, as a wrench would.
        pipe(b, "pipez:fluid_pipe", FLUID_PIPE, ROW, new Direction[]{Direction.WEST, Direction.EAST}, Direction.WEST, null);
        pipe(b, "pipez:energy_pipe", ENERGY_PIPE, ROW, new Direction[]{Direction.WEST, Direction.DOWN}, Direction.WEST, Direction.EAST);
        pipe(b, "pipez:energy_pipe", ENERGY_PIPE, FLOOR, new Direction[]{Direction.UP, Direction.EAST}, null, null);

        // Cove light over the bank: teal strips let into the lining, like the ship's power aft.
        BlockState cove = CrashSite.s(com.tmac2k.allclear.registry.ModBlocks.LIGHT_STRIPS.get("cyan").get())
                .setValue(com.tmac2k.allclear.block.LightStripBlock.FACING, FRONT).setValue(com.tmac2k.allclear.block.LightStripBlock.ACROSS, true);
        for (int sx = DRAWER; sx <= DRIVE; sx++) b.set(sx, y(sx, COVE), LZ, cove);
    }

    /**
     * A Pipez pipe joined toward {@code joins} (local directions), pulling from {@code extract}, and kept apart
     * from the block toward {@code apart} (a machine it would otherwise plug into). The pipe's saved data is in
     * world directions, indexed down, up, north, south, west, east.
     */
    static void pipe(Builder b, String id, int sx, int sy, Direction[] joins, Direction extract, Direction apart) {
        StringBuilder props = new StringBuilder("has_data=true");
        for (Direction d : joins) props.append(',').append(b.face(d).getName()).append("=true");
        raw(b, sx, sy, Builder.foreign(id, props.toString()));
        b.data(sx, y(sx, sy), LZ, tag -> {
            tag.put("ExtractingSides", sides(extract == null ? null : b.face(extract)));
            tag.put("DisconnectedSides", sides(apart == null ? null : b.face(apart)));
        });
    }

    static ListTag sides(Direction on) {
        ListTag list = new ListTag();
        for (Direction d : Direction.values()) list.add(ByteTag.valueOf(d == on));
        return list;
    }

    static CompoundTag stack(String item) {
        CompoundTag tag = id(item);
        tag.putInt("count", 1);
        return tag;
    }

    static CompoundTag id(String id) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", id);
        return tag;
    }

    static void raw(Builder b, int sx, int sy, BlockState state) {
        b.raw(sx, y(sx, sy), LZ, state);
    }

    static int y(int sx, int sy) {
        return CrashSite.y(sx, sy, LZ);
    }
    /** Dev: each block of the console with its state and saved data, for the log ({@code /allclear pilgrim station}). */
    public static String report(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos origin, net.minecraft.world.level.block.Rotation rot) {
        int[][] spots = {{DRAWER, ROW}, {FLUID_PIPE, ROW}, {MAGMATOR, ROW}, {ENERGY_PIPE, ROW}, {ENERGY_PIPE, FLOOR},
                {CONTROLLER, FLOOR}, {CONTROLLER, ROW}, {CONTROLLER, TERMINAL}, {DRIVE, ROW}};
        StringBuilder out = new StringBuilder("[PILGRIM] station:");
        for (int[] s : spots) {
            var p = origin.offset(new net.minecraft.core.BlockPos(s[0], y(s[0], s[1]), LZ).rotate(rot));
            BlockState state = level.getBlockState(p);
            var be = level.getBlockEntity(p);
            String data = be == null ? "-" : be.saveWithoutMetadata(level.registryAccess()).toString();
            out.append("\n  ").append(s[0]).append(',').append(s[1]).append(' ').append(state).append(' ')
                    .append(data.length() > 700 ? data.substring(0, 700) + "..." : data);
        }
        return out.toString();
    }
}
