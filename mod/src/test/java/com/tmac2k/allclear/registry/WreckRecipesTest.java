package com.tmac2k.allclear.registry;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every block of the Pilgrim's wreck can be crafted (owner, Dec 6), and the recipe book unlocks each of those
 * recipes. A new wreck block goes in {@link #WRECK}; this fails until it has a recipe.
 */
class WreckRecipesTest {
    static final List<String> WRECK = List.of(
            "hull_plate", "hull_plate_orange", "hull_plate_grimy", "hull_plate_scorched", "hull_plate_dark",
            "hull_plate_slab", "hull_plate_dark_slab", "hull_plate_grimy_slab", "hull_plate_scorched_slab",
            "hull_plate_stairs", "hull_plate_dark_stairs", "torn_hull_plate", "torn_hull_plate_orange",
            "light_strip_orange", "light_strip_warm_white", "light_strip_white", "light_strip_cyan", "light_strip_blue",
            "light_strip_green", "light_strip_dark", "light_strip_red",
            "crash_seat", "crew_helmet", "supply_case", "flight_console", "monitor", "hull_hatch",
            "hull_plate_slope", "hull_plate_dark_slope", "hull_panel", "hull_panel_dark", "hull_panel_orange", "hull_vent");

    /** The Pilgrim's aircraft parked on the skiff's deck: each can be built again once lost. */
    static final List<String> AIRCRAFT = List.of("kestrel", "survey_flyer");

    static final Path DATA = Path.of("src/main/resources/data/allclear");

    static JsonObject json(Path p) {
        try {
            return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    @Test
    void everyWreckBlockHasARecipeTheBookUnlocks() throws IOException {
        Set<String> made = new HashSet<>(), wreckRecipes = new TreeSet<>();
        try (Stream<Path> files = Files.list(DATA.resolve("recipe"))) {
            for (Path p : files.toList()) {
                String result = json(p).getAsJsonObject("result").get("id").getAsString();
                made.add(result);
                if (WRECK.contains(result.substring(result.indexOf(':') + 1)))
                    wreckRecipes.add("allclear:" + p.getFileName().toString().replace(".json", ""));
            }
        }
        Set<String> missing = new TreeSet<>();
        for (String id : WRECK) if (!made.contains("allclear:" + id)) missing.add(id);
        for (String id : AIRCRAFT) if (!made.contains("allclear:" + id)) missing.add(id);
        assertTrue(missing.isEmpty(), "wreck blocks with no recipe: " + missing);

        Set<String> unlocked = new HashSet<>();
        json(DATA.resolve("advancement/recipes/wreck_blocks.json")).getAsJsonObject("rewards").getAsJsonArray("recipes")
                .forEach(e -> unlocked.add(e.getAsString()));
        wreckRecipes.removeAll(unlocked);
        assertTrue(wreckRecipes.isEmpty(), "wreck recipes the recipe book never unlocks: " + wreckRecipes);
    }
}
