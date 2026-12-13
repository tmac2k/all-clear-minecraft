package com.tmac2k.allclear.client;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/**
 * Makes our lights glow under shader packs. A pack decides what glows from its block.properties, a list of block
 * IDs that names vanilla and a few hundred known mods but not us, so our lamps only got Complementary's faint
 * automatic glow on their brightest pixels. Iris hands that list to {@code WorldRenderingSettings.setBlockStateIds}
 * (IrisBlockIdsMixin), and this adds our lit block states to it before it is stored.
 *
 * With Euphoria Patches (the pack's default shader) each light takes Euphoria's "Modded Light Source" ID for its
 * colour (block.21000-21024: a glow over the whole block plus coloured light). Under any other pack it copies the ID
 * the pack gave a vanilla light of the same colour. Lights with lit parts on a frame (monitors, radios, the port's
 * fixtures) are left out: their lit parts are full-bright model elements, which Complementary already picks out.
 */
public final class ShaderGlow {
    private ShaderGlow() {
    }

    /** Euphoria's modded light colours, in its ID order (21000 + 2 * ordinal), with a vanilla light for other packs. */
    enum Glow {
        WHITE(Blocks.SEA_LANTERN), BROWN(Blocks.SHROOMLIGHT), RED(Blocks.SHROOMLIGHT), ORANGE(Blocks.SHROOMLIGHT),
        YELLOW(Blocks.GLOWSTONE), LIME(Blocks.VERDANT_FROGLIGHT), GREEN(Blocks.VERDANT_FROGLIGHT), CYAN(Blocks.SEA_LANTERN),
        LIGHT_BLUE(Blocks.SEA_LANTERN), BLUE(Blocks.SEA_LANTERN), PURPLE(Blocks.PEARLESCENT_FROGLIGHT),
        MAGENTA(Blocks.PEARLESCENT_FROGLIGHT), PINK(Blocks.PEARLESCENT_FROGLIGHT),
        /** A flame on a stick: the torch's own treatment (only its hot pixels glow) in every pack. */
        TORCH(Blocks.TORCH);

        final Block standIn;

        Glow(Block standIn) {
            this.standIn = standIn;
        }

        int euphoriaId(boolean strong) {
            return this == TORCH ? -1 : (strong ? 21026 : 21000) + 2 * ordinal();
        }
    }

    /**
     * A glow for a block's states that give at least {@code minLight} (so a switched-off strip stays dark). Strong
     * lights are all lamp, so they take Euphoria's constant "Emissive Blocks" IDs (block.21026-21050: glow 3.0, about
     * glowstone's); the rest take its "Modded Light Source" IDs, which glow from 1.0 up with the texture's brightness.
     */
    record Rule(Glow glow, int minLight, boolean strong) {
    }

    static final Map<String, Rule> RULES = new HashMap<>();

    static {
        strong("light_strip_white", Glow.WHITE, 5);
        strong("light_strip_warm_white", Glow.WHITE, 5);
        strong("light_strip_cyan", Glow.CYAN, 5);
        strong("light_strip_blue", Glow.BLUE, 5);
        strong("light_strip_green", Glow.LIME, 5);
        strong("light_strip_orange", Glow.ORANGE, 5);
        strong("light_strip_red", Glow.RED, 1);               // the dim markers a launched colony leaves on
        strong("flickering_light_strip_teal", Glow.CYAN, 5);  // lit only; the off flicker keeps its faint glow
        strong("flood_strip", Glow.ORANGE, 5);
        rule("steward_hex_panel", Glow.CYAN, 1);
        strong("steward_hex_node", Glow.CYAN, 5);
        strong("jammer_core", Glow.CYAN, 1);
        rule("hologram_land", Glow.CYAN, 1);
        rule("hologram_sea", Glow.LIGHT_BLUE, 1);
        rule("vigilite_heart", Glow.LIME, 1);
        rule("cradlium_block", Glow.ORANGE, 1);
        rule("vigilite_block", Glow.LIME, 1);
        rule("hexium_block", Glow.CYAN, 1);
        rule("flare", Glow.TORCH, 1);
    }

    /**
     * Our ores, for the pack's "Glowing Ores" setting. Complementary (and Euphoria Patches on it) keeps IDs for
     * modded ores by host rock (block.10024 stone, 10026 netherrack, 10028 end stone) and lights the pixels that
     * differ from the texture's border, so each ore is one baked texture (mod/tools/BakeOreTextures.java). Other
     * packs get the ID of a vanilla ore of about the same colour.
     */
    record Ore(int complementaryId, Block standIn) {
    }

    static final Map<String, Ore> ORES = Map.of(
            "cradlite_ore", new Ore(10024, Blocks.DEEPSLATE_COPPER_ORE),
            "vigilite_ore", new Ore(10026, Blocks.EMERALD_ORE),
            "hexium_ore", new Ore(10028, Blocks.DIAMOND_ORE));

    private static void rule(String path, Glow glow, int minLight) {
        RULES.put(path, new Rule(glow, minLight, false));
    }

    private static void strong(String path, Glow glow, int minLight) {
        RULES.put(path, new Rule(glow, minLight, true));
    }

    /** The shader pack's block ID map with our lights added; the same map when there is nothing to add to. */
    public static Object2IntMap<BlockState> extend(Object2IntMap<BlockState> ids) {
        if (ids == null || ids.isEmpty()) return ids;
        boolean euphoria = euphoria();
        Object2IntOpenHashMap<BlockState> out = new Object2IntOpenHashMap<>(ids);
        out.defaultReturnValue(ids.defaultReturnValue());
        int added = 0;
        for (Map.Entry<String, Rule> e : RULES.entrySet()) {
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("allclear", e.getKey()));
            if (block == Blocks.AIR) continue;
            Rule rule = e.getValue();
            int id = euphoria && rule.glow().euphoriaId(rule.strong()) >= 0 ? rule.glow().euphoriaId(rule.strong()) : standInId(ids, rule.glow().standIn);
            if (id < 0) continue;
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (ids.containsKey(state) || state.getLightEmission() < rule.minLight()) continue;
                out.put(state, id);
                added++;
            }
        }
        boolean complementary = euphoria || complementary(ids);
        for (Map.Entry<String, Ore> e : ORES.entrySet()) {
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("allclear", e.getKey()));
            if (block == Blocks.AIR) continue;
            int id = complementary ? e.getValue().complementaryId() : standInId(ids, e.getValue().standIn());
            if (id < 0) continue;
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (ids.containsKey(state)) continue;
                out.put(state, id);
                added++;
            }
        }
        com.tmac2k.allclear.AllClear.LOGGER.info("Shader glow: {} All Clear block states mapped ({})", added, euphoria ? "Euphoria Patches" : complementary ? "Complementary" : "vanilla stand-ins");
        return added == 0 ? ids : out;
    }

    /** The ID the pack gave the stand-in's default state, or -1 if the pack doesn't list it. */
    private static int standInId(Object2IntMap<BlockState> ids, Block standIn) {
        BlockState s = standIn.defaultBlockState();
        return ids.containsKey(s) ? ids.getInt(s) : -1;
    }

    /** Whether the pack numbers blocks as Complementary does: iron ore at 10272, diamond ore at 10320. */
    private static boolean complementary(Object2IntMap<BlockState> ids) {
        return standInId(ids, Blocks.IRON_ORE) == 10272 && standInId(ids, Blocks.DIAMOND_ORE) == 10320;
    }

    /** Whether the active pack is patched by Euphoria Patches (its patched copy is named "... + EuphoriaPatches_x"). */
    private static boolean euphoria() {
        try {
            Object name = Class.forName("net.irisshaders.iris.Iris").getMethod("getCurrentPackName").invoke(null);
            return name != null && name.toString().contains("EuphoriaPatches");
        } catch (Throwable t) {
            return false;
        }
    }
}
