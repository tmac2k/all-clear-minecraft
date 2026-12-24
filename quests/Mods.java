import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

/**
 * The "Mods:" line under every quest's To do line: the mods the player has to deal with to finish it.
 * Worked out from the quest itself, so it can't drift: the mods its items and creatures come from, the mods whose
 * items an All Clear recipe takes, and When Dungeons Arise where the To do line names it. {@link #SET} covers what a
 * quest can't tell by itself (a story event for building a Quantum Computer, say).
 */
final class Mods {
    private Mods() {}

    /** Every hold is one of When Dungeons Arise's places. */
    static final java.util.regex.Pattern HOLD = java.util.regex.Pattern.compile("hold(, | by |'s chests)|(a|any|every|the first|chests in|kinds? of) holds?|(all [0-9]+|kinds of) holds?");
    static final String CORE = "All Clear Core", VANILLA = "Minecraft (no mod)", WDA = "When Dungeons Arise";

    /** Mod id to the name a player sees in JEI and on tooltips. A quest using a mod that isn't here fails the build. */
    static final Map<String, String> NAMES = new HashMap<>();
    static {
        String[] n = {"allclear", CORE, "minecraft", VANILLA, "create", "Create", "ae2", "Applied Energistics 2 (AE2)",
                "advanced_ae", "Advanced AE", "extendedae", "Extended AE", "mekanism", "Mekanism",
                "mekanismgenerators", "Mekanism Generators", "powah", "Powah", "oritech", "Oritech", "ad_astra", "Ad Astra",
                "ars_nouveau", "Ars Nouveau", "productivebees", "Productive Bees", "alltheores", "AllTheOres",
                "aeronautics", "Create Aeronautics", "simulated", "Create Aeronautics", "cataclysm", "L_Ender's Cataclysm",
                "immersive_aircraft", "Immersive Aircraft", "modularrouters", "Modular Routers", "rftoolsbase", "RFTools Base",
                "rftoolspower", "RFTools Power", "rftoolsutility", "RFTools Utility", "rftoolsstorage", "RFTools Storage",
                "rftoolsbuilder", "RFTools Builder"};
        for (int i = 0; i < n.length; i += 2) NAMES.put(n[i], n[i + 1]);
    }

    /** Quests whose mods can't be read off their items: the whole list, in order. */
    static final Map<String, List<String>> SET = new LinkedHashMap<>();
    private static void set(String key, String... mods) { SET.put(key, List.of(mods)); }
    static {
        String ae2 = NAMES.get("ae2");
        set("ch3.scorch", VANILLA);
        set("ch3.mine", "Create (or any mod with a drill, miner or quarry)", CORE);
        set("ch3.power", "Create (or any mod with a generator)", CORE);
        set("ch3.landing", "Create (or any mod with a drill and a generator)", CORE);
        set("ch3.mill", "Create (or any mod with machines)");
        set("ch5.concord", "Ars Nouveau", CORE);
        set("ch5.listener", VANILLA);
        set("ch8.silo", VANILLA);
        set("ch8.leave", "Ad Astra");
        set("ch9.home", "Ad Astra", CORE);
        set("ch10.home", "Ad Astra", CORE);
        set("hub.quantum_computer", "Advanced AE", ae2);
        set("hub.assembler_matrix", "Extended AE", ae2);
        set("hub.voss_tunes", "Advanced AE", ae2, CORE);
        set("hub.cell", "Powah or Oritech", CORE);
        set("hub.polonium", "Mekanism", "Mekanism Generators (the Fission Reactor)");
        set("manual_mekanism.keystone", "Mekanism", "Mekanism Generators (the Fission Reactor)");
        set("manual_ad_astra.mars", "Ad Astra");
        set("manual_ad_astra.steel", "Ad Astra (or any mod that makes steel)");
        set("manual_mekanism.fusion", "Mekanism Generators");
        set("bounties.site", "Create (or any mod with a drill and a generator)", CORE);
    }

    private static final Pattern ITEM = Pattern.compile("\"item\"\\s*:\\s*\"([a-z0-9_]+):");

    /** Mods whose items All Clear's own recipe for {@code item} takes (the recipe file named after it). */
    private static Set<String> ingredients(Path recipes, String item) {
        Set<String> out = new TreeSet<>();
        Path f = recipes.resolve(item + ".json");
        try {
            if (Files.exists(f)) {
                var m = ITEM.matcher(Files.readString(f));
                while (m.find()) if (!m.group(1).equals("minecraft") && !m.group(1).equals("allclear")) out.add(m.group(1));
            }
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return out;
    }

    /** The mods for {@code q}, or empty for a page that only wants reading. */
    static List<String> of(BuildQuests.Quest q, Path recipes) {
        if (SET.containsKey(q.key)) return SET.get(q.key);
        LinkedHashSet<String> ids = new LinkedHashSet<>();
        boolean core = false, vanilla = false, hold = q.todo != null && (q.todo.contains(WDA) || HOLD.matcher(q.todo).find()), onlyHolds = true;
        for (BuildQuests.Task t : q.tasks) {
            if (t.type().equals("checkmark")) continue;
            String ns = t.target().substring(0, t.target().indexOf(':')), path = t.target().substring(ns.length() + 1);
            if (!path.startsWith("story/hold")) onlyHolds = false;
            if (ns.equals("allclear")) {
                core = true;
                if (!t.type().equals("advancement")) ids.addAll(ingredients(recipes, path));
            } else if (ns.equals("minecraft")) vanilla = true;
            else ids.add(ns);
        }
        if (q.tasks.stream().allMatch(t -> t.type().equals("checkmark"))) return List.of();
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (hold) out.add(WDA);
        for (String id : ids) {
            if (!NAMES.containsKey(id)) throw new IllegalStateException(q.key + " uses mod " + id + ", which Mods.NAMES doesn't name");
            out.add(NAMES.get(id));
        }
        if (core && !(hold && onlyHolds)) out.add(CORE);
        if (out.isEmpty() && vanilla) out.add(VANILLA);
        return List.copyOf(out);
    }

    /** The line itself, or null for a page that only wants reading. */
    static String line(BuildQuests.Quest q, Path recipes) {
        List<String> mods = of(q, recipes);
        return mods.isEmpty() ? null : "&b&l" + (mods.size() == 1 ? "Mod" : "Mods") + ":&r &b" + String.join(", ", mods) + "&r";
    }
}
