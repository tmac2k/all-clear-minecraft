package com.tmac2k.allclear.registry;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.block.CrewPodBlock;
import com.tmac2k.allclear.block.FlickeringLightStripBlock;
import com.tmac2k.allclear.block.HexNodeBlock;
import com.tmac2k.allclear.block.LightStripBlock;
import com.tmac2k.allclear.block.MonitorBlock;
import com.tmac2k.allclear.block.RadioBlock;
import com.tmac2k.allclear.block.StillBannerBlock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AllClear.MODID);

    /** Every block that gets a plain block item and a place in the creative tab, in tab order. */
    public static final List<DeferredBlock<? extends Block>> WITH_ITEMS = new ArrayList<>();

    /** W2: STEWARD's sleep pod. Drops nothing: it shatters. */
    public static final DeferredBlock<CrewPodBlock> CREW_POD = BLOCKS.register("crew_pod",
            () -> new CrewPodBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.GLASS)
                    .lightLevel(s -> 10)
                    .noOcclusion()
                    .isViewBlocking((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false)
                    .isRedstoneConductor((s, l, p) -> false)
                    .pushReaction(PushReaction.BLOCK)));

    // ---------------------------------------------------------------- K1 light strips

    /** K1: thin glowing strips in each faction's color: player orange, Facsimile warm white, STEWARD white and cyan. */
    public static final Map<String, DeferredBlock<LightStripBlock>> LIGHT_STRIPS = new LinkedHashMap<>();

    static {
        LIGHT_STRIPS.put("orange", withItem("light_strip_orange", () -> new LightStripBlock(stripProps(MapColor.COLOR_ORANGE, 14))));   // the Pilgrim's, brightest
        lightStrip("warm_white", MapColor.SAND);
        lightStrip("white", MapColor.SNOW);
        lightStrip("cyan", MapColor.COLOR_CYAN);
        lightStrip("blue", MapColor.COLOR_BLUE);          // the map room (polish plan C5)
        lightStrip("green", MapColor.COLOR_LIGHT_GREEN);  // the growth chambers
    }

    /** K2: the bunker's failing teal strip. */
    public static final DeferredBlock<FlickeringLightStripBlock> FLICKERING_STRIP_TEAL = withItem(
            "flickering_light_strip_teal", () -> new FlickeringLightStripBlock(stripProps(MapColor.COLOR_CYAN, 0)
                    .lightLevel(s -> s.getValue(FlickeringLightStripBlock.LIT) ? 13 : 3)));   // bright cold teal; never fully dark

    // ---------------------------------------------------------------- K3 STEWARD panels

    /** K3: STEWARD's glowing hex wall. Its texture runs on across a 6x6-block pattern (CTM). */
    public static final DeferredBlock<Block> STEWARD_HEX_PANEL = withItem("steward_hex_panel",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(25F, 1200F)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(s -> 12)));

    /** The Lattice Keel: Hexium lift for a Create Aeronautics craft, lifting only while powered (the Pilgrim refit). */
    public static final DeferredBlock<com.tmac2k.allclear.block.LatticeKeelBlock> LATTICE_KEEL = withItem("lattice_keel",
            () -> new com.tmac2k.allclear.block.LatticeKeelBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(25F, 1200F)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(s -> s.getValue(com.tmac2k.allclear.block.LatticeKeelBlock.POWERED) ? 12 : 3)));

    /** K3: STEWARD's near-black polished panel. Mirror-glossy with shaders (K8). */
    public static final DeferredBlock<Block> BLACK_GLOSSY_PANEL = withItem("black_glossy_panel",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(25F, 1200F)
                    .requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE_TILES)));

    // ---------------------------------------------------------------- K4 Pilgrim hull

    /** K4: the Pilgrim lander's hull, white and orange, plain and torn (the torn ones have holes). */
    public static final DeferredBlock<Block> HULL_PLATE = withItem("hull_plate", () -> new Block(hullProps(MapColor.SNOW)));
    public static final DeferredBlock<Block> HULL_PLATE_ORANGE = withItem("hull_plate_orange", () -> new Block(hullProps(MapColor.COLOR_ORANGE)));
    /** Domeglass (Line of Sight): fused Mars regolith, what Marian Colony's dome is made of. Carried on the Porchlight; always drops itself. */
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> DOMEGLASS = withItem("domeglass", () -> new net.minecraft.world.level.block.TransparentBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.5F, 6.0F).sound(SoundType.GLASS).noOcclusion().lightLevel(s -> 4)
                    .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false)));
    public static final DeferredBlock<Block> HULL_PLATE_GRIMY = withItem("hull_plate_grimy", () -> new Block(hullProps(MapColor.COLOR_LIGHT_GRAY)));
    public static final DeferredBlock<Block> HULL_PLATE_SCORCHED = withItem("hull_plate_scorched", () -> new Block(hullProps(MapColor.COLOR_GRAY)));
    /** Dark hull plate for the belly, couplings, struts and housings: metal, not stone. */
    public static final DeferredBlock<Block> HULL_PLATE_DARK = withItem("hull_plate_dark", () -> new Block(hullProps(MapColor.COLOR_GRAY)));
    /** Half steps in the dark plate, so the nose's long shallow undercut reads as one slope. */
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> HULL_PLATE_DARK_SLAB = withItem("hull_plate_dark_slab", () -> new net.minecraft.world.level.block.SlabBlock(hullProps(MapColor.COLOR_GRAY)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> HULL_PLATE_GRIMY_SLAB = withItem("hull_plate_grimy_slab", () -> new net.minecraft.world.level.block.SlabBlock(hullProps(MapColor.COLOR_LIGHT_GRAY)));
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> HULL_PLATE_SCORCHED_SLAB = withItem("hull_plate_scorched_slab", () -> new net.minecraft.world.level.block.SlabBlock(hullProps(MapColor.COLOR_GRAY)));
    /** A walkable slab of hull plate, for the fallen plate that ramps down from the breach. */
    public static final DeferredBlock<net.minecraft.world.level.block.SlabBlock> HULL_PLATE_SLAB = withItem("hull_plate_slab", () -> new net.minecraft.world.level.block.SlabBlock(hullProps(MapColor.SNOW)));
    /** Stairs in the plate itself, so the nose bevels and the undercut read as one smooth slope, not a staircase of another material. */
    public static final DeferredBlock<StairBlock> HULL_PLATE_STAIRS = withItem("hull_plate_stairs", () -> new StairBlock(HULL_PLATE.get().defaultBlockState(), hullProps(MapColor.SNOW)));
    public static final DeferredBlock<StairBlock> HULL_PLATE_DARK_STAIRS = withItem("hull_plate_dark_stairs", () -> new StairBlock(HULL_PLATE_DARK.get().defaultBlockState(), hullProps(MapColor.COLOR_GRAY)));
    /** The Pilgrim's dress (docs/pilgrim-detail-plan.md): 45-degree chamfers, thin raised plates, recessed vents. */
    public static final DeferredBlock<com.tmac2k.allclear.block.HullSlopeBlock> HULL_PLATE_SLOPE = withItem("hull_plate_slope", () -> new com.tmac2k.allclear.block.HullSlopeBlock(hullProps(MapColor.SNOW).noOcclusion()));
    public static final DeferredBlock<com.tmac2k.allclear.block.HullSlopeBlock> HULL_PLATE_DARK_SLOPE = withItem("hull_plate_dark_slope", () -> new com.tmac2k.allclear.block.HullSlopeBlock(hullProps(MapColor.COLOR_GRAY).noOcclusion()));
    /** Standing diagonal wedges (the skiff Mk II's nose and sponson tapers). */
    public static final DeferredBlock<com.tmac2k.allclear.block.HullBevelBlock> HULL_PLATE_BEVEL = withItem("hull_plate_bevel", () -> new com.tmac2k.allclear.block.HullBevelBlock(hullProps(MapColor.SNOW).noOcclusion()));
    public static final DeferredBlock<com.tmac2k.allclear.block.HullBevelBlock> HULL_PLATE_DARK_BEVEL = withItem("hull_plate_dark_bevel", () -> new com.tmac2k.allclear.block.HullBevelBlock(hullProps(MapColor.COLOR_GRAY).noOcclusion()));
    public static final DeferredBlock<com.tmac2k.allclear.block.HullPanelBlock> HULL_PANEL = withItem("hull_panel", () -> new com.tmac2k.allclear.block.HullPanelBlock(hullProps(MapColor.SNOW).noOcclusion()));
    public static final DeferredBlock<com.tmac2k.allclear.block.HullPanelBlock> HULL_PANEL_DARK = withItem("hull_panel_dark", () -> new com.tmac2k.allclear.block.HullPanelBlock(hullProps(MapColor.COLOR_GRAY).noOcclusion()));
    public static final DeferredBlock<com.tmac2k.allclear.block.HullPanelBlock> HULL_PANEL_ORANGE = withItem("hull_panel_orange", () -> new com.tmac2k.allclear.block.HullPanelBlock(hullProps(MapColor.COLOR_ORANGE).noOcclusion()));
    public static final DeferredBlock<com.tmac2k.allclear.block.HullVentBlock> HULL_VENT = withItem("hull_vent", () -> new com.tmac2k.allclear.block.HullVentBlock(hullProps(MapColor.COLOR_GRAY).noOcclusion()));
    public static final DeferredBlock<Block> TORN_HULL_PLATE = withItem("torn_hull_plate", () -> new Block(hullProps(MapColor.SNOW).noOcclusion()));
    public static final DeferredBlock<Block> TORN_HULL_PLATE_ORANGE = withItem("torn_hull_plate_orange", () -> new Block(hullProps(MapColor.COLOR_ORANGE).noOcclusion()));

    static BlockBehaviour.Properties hullProps(MapColor map) {
        return BlockBehaviour.Properties.of().mapColor(map).strength(4F, 8F).requiresCorrectToolForDrops().sound(SoundType.METAL);
    }

    // ---------------------------------------------------------------- K5 monitor wall

    /** L1: a Pilgrim crew crash seat: dark base, orange cushion, tall white back with harness straps. */
    public static final DeferredBlock<com.tmac2k.allclear.block.MarianFixtureBlock> CRASH_SEAT = withItem("crash_seat",
            // Always drops itself (no tool needed): the shelter check and the bunk live here, so it can move but never be lost.
            () -> new com.tmac2k.allclear.block.MarianFixtureBlock(fixtureProps(MapColor.SNOW).noOcclusion(), Block.box(2, 0, 2, 14, 16, 14)));
    /** L1: a crew helmet dropped on the meadow: a rounded white shell, a big dark visor, an orange collar and side pod. */
    public static final DeferredBlock<com.tmac2k.allclear.block.MarianFixtureBlock> CREW_HELMET = withItem("crew_helmet",
            () -> new com.tmac2k.allclear.block.MarianFixtureBlock(hullProps(MapColor.SNOW).noOcclusion(), Block.box(1, 0, 1, 15, 15, 15)));
    /** L1: a crew supply case dropped open on the meadow, its orange contents glowing. */
    public static final DeferredBlock<com.tmac2k.allclear.block.MarianFixtureBlock> SUPPLY_CASE = withItem("supply_case",
            () -> new com.tmac2k.allclear.block.MarianFixtureBlock(hullProps(MapColor.COLOR_GRAY).noOcclusion().lightLevel(s -> 8), Block.box(0, 0, 3, 16, 8, 13)));
    /** CRADLE-01's own supply case: the same look, and it opens. */
    public static final DeferredBlock<com.tmac2k.allclear.block.LabCaseBlock> LAB_CASE = withItem("lab_case",
            () -> new com.tmac2k.allclear.block.LabCaseBlock(hullProps(MapColor.COLOR_GRAY).noOcclusion().lightLevel(s -> 8)));
    /** L1: the Pilgrim flight console: a dark desk with an angled screen and amber indicators. */
    public static final DeferredBlock<com.tmac2k.allclear.block.MarianFixtureBlock> FLIGHT_CONSOLE = withItem("flight_console",
            () -> new com.tmac2k.allclear.block.MarianFixtureBlock(fixtureProps(MapColor.COLOR_GRAY).noOcclusion().lightLevel(s -> 4), Block.box(0, 0, 0, 16, 12, 16)));

    /** Story fixtures: as tough as hull, but they always drop themselves, so the story can't be broken by mining one. */
    private static BlockBehaviour.Properties fixtureProps(MapColor map) {
        return BlockBehaviour.Properties.of().mapColor(map).strength(4F, 8F).sound(SoundType.METAL);
    }

    /** K5: the seven-day monitor wall: six calm screens, the seventh black. */
    public static final DeferredBlock<MonitorBlock> MONITOR = withItem("monitor", () -> new MonitorBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3F, 6F).requiresCorrectToolForDrops()
                    .sound(SoundType.METAL).lightLevel(s -> MonitorBlock.isLit(s) ? 7 : 0)));

    // ---------------------------------------------------------------- K6 still banner

    /** K6: the settlement's banner. A plain model, so it never sways (a fair-play clue). */
    public static final DeferredBlock<StillBannerBlock> STILL_BANNER = withItem("still_banner", () -> new StillBannerBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1F).sound(SoundType.WOOL)
                    .noCollission().noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY)));

    // ---------------------------------------------------------------- S2 settlement plaster

    /** S2: the settlement's faded powder-blue plaster (A2.1), a diluted copy of STEWARD's cyan. */
    public static final DeferredBlock<Block> POWDER_BLUE_PLASTER = withItem("powder_blue_plaster",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.8F).requiresCorrectToolForDrops()));

    /** The deeper powder blue (about #6F93C2) for the settlement's exterior bands, read from outside the wall at distance. */
    public static final DeferredBlock<Block> POWDER_BLUE_PLASTER_DEEP = withItem("powder_blue_plaster_deep",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.8F).requiresCorrectToolForDrops()));

    // ---------------------------------------------------------------- S3 radio

    /** S3: the rebuilt short-range radio. The settlement answers with its bearing (A1.9). */
    public static final DeferredBlock<RadioBlock> RADIO = withItem("short_range_radio", () -> new RadioBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5F).sound(SoundType.METAL).noOcclusion()
                    .lightLevel(s -> s.getValue(RadioBlock.REPLY) ? 7 : 2)));

    // ---------------------------------------------------------------- T5 hex wall and hologram

    /** T5: a hex wall cell that lights on a signal and passes the light on (A4.6). */
    public static final DeferredBlock<HexNodeBlock> STEWARD_HEX_NODE = withItem("steward_hex_node", () -> new HexNodeBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(25F, 1200F).requiresCorrectToolForDrops()
                    .sound(SoundType.METAL).lightLevel(s -> s.getValue(HexNodeBlock.LIT) ? 13 : 0)));

    /** C12: the core of STEWARD's jamming mast. Breaks like obsidian, with a diamond pick; drops nothing. */
    public static final DeferredBlock<Block> JAMMER_CORE = BLOCKS.register("jammer_core",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(50F, 1200F)
                    .requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(s -> 13)));
    /** B8: a relay substation's service port: no item, unbreakable while its relay is live (the perimeter guards it). */
    public static final DeferredBlock<com.tmac2k.allclear.block.RelayServicePortBlock> RELAY_SERVICE_PORT = BLOCKS.register("relay_service_port",
            () -> new com.tmac2k.allclear.block.RelayServicePortBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(-1F, 3600000F).noLootTable().sound(SoundType.METAL).lightLevel(s -> 9)));

    /** STEWARD v3 (the Directive Monolith): a shield relay breaker and the Vesper socket. Unbreakable; no items. */
    public static final DeferredBlock<com.tmac2k.allclear.block.RelayBreakerBlock> RELAY_BREAKER = BLOCKS.register("relay_breaker",
            () -> new com.tmac2k.allclear.block.RelayBreakerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(-1F, 3600000F).noLootTable().sound(SoundType.METAL)
                    .lightLevel(s -> s.getValue(com.tmac2k.allclear.block.RelayBreakerBlock.STATE) == com.tmac2k.allclear.block.RelayBreakerBlock.State.OPEN ? 12 : 2)));
    public static final DeferredBlock<com.tmac2k.allclear.block.StewardSocketBlock> STEWARD_SOCKET = BLOCKS.register("steward_socket",
            () -> new com.tmac2k.allclear.block.StewardSocketBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN)
                    .strength(-1F, 3600000F).noLootTable().sound(SoundType.METAL)
                    .lightLevel(s -> s.getValue(com.tmac2k.allclear.block.StewardSocketBlock.LIT) ? 13 : 6)));

    /** T5: STEWARD's hologram, for the holographic Earth in the map room (A4.8): land and sea. */
    public static final DeferredBlock<Block> HOLOGRAM_LAND = withItem("hologram_land", () -> new net.minecraft.world.level.block.TransparentBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(2.0F).sound(SoundType.GLASS).noOcclusion()
                    .lightLevel(s -> 10).isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
    public static final DeferredBlock<Block> HOLOGRAM_SEA = withItem("hologram_sea", () -> new net.minecraft.world.level.block.TransparentBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.5F).sound(SoundType.GLASS).noOcclusion()
                    .lightLevel(s -> 4).isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));


    // ---------------------------------------------------------------- Lifeboat Field (the Mars port)

    /** The port's strips when a group is switched off, and the dim red markers a launched colony leaves on. */
    public static final DeferredBlock<LightStripBlock> LIGHT_STRIP_DARK = withItem("light_strip_dark", () -> new LightStripBlock(stripProps(MapColor.COLOR_GRAY, 0)));
    public static final DeferredBlock<LightStripBlock> LIGHT_STRIP_RED = withItem("light_strip_red", () -> new LightStripBlock(stripProps(MapColor.COLOR_RED, 4)));

    /** The arrivals room's fittings. They drop themselves, like every story fixture. */
    public static final Map<com.tmac2k.allclear.block.PortFixtureBlock.Kind, DeferredBlock<com.tmac2k.allclear.block.PortFixtureBlock>> PORT_FIXTURES = new java.util.EnumMap<>(com.tmac2k.allclear.block.PortFixtureBlock.Kind.class);

    static {
        for (var kind : com.tmac2k.allclear.block.PortFixtureBlock.Kind.values()) {
            int light = kind == com.tmac2k.allclear.block.PortFixtureBlock.Kind.BOARD ? 9 : 5;
            PORT_FIXTURES.put(kind, withItem("port_" + kind.name().toLowerCase(java.util.Locale.ROOT),
                    () -> new com.tmac2k.allclear.block.PortFixtureBlock(fixtureProps(MapColor.COLOR_GRAY).lightLevel(s -> light), kind)));
        }
    }

    /** The arrivals room's relay screen: six blocks, one picture, which shows the port's state or your ending. */
    public static final DeferredBlock<com.tmac2k.allclear.block.PortScreenBlock> PORT_SCREEN = withItem("port_screen",
            () -> new com.tmac2k.allclear.block.PortScreenBlock(fixtureProps(MapColor.COLOR_BLACK)
                    .lightLevel(s -> s.getValue(com.tmac2k.allclear.block.PortScreenBlock.FEED) == com.tmac2k.allclear.block.PortScreenBlock.Feed.OFF ? 0 : 7)));

    public static BlockState portFixture(com.tmac2k.allclear.block.PortFixtureBlock.Kind kind, net.minecraft.core.Direction facing) {
        return PORT_FIXTURES.get(kind).get().defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, facing);
    }

    private static void lightStrip(String color, MapColor map) {
        LIGHT_STRIPS.put(color, withItem("light_strip_" + color, () -> new LightStripBlock(stripProps(map, 12))));
    }

    static BlockBehaviour.Properties stripProps(MapColor map, int light) {
        return BlockBehaviour.Properties.of()
                .mapColor(map)
                .strength(0.3F)
                .sound(SoundType.GLASS)
                .lightLevel(s -> light)
                .noOcclusion()
                .isViewBlocking((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false)
                .isRedstoneConductor((s, l, p) -> false)
                .pushReaction(PushReaction.DESTROY);
    }


    // ---------------------------------------------------------------- B4: answers to machine noise

    /** D2: the bunker archive's rack of dead pre-war radios; one core a player. Set piece: unbreakable in survival. */
    public static final DeferredBlock<com.tmac2k.allclear.block.CommsRackBlock> COMMS_RACK = withItem("comms_rack",
            () -> new com.tmac2k.allclear.block.CommsRackBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(-1.0F, 3600000.0F)
                    .sound(SoundType.METAL).noLootTable()));

    /** B4: dense orange-and-grey panels; wall a machine in with them and it's muffled ({@code MachineNoise.muffle}). */
    public static final DeferredBlock<Block> CRADLIUM_BAFFLE = withItem("cradlium_baffle", () -> new Block(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_ORANGE).strength(2.0F).sound(SoundType.WOOL)));
    /** B4: fed with FE it floods the dark with light at night, and the Restless back away from it. */
    public static final DeferredBlock<com.tmac2k.allclear.block.FloodStripBlock> FLOOD_STRIP = withItem("flood_strip",
            () -> new com.tmac2k.allclear.block.FloodStripBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.5F)
                    .sound(SoundType.METAL).lightLevel(s -> s.getValue(com.tmac2k.allclear.block.FloodStripBlock.LIT) ? 15 : 0)));
    private static <B extends Block> DeferredBlock<B> withItem(String name, Supplier<B> block) {
        DeferredBlock<B> holder = BLOCKS.register(name, block);
        WITH_ITEMS.add(holder);
        return holder;
    }

    private ModBlocks() {}
}
