package com.tmac2k.allclear.world;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.BuildPiece;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.design.PilgrimRefit;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The Pilgrim refit's trigger: a player holding Lattice Keels uses one of the wreck's flight consoles. If they
 * hold enough for her weight, the keels are taken and the ship is refitted ({@link PilgrimRefit#refit}); if
 * not, they're told how many she needs. A world's Pilgrim is refitted once.
 */
public final class PilgrimEvents {
    private PilgrimEvents() {}

    public static void register(IEventBus bus) {
        // Ahead of the story's console handler (the captain's log), which cancels the click.
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGH, PilgrimEvents::onUse);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        ItemStack held = event.getItemStack();
        if (!held.is(ModBlocks.LATTICE_KEEL.get().asItem())) return;
        if (!level.getBlockState(event.getPos()).is(ModBlocks.FLIGHT_CONSOLE.get())) return;
        boolean wreck = level.dimension() == Level.OVERWORLD && WorldEvents.inWreck(level, event.getPos());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!wreck && !PilgrimRefit.refitted(level)) {
            // A copy of the wreck (built by command, say), or a console carried off: the keels only take in this world's own Pilgrim.
            tell(player, "This console isn't in this world's Pilgrim. The keels only take in her own wreck, at the crash site.", ChatFormatting.GRAY);
            return;
        }
        if (PilgrimRefit.refitted(level)) {
            tell(player, "The Pilgrim is already refitted. Her dash is on the flight deck, by the stair.", ChatFormatting.GRAY);
            return;
        }
        BuildPiece piece = WorldEvents.crashPiece(level);
        if (piece == null) return;
        if (Builder.foreign("simulated:physics_assembler", null) == null) {
            tell(player, "The keels need Create Aeronautics to lift anything.", ChatFormatting.RED);
            return;
        }
        var survey = PilgrimRefit.survey(level, piece.origin(), piece.rot());
        int need = survey.keels();
        if (!player.getAbilities().instabuild && held.getCount() < need) {
            tell(player, String.format("The console reads her mass: about %.0f. To lift her she needs %d Lattice Keels; you hold %d.",
                    survey.mass(), need, held.getCount()), ChatFormatting.GOLD);
            return;
        }
        var result = PilgrimRefit.refit(level, piece.origin(), piece.rot());
        if (!result.ok()) {
            tell(player, "The refit failed: " + result.message(), ChatFormatting.RED);
            return;
        }
        if (!player.getAbilities().instabuild) held.shrink(need);
        level.playSound(null, event.getPos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5F, 0.7F);
        level.playSound(null, event.getPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1.0F, 0.6F);
        tell(player, "The lattice takes. Her back straightens, the breach plates over, the engines wake. "
                + "Her dash is on the flight deck by the stair: read the flight card.", ChatFormatting.AQUA);
        ItemStack card = flightCard();
        if (!player.getInventory().add(card)) player.drop(card, false);
        com.tmac2k.allclear.story.Story.award(player, "pilgrim_refit");
        AllClear.LOGGER.info("[PILGRIM] refitted by {} with {} keels", player.getGameProfile().getName(), need);
    }

    private static void tell(ServerPlayer player, String text, ChatFormatting colour) {
        player.sendSystemMessage(Component.literal(text).withStyle(colour));
    }

    /** The Pilgrim's flight card: how to free her and fly her, the skiff's keys at ten times the mass. */
    public static ItemStack flightCard() {
        return Builder.book("Pilgrim Flight Card", "Pilgrim Flight Ops",
                "PILGRIM\nFLIGHT CARD\n\nRefitted on the lattice.\n\n1. Board by the port hatch, up the ladder where the breach was.\n\n"
                        + "2. Flight deck, by the stair: the dash. Typewriter, four throttles to its right.",
                "3. Behind the typewriter: the retro throttle. Behind the throttles' far end: the lattice throttle. "
                        + "Keep it open: it powers the keels in her spine.\n\n"
                        + "4. The Physics Assembler beside the seat: pull it to free her from the ground.",
                "5. Keyboard: right-click the typewriter. Shift lets go.\n\nW: engines up a notch.\nS: tap for less; HOLD to brake, "
                        + "keep holding to back up.\nA, D: turn. She is long: give her time.",
                "Space: climb while held.\nCtrl: descend while held.\nX: close all throttles.\n\n"
                        + "Let go of Space and Ctrl and she holds her height.",
                "6. To park: set her down level on her legs, under walking pace, close the throttles and pull the assembler again. "
                        + "She becomes part of the ground where she stands.\n\n"
                        + "FUEL: a closed loop keeps every thruster full.");
    }
}
