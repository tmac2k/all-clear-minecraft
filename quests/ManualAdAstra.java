/**
 * Field manual: Ad Astra (opens in chapter 8). The way off the world, step by step: steel, the
 * workbench, oil into fuel, a suit and air, then the rocket and its pad; then the Moon, desh, the tier 2
 * rocket, Mars and Lifeboat Field. Chapter 8's "A Way Off the World" points here instead of to an
 * outside guide.
 */
final class ManualAdAstra {
    private ManualAdAstra() {}

    static BuildQuests.Chapter build() {
        var c = new BuildQuests.Chapter("manual_ad_astra", BuildQuests.Group.MANUALS, "ad_astra:tier_1_rocket", "Ad Astra",
                "The Lifeboat's way up, rebuilt");

        c.quest("steel", 0, 0).title("Steel").icon("ad_astra:steel_ingot").after("ch8.sky")
                .desc("Rockets are steel. Ad Astra's steel comes from iron and coal in its compressor, or any steel the other mods make.")
                .item("ad_astra:steel_ingot", 8).give("minecraft:coal", 16).xp(40);
        c.quest("workbench", 2, 0).title("NASA Workbench").icon("ad_astra:nasa_workbench").after("steel")
                .desc("Where a rocket is put together. The Lifeboat crews had a hundred of these; you have one.")
                .item("ad_astra:nasa_workbench", 1).xp(60);
        c.quest("parts", 4, -1).title("Nose, Tank, Engine").icon("ad_astra:rocket_nose_cone").after("workbench")
                .desc("The rocket's parts: a nose cone, steel tanks, a steel engine, fins.")
                .item("ad_astra:rocket_nose_cone", 1).item("ad_astra:steel_tank", 1).item("ad_astra:steel_engine", 1).xp(80);
        c.quest("fuel", 4, 1).title("Fuel").icon("ad_astra:fuel_refinery").after("workbench")
                .desc("Oil, refined. Oil wells up in the deserts and the seas; a fuel refinery turns it into rocket fuel.")
                .item("ad_astra:fuel_refinery", 1).xp(80);
        c.quest("suit", 6, 1).title("Air to Breathe").icon("ad_astra:space_helmet").after("fuel")
                .desc("Nothing up there to breathe. A space suit, and an oxygen loader to fill it.")
                .item("ad_astra:space_helmet", 1).item("ad_astra:space_suit", 1).item("ad_astra:oxygen_loader", 1).xp(100);
        c.quest("pad", 6, -1).title("Launch Pad").icon("ad_astra:launch_pad").after("parts")
                .desc("Place the rocket on a launch pad, fill its tank, climb in.")
                .item("ad_astra:launch_pad", 1).xp(60);
        c.quest("rocket", 8, 0).title("Tier 1 Rocket").icon("ad_astra:tier_1_rocket").shape("gear").size(1.5).after("pad", "suit")
                .desc("Everything together at the workbench. Then up.")
                .item("ad_astra:tier_1_rocket", 1).loot("tier4").xp(300);
        c.quest("moon", 10, 0).title("The Moon, and Desh").icon("ad_astra:desh_ingot").after("rocket")
                .desc("A tier 1 rocket reaches the Moon and no further. The Lifeboat staged through there on the way out.",
                        "",
                        "Desh ore is in the Moon's rock. Mine it, smelt it, and bring home enough for six blocks, two tanks and an engine. There is no air and little gravity: keep your suit's oxygen filled.")
                .item("ad_astra:desh_ingot", 16).xp(150);
        c.quest("tier2", 12, 0).title("Tier 2 Rocket").icon("ad_astra:tier_2_rocket").shape("gear").size(1.5).after("moon")
                .desc("At the NASA workbench: a nose cone, six blocks of desh, two desh tanks, a desh engine and four fins.",
                        "",
                        "It flies like the first one, from the same launch pad, on the same fuel.")
                .item("ad_astra:desh_tank", 2, "Have 2 desh tanks").item("ad_astra:desh_engine", 1).item("ad_astra:tier_2_rocket", 1).loot("tier4").xp(300);
        c.quest("mars", 14, -1).title("Mars").icon("ad_astra:mars_globe").after("tier2")
                .desc("A tier 2 rocket reaches Mars. No air, and sixty-five below: the suit that got you to the Moon will do, with its oxygen full.",
                        "",
                        "You come down in a lander. Hold jump to brake before the ground. Bring fuel for the launch home, and a launch pad if you plan to land away from the port.")
                .event("mars_reached", "Set foot on Mars")
                .xp(200);
        c.quest("port", 14, 1).title("Lifeboat Field").icon("allclear:port_transponder").after("tier2")
                .desc("Marian Colony's surface port. Your first landing on Mars is brought down on one of its pads, wherever on Earth you launched from.",
                        "",
                        "After that the &6port transponder&r decides. It is in the returnee locker by the gantry, with fuel for one trip back. Carry it in your inventory or off hand and you land at the port. Leave it in a chest and you land where you launched, or at your previous location.",
                        "",
                        "&7A lost transponder is replaced free at the locker. A crew member stranded at the port with no fuel can draw an emergency load there, once every eight days.&r")
                .item("allclear:port_transponder", 1)
                .xp(100);
        Ch3Hub.spoke(c, 10, 2, "moon", "ad_astra:desh_plate", 6, "Sky Vane", "Six desh plates, pressed from Moon desh.");
        return c;
    }
}
