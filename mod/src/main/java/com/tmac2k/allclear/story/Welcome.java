package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.item.CrewPatchItem;
import com.tmac2k.allclear.worldgen.Anchors;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Chapter 2, The Welcome (game plan stage 2): reaching the settlement, the clues hidden in ordinary
 * play, and the first report home, which is the reveal. When the player reports from the settlement,
 * the settler beside them stops, its face opens on white light, and STEWARD speaks. From then on the
 * player knows; Marian doesn't, and STEWARD owns the only radio that reaches Mars.
 */
public final class Welcome {
    private Welcome() {}

    /** How close to the settlement's centre counts as being there. */
    static final int SETTLEMENT_RADIUS = 72;

    public static void register(IEventBus bus) {
        bus.addListener(Welcome::onInteractEntity);
        bus.addListener(Welcome::onAttack);
    }

    @org.jetbrains.annotations.Nullable
    static BlockPos settlement(ServerLevel level) {
        return Anchors.block(level.getSeed(), Anchors.SETTLEMENT).orElse(null);
    }

    static boolean atSettlement(ServerPlayer player) {
        BlockPos s = settlement(player.serverLevel());
        if (s == null) return false;
        double dx = player.getX() - s.getX(), dz = player.getZ() - s.getZ();
        return dx * dx + dz * dz < SETTLEMENT_RADIUS * SETTLEMENT_RADIUS;
    }

    /** Every second, from {@link StoryEvents}: arrival and the clues you notice just by being there. */
    static void tick(ServerPlayer player, ServerLevel level) {
        if (!Story.has(player, "settlement_reached") && atSettlement(player)) {
            Story.award(player, "settlement_reached");
            Thoughts.think(player, "settlement");
        }
        // Books and patches in the pack.
        if (player.tickCount % 40 == 0) {
            for (ItemStack s : player.getInventory().items) {
                if (s.getItem() instanceof CrewPatchItem && Story.award(player, "patch_found")) Thoughts.think(player, "patch");
                var book = s.get(DataComponents.WRITTEN_BOOK_CONTENT);
                String forged = ForgedReports.kindOf(s);   // C7: a forged sheet in the pack
                if (!forged.isEmpty() && Story.award(player, "doc_forged_" + forged)) Story.award(player, "doc_forged");
                if (book == null || !Story.isStoryBook(s, book)) continue;
                String title = book.title().raw();
                read(player, title);
                Archive.onBook(player, title);   // the quest book's Archive (game plan 11.5)
            }
        }
        // At night near the walls: a Restless walks right past a settler.
        if (!Story.has(player, "walked_past") && level.isNight() && Story.has(player, "settlement_reached")) {
            for (RestlessEntity r : level.getEntitiesOfClass(RestlessEntity.class, player.getBoundingBox().inflate(32))) {
                if (!level.getEntitiesOfClass(FacsimileEntity.class, r.getBoundingBox().inflate(5)).isEmpty() && player.hasLineOfSight(r)) {
                    Story.award(player, "walked_past");
                    Thoughts.think(player, "walked_past");
                    break;
                }
            }
        }
    }

    private static void onInteractEntity(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof FacsimileEntity f && !f.isDark()
                && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) {
            if (Story.award(player, "settler_talked")) Scenes.after(player, 70, () -> Thoughts.think(player, "knew_name"));
        }
    }

    /** Hitting a settler: no blood, just a seam (F3). */
    private static void onAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof FacsimileEntity) {
            if (Story.award(player, "settler_wounded")) Scenes.after(player, 30, () -> Thoughts.think(player, "no_blood"));
        }
        // A crew patch in a frame goes straight into your pack, not onto the floor where it's easily lost
        // (team feedback, fun review r1 batch 2).
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof net.minecraft.world.entity.decoration.ItemFrame frame
                && frame.getItem().getItem() instanceof CrewPatchItem) {
            ItemStack patch = frame.getItem().copy();
            frame.setItem(ItemStack.EMPTY);
            if (!player.getInventory().add(patch)) player.drop(patch, false);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.allclear.patch_taken", patch.getHoverName())
                    .withStyle(ChatFormatting.GOLD), true);
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.0F);
            event.setCanceled(true);
        }
    }

    /**
     * The radio, used in chapter 2 or later. The first time it's used at the settlement it sends the
     * first report and plays the reveal. Returns true when it took over the radio (so the radio's own
     * reply doesn't also play).
     */
    static boolean onRadio(ServerPlayer player, BlockPos radio) {
        // Keyed on the reveal finishing, not starting: quitting mid-scene lets the report be sent again.
        if (Story.has(player, "the_reveal") || com.tmac2k.allclear.world.AllClearState.get(player.level()).getChapter() < 2) return false;
        if (!Story.has(player, "settlement_reached")) return false;
        if (CHOOSING.containsKey(player.getUUID())) { askFirst(player); return true; }   // put away unanswered: it asks again
        if (REVEALING.contains(player.getUUID())) return true;   // already playing
        // The reveal needs a face: if no settler is close, the nearest one comes over to see what you're doing.
        ServerLevel level = player.serverLevel();
        List<FacsimileEntity> around = level.getEntitiesOfClass(FacsimileEntity.class, player.getBoundingBox().inflate(SETTLEMENT_RADIUS),
                f -> !f.isDark());
        around.sort(Comparator.comparingDouble(f -> f.distanceToSqr(player)));
        if (!around.isEmpty() && around.get(0).distanceToSqr(player) > NEAR * NEAR) {
            REVEALING.add(player.getUUID());
            FacsimileEntity walker = around.get(0);
            Thoughts.think(player, "settler_coming");
            walkOver(player, radio, walker, 0);
            return true;
        }
        offerFirst(player, radio);   // C9
        return true;
    }

    /** How close a settler must be for the reveal to play on its face. */
    static final int NEAR = 12;

    /** Steers a settler towards the player for up to 15 seconds, then plays the report wherever it got to. */
    private static void walkOver(ServerPlayer player, BlockPos radio, FacsimileEntity walker, int tries) {
        walker.getNavigation().moveTo(player, 1.0);
        Scenes.after(player, 20, () -> {
            if (walker.isAlive() && walker.distanceToSqr(player) > 9 && tries < 15) walkOver(player, radio, walker, tries + 1);
            else offerFirst(player, radio);
        });
    }

    /** The first report home, and STEWARD answering it. About 30 seconds. */
    private static final java.util.Set<java.util.UUID> REVEALING = new java.util.HashSet<>();

    /** Settlers each reveal froze, so a death or logout mid-scene can let them go (fun review r1). */
    private static final java.util.Map<java.util.UUID, List<FacsimileEntity>> FROZEN = new java.util.HashMap<>();

    static void forget(java.util.UUID id) {
        CHOOSING.remove(id);
        REVEALING.remove(id);
        thaw(FROZEN.remove(id));
    }

    static void clearAll() {
        CHOOSING.clear();
        REVEALING.clear();
        FROZEN.values().forEach(Welcome::thaw);
        FROZEN.clear();
    }

    private static void thaw(List<FacsimileEntity> settlers) {
        if (settlers == null) return;
        for (FacsimileEntity f : settlers) {
            if (!f.isAlive()) continue;
            f.setNoAi(false);
            f.setFaceOpen(false);
            f.getPersistentData().remove("allclear_frozen");
        }
    }

    // ---------------------------------------------------------------- C9: the first report is a choice

    /** Where the player chose their first words (story data): hopeful, wary or alarm. Absent means hopeful. */
    public static final String FIRST_KEY = "FirstReport";
    public static final String[] KINDS = {"hopeful", "wary", "alarm"};
    static final int CHOICE_RANGE = 8;
    /** Readiness at the reveal for each choice: your words carried STEWARD's case, or two words got through. */
    static int readinessFor(String kind) { return kind.equals("hopeful") ? 5 : kind.equals("alarm") ? -5 : 0; }

    private static final java.util.Map<java.util.UUID, BlockPos> CHOOSING = new java.util.HashMap<>();

    /** Before anything is sent: "What do I tell them?" and three answers on the screen. Only walking off cancels it. */
    static void offerFirst(ServerPlayer player, BlockPos radio) {
        REVEALING.add(player.getUUID());
        CHOOSING.put(player.getUUID(), radio.immutable());
        Thoughts.think(player, "first_report_choice");
        askFirst(player);
        watchChoice(player, radio);
    }

    private static void askFirst(ServerPlayer player) {
        List<String> labels = new java.util.ArrayList<>(), details = new java.util.ArrayList<>(), commands = new java.util.ArrayList<>();
        for (String k : KINDS) {
            labels.add("report.allclear.first.choice_" + k);
            details.add("report.allclear.first.hover_" + k);
            commands.add("allclear_first " + k);
        }
        com.tmac2k.allclear.network.StoryNetwork.sendChoice(player, new com.tmac2k.allclear.network.StoryNetwork.Choice("report.allclear.first.prompt", labels, details, commands));
    }

    private static void watchChoice(ServerPlayer player, BlockPos radio) {
        Scenes.after(player, 20, () -> {
            if (!radio.equals(CHOOSING.get(player.getUUID()))) return;   // chosen, or gone
            boolean away = !player.isAlive() || player.distanceToSqr(radio.getX() + 0.5, radio.getY() + 0.5, radio.getZ() + 0.5) > CHOICE_RANGE * CHOICE_RANGE;
            if (away) {
                cancelChoice(player.getUUID());
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("report.allclear.first.cancelled").withStyle(ChatFormatting.GRAY), true);
            } else watchChoice(player, radio);
        });
    }

    static void cancelChoice(java.util.UUID id) {
        if (CHOOSING.remove(id) != null) REVEALING.remove(id);
    }

    /** Tests: whether this player is choosing their first words. */
    public static boolean choosing(ServerPlayer player) { return CHOOSING.containsKey(player.getUUID()); }

    /** The click: sends the chosen words. */
    public static boolean choose(ServerPlayer player, String kind) {
        BlockPos radio = CHOOSING.remove(player.getUUID());
        if (radio == null || !java.util.Arrays.asList(KINDS).contains(kind)) {
            if (radio != null) CHOOSING.put(player.getUUID(), radio);
            return false;
        }
        firstReport(player, radio, kind);
        return true;
    }

    public static void registerCommand(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> d) {
        d.register(net.minecraft.commands.Commands.literal("allclear_first")
                .then(net.minecraft.commands.Commands.argument("kind", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            return choose(p, com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "kind")) ? 1 : 0;
                        })));
    }

    /** Reading a settlement book on its lectern counts too: there is one copy of each, and more than one player. */
    public static void onLectern(ServerPlayer player, net.minecraft.world.level.block.entity.LecternBlockEntity lectern) {
        var book = lectern.hasBook() ? lectern.getBook().get(DataComponents.WRITTEN_BOOK_CONTENT) : null;
        if (book != null && Story.isStoryBook(lectern.getBook(), book)) read(player, book.title().raw());
    }

    private static void read(ServerPlayer player, String title) {
        if (title.equals("The Gift of the Truce") && Story.award(player, "truce_book")) Thoughts.think(player, "truce_book");
        if (title.equals("Household Notes") && Story.award(player, "household_notes")) Thoughts.think(player, "household");
    }

    public static void firstReport(ServerPlayer player, BlockPos radio) {
        firstReport(player, radio, "hopeful");
    }

    public static void firstReport(ServerPlayer player, BlockPos radio, String kind) {
        CHOOSING.remove(player.getUUID());
        StoryEvents.data(player).putString(FIRST_KEY, kind);
        REVEALING.add(player.getUUID());
        ServerLevel level = player.serverLevel();
        Story.award(player, "first_report");
        AllClear.LOGGER.info("[STORY] first report from {} at {}", player.getGameProfile().getName(), radio);
        say(player, kind.equals("hopeful") ? "report.allclear.first.out" : "report.allclear.first.out_" + kind, ChatFormatting.GOLD);
        StoryRecord.emit(player, "first_report", "kind", kind);   // E S1
        level.playSound(null, radio, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.8F, 1.2F);

        List<FacsimileEntity> near = level.getEntitiesOfClass(FacsimileEntity.class, player.getBoundingBox().inflate(32),
                f -> !f.isDark());
        near.sort(Comparator.comparingDouble(f -> f.distanceToSqr(player)));
        FacsimileEntity speaker = near.isEmpty() ? null : near.get(0);

        Scenes.after(player, 60, () -> say(player, "report.allclear.first.sent", ChatFormatting.DARK_GRAY));
        // Every settler near you stops what it's doing and turns to look at you.
        Scenes.after(player, 90, () -> {
            for (FacsimileEntity f : near) {
                f.getNavigation().stop();
                f.setNoAi(true);
                f.getPersistentData().putBoolean("allclear_frozen", true);
                face(f, player);
            }
            FROZEN.put(player.getUUID(), near);
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.AMBIENT, 0.8F, 0.5F);
        });
        Scenes.after(player, 120, () -> {
            for (FacsimileEntity f : near) face(f, player);
            if (speaker != null) {
                speaker.setFaceOpen(true);
                level.playSound(null, speaker.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 1.0F, 1.6F);
            }
            // The radio answers in the recall's own voice: the tone that called the Pilgrim home (11.1).
            Motif.play(player, Motif.Variant.RECALL);
            Thoughts.say(player, kind.equals("hopeful") ? "steward_relayed" : "steward_relayed_" + kind, Thoughts.STEWARD);
        });
        Scenes.after(player, 130, () -> Thoughts.say(player, "steward_hello", Thoughts.STEWARD));
        Scenes.after(player, 135, () -> Thoughts.think(player, "reveal_recognise"));
        Scenes.after(player, 140, () -> Thoughts.think(player, speaker != null ? "reveal_face" : "reveal_voice"));
        // The recall tone turns wrong as the face opens: same notes, the last one flat. Played just after the
        // RECALL motif's busy window (16 ticks + 10 from tick 120), or Motif.play would drop it.
        Scenes.after(player, 148, () -> Motif.play(player, Motif.Variant.WRONG));
        Scenes.after(player, 150, () -> Thoughts.say(player, "steward_safe", Thoughts.STEWARD));
        Scenes.after(player, 160, () -> Thoughts.say(player, "steward_continue", Thoughts.STEWARD));
        Scenes.after(player, 165, () -> Thoughts.say(player, "steward_crew", Thoughts.STEWARD));
        // Back to the day, as if nothing happened.
        Scenes.afterThoughts(player, 120, () -> {
            for (FacsimileEntity f : near) {
                f.setNoAi(false);
                f.setFaceOpen(false);
                f.getPersistentData().remove("allclear_frozen");
            }
            FROZEN.remove(player.getUUID());
            REVEALING.remove(player.getUUID());
            OwnVoice.move(player.server, readinessFor(kind));   // C9: before the chapter 3 forgery
            Story.award(player, "the_reveal");
            Story.award(player, "mission_confirm");
            com.tmac2k.allclear.network.StoryNetwork.sendReadiness(player, 0);   // readiness on the visor from here (proposal D3)
            Story.stewardForgotten(player);   // seen the masked ones before it knew what STEWARD was: it says so now
            Story.setChapter(player.server, Math.max(3, com.tmac2k.allclear.world.AllClearState.get(level).getChapter()));
        });
    }

    private static void face(FacsimileEntity f, ServerPlayer player) {
        double dx = player.getX() - f.getX(), dz = player.getZ() - f.getZ();
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        f.setYRot(yaw);
        f.setYHeadRot(yaw);
        f.setYBodyRot(yaw);
        f.yRotO = yaw;
    }

    private static void say(ServerPlayer player, String key, ChatFormatting color) {
        player.sendSystemMessage(Component.translatable(key).withStyle(color));
    }

    /** Settlers who are mid-scene (for tests). */
    static boolean anyFrozen(ServerLevel level, BlockPos at) {
        return !level.getEntitiesOfClass(FacsimileEntity.class, new AABB(at).inflate(32), FacsimileEntity::isNoAi).isEmpty();
    }
}
