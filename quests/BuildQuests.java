import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * All Clear quest book generator. Writes the FTB Quests 2101.1.30 files from the chapters defined in
 * {@link Chapters} (one Java file per chapter group of the plan).
 *
 *   java quests/BuildQuests.java pack/config/ftbquests/quests
 *
 * Quests, tasks and rewards get stable ids from their keys (e.g. "ch1.lockers"), so regenerating never
 * breaks saved progress as long as a key stays the same. All text goes to lang/en_us.snbt.
 */
public class BuildQuests {

    // ------------------------------------------------------------------ model

    /** Text pictures the chapters asked for (section titles, page banners), painted into the mod at the end of the build. */
    static final List<Labels.Label> LABELS = new ArrayList<>();

    enum Group {
        // Sidebar order (docs/questline-review.md): the three story chapters, then Atlas and Aftermath, then the manuals.
        STORY("story", "Story"), WORLD("world", "Atlas and Aftermath"), MANUALS("manuals", "Field Manuals");
        final String key, title;
        Group(String key, String title) { this.key = key; this.title = title; }
    }

    static final class Chapter {
        final String key, title, subtitle, icon;
        final Group group;
        final List<Quest> quests = new ArrayList<>();
        final List<Image> images = new ArrayList<>();
        String shape = "rsquare";
        /** Item and XP rewards are given the moment a quest completes (for the first chapters, before players know to claim). */
        boolean autoclaim;
        Chapter autoclaim() { autoclaim = true; return this; }
        Chapter(String key, Group group, String icon, String title, String subtitle) {
            this.key = key; this.group = group; this.icon = icon; this.title = title; this.subtitle = subtitle;
        }
        Quest quest(String key, double x, double y) {
            Quest q = new Quest(this.key + "." + key, x, y);
            q.section = section;
            quests.add(q);
            return q;
        }

        // ---------------------------------------------------------------- row pages
        // Chapters 1 and 2 read left to right (design feedback, Dec 4): each section is a column of the page,
        // placed after the one before, and every plate shares one top edge, so the titles sit in a line above
        // every quest and no dependency line can run through one. Quests in a section are written in that
        // section's own coordinates, with y = 0 the story's spine, so the spine runs straight across the page.

        /** The section title quests made from now on belong to (their plate's title on a row page). */
        String section;
        Chapter section(String title) { section = title; return this; }

        /** A section placed on a row page: its plate's x range, waiting for {@link #banner} to draw it. */
        record Placed(String name, String title, String texture, double x0, double x1) {}
        final List<Placed> placed = new ArrayList<>();
        double cursor = Double.NaN;
        static final double PAD = 0.5, GAP = 0.75;

        /**
         * Lays the parts' sections out left to right after anything already on the row, each on a plate of
         * {@code texture} wide enough for its quests and its title. Quest keys (and so FTB ids and saved
         * progress) keep the part's own prefix; local dependencies resolve against the part they were written in.
         */
        Chapter row(String texture, Chapter... parts) {
            for (Chapter p : parts) {
                Map<String, List<Quest>> bySection = new LinkedHashMap<>();
                for (Quest qu : p.quests) {
                    if (qu.section == null) throw new IllegalStateException(qu.key + " has no section, so it has no place on a row page");
                    bySection.computeIfAbsent(qu.section, s -> new ArrayList<>()).add(qu);
                }
                for (var e : bySection.entrySet()) {
                    double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
                    for (Quest qu : e.getValue()) { min = Math.min(min, qu.x - qu.size / 2); max = Math.max(max, qu.x + qu.size / 2); }
                    double tabW = 0.5 * Labels.width(e.getKey(), false) / Labels.height(false);
                    double w = Math.max(max - min + 2 * PAD, tabW + 0.9);
                    double x0 = Double.isNaN(cursor) ? min - PAD : cursor;
                    double dx = x0 + (w - (max - min)) / 2 - min;
                    for (Quest qu : e.getValue()) {
                        qu.x += dx;
                        qu.autoclaim |= p.autoclaim;
                        qu.deps.replaceAll(k -> k.contains(".") ? k : p.key + "." + k);
                        quests.add(qu);
                    }
                    placed.add(new Placed(p.key + "_" + placed.size(), e.getKey(), texture, x0, x0 + w));
                    cursor = x0 + w + GAP;
                }
                if (!p.images.isEmpty()) throw new IllegalStateException(p.key + " has pictures, which a row page can't place");
            }
            return this;
        }

        /** Draws the row's plates, all one height, each with its title on a tab across the top edge. */
        private void plates() {
            if (placed.isEmpty()) return;
            double y0 = Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
            for (Quest qu : quests) { y0 = Math.min(y0, qu.y - qu.size / 2); y1 = Math.max(y1, qu.y + qu.size / 2); }
            y0 -= PAD; y1 += PAD;
            for (Placed s : placed) {
                backdrop("band_" + s.name(), s.texture(), (s.x0() + s.x1()) / 2, (y0 + y1) / 2, s.x1() - s.x0(), y1 - y0, -2, null);
                tab(s.name(), s.title(), Labels.colourFor(s.texture()), s.x0() + 0.45, y0);
            }
            placed.clear();
        }
        /** Folds a chapter in like {@link #absorb}, but at an offset of the caller's choosing, for a laid-out page. */
        Chapter place(Chapter p, double dx, double dy) {
            for (Quest qu : p.quests) {
                qu.x += dx;
                qu.y += dy;
                qu.autoclaim |= p.autoclaim;
                qu.deps.replaceAll(k -> k.contains(".") ? k : p.key + "." + k);
                quests.add(qu);
            }
            for (Image im : p.images) images.add(im.moved(dx, dy));
            return this;
        }
        Chapter image(String texture, double x, double y, double w, double h) {
            images.add(new Image(this.key + ".img" + images.size(), texture, x, y, w, h, 0, null));
            return this;
        }
        /** A picture behind the quests (order below zero), optionally shown only once {@code dependency} is done. */
        Chapter backdrop(String name, String texture, double x, double y, double w, double h, int order, String dependency) {
            images.add(new Image(this.key + "." + name, texture, x, y, w, h, order, dependency));
            return this;
        }
        /**
         * A tinted plate behind every quest whose key starts with {@code prefix + "."} (one absorbed section),
         * padded by {@code pad} on each side: the book's section colours (docs/questline-review.md, look of the book).
         */
        Chapter band(String prefix, String title, String texture, double pad) {
            double x0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y0 = Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
            for (Quest qu : quests) {
                if (!qu.key.startsWith(prefix + ".")) continue;
                double r = qu.size / 2;
                x0 = Math.min(x0, qu.x - r); x1 = Math.max(x1, qu.x + r);
                y0 = Math.min(y0, qu.y - r); y1 = Math.max(y1, qu.y + r);
            }
            if (x0 == Double.MAX_VALUE) throw new IllegalStateException("no quests for band " + prefix);
            backdrop("band_" + prefix, texture, (x0 + x1) / 2, (y0 + y1) / 2, x1 - x0 + 2 * pad, y1 - y0 + 2 * pad, -2, null);
            // Its title on a tab across the plate's top edge, left-aligned past the corner bracket (design feedback:
            // every grouping says what it's about). Drawn under the quests, over the plate.
            return tab(prefix, title, Labels.colourFor(texture), x0 - pad + 0.45, y0 - pad);
        }
        /** A title tab whose left edge sits at x, centred on y: names a grouping that isn't a band (a ring, say). */
        Chapter tab(String name, String title, int rgb, double x, double y) {
            var label = new Labels.Label(key + "_" + name, title, rgb, false);
            LABELS.add(label);
            double h = 0.5, w = h * label.aspect();
            return backdrop("title_" + name, Labels.RES + label.name() + ".png", x + w / 2, y, w, h, 1, null);   // over the lines, so none crosses the text
        }
        /**
         * The page's name in big letters above everything on it (design feedback: start on the book's graphics).
         * Call after every quest is placed.
         */
        Chapter banner(String text, int rgb) {
            plates();
            double x0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y0 = Double.MAX_VALUE;
            for (Quest qu : quests) {
                x0 = Math.min(x0, qu.x - qu.size / 2); x1 = Math.max(x1, qu.x + qu.size / 2); y0 = Math.min(y0, qu.y - qu.size / 2);
            }
            for (Image im : images) y0 = Math.min(y0, im.y() - im.h() / 2);
            var label = new Labels.Label("banner_" + key, text, rgb, true);
            LABELS.add(label);
            double h = 1.1, w = h * label.aspect();
            return backdrop("banner", Labels.RES + label.name() + ".png", (x0 + x1) / 2, y0 - 0.4 - h / 2, w, h, -1, null);
        }
    }

    /** A picture on the chapter page. Negative order draws it behind the quests; with a dependency it shows once that quest is done. */
    record Image(String key, String texture, double x, double y, double w, double h, int order, String dependency) {
        Image moved(double dx, double dy) { return new Image(key, texture, x + dx, y + dy, w, h, order, dependency); }
    }

    static final class Quest {
        final String key;
        double x, y;
        String title, subtitle, icon, shape;
        /** The section it was written in, for a row page (null elsewhere). */
        String section;
        /** Rewards given on completion without a claim (set from the chapter the quest was written in). */
        boolean autoclaim;
        double size = 1.0;
        boolean optional;
        /** Any one dependency is enough (FTB "one_completed"), for an either-or choice. */
        boolean anyOf;
        /** Leaves this quest's dependency lines undrawn, when they would cross the whole page. */
        boolean hideLines;
        /** FTB "can_repeat": the quest resets once its rewards are claimed, for standing work (bounties). */
        boolean repeatable;
        /** FTB "hide_until_deps_complete": off the page until its dependencies are done, so it spoils nothing. */
        boolean hidden;
        /**
         * FTB "invisible" with "invisible_until_tasks: 1": off the page until its own task is done, whatever
         * its dependencies, so an Archive or Bestiary entry never spoils the thing it's about.
         */
        boolean secret;
        /** FTB "repeat_cooldown", in real seconds: how long a repeatable quest waits before it starts over. */
        int cooldown;
        final List<String> desc = new ArrayList<>();
        final List<String> deps = new ArrayList<>();
        final List<Task> tasks = new ArrayList<>();
        final List<Reward> rewards = new ArrayList<>();
        Quest(String key, double x, double y) { this.key = key; this.x = x; this.y = y; }
        Quest title(String t) { title = t; return this; }
        Quest subtitle(String s) { subtitle = s; return this; }
        Quest icon(String i) { icon = i; return this; }
        Quest shape(String s) { shape = s; return this; }
        Quest size(double s) { size = s; return this; }
        Quest optional() { optional = true; return this; }
        Quest anyOf() { anyOf = true; return this; }
        Quest hideLines() { hideLines = true; return this; }
        Quest repeatable() { repeatable = true; return this; }
        Quest hidden() { hidden = true; return this; }
        Quest secret() { secret = true; return this; }
        Quest cooldown(int seconds) { cooldown = seconds; return this; }
        /**
         * FTB "team_reward" on every reward: claimed once for the whole team, not once per member (progress is
         * shared by the team, so standing work would otherwise pay each player).
         */
        boolean teamReward;
        Quest teamReward() { teamReward = true; return this; }
        /**
         * The plain instruction (quest clarity pass): what the player has to do, in game terms, with counts and
         * mod names where they help ("Enter 5 different When Dungeons Arise structures"). Written as the first
         * line of the description, above the story text. Every quest has one (a book check).
         */
        String todo;
        Quest todo(String t) { todo = t; return this; }
        /** Each argument is a paragraph; "" is a blank line. */
        Quest desc(String... lines) { desc.addAll(List.of(lines)); return this; }
        /** A second page (FTB Quests page break): the how-to and reference that would crowd the first page. */
        Quest more(String... lines) { desc.add("{@pagebreak}"); desc.addAll(List.of(lines)); return this; }
        /** Dependencies by full key ("ch1.lockers") or chapter-local key ("lockers"). */
        Quest after(String... keys) { deps.addAll(List.of(keys)); return this; }
        /** A checkmark task: the player clicks it once they've read the quest. Its hover says so. */
        Quest check() { return check("Read this, then click here to complete"); }
        Quest check(String title) { return task(new Task("checkmark", null, 1, title)); }
        Quest event(String event, String title) { return task(new Task("advancement", "allclear:story/" + event, 1, title)); }
        Quest item(String id, int count) { return task(new Task("item", id, count, null)); }
        Quest item(String id, int count, String title) { return task(new Task("item", id, count, title)); }
        /** An item task that takes what it asks for (FTB consume_items), for hand-ins. */
        Quest consume(String id, int count, String title) { return task(new Task("item_consume", id, count, title)); }
        Quest kill(String entity, int count) { return task(new Task("kill", entity, count, null)); }
        Quest kill(String entity, int count, String title) { return task(new Task("kill", entity, count, title)); }
        Quest task(Task t) { tasks.add(t); return this; }
        Quest give(String id, int count) { rewards.add(new Reward("item", id, count, null)); return this; }
        Quest autoclaim() { autoclaim = true; return this; }
        Quest xp(int amount) { rewards.add(new Reward("xp", null, amount, null)); return this; }
        /**
         * Pick one (docs/questline-review.md, rewards: rung-end and boss quests offer one of three). Each option
         * is "item*count". Never auto-claimed: the player chooses.
         */
        Quest choice(String... options) { rewards.add(new Reward("choice", String.join(",", options), 0, null)); return this; }
        /** A command run for the player when the quest completes (no claim button). */
        Quest command(String cmd) { rewards.add(new Reward("command", cmd, 0, null)); return this; }
        /** A command whose output the player should see (a bearing, say). */
        Quest tell(String cmd) { rewards.add(new Reward("command", cmd, 1, null)); return this; }
        /**
         * A roll on one of the mod's reward loot tables ({@code allclear:rewards/<table>}), given on completion.
         * Tiers 1-4 follow the material tiers; there are themed tables too (hold, accord, endgame).
         */
        Quest loot(String table) { return command("/loot give {p} loot allclear:rewards/" + table); }
    }

    record Task(String type, String target, int count, String title) {}
    record Reward(String type, String target, int count, String title) {}

    // ------------------------------------------------------------------ ids

    /** Stable 64-bit id (FNV-1a) as 16 upper-case hex digits, never 0. */
    static String id(String key) {
        long h = 0xcbf29ce484222325L;
        for (byte b : key.getBytes(StandardCharsets.UTF_8)) { h ^= (b & 0xff); h *= 0x100000001b3L; }
        h &= 0x7FFFFFFFFFFFFFFFL;   // FTB Quests parses ids as signed longs: keep them positive
        if (h == 0) h = 1;
        return String.format("%016X", h);
    }

    // ------------------------------------------------------------------ writing

    static String q(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    static String d(double v) {
        return v + "d";
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args.length > 0 ? args[0] : "pack/config/ftbquests/quests");
        List<Chapter> chapters = Chapters.all();

        // Resolve and check keys.
        Map<String, Quest> byKey = new LinkedHashMap<>();
        for (Chapter c : chapters) for (Quest qu : c.quests) {
            if (byKey.put(qu.key, qu) != null) throw new IllegalStateException("duplicate quest key " + qu.key);
        }
        List<String> problems = BookChecks.run(chapters, byKey);
        for (String p : problems) System.err.println("book check: " + p);
        if (!problems.isEmpty() && !"warn".equals(System.getenv("BOOK_CHECKS"))) throw new IllegalStateException(problems.size() + " book check(s) failed");
        for (String k : Mods.SET.keySet()) if (!byKey.containsKey(k)) throw new IllegalStateException("Mods.SET names unknown quest " + k);
        Path recipes = out.resolve("../../../../mod/src/main/resources/data/allclear/recipe").normalize();
        Map<String, String> ids = new TreeMap<>();
        Map<String, String> lang = new TreeMap<>();

        if (Files.isDirectory(out.resolve("chapters"))) {
            try (var s = Files.list(out.resolve("chapters"))) {
                for (Path p : s.toList()) Files.delete(p);
            }
        }
        Files.createDirectories(out.resolve("chapters"));
        Files.createDirectories(out.resolve("lang"));

        // data.snbt
        Files.writeString(out.resolve("data.snbt"), String.join("\n",
                "{",
                "\tdefault_autoclaim_rewards: \"disabled\"",
                "\tdefault_consume_items: false",
                "\tdefault_quest_disable_jei: false",
                "\tdefault_quest_shape: \"rsquare\"",
                "\tdefault_reward_team: false",
                "\tdetection_delay: 20",
                "\tdisable_gui: false",
                "\tdrop_book_on_death: false",
                "\tdrop_loot_crates: false",
                "\temergency_items_cooldown: 300",
                "\tfallback_locale: \"\"",
                "\tgrid_scale: 0.5d",
                "\thide_excluded_quests: false",
                "\ticon: { id: \"allclear:crew_patch_1\" }",
                "\tlock_message: \"Not yet.\"",
                "\tloot_crate_no_drop: { boss: 0, monster: 600, passive: 4000 }",
                "\tpause_game: false",
                "\tprogression_mode: \"flexible\"",
                "\tshow_lock_icons: true",
                "\tverify_on_load: false",
                "\tversion: 13",
                "}", ""));

        // chapter_groups.snbt (the default, ungrouped, group comes first in FTB Quests; we use three named ones)
        StringBuilder groups = new StringBuilder("{\n\tchapter_groups: [\n");
        for (Group g : Group.values()) {
            String gid = id("group." + g.key);
            groups.append("\t\t{ id: \"").append(gid).append("\" }\n");
            lang.put("chapter_group." + gid + ".title", g.title);
        }
        groups.append("\t]\n}\n");
        Files.writeString(out.resolve("chapter_groups.snbt"), groups.toString());

        int order = 0;
        for (Chapter c : chapters) {
            String cid = id("chapter." + c.key);
            lang.put("chapter." + cid + ".title", c.title);
            if (c.subtitle != null) lang.put("chapter." + cid + ".chapter_subtitle", "[" + q(c.subtitle) + "]");
            StringBuilder sb = new StringBuilder();
            sb.append("{\n");
            sb.append("\tdefault_hide_dependency_lines: false\n");
            sb.append("\tdefault_quest_shape: ").append(q(c.shape)).append("\n");
            sb.append("\tfilename: ").append(q(c.key.replace('.', '_'))).append("\n");
            sb.append("\tgroup: ").append(q(id("group." + c.group.key))).append("\n");
            sb.append("\ticon: { id: ").append(q(c.icon)).append(" }\n");
            sb.append("\tid: ").append(q(cid)).append("\n");
            sb.append("\timages: [");
            for (Image im : c.images) {
                sb.append("\n\t\t{ ");
                if (im.dependency() != null) {
                    if (!byKey.containsKey(im.dependency())) throw new IllegalStateException(im.key() + " shows after unknown " + im.dependency());
                    sb.append("dependency: ").append(q(id("quest." + im.dependency()))).append(", ");
                }
                sb.append("height: ").append(d(im.h())).append(", id: ").append(q(id(im.key())))
                        .append(", image: ").append(q(im.texture()));
                if (im.order() != 0) sb.append(", order: ").append(im.order());
                sb.append(", rotation: 0.0d, width: ").append(d(im.w()))
                        .append(", x: ").append(d(im.x())).append(", y: ").append(d(im.y())).append(" }");
            }
            sb.append(c.images.isEmpty() ? "]\n" : "\n\t]\n");
            sb.append("\torder_index: ").append(order++).append("\n");
            sb.append("\tquest_links: [ ]\n");
            sb.append("\tquests: [\n");
            for (Quest qu : c.quests) {
                String qid = id("quest." + qu.key);
                ids.put(qu.key, qid);
                if (qu.title != null) lang.put("quest." + qid + ".title", qu.title);
                if (qu.subtitle != null) lang.put("quest." + qid + ".quest_subtitle", qu.subtitle);
                List<String> body = new ArrayList<>();
                if (qu.todo != null) {
                    body.add("&e&lTo do:&r &e" + qu.todo + "&r");
                    String mods = Mods.line(qu, recipes);
                    if (mods != null) body.add(mods);
                    if (!qu.desc.isEmpty() && !qu.desc.get(0).equals("{@pagebreak}")) body.add("");
                }
                body.addAll(qu.desc);
                if (!body.isEmpty()) {
                    StringBuilder ds = new StringBuilder("[");
                    for (int i = 0; i < body.size(); i++) ds.append(i == 0 ? "" : ", ").append(q(body.get(i)));
                    lang.put("quest." + qid + ".quest_desc", ds.append("]").toString());
                }
                sb.append("\t\t{\n");
                if (!qu.deps.isEmpty()) {
                    sb.append("\t\t\tdependencies: [");
                    for (int i = 0; i < qu.deps.size(); i++) {
                        String k = qu.deps.get(i);
                        String full = byKey.containsKey(k) ? k : c.key + "." + k;
                        if (!byKey.containsKey(full)) throw new IllegalStateException(qu.key + " depends on unknown " + k);
                        sb.append(i == 0 ? "" : ", ").append(q(id("quest." + full)));
                    }
                    sb.append("]\n");
                }
                if (qu.anyOf) sb.append("\t\t\tdependency_requirement: \"one_completed\"\n");
                if (qu.hideLines) sb.append("\t\t\thide_dependency_lines: true\n");
                if (qu.hidden) sb.append("\t\t\thide_until_deps_complete: true\n");
                if (qu.repeatable) sb.append("\t\t\tcan_repeat: true\n");
                if (qu.secret) sb.append("\t\t\tinvisible: true\n\t\t\tinvisible_until_tasks: 1\n");
                if (qu.cooldown > 0) sb.append("\t\t\trepeat_cooldown: ").append(qu.cooldown).append("\n");
                if (qu.icon != null) sb.append("\t\t\ticon: { id: ").append(q(qu.icon)).append(" }\n");
                sb.append("\t\t\tid: ").append(q(qid)).append("\n");
                if (qu.optional) sb.append("\t\t\toptional: true\n");
                if (!qu.rewards.isEmpty()) {
                    sb.append("\t\t\trewards: [\n");
                    for (int i = 0; i < qu.rewards.size(); i++) {
                        Reward r = qu.rewards.get(i);
                        String rid = id("reward." + qu.key + "." + i);
                        sb.append("\t\t\t\t{ ");
                        if ((c.autoclaim || qu.autoclaim) && !r.type().equals("command") && !r.type().equals("choice")) sb.append("auto: \"enabled\", ");
                        if (qu.teamReward) sb.append("team_reward: true, ");
                        switch (r.type()) {
                            case "item" -> sb.append("count: ").append(r.count()).append(", id: ").append(q(rid))
                                    .append(", item: { count: 1, id: ").append(q(r.target())).append(" }, type: \"item\"");
                            case "xp" -> sb.append("id: ").append(q(rid)).append(", type: \"xp\", xp: ").append(r.count());
                            case "command" -> sb.append("auto: \"invisible\", command: ").append(q(r.target())).append(", elevate_perms: true, id: ")
                                    .append(q(rid)).append(", permission_level: 2, silent: ").append(r.count() == 1 ? "false" : "true")
                                    .append(", type: \"command\"");
                            case "choice" -> {
                                // An inline reward table (FTB Quests reads table_data when there is no table_id): pick one.
                                String[] opts = r.target().split(",");
                                sb.append("id: ").append(q(rid)).append(", table_data: { loot_size: 1, rewards: [");
                                for (int j = 0; j < opts.length; j++) {
                                    int star = opts[j].indexOf('*');
                                    sb.append(j == 0 ? "" : ", ").append("{ count: ").append(opts[j].substring(star + 1))
                                            .append(", id: ").append(q(id("reward." + qu.key + "." + i + "." + j)))
                                            .append(", item: { count: 1, id: ").append(q(opts[j].substring(0, star)))
                                            .append(" }, type: \"item\", weight: 1.0f }");
                                }
                                sb.append("] }, type: \"choice\"");
                            }
                            default -> throw new IllegalStateException(r.type());
                        }
                        sb.append(" }\n");
                    }
                    sb.append("\t\t\t]\n");
                }
                if (qu.shape != null) sb.append("\t\t\tshape: ").append(q(qu.shape)).append("\n");
                if (qu.size != 1.0) sb.append("\t\t\tsize: ").append(d(qu.size)).append("\n");
                if (qu.tasks.isEmpty()) throw new IllegalStateException(qu.key + " has no task");
                sb.append("\t\t\ttasks: [\n");
                for (int i = 0; i < qu.tasks.size(); i++) {
                    Task t = qu.tasks.get(i);
                    String tid = id("task." + qu.key + "." + i);
                    if (t.title() != null) lang.put("task." + tid + ".title", t.title());
                    sb.append("\t\t\t\t{ ");
                    switch (t.type()) {
                        case "checkmark" -> sb.append("id: ").append(q(tid)).append(", type: \"checkmark\"");
                        case "advancement" -> sb.append("advancement: ").append(q(t.target())).append(", criterion: \"\", ")
                                .append(qu.icon != null ? "icon: { id: " + q(qu.icon) + " }, " : "").append("id: ")
                                .append(q(tid)).append(", type: \"advancement\"");
                        // "id|component=value": one data component the item must carry (a Productive Bees comb's bee type, say)
                        case "item" -> {
                            String[] part = t.target().split("\\|", 2);
                            sb.append(t.count() > 1 ? "count: " + t.count() + "L, " : "").append("id: ").append(q(tid))
                                    .append(", item: { ");
                            if (part.length > 1) {
                                String[] kv = part[1].split("=", 2);
                                sb.append("components: { ").append(q(kv[0])).append(": ").append(q(kv[1])).append(" }, ");
                            }
                            sb.append("count: 1, id: ").append(q(part[0])).append(" }")
                                    .append(part.length > 1 ? ", match_components: \"fuzzy\"" : "").append(", type: \"item\"");
                        }
                        case "item_consume" -> sb.append("consume_items: true, ").append(t.count() > 1 ? "count: " + t.count() + "L, " : "").append("id: ").append(q(tid))
                                .append(", item: { count: 1, id: ").append(q(t.target())).append(" }, type: \"item\"");
                        case "kill" -> sb.append("entity: ").append(q(t.target())).append(", id: ").append(q(tid))
                                .append(", type: \"kill\", value: ").append(t.count()).append("L");
                        default -> throw new IllegalStateException(t.type());
                    }
                    sb.append(" }\n");
                }
                sb.append("\t\t\t]\n");
                sb.append("\t\t\tx: ").append(d(qu.x)).append("\n");
                sb.append("\t\t\ty: ").append(d(qu.y)).append("\n");
                sb.append("\t\t}\n");
            }
            sb.append("\t]\n}\n");
            Files.writeString(out.resolve("chapters").resolve(c.key.replace('.', '_') + ".snbt"), sb.toString());
        }

        // lang/en_us.snbt: values that start with [ are already SNBT lists.
        StringBuilder lb = new StringBuilder("{\n");
        lang.forEach((k, v) -> lb.append("\t").append(k).append(": ").append(v.startsWith("[") ? v : q(v)).append("\n"));
        lb.append("}\n");
        Files.writeString(out.resolve("lang").resolve("en_us.snbt"), lb.toString());

        // Quest ids by key, for shot scripts ("quests <id>") and for looking things up in a save.
        StringBuilder idList = new StringBuilder("# Generated by BuildQuests.java: quest key -> FTB Quests id\n");
        ids.forEach((k, v) -> idList.append(k).append(' ').append(v).append('\n'));
        Files.writeString(out.resolve("../../../../quests/ids.txt").normalize(), idList.toString());

        // Section titles and page banners: repaint them all, so a renamed section leaves nothing stale behind.
        Path labelDir = out.resolve("../../../../mod/src/main/resources/assets/allclear/" + Labels.DIR).normalize();
        if (Files.isDirectory(labelDir)) try (var s = Files.list(labelDir)) { for (Path p : s.toList()) Files.delete(p); }
        for (Labels.Label l : LABELS) Labels.paint(l, labelDir);

        // Every story event a quest listens for needs its hidden advancement in the mod. Write the missing ones.
        Path adv = out.resolve("../../../../mod/src/main/resources/data/allclear/advancement/story").normalize();
        Files.createDirectories(adv);
        int added = 0;
        for (Chapter c : chapters) for (Quest qu : c.quests) for (Task t : qu.tasks) {
            if (!t.type().equals("advancement") || !t.target().startsWith("allclear:story/")) continue;   // vanilla advancements exist already
            Path f = adv.resolve(t.target().substring("allclear:story/".length()) + ".json");
            if (Files.exists(f)) continue;
            Files.writeString(f, "{\n  \"criteria\": { \"done\": { \"trigger\": \"minecraft:impossible\" } },\n  \"requirements\": [[\"done\"]]\n}\n");
            added++;
        }
        if (added > 0) System.out.println("Added " + added + " story advancements in " + adv);

        // E S8: each story chapter's required events and quest ids, for landing points. The lists can never drift from the book.
        Path landing = out.resolve("../../../../mod/src/main/resources/data/allclear/landing").normalize();
        Files.createDirectories(landing);
        // Row pages keep each part's prefix on its quest keys (ch1.wake...), so group by that.
        Map<String, StringBuilder[]> byPart = new java.util.TreeMap<>();
        for (Chapter c : chapters) for (Quest qu : c.quests) {
            String part = qu.key.substring(0, Math.max(0, qu.key.indexOf('.')));
            if (!part.matches("ch[0-9]") || qu.optional) continue;   // the story's parts, ch0-ch9
            StringBuilder[] b = byPart.computeIfAbsent(part, k -> new StringBuilder[] {new StringBuilder(), new StringBuilder()});
            for (int i = 0; i < qu.tasks.size(); i++) b[1].append(b[1].length() == 0 ? "" : ", ").append('"').append(id("task." + qu.key + "." + i)).append('"');
            for (Task t : qu.tasks)
                if (t.type().equals("advancement") && t.target().startsWith("allclear:story/"))
                    b[0].append(b[0].length() == 0 ? "" : ", ").append('"').append(t.target().substring("allclear:story/".length())).append('"');
        }
        for (var e : byPart.entrySet())
            Files.writeString(landing.resolve("events_" + e.getKey() + ".json"), "{\n  \"events\": [" + e.getValue()[0] + "],\n  \"tasks\": [" + e.getValue()[1] + "]\n}\n");

        // What stands behind each story event in the book: the pages that only ask to be ticked, and every required
        // quest of its own part. The Keystone's parts have a page too. An event earned with one of those pages unticked would leave the book stuck.
        StringBuilder behind = new StringBuilder("{");
        java.util.Set<String> listed = new java.util.HashSet<>();
        for (Chapter c : chapters) for (Quest qu : c.quests) for (Task t : qu.tasks) {
            if (!t.type().equals("advancement") || !t.target().startsWith("allclear:story/") || !qu.key.matches("ch[0-9][.].*") || qu.optional) continue;
            String event = t.target().substring("allclear:story/".length()), part = qu.key.substring(0, 3);
            if (!listed.add(event)) continue;
            java.util.LinkedHashSet<String> before = new java.util.LinkedHashSet<>();
            before(qu, c, chapters, byKey, before);
            List<String> pages = new ArrayList<>(), all = new ArrayList<>();
            for (String k : before) {
                Quest b = byKey.get(k);
                if (b.optional) continue;
                for (int i = 0; i < b.tasks.size(); i++) {
                    String tid = q(id("task." + k + "." + i));
                    if (b.tasks.stream().allMatch(x -> x.type().equals("checkmark"))) pages.add(tid);
                    if (k.startsWith(part + ".")) all.add(tid);
                }
            }
            behind.append(listed.size() == 1 ? "\n" : ",\n").append("  ").append(q(event)).append(": { \"chapter\": ").append(part.charAt(2))
                    .append(", \"pages\": ").append(pages).append(", \"all\": ").append(all).append(" }");
        }
        Files.writeString(landing.resolve("behind.json"), behind.append("\n}\n").toString());

        // What the card names when a chapter's last page waits on quests it never showed: everything in the book behind
        // that page, with its id and title, in play order. And the Keystone's seven parts.
        String[][] ends = {{"edge", "ch3.goes_on"}, {"landing", "ch3.landing"}, {"used_to_be", "ch4.used_to_be"}, {"signed", "ch5.signed"}, {"heard", "ch6.report"}, {"built_it", "ch7.built_it"}};
        StringBuilder open = new StringBuilder("{");
        for (String[] e : ends) {
            java.util.LinkedHashSet<String> before = new java.util.LinkedHashSet<>();
            before(byKey.get(e[1]), chapters.stream().filter(x -> x.quests.contains(byKey.get(e[1]))).findFirst().orElseThrow(), chapters, byKey, before);
            before.add(e[1]);
            open.append(open.length() == 1 ? "\n" : ",\n").append("  ").append(q(e[0])).append(": [");
            boolean first = true;
            for (String k : before) {
                if (byKey.get(k).optional) continue;
                open.append(first ? "\n" : ",\n").append("    { \"id\": ").append(q(id("quest." + k))).append(", \"title\": ").append(q(byKey.get(k).title)).append(" }");
                first = false;
            }
            open.append("]");
        }
        Files.writeString(landing.resolve("open.json"), open.append("\n}\n").toString());

        // Every quest's title by key, for the check that a card and its quest share one (CardTextTest).
        StringBuilder titles = new StringBuilder("{");
        for (Chapter c : chapters) for (Quest qu : c.quests)
            titles.append(titles.length() == 1 ? "\n" : ",\n").append("  ").append(q(qu.key)).append(": ").append(q(qu.title));
        Files.writeString(out.resolve("../../../../quests/titles.json").normalize(), titles.append("\n}\n").toString());

        // The story line's required quests, each after everything it waits on, for the headless playthrough (tools/playthrough.sh).
        java.util.Set<String> order2 = new java.util.LinkedHashSet<>();
        for (Chapter c : chapters) for (Quest qu : c.quests) {
            if (qu.optional || !qu.key.matches("ch[0-9][.].*")) continue;
            before(qu, c, chapters, byKey, order2);
            order2.add(qu.key);
        }
        StringBuilder spine = new StringBuilder("[");
        for (String k : order2) {
            Quest qu = byKey.get(k);
            if (qu.optional) continue;
            String opens = qu.rewards.stream().filter(r -> r.type().equals("command") && r.target().startsWith("/allclear chapter "))
                    .map(r -> r.target().substring("/allclear chapter ".length()).trim()).findFirst().orElse("-1");
            spine.append(spine.length() == 1 ? "\n" : ",\n").append("  { \"key\": ").append(q(k)).append(", \"id\": ").append(q(id("quest." + k)))
                    .append(", \"opens\": ").append(opens).append(", \"tasks\": [");
            for (int i = 0; i < qu.tasks.size(); i++) spine.append(i == 0 ? "" : ", ").append("{ \"id\": ").append(q(id("task." + k + "." + i)))
                    .append(", \"type\": ").append(q(qu.tasks.get(i).type())).append(", \"target\": ").append(q(qu.tasks.get(i).target() == null ? "" : qu.tasks.get(i).target())).append(" }");
            spine.append("] }");
        }
        Files.writeString(out.resolve("../../../../quests/spine.json").normalize(), spine.append("\n]\n").toString());

        int quests = chapters.stream().mapToInt(c -> c.quests.size()).sum();
        System.out.println("Wrote " + chapters.size() + " chapters, " + quests + " quests to " + out);
    }

    /** Every quest a quest waits on, however far back, earliest first. */
    private static void before(Quest qu, Chapter c, List<Chapter> chapters, Map<String, Quest> byKey, java.util.Set<String> out) {
        for (String d : qu.deps) {
            String k = byKey.containsKey(d) ? d : c.key + "." + d;
            if (out.contains(k)) continue;
            Quest b = byKey.get(k);
            Chapter home = chapters.stream().filter(x -> x.quests.contains(b)).findFirst().orElse(c);
            before(b, home, chapters, byKey, out);
            out.add(k);
        }
    }
}
