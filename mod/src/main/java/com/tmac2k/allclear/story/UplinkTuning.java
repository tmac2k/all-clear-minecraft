package com.tmac2k.allclear.story;

import com.tmac2k.allclear.registry.KeystoneParts;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Playtest, Dec 5: the Keystone should take AE2's end game, the Quantum Computer (Advanced AE) and the Assembler
 * Matrix (Extended AE). Some of their parts go into the Marian Colony Uplink's recipe, but parts can be crafted and
 * never built. So a new Uplink comes off the bench untuned: it locks on to Marian Colony only once both machines have
 * been built. The Keystone recipe takes only a tuned Uplink.
 *
 * <p>Every few seconds, until both are found, the blocks round each player are checked: a Quantum Computer core in
 * its {@code formed} state with Quantum Structure round it, an Assembler Matrix frame that is {@code powered} (it only
 * powers up once the matrix is whole and on a grid). A machine found counts for the whole world (the story is shared,
 * like the quest book): every player gets its story event, now or when they next log in.
 *
 * <p>Uplinks tune while carried (main inventory and off hand), and the moment they're crafted or picked up.
 */
public final class UplinkTuning {
    private UplinkTuning() {}

    public static final String QUANTUM = "quantum_computer_formed", MATRIX = "assembler_matrix_formed";
    /** The custom data a tuned Uplink carries; the Keystone recipe matches it exactly. */
    public static final String TUNED_KEY = "allclear_tuned";
    private static final int EVERY = 100, RADIUS = 10, HEIGHT = 8;

    private static Block core, structure, frame;

    public static void register(IEventBus bus) {
        bus.addListener(UplinkTuning::onPlayerTick);
        bus.addListener(UplinkTuning::onCrafted);
        bus.addListener(UplinkTuning::onPickup);
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElse(Blocks.AIR);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || (player.tickCount + player.getId()) % EVERY != 0) return;
        AllClearState state = AllClearState.get(player.server);
        boolean quantum = state.has(QUANTUM), matrix = state.has(MATRIX);
        if (!quantum || !matrix) {
            if (core == null) { core = block("advanced_ae:quantum_core"); structure = block("advanced_ae:quantum_structure"); frame = block("extendedae:assembler_matrix_frame"); }
            if (core != Blocks.AIR && frame != Blocks.AIR) {   // both mods installed
                ServerLevel level = player.serverLevel();
                BlockPos at = player.blockPosition();
                // Chunk by chunk, loaded ones only: never load or generate ground just to look.
                outer:
                for (int cx = (at.getX() - RADIUS) >> 4; cx <= (at.getX() + RADIUS) >> 4; cx++)
                    for (int cz = (at.getZ() - RADIUS) >> 4; cz <= (at.getZ() + RADIUS) >> 4; cz++) {
                        if (!level.hasChunk(cx, cz)) continue;
                        int x0 = Math.max(at.getX() - RADIUS, cx << 4), x1 = Math.min(at.getX() + RADIUS, (cx << 4) + 15);
                        int z0 = Math.max(at.getZ() - RADIUS, cz << 4), z1 = Math.min(at.getZ() + RADIUS, (cz << 4) + 15);
                        for (BlockPos p : BlockPos.betweenClosed(x0, at.getY() - HEIGHT, z0, x1, at.getY() + HEIGHT, z1)) {
                            BlockState s = level.getBlockState(p);
                            if (!quantum && s.is(core) && flag(s, "formed") && framed(level, p)) { found(player, state, QUANTUM); quantum = true; }
                            else if (!matrix && s.is(frame) && flag(s, "powered")) { found(player, state, MATRIX); matrix = true; }
                            if (quantum && matrix) break outer;
                        }
                    }
            }
        }
        // A machine someone else built counts for this player too.
        if (quantum && !Story.has(player, QUANTUM)) Story.award(player, QUANTUM);
        if (matrix && !Story.has(player, MATRIX)) Story.award(player, MATRIX);
        if (quantum && matrix) tuneAll(player);
    }

    /** A lone core forms a computer by itself; the quest asks for the real thing, a core built into Quantum Structure. */
    private static boolean framed(ServerLevel level, BlockPos core) {
        for (BlockPos p : BlockPos.betweenClosed(core.offset(-3, -3, -3), core.offset(3, 3, 3)))
            if (level.getBlockState(p).is(structure)) return true;
        return false;
    }

    private static void found(ServerPlayer player, AllClearState state, String key) {
        if (!state.firstTime(key)) return;
        Component line = Component.translatable(key.equals(QUANTUM) ? "message.allclear.quantum_online" : "message.allclear.matrix_online",
                player.getDisplayName()).withStyle(ChatFormatting.AQUA);
        for (ServerPlayer p : player.server.getPlayerList().getPlayers()) {
            p.displayClientMessage(line, false);
            p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.3F);
        }
    }

    private static boolean ready(Player player) {
        return player instanceof ServerPlayer sp && AllClearState.get(sp.server).has(QUANTUM) && AllClearState.get(sp.server).has(MATRIX);
    }

    private static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack stack = event.getCrafting();
        if (stack.is(KeystoneParts.MARIAN_UPLINK.get()) && !isTuned(stack) && ready(event.getEntity())) {
            tune(stack);
            if (event.getEntity() instanceof ServerPlayer sp) CounterMoves.jam(sp);   // C12
        }
    }

    private static void onPickup(ItemEntityPickupEvent.Post event) {
        if (event.getOriginalStack().is(KeystoneParts.MARIAN_UPLINK.get()) && event.getPlayer() instanceof ServerPlayer sp && ready(sp)) tuneAll(sp);
    }

    private static boolean flag(BlockState s, String name) {
        for (Property<?> p : s.getProperties())
            if (p.getName().equals(name) && p instanceof BooleanProperty b) return s.getValue(b);
        return false;
    }

    /** Tunes every untuned Uplink the player carries (main inventory and off hand). */
    static void tuneAll(ServerPlayer player) {
        boolean any = false;
        var inv = player.getInventory();
        for (var list : java.util.List.of(inv.items, inv.offhand))
            for (ItemStack stack : list)
                if (stack.is(KeystoneParts.MARIAN_UPLINK.get()) && !isTuned(stack)) {
                    tune(stack);
                    any = true;
                }
        if (any) player.displayClientMessage(Component.translatable("message.allclear.uplink_tuned").withStyle(ChatFormatting.AQUA), false);
        if (any) CounterMoves.jam(player);   // C12: STEWARD answers the Uplink
    }

    public static void tune(ItemStack stack) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(TUNED_KEY, true);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static boolean isTuned(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(TUNED_KEY);
    }
}
