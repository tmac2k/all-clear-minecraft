package com.tmac2k.allclear.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.network.StoryNetwork;
import com.tmac2k.allclear.story.Facility;
import com.tmac2k.allclear.story.Guidance;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.StoryGates;
import com.tmac2k.allclear.story.Thoughts;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Wave 1 of the holistic proposals (docs/proposals): the mods added on Dec 4 gated, no foreign source of the story
 * metals, story mobs safe from capture, Haddad's log, the "where I am" thought, the card text, and the readiness line.
 */
@GameTestHolder(AllClear.MODID)
@PrefixGameTestTemplate(false)
public final class WaveOneGameTests {
    private static final String PLATFORM = "platform";

    private WaveOneGameTests() {}

    static JsonObject lang(String ns) {
        try (var in = WaveOneGameTests.class.getResourceAsStream("/assets/" + ns + "/lang/en_us.json")) {
            if (in == null) throw new IllegalStateException("no lang file for " + ns);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    /** The mods added on Dec 4 are gated until chapter 3 at least (Create add-ons 2); story mobs can't be captured. */
    @GameTest(template = PLATFORM, batch = "wave1_gates")
    public static void decemberModsAreGated(GameTestHelper h) {
        String[][] expect = {
                {"wirelesschargers:charger", "3"}, {"create_aquatic_ambitions:anything", "2"},
                {"mysticalagriculture:inferium_essence", "3"}, {"productivebees:advanced_oak_beehive", "3"}, {"cataclysm:ignitium_ingot", "3"},
                {"hostilenetworks:sim_chamber", "3"}, {"industrialforegoing:mob_crusher", "3"}, {"mob_grinding_utils:fan", "3"},
                {"mffs:projector", "3"}, {"pylons:expulsion_pylon", "3"}, {"arseng:source_cell", "3"},
                {"aether:skyroot_planks", "3"}};
        for (String[] e : expect) {
            int got = StoryGates.chapterFor(ResourceLocation.parse(e[0]));
            h.assertTrue(got >= Integer.parseInt(e[1]), e[0] + " opens at chapter " + got + ", expected " + e[1]);
        }
        TagKey<EntityType<?>> noCapture = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse("c:capturing_not_supported"));
        for (String id : new String[] {"restless", "facsimile", "crew", "adam", "noor", "forgotten"}) {
            var type = BuiltInRegistries.ENTITY_TYPE.get(AllClear.id(id));
            h.assertTrue(type.is(noCapture), id + " can be captured");
        }
        h.succeed();
    }

    /** Cradlium, Vigilite and Hexium come only from our own recipes (no other mod crafts or grows them). */
    @GameTest(template = PLATFORM, batch = "wave1_metals")
    public static void noForeignSourceOfStoryMetals(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var access = server.registryAccess();
        for (var holder : server.getRecipeManager().getRecipes()) {
            var out = holder.value().getResultItem(access);
            if (out.isEmpty()) continue;
            var id = BuiltInRegistries.ITEM.getKey(out.getItem());
            if (!id.getNamespace().equals(AllClear.MODID)) continue;
            String path = id.getPath();
            if (!(path.contains("cradlium") || path.contains("vigilite") || path.contains("hexium"))) continue;
            String ns = holder.id().getNamespace();
            h.assertTrue(ns.equals(AllClear.MODID) || ns.equals("kubejs"), "a foreign recipe makes " + id + ": " + holder.id());
        }
        h.succeed();
    }

    /** Freeing Haddad after reading his log: his two lines, your thought, STEWARD's, and the event; without it, neither. */
    @GameTest(template = PLATFORM, batch = "wave1_haddad")
    public static void haddadCorrectsHisLog(GameTestHelper h) {
        ServerPlayer reader = h.makeMockServerPlayerInLevel();
        Story.award(reader, "read_log");
        Facility.haddad(reader);
        h.assertTrue(Story.has(reader, "haddad_log"), "reading the log and freeing Haddad didn't award haddad_log");
        ServerPlayer other = h.makeMockServerPlayerInLevel();
        Facility.haddad(other);
        h.assertFalse(Story.has(other, "haddad_log"), "haddad_log without the log read");
        var story = lang("allclear_story");
        for (String k : new String[] {"crew_haddad_freed", "crew_haddad_freed_2", "crew_haddad_freed_alt", "haddad_log", "steward_haddad_log", "steward_forgotten"})
            h.assertTrue(story.has("thought.allclear." + k), "missing thought " + k);
        h.assertTrue(story.has("book.allclear.captains_log.3_true"), "missing Haddad's own last page");
        h.succeed();
    }

    /** Back after half an hour: the "where I am" thought is queued; after ten minutes it isn't. */
    @GameTest(template = PLATFORM, batch = "wave1_resume")
    public static void whereIAmOnLogin(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Story.award(p, "wake");
        long now = System.currentTimeMillis();
        h.assertTrue(!Guidance.current(p).id().isEmpty(), "no objective after waking");
        p.getPersistentData().putLong(Thoughts.LOGOUT_TAG, now - 31L * 60 * 1000);
        h.assertTrue(Thoughts.resume(p, now), "no thought after half an hour away");
        p.getPersistentData().putLong(Thoughts.LOGOUT_TAG, now - 10L * 60 * 1000);
        h.assertFalse(Thoughts.resume(p, now), "a thought after ten minutes away");
        p.getPersistentData().remove(Thoughts.LOGOUT_TAG);
        h.assertFalse(Thoughts.resume(p, now), "a thought on the first login");
        h.succeed();
    }

    /** The Line of Sight slices keep their lines in their own lang files, where they have one. */
    static boolean inSliceLang(String key) {
        for (String ns : new String[] {"allclear_horizon", "allclear_net", "allclear_canopy"}) {
            try (var in = WaveOneGameTests.class.getResourceAsStream("/assets/" + ns + "/lang/en_us.json")) {
                if (in != null && JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().has(key)) return true;
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
        }
        return false;
    }

    /** Every step of every card has a title, a hint and a "where I am" thought (catches steps added later). */
    @GameTest(template = PLATFORM, batch = "wave1_lang")
    public static void everyStepHasItsLines(GameTestHelper h) {
        var story = lang("allclear_story");
        var main = lang("allclear");
        for (String id : Guidance.allStepIds()) {
            for (String key : new String[] {"guidance.allclear." + id, "guidance.allclear." + id + ".hint", "thought.allclear.resume_" + id})
                h.assertTrue(story.has(key) || main.has(key) || inSliceLang(key), "missing " + key);
        }
        h.assertTrue(story.has("hud.allclear.readiness") && story.has("hud.allclear.readiness.launched"), "missing the readiness line");
        h.succeed();
    }

    /** The readiness line: nothing before the reveal, STEWARD's colour after it, Marian's once you've spoken to them. */
    @GameTest(template = PLATFORM, batch = "wave1_readiness")
    public static void readinessOnTheVisor(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        h.assertTrue(StoryNetwork.readinessFor(p, 0) == null, "readiness shown before the reveal");
        Story.award(p, "the_reveal");
        var state = com.tmac2k.allclear.world.AllClearState.get(h.getLevel());
        boolean free = state.has("argus_down") || state.isStewardDestroyed();
        var r = StoryNetwork.readinessFor(p, 5);
        h.assertTrue(r != null && r.delta() == 5 && r.value() == state.getReadiness(), "wrong readiness after the reveal: " + r);
        if (!state.has("launched")) h.assertTrue(r.mode() == (free ? 1 : 0), "wrong colour after the reveal: " + r.mode());
        Story.award(p, "marian_contact");
        if (!state.has("launched")) h.assertTrue(StoryNetwork.readinessFor(p, 0).mode() == 1, "not Marian's colour after contact");
        // The codec carries a fall as well as a rise.
        var buf = io.netty.buffer.Unpooled.buffer();
        StoryNetwork.Readiness.CODEC.encode(buf, new StoryNetwork.Readiness(54, -25, 1));
        var back = StoryNetwork.Readiness.CODEC.decode(buf);
        h.assertTrue(back.value() == 54 && back.delta() == -25 && back.mode() == 1, "codec lost something: " + back);
        h.succeed();
    }
}
