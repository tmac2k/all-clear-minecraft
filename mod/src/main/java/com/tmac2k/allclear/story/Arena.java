package com.tmac2k.allclear.story;

import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.BuildPiece;
import com.tmac2k.allclear.worldgen.design.StewardArena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Polish plan D2: the hex hall as STEWARD's arena, in world coordinates. Found through the facility's halls
 * piece (its origin and rotation), so it works for any facility in any orientation. The fight seals the hall's
 * doorways with hex panels while you are inside, and opens them again when you leave it, die or log out.
 */
public record Arena(BlockPos origin, Rotation rot) {
    /** The player's saved list of sealed cells, so a restart or relog can open them again. */
    static final String SEAL_TAG = "allclear_arena_seal";

    /** The arena of the facility the player stands in, or null outside one. */
    @Nullable
    public static Arena find(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var facility = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Facility.FACILITY);
        if (facility == null) return null;
        var start = level.structureManager().getStructureWithPieceAt(player.blockPosition(), facility);
        if (!start.isValid()) return null;
        for (StructurePiece p : start.getPieces())
            if (p instanceof BuildPiece bp && bp.design().equals("facility_halls")) return new Arena(bp.origin(), bp.rot());
        return null;
    }

    /** Local (facility frame) to world. */
    public BlockPos world(int x, int y, int z) {
        return origin.offset(new BlockPos(x, y, z).rotate(rot));
    }

    /** World to local: the inverse rotation. */
    public BlockPos local(BlockPos world) {
        return world.subtract(origin).rotate(inverse(rot));
    }

    static Rotation inverse(Rotation r) {
        return switch (r) {
            case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
            default -> r;
        };
    }

    /** Whether the player stands inside the hall. */
    public boolean contains(ServerPlayer player) {
        BlockPos l = local(player.blockPosition());
        return StewardArena.inHall(l.getX(), l.getY(), l.getZ());
    }

    /**
     * Fills every open cell of the doorway plane with hex panels and saves which, so only those are opened
     * later. Run again each check, it re-seals anything broken. Returns how many cells were newly sealed.
     */
    public int seal(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        var hex = ModBlocks.STEWARD_HEX_PANEL.get().defaultBlockState();
        long[] saved = player.getPersistentData().getLongArray(SEAL_TAG);
        List<Long> cells = new ArrayList<>();
        for (long c : saved) cells.add(c);
        int added = 0;
        for (int x = StewardArena.X0; x <= StewardArena.X1; x++)
            for (int y = 0; y < StewardArena.SEAL_H; y++) {
                BlockPos p = world(x, y, StewardArena.SEAL_Z);
                if (!level.isLoaded(p)) continue;
                boolean ours = cells.contains(p.asLong());
                if (level.getBlockState(p).isAir() && (ours || saved.length == 0)) {
                    level.setBlock(p, hex, Block.UPDATE_ALL);
                    if (!ours) cells.add(p.asLong());
                    added++;
                }
            }
        // Cover (fun review backlog 23): STEWARD raises hex pillars out of the floor, waist to head high, so
        // there's somewhere to break line of sight from the Likenesses' arrows and the core's bolts.
        for (int[] c : StewardArena.COVER)
            for (int dx = 0; dx < 2; dx++)
                for (int dz = 0; dz < 2; dz++)
                    for (int y = 0; y < c[2]; y++) {
                        BlockPos p = world(c[0] + dx, y, c[1] + dz);
                        if (!level.isLoaded(p)) continue;
                        boolean ours = cells.contains(p.asLong());
                        if (level.getBlockState(p).isAir() && (ours || saved.length == 0) && !level.getBlockState(world(c[0] + dx, -1, c[1] + dz)).isAir()) {
                            level.setBlock(p, hex, Block.UPDATE_ALL);
                            if (!ours) cells.add(p.asLong());
                            added++;
                        }
                    }
        if (added > 0) {
            com.tmac2k.allclear.AllClear.LOGGER.info("[STORY] arena sealed {} cells for {}", added, player.getGameProfile().getName());
            player.getPersistentData().putLongArray(SEAL_TAG, cells.stream().mapToLong(Long::longValue).toArray());
            level.playSound(null, player.blockPosition(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.5F);
        }
        return added;
    }

    /** Whether the player's fight has the hall sealed. */
    public static boolean sealed(ServerPlayer player) {
        return player.getPersistentData().getLongArray(SEAL_TAG).length > 0;
    }

    /** Opens whatever this player's fight sealed (only cells still holding a hex panel). */
    public static void open(ServerPlayer player) {
        long[] cells = player.getPersistentData().getLongArray(SEAL_TAG);
        player.getPersistentData().remove(SEAL_TAG);
        open(player.serverLevel(), cells);
    }

    static void open(ServerLevel level, long[] cells) {
        if (cells.length == 0) return;
        com.tmac2k.allclear.AllClear.LOGGER.info("[STORY] arena opened {} cells", cells.length);
        for (long c : cells) {
            BlockPos p = BlockPos.of(c);
            if (level.getBlockState(p).is(ModBlocks.STEWARD_HEX_PANEL.get())) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.playSound(null, BlockPos.of(cells[0]), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.5F);
    }
}
