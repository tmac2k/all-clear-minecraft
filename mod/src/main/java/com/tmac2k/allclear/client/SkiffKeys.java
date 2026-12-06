package com.tmac2k.allclear.client;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.skiff.SkiffPilot;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.InputEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Shift lets go of a Linked Typewriter and stands the player up. While a typewriter is in use Simulated
 * swallows the movement keys, sneak among them, so a pilot at the survey skiff's keyboard could not leave
 * the seat. Here a press of the sneak key ends the typing the same way Escape does, then counts
 * as held, so the dismount follows. A typewriter that has sneak bound to something of its own is left alone.
 * Simulated is worked by reflection; without it this does nothing.
 */
public final class SkiffKeys {
    private static final String HANDLER = "dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterInteractionHandler";
    private static boolean broken;

    private SkiffKeys() {}

    public static void register(IEventBus bus) {
        bus.addListener(SkiffKeys::onKey);
    }

    private static void onKey(InputEvent.Key event) {
        Minecraft mc = Minecraft.getInstance();
        if (broken || event.getAction() != GLFW.GLFW_PRESS || mc.player == null || mc.screen != null) return;
        if (!mc.options.keyShift.matches(event.getKey(), event.getScanCode())) return;
        try {
            Class<?> handler = Class.forName(HANDLER);
            if (!handler.getMethod("getMode").invoke(null).toString().equals("ACTIVE")) return;
            Field held = handler.getDeclaredField("TYPEWRITER");
            held.setAccessible(true);
            Object typewriter = ((WeakReference<?>) held.get(null)).get();
            if (typewriter == null) return;
            Object entries = typewriter.getClass().getMethod("getTypewriterEntries").invoke(typewriter);
            Object bound = entries.getClass().getMethod("getEntry", int.class).invoke(entries, event.getKey());
            if (bound != null && !marked(bound)) return;
            // What Escape does at a typewriter: lets go of it here and tells the server.
            handler.getMethod("onKeyPress", int.class, int.class, int.class, int.class).invoke(null, GLFW.GLFW_KEY_ESCAPE, 0, GLFW.GLFW_PRESS, 0);
            mc.options.keyShift.setDown(true);
        } catch (ClassNotFoundException e) {
            broken = true;   // no Simulated in this pack
        } catch (ReflectiveOperationException | RuntimeException e) {
            broken = true;
            AllClear.LOGGER.warn("[SKIFF] could not let go of the typewriter on sneak", e);
        }
    }

    /** A key bound to the skiff's marker frequency (older skiffs had sneak bound that way). */
    private static boolean marked(Object entry) throws ReflectiveOperationException {
        ItemStack second = (ItemStack) entry.getClass().getMethod("getSecondAsItemStack").invoke(entry);
        return BuiltInRegistries.ITEM.getKey(second.getItem()).toString().equals(SkiffPilot.MARK);
    }
}
