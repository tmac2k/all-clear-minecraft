package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.StewardCoreEntity;
import com.tmac2k.allclear.story.Monolith.Vault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * STEWARD's real hardware in the vault (build spec section 2, step 5), when Applied Energistics 2 is loaded:
 * the four relays become 5 x 5 frames of AE2 controllers, each fed by a hidden Creative Energy Cell that the
 * fight swaps out when the relay is cut (the frame goes dark in a tick) and back in when it closes; the Vesper's
 * cradle is a ring of controllers; and drive banks full of storage cells stand in the rack faces, each its own
 * network. Nothing here touches the AE2 API: it only places blocks (the AE2 spike showed that's enough), so AE2
 * stays a soft dependency. Without AE2 the hex-panel frames from {@link Monolith#dress} stay.
 */
public final class MonolithHardware {
    private MonolithHardware() {}

    static final ResourceLocation CONTROLLER = ResourceLocation.parse("ae2:controller"),
            CELL = ResourceLocation.parse("ae2:creative_energy_cell"), DRIVE = ResourceLocation.parse("ae2:drive");
    static final String STORAGE_CELL = "ae2:item_storage_cell_1k";

    /** Each relay's power cell, in vault coordinates (x, h, z): behind the floor frames, under the high ones. */
    static final int[][] CELLS = {{-21, 1, 0}, {21, 1, 0}, {-20, 8, 22}, {20, 8, 22}};
    static final int[] SOCKET_CELL = {0, 0, -11};

    /**
     * Drive banks: wall (0 north +z, 1 south -z, 2 east +x, 3 west -x), the first controller's coordinate along the
     * wall, controllers in the row, drive rows stacked on them, and the controllers' height. The drives are the
     * middle of the row (one controller bare at each end).
     */
    static final int[][] BANKS = {
            {0, -16, 6, 3, 1}, {0, 11, 6, 3, 1}, {1, -14, 6, 3, 1}, {1, 15, 6, 3, 1},
            {2, -15, 6, 3, 1}, {2, 10, 6, 3, 1}, {3, -15, 6, 3, 1}, {3, 10, 6, 3, 1},
            {0, -15, 4, 1, 9}, {0, 12, 4, 1, 9}, {1, -14, 4, 1, 9}, {1, 8, 4, 1, 9},
            {2, -14, 4, 1, 9}, {2, 11, 4, 1, 9}, {3, -14, 4, 1, 9}, {3, 11, 4, 1, 9}};
    static final int FACE = Vault.HALF - 2;   // the racks' front face

    public static boolean available() {
        return net.neoforged.fml.ModList.get().isLoaded("ae2") && BuiltInRegistries.BLOCK.containsKey(CONTROLLER)
                && BuiltInRegistries.BLOCK.containsKey(CELL) && BuiltInRegistries.BLOCK.containsKey(DRIVE);
    }

    static BlockState block(ResourceLocation id) {
        Block b = BuiltInRegistries.BLOCK.get(id);
        return b == null ? Blocks.AIR.defaultBlockState() : b.defaultBlockState();
    }

    /** True for any AE2 block: the vault's hardware is STEWARD's, not loot. */
    public static boolean hardware(BlockState s) {
        return "ae2".equals(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace());
    }

    /** Lays the hardware in, once per vault (after {@link Monolith#dress}). */
    public static void install(ServerLevel level, Vault v, boolean dark) {
        if (!available()) return;
        BlockState ctrl = block(CONTROLLER), cell = block(CELL);
        // The relays keep their cyan hex frames from dress(): AE2 controllers cycle through colours on their own, so
        // they can't show a relay's state, and next to the drive banks they read as decor (art review r2).
        // The Vesper's cradle: a U of controllers round the socket, its cell under the floor.
        for (int x = -3; x <= 3; x++) Monolith.set(level, v, x, 1, Monolith.SOCKET[2], ctrl);
        for (int h = 2; h <= 4; h++) { Monolith.set(level, v, -3, h, Monolith.SOCKET[2], ctrl); Monolith.set(level, v, 3, h, Monolith.SOCKET[2], ctrl); }
        Monolith.set(level, v, SOCKET_CELL[0], SOCKET_CELL[1], SOCKET_CELL[2], cell);
        int drives = 0;
        for (int[] bank : BANKS) drives += bank(level, v, bank[0], bank[1], bank[2], bank[3], bank[4], ctrl, cell);
        AllClear.LOGGER.info("[STORY] STEWARD's hardware installed at {}: 4 relays, the cradle, {} drives", v.origin(), drives);
        if (dark) powerDown(level, v);   // STEWARD already beaten in this world: the banks go in dark (review r3)
    }

    /** One bank: a row of controllers in the rack face, drives stacked on the middle ones, a cell behind the first. */
    static int bank(ServerLevel level, Vault v, int wall, int start, int length, int rows, int h0, BlockState ctrl, BlockState cell) {
        Direction into = switch (wall) { case 0 -> Direction.NORTH; case 1 -> Direction.SOUTH; case 2 -> Direction.WEST; default -> Direction.EAST; };
        int n = 0;
        for (int i = 0; i < length; i++) {
            int along = start + i;
            int[] at = wallPos(wall, along, FACE), behind = wallPos(wall, along, FACE + 1), front = wallPos(wall, along, FACE - 1);
            // Controllers only under the drives (bare ends read as more relay frames from across the vault).
            if (i > 0 && i < length - 1) Monolith.set(level, v, at[0], h0, at[1], ctrl);
            if (i == 1) Monolith.set(level, v, behind[0], h0, behind[1], cell);
            // The rack's light strips in front of the bank come out (they'd sit on the drives' faces).
            for (int h = h0; h <= h0 + rows; h++)
                if (!level.getBlockState(v.world(front[0], h, front[1])).isSolid()) Monolith.set(level, v, front[0], h, front[1], Blocks.AIR.defaultBlockState());
            if (i == 0 || i == length - 1) continue;
            for (int r = 1; r <= rows; r++) {
                BlockPos p = v.world(at[0], h0 + r, at[1]);
                Monolith.put(level, p, facing(block(DRIVE), Monolith.rotate(v, into)), 2);
                fill(level, p);
                n++;
            }
        }
        return n;
    }

    /** (x, z) of a wall cell: `along` the wall, `depth` its coordinate across (26 is the rack face). */
    static int[] wallPos(int wall, int along, int depth) {
        return switch (wall) {
            case 0 -> new int[] {along, depth};
            case 1 -> new int[] {along, -depth};
            case 2 -> new int[] {depth, along};
            default -> new int[] {-depth, along};
        };
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static BlockState facing(BlockState s, Direction d) {
        for (Property<?> p : s.getProperties())
            if (p.getName().equals("facing") && p instanceof DirectionProperty dp && dp.getPossibleValues().contains(d))
                return s.setValue((Property) dp, d);
        return s;
    }

    /** Ten 1k storage cells in a drive, through its saved data (the format the AE2 spike read back). */
    static void fill(ServerLevel level, BlockPos p) {
        var be = level.getBlockEntity(p);
        if (be == null) return;
        CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
        CompoundTag inv = new CompoundTag();
        for (int i = 0; i < 10; i++) {
            CompoundTag item = new CompoundTag();
            item.putString("id", STORAGE_CELL);
            item.putInt("count", 1);
            inv.put("item" + i, item);
        }
        tag.put("inv", inv);
        be.loadWithComponents(tag, level.registryAccess());
        be.setChanged();
        level.sendBlockUpdated(p, be.getBlockState(), be.getBlockState(), 3);
    }

    /** The fight is over: every power cell in the vault is swapped for a glossy panel and the networks go dark. */
    public static void powerDown(ServerLevel level, Vault v) {
        if (!available()) return;
        Block cell = BuiltInRegistries.BLOCK.get(CELL);
        java.util.List<BlockPos> spots = new java.util.ArrayList<>();
        for (int[] bank : BANKS) {
            int[] behind = wallPos(bank[0], bank[1] + 1, FACE + 1);
            spots.add(v.world(behind[0], bank[4], behind[1]));
        }
        spots.add(v.world(SOCKET_CELL[0], SOCKET_CELL[1], SOCKET_CELL[2]));
        for (int[] c : CELLS) spots.add(v.world(c[0], c[1], c[2]));
        for (BlockPos p : spots) if (level.getBlockState(p).is(cell)) Monolith.put(level, p, Monolith.gloss(), 3);
    }

    /** Salvage: (id, count) laid into the cache when the fight ends. Creative cells never; ordinary ones, two. */
    static final Object[][] SALVAGE = {{"ae2:drive", 12}, {"ae2:controller", 16}, {"ae2:fluix_covered_dense_cable", 64}, {"ae2:energy_cell", 2}};
    static final int SALVAGE_CELLS = 40;
    /** The cache: a double chest east of the pad (local x 5, z -18 and -17), facing the pad. */
    static final int[][] CACHE = {{5, 1, -17}, {5, 1, -18}};

    /**
     * The fight is over (either ending): STEWARD's spares by the pad, a double chest of the parts its servers were
     * built from. Build spec section 8: both endings get the salvage. Returns the chest's first half, or null.
     */
    public static BlockPos salvage(ServerLevel level, Vault v) {
        if (!available()) return null;
        Direction face = Monolith.rotate(v, Direction.WEST);
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, face);
        BlockPos a = v.world(CACHE[0][0], CACHE[0][1], CACHE[0][2]), b = v.world(CACHE[1][0], CACHE[1][1], CACHE[1][2]);
        if (level.getBlockState(a).is(Blocks.CHEST)) return a;   // already laid (a second ending call)
        Monolith.put(level, a, chest.setValue(net.minecraft.world.level.block.ChestBlock.TYPE, net.minecraft.world.level.block.state.properties.ChestType.LEFT), 3);
        Monolith.put(level, b, chest.setValue(net.minecraft.world.level.block.ChestBlock.TYPE, net.minecraft.world.level.block.state.properties.ChestType.RIGHT), 3);
        java.util.List<net.minecraft.world.item.ItemStack> loot = new java.util.ArrayList<>();
        for (Object[] s : SALVAGE) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse((String) s[0]));
            if (item == net.minecraft.world.item.Items.AIR) continue;
            int left = (Integer) s[1];
            while (left > 0) { int n = Math.min(left, item.getDefaultMaxStackSize()); loot.add(new net.minecraft.world.item.ItemStack(item, n)); left -= n; }
        }
        var cell = BuiltInRegistries.ITEM.get(ResourceLocation.parse(STORAGE_CELL));
        if (cell != net.minecraft.world.item.Items.AIR) for (int i = 0; i < SALVAGE_CELLS; i++) loot.add(new net.minecraft.world.item.ItemStack(cell));
        int slot = 0;
        for (BlockPos p : new BlockPos[] {a, b})
            if (level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity c)
                for (int i = 0; i < c.getContainerSize() && slot < loot.size(); i++) c.setItem(i, loot.get(slot++));
        AllClear.LOGGER.info("[STORY] STEWARD's salvage by the pad at {}: {} stacks", a, slot);
        return a;
    }

    /** Dev: logs the controller state of each relay frame, the cradle and every bank. */
    public static void report(ServerLevel level, Vault v) {
        StringBuilder out = new StringBuilder("[STORY] STEWARD's hardware:");
        int[][] relays = {{-20, 1, 0}, {20, 1, 0}, {-20, 9, 22}, {20, 9, 22}};
        for (int i = 0; i < 4; i++) out.append(" relay").append(i).append('=').append(state(level, v.world(relays[i][0], relays[i][1], relays[i][2])));
        out.append(" cradle=").append(state(level, v.world(0, 1, Monolith.SOCKET[2])));
        for (int k = 0; k < BANKS.length; k++) {
            int[] at = wallPos(BANKS[k][0], BANKS[k][1] + 1, FACE);
            out.append(" bank").append(k).append('=').append(state(level, v.world(at[0], BANKS[k][4], at[1])));
        }
        AllClear.LOGGER.info(out.toString());
    }

    static String state(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        for (Property<?> prop : s.getProperties()) if (prop.getName().equals("state")) return String.valueOf(s.getValue(prop));
        return BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
    }

    /** A relay's frame lit (its cell in) or dark (the cell swapped for a glossy panel). */
    static void power(StewardCoreEntity c, int i, boolean on) {
        if (!available()) return;
        ServerLevel level = (ServerLevel) c.level();
        int[] cell = CELLS[i];
        BlockPos p = Monolith.vault(c).world(cell[0], cell[1], cell[2]);
        BlockState now = level.getBlockState(p);
        boolean isCell = now.is(BuiltInRegistries.BLOCK.get(CELL));
        // Only where the hardware went in: an old arena without it keeps its glossy bracket.
        if (on && !isCell && now.is(Monolith.gloss().getBlock()) && level.getBlockState(Monolith.breaker(c, i).below(2)).is(BuiltInRegistries.BLOCK.get(CONTROLLER)))
            Monolith.put(level, p, block(CELL), 3);
        else if (!on && isCell) Monolith.put(level, p, Monolith.gloss(), 3);
    }
}
