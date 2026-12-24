import java.util.*;

/**
 * The quest line review's book tests (docs/questline-review.md, "Tests the finished line should pass" and
 * "Quest-writing rules"), checked every time the book is built. A failure stops the build.
 *
 * Spine quests are the story chapters' required quests. Their descriptions keep to 50 words and name no
 * mod (that belongs in the Field Manuals), and no spine quest asks for more than 16 of an item. Playing
 * the required quests in order, a story chapter never has more than 12 quests open at once.
 */
final class BookChecks {
    private BookChecks() {}

    /** A regex word boundary and whitespace run, built from a char so no escaping can go wrong. */
    static final String B = (char) 92 + "b", WS = (char) 92 + "s+";
    static final int MAX_WORDS = 50, MAX_ITEMS = 16, MAX_OPEN = 12, MIN_TASK_WORDS = 3, MAX_TODO_WORDS = 30;
    static final String[] MODS = {"Create", "AE2", "Applied Energistics", "Mekanism", "Powah", "Oritech", "Ad Astra",
            "Ars Nouveau", "RFTools", "Aeronautics", "Just Dire Things", "Sable"};

    static List<String> run(List<BuildQuests.Chapter> chapters, Map<String, BuildQuests.Quest> byKey) {
        List<String> out = new ArrayList<>();
        // Task hovers say what's needed (design feedback, Dec 4): a custom title replaces FTB's own "12x Item"
        // line, so it has to carry the count itself, as a number.
        for (BuildQuests.Chapter c : chapters) for (BuildQuests.Quest q : c.quests) for (BuildQuests.Task t : q.tasks) {
            if (t.title() == null) continue;
            if (t.count() > 1 && !t.title().matches(".*" + B + t.count() + B + ".*"))
                out.add(q.key + ": task \"" + t.title() + "\" asks for " + t.count() + " but its hover doesn't say " + t.count());
        }
        // Nothing vanishes by accident: FTB Quests also hides a quest while every quest it waits on is hidden,
        // so one hidden() on the story line takes whole chapters and manuals off the page (0.1.6 did this).
        Set<String> gone = new HashSet<>();
        for (BuildQuests.Chapter c : chapters) for (BuildQuests.Quest q : c.quests) if (q.hidden || q.secret) gone.add(q.key);
        for (boolean more = true; more; ) {
            more = false;
            for (BuildQuests.Chapter c : chapters) for (BuildQuests.Quest q : c.quests) {
                if (gone.contains(q.key) || q.deps.isEmpty()) continue;
                boolean all = true;
                for (String d : q.deps) all &= gone.contains(byKey.containsKey(d) ? d : c.key + "." + d);
                if (!all) continue;
                gone.add(q.key);
                more = true;
                out.add(q.key + ": never shown early, because every quest it waits on is hidden");
            }
        }
        // Quest clarity pass: every quest opens with a plain "To do" line, and every story event's hover says
        // what to do, in every chapter (the hover is all the player sees of an event).
        for (BuildQuests.Chapter c : chapters) for (BuildQuests.Quest q : c.quests) {
            if (q.todo == null || q.todo.isBlank()) out.add(q.key + ": no To do line (say plainly what the player has to do)");
            else if (q.todo.trim().split(WS).length > MAX_TODO_WORDS) out.add(q.key + ": To do line is over " + MAX_TODO_WORDS + " words");
            for (BuildQuests.Task t : q.tasks)
                if (t.type().equals("advancement") && (t.title() == null || t.title().trim().split(WS).length < MIN_TASK_WORDS))
                    out.add(q.key + ": task \"" + t.title() + "\" is too vague a hover (say what to do, " + MIN_TASK_WORDS + "+ words)");
        }
        for (BuildQuests.Chapter c : chapters) {
            if (c.group != BuildQuests.Group.STORY) continue;
            for (BuildQuests.Quest q : c.quests) {
                if (q.optional) continue;
                // Only the first page counts: the second (after a page break) is reference.
                int brk = q.desc.indexOf("{@pagebreak}");
                String text = String.join(" ", brk < 0 ? q.desc : q.desc.subList(0, brk)).replaceAll("&[0-9a-fk-or]", "");
                int words = text.isBlank() ? 0 : text.trim().split(WS).length;
                if (words > MAX_WORDS) out.add(q.key + ": " + words + " words (spine limit " + MAX_WORDS + ")");
                // The hub's ingredient quests are the machine spokes: naming their mod is their job.
                if (!q.key.startsWith("hub.")) for (String m : MODS) if (java.util.regex.Pattern.compile(B + java.util.regex.Pattern.quote(m) + B).matcher(text).find())
                    out.add(q.key + ": names " + m + " (mod names go in the Field Manuals)");
                for (BuildQuests.Task t : q.tasks) {
                    if (t.type().equals("item") && t.count() > MAX_ITEMS) out.add(q.key + ": asks for " + t.count() + " " + t.target());
                }
            }
            // A player who skips every optional quest can still finish: nothing required waits on an optional quest.
            for (BuildQuests.Quest q : c.quests) {
                if (q.optional) continue;
                for (String d : q.deps) {
                    BuildQuests.Quest dep = byKey.containsKey(d) ? byKey.get(d) : byKey.get(c.key + "." + d);
                    if (dep != null && dep.optional && !q.anyOf) out.add(q.key + ": required, but waits on optional " + dep.key);
                }
            }
            // A reward at least every third quest (polish plan B4): items, a loot roll or a pick, not just XP.
            {
                int n = 0, with = 0;
                StringBuilder dry = new StringBuilder();
                for (BuildQuests.Quest q : c.quests) {
                    n++;
                    boolean item = q.rewards.stream().anyMatch(r -> !r.type().equals("xp") && !(r.type().equals("command") && !r.target().startsWith("/loot")));
                    if (item) with++; else dry.append(' ').append(q.key).append(q.optional ? "*" : "");
                }
                if (System.getenv("BOOK_REWARDS") != null) System.err.println(c.key + ": " + with + "/" + n + " give items; none:" + dry);
                if (with * 3 < n) out.add(c.key + ": only " + with + " of " + n + " quests give items (at least one in three)");
            }
            int open = maxOpen(c, byKey);
            if (open > MAX_OPEN) out.add(c.key + ": " + open + " quests open at once (limit " + MAX_OPEN + ")");
        }
        return out;
    }

    /**
     * Plays a chapter as a steady player would: each step finishes the quest that has been open longest
     * (side quests included), and counts the quests open (unlocked, not done) along the way.
     */
    static int maxOpen(BuildQuests.Chapter c, Map<String, BuildQuests.Quest> byKey) {
        Set<String> here = new HashSet<>();
        for (BuildQuests.Quest q : c.quests) here.add(q.key);
        Set<String> done = new HashSet<>();
        LinkedHashSet<String> queue = new LinkedHashSet<>();   // open quests, oldest first
        int max = 0;
        while (true) {
            for (BuildQuests.Quest q : c.quests) if (!done.contains(q.key) && unlocked(q, c, here, done)) queue.add(q.key);
            if (queue.size() > max && System.getenv("BOOK_OPEN") != null && c.key.equals(System.getenv("BOOK_OPEN")))
                System.err.println("open " + queue.size() + ": " + queue);
            max = Math.max(max, queue.size());
            if (queue.isEmpty()) return max;
            String next = queue.iterator().next();
            queue.remove(next);
            done.add(next);
        }
    }

    private static boolean unlocked(BuildQuests.Quest q, BuildQuests.Chapter c, Set<String> here, Set<String> done) {
        if (q.deps.isEmpty()) return true;
        boolean any = false, all = true;
        for (String d : q.deps) {
            String k = here.contains(d) ? d : here.contains(c.key + "." + d) ? c.key + "." + d : d;
            boolean ok = !here.contains(k) || done.contains(k);   // other chapters count as done
            any |= ok;
            all &= ok;
        }
        return q.anyOf ? any : all;
    }
}
