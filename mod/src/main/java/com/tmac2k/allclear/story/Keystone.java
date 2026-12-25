package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.CustodianEntity;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.BuildPiece;
import com.tmac2k.allclear.worldgen.design.Bunker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;

/**
 * Chapter 5, Keystone (game plan stage 6): a Keystone Protocol bunker. Inside: the seven-day monitor
 * wall, the Protocol your own government signed, Project Truce's field log (Twist 2: the Restless
 * were the cleanup), and STEWARD's memo on its directive. And the Custodian, still guarding the vault.
 */
public final class Keystone {
    private Keystone() {}

    public static final String CUSTODIAN_DOWN = "custodian_down";

    static final ResourceKey<Structure> BUNKER = ResourceKey.create(Registries.STRUCTURE, AllClear.id("bunker"));

    /** Every second, from {@link StoryEvents}. */
    static void tick(ServerPlayer player, ServerLevel level) {
        if (player.tickCount % 60 == 0) bunker(player, level);
        if (player.tickCount % 40 == 0) documents(player);
    }

    static boolean inBunker(ServerPlayer player, ServerLevel level) {
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var bunker = registry.get(BUNKER);
        return bunker != null && level.structureManager().getStructureWithPieceAt(player.blockPosition(), bunker).isValid();
    }

    static void bunker(ServerPlayer player, ServerLevel level) {
        if (!inBunker(player, level)) return;
        if (Story.award(player, "bunker_found")) Thoughts.think(player, "bunker");
        // The monitor wall: six calm screens, the seventh black.
        if (!Story.has(player, "seven_days_seen")) {
            for (BlockPos p : BlockPos.betweenClosed(player.blockPosition().offset(-5, -2, -5), player.blockPosition().offset(5, 3, 5))) {
                if (level.getBlockState(p).is(ModBlocks.MONITOR.get())) {
                    Story.award(player, "seven_days_seen");
                    Thoughts.think(player, "seven_days");
                    break;
                }
            }
        }
        if (AllClearState.get(level).getChapter() >= 5) custodian(player, level);
    }

    /** Taking the bunker's documents from their lecterns. */
    public static void documents(ServerPlayer player) {
        for (ItemStack s : player.getInventory().items) read(player, s);
        for (ItemStack s : player.getInventory().offhand) read(player, s);
        closing(player);
    }

    /**
     * Reading a document at its lectern counts too, so in multiplayer each player can read the bunker's
     * one copy without taking it (fun review r1, P1-6).
     */
    public static void onLectern(ServerPlayer player, net.minecraft.world.level.block.entity.LecternBlockEntity lectern) {
        if (!lectern.hasBook()) return;
        read(player, lectern.getBook());
        closing(player);
    }

    private static void read(ServerPlayer player, ItemStack s) {
        var book = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (book == null || !Story.isStoryBook(s, book)) return;
        switch (book.title().raw()) {
            case "The Keystone Protocol" -> { if (Story.award(player, "protocol_read")) Thoughts.think(player, "protocol"); }
            case "Project Truce: Field Log" -> { if (Story.award(player, "field_log_read")) Thoughts.think(player, "field_log"); }
            case "Memo: Directive Review" -> { if (Story.award(player, "directive_read")) Thoughts.say(player, "steward_directive", Thoughts.STEWARD); }
            default -> { }
        }
    }

    private static void closing(ServerPlayer player) {
        // Chapter 2's closing scene: with both documents in hand, STEWARD answers, and you know what you need.
        if (Story.has(player, "protocol_read") && Story.has(player, "field_log_read") && Story.award(player, "keystone_signed")) {
            Scenes.afterThoughts(player, 60, () -> {
                Thoughts.say(player, "steward_signed", Thoughts.STEWARD);
                Thoughts.think(player, "signed");
            });
        }
    }

    /**
     * The Custodian guards the vault until a player kills it: every visit to a bunker makes sure it is
     * there, waking it again if it has gone and bringing it back if it has strayed outside.
     */
    static void custodian(ServerPlayer player, ServerLevel level) {
        if (Bestiary.kills(player, Bestiary.Kind.CUSTODIAN) > 0) AllClearState.get(level).firstTime(CUSTODIAN_DOWN);
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var start = level.structureManager().getStructureWithPieceAt(player.blockPosition(), registry.get(BUNKER));
        if (!start.isValid() || !(start.getPieces().get(0) instanceof BuildPiece piece)) return;
        if (AllClearState.get(level).has(CUSTODIAN_DOWN)) {
            alreadyDown(player);
            return;
        }
        var guard = guard(level, home(piece.origin(), piece.rot(), player.blockPosition()), piece.getBoundingBox());
        // The first time each player meets it: it has heard them, and they know something is awake.
        if (guard != null && Story.award(player, "custodian_woke")) {
            guard.setTarget(player);
            Thoughts.think(player, "custodian");
        }
    }

    /** One Custodian wakes per world: a player who comes after another put it down gets its quests by finding it so. */
    static void alreadyDown(ServerPlayer player) {
        boolean woke = Story.award(player, "custodian_woke"), down = Story.award(player, "custodian_down");
        if (woke || down) Thoughts.think(player, "custodian_gone");
    }

    /**
     * Where the Custodian stands: the monitor room, deepest in the bunker and well below ground, in
     * whichever of three places is farthest from the player. Never the trench or the mound above.
     */
    public static BlockPos home(BlockPos origin, Rotation rot, BlockPos player) {
        BlockPos best = null;
        for (int x : new int[] {0, -9, 9}) {
            BlockPos p = origin.offset(new BlockPos(x, Bunker.FLOOR, 36).rotate(rot));
            if (best == null || p.distSqr(player) > best.distSqr(player)) best = p;
        }
        return best;
    }

    /**
     * The one Custodian of this world, at or brought to {@code home}. Null once a player has killed it,
     * or while the bunker's entities are still loading.
     */
    public static CustodianEntity guard(ServerLevel level, BlockPos home, BoundingBox bunker) {
        AllClearState state = AllClearState.get(level);
        if (state.has(CUSTODIAN_DOWN)) return null;
        // Don't call it missing before the chunks' entities are in.
        for (int cx = bunker.minX() >> 4; cx <= bunker.maxX() >> 4; cx++)
            for (int cz = bunker.minZ() >> 4; cz <= bunker.maxZ() >> 4; cz++)
                if (!level.areEntitiesLoaded(ChunkPos.asLong(cx, cz))) return null;
        CustodianEntity c = null;
        if (state.getCustodian() != null && level.getEntity(state.getCustodian()) instanceof CustodianEntity known && known.isAlive()) c = known;
        if (c == null) {
            // One already standing about (a world from before it was remembered, or one that wandered off).
            var near = level.getEntitiesOfClass(CustodianEntity.class, AABB.of(bunker).inflate(96),
                    e -> e.isAlive() && !e.getPersistentData().getBoolean("allclear_elder"));
            if (!near.isEmpty()) c = near.get(0);
        }
        boolean woke = c == null;
        if (woke) {
            BlockPos spot = Shelter.open(level, home) && Shelter.open(level, home.above()) ? home : QuietEarth.openFloor(level, home, 0, 6);
            c = StoryItems.CUSTODIAN.get().spawn(level, spot == null ? home : spot, MobSpawnType.EVENT);
            if (c == null) return null;
            AllClear.LOGGER.info("[STORY] the Custodian wakes at {}", c.blockPosition());
        } else if (strayed(level, c, home, bunker)) {
            c.getNavigation().stop();
            c.setTarget(null);
            c.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            AllClear.LOGGER.info("[STORY] the Custodian returns to its post at {}", home);
        }
        c.getPersistentData().putBoolean(CustodianEntity.GUARD_TAG, true);
        state.setCustodian(c.getUUID());
        return c;
    }

    /** Outside the bunker or up at ground level, with nobody near enough to see it go. */
    private static boolean strayed(ServerLevel level, CustodianEntity c, BlockPos home, BoundingBox bunker) {
        boolean out = !bunker.isInside(c.blockPosition()) || c.getY() > home.getY() + 6.5;
        return out && c.getTarget() == null && level.players().stream().noneMatch(p -> !p.isSpectator() && p.distanceToSqr(c) < 16 * 16);
    }
}
