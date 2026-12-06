package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Chapter 5, Keystone (game plan stage 6): a Keystone Protocol bunker. Inside: the seven-day monitor
 * wall, the Protocol your own government signed, Project Truce's field log (Twist 2: the Restless
 * were the cleanup), and STEWARD's memo on its directive. And the Custodian, still guarding the vault.
 */
public final class Keystone {
    private Keystone() {}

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
        if (AllClearState.get(level).getChapter() >= 5 && Story.award(player, "custodian_woke")) custodian(player, level);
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

    /** Somewhere deeper in the bunker, something old starts up. */
    static void custodian(ServerPlayer player, ServerLevel level) {
        BlockPos spot = QuietEarth.openFloor(level, player.blockPosition(), 8, 16);
        if (spot == null) spot = QuietEarth.openFloor(level, player.blockPosition(), 3, 24);
        if (spot == null) spot = player.blockPosition();   // never inside a wall
        var c = StoryItems.CUSTODIAN.get().spawn(level, spot, MobSpawnType.EVENT);
        if (c != null) c.setTarget(player);
        Thoughts.think(player, "custodian");
        AllClear.LOGGER.info("[STORY] the Custodian wakes for {} at {}", player.getGameProfile().getName(), spot);
    }
}
