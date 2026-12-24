package com.tmac2k.allclear.worldgen.design;

import static com.tmac2k.allclear.worldgen.design.Porchlight.mod;
import static com.tmac2k.allclear.worldgen.design.Porchlight.turned;

import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.worldgen.Builder;
import com.tmac2k.allclear.worldgen.Design;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * HORIZON-01, "the ear" (Line of Sight, slice D): a deep-space tracking dish in a valley, built by people and left
 * forty years ago. A 65-block dish on a tower ({@link HorizonDish}), a control building looking at it, a generator
 * hall, a transformer yard, a cable trench between them, a workshop, a bunkhouse, a gatehouse, five small
 * reference antennas out on the slopes, and a ring road of lamp standards that stay dark until the dish finds
 * something.
 *
 * <p>The site frame: x east, z south, y up from the pad (the origin is the first free block over the graded
 * ground, under the dish's centre). Drawn unrotated, a chunk at a time, by {@code story.Horizon}, which also
 * switches the lights and turns the dish afterwards: the variant carries the dish's pose and which light zones are
 * on, and every lamp and control the design places is reported to {@link #REC} so they can be found again.
 */
public final class Horizon01 implements Design {
    public static final String NAME = "horizon";
    /** Everything is within this many blocks of the origin, sideways. */
    public static final int RADIUS = 160;

    // ---------------------------------------------------------------- variant: pose and light zones

    /** Light zones: the three power stages, the net link, the lock, four rings of the valley, and two flags the status board shows. */
    public static final int GEN = 0, YARD = 1, CTRL = 2, LINK = 3, LOCK = 4, VALLEY = 5, CLEARED = 9, LENS = 10, OPEN = 11, ZONES = 12;
    /** The signal meter's eight lamps are zones {@code METER} to {@code METER + 7}. */
    public static final int METER = 20;
    public static final int ALL_LIT = (1 << ZONES) - 1;

    public static int variant(int az, int el, int mask) {
        return (az & 15) | (el & 3) << 4 | (mask & ALL_LIT) << 8;
    }

    public static int az(int variant) { return variant & 15; }
    public static int el(int variant) { return variant >> 4 & 3; }
    public static int mask(int variant) { return variant >> 8 & ALL_LIT; }

    private static boolean on(int zone, int variant) {
        return zone < ZONES && (mask(variant) >> zone & 1) != 0;
    }

    // ---------------------------------------------------------------- lamps and controls, reported as they are placed

    /** Lamp kinds: a ceiling panel, a street lamp's head, a console screen, the exhaust stack's fire, a meter lamp, a status lamp. */
    public static final int PANEL = 0, STREET = 1, SCREEN = 2, FIRE = 3, AMBER = 4, STATUS = 5, PAPER = 6;
    /** Controls, by what they do. */
    public static final int FUEL = 1, START = 2, BREAKER_INCOMER = 3, BREAKER_T1 = 4, BREAKER_FEEDER = 5, BUS = 6, CONSOLE = 7, NET = 8,
            WHEEL_AZ = 9, WHEEL_EL = 10, LOCK_RELAY = 11;

    /** What a build reports: lamps (cell, and zone | kind << 8 | facing << 12), controls (cell to id), nest cells and the three nest hearts. */
    public static final class Rec {
        public final LongArrayList lamps = new LongArrayList();
        public final IntArrayList lampMeta = new IntArrayList();
        public final Long2IntOpenHashMap controls = new Long2IntOpenHashMap();
        public final LongArrayList nest = new LongArrayList();
        public final IntArrayList nestOf = new IntArrayList();
        public final long[] hearts = {Long.MIN_VALUE, Long.MIN_VALUE, Long.MIN_VALUE};
    }

    /** Set by the caller round a build (server thread only); null when nobody is listening. */
    public static Rec REC;

    public static int zone(int meta) { return meta & 255; }
    public static int kind(int meta) { return meta >> 8 & 15; }

    /** A lamp's block, lit or dark. */
    public static BlockState lamp(int meta, boolean lit) {
        Direction face = Direction.from3DDataValue(meta >> 12 & 7);
        return switch (kind(meta)) {
            case STREET -> lit ? Blocks.OCHRE_FROGLIGHT.defaultBlockState() : Blocks.BROWN_STAINED_GLASS.defaultBlockState();
            case SCREEN -> ModBlocks.MONITOR.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, face.getAxis().isVertical() ? Direction.NORTH : face)
                    .setValue(com.tmac2k.allclear.block.MonitorBlock.DAY, lit ? 1 + (meta >> 16 & 3) : 7);
            case PAPER -> lit ? mod("mcwlights:orange_paper_lamp", Blocks.OCHRE_FROGLIGHT.defaultBlockState()) : AIR;
            case FIRE -> Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, lit).setValue(CampfireBlock.SIGNAL_FIRE, true);
            case AMBER, STATUS -> Blocks.WAXED_COPPER_BULB.defaultBlockState().setValue(net.minecraft.world.level.block.CopperBulbBlock.LIT, lit);
            default -> lit ? mod("simplylight:illuminant_block_on", Blocks.OCHRE_FROGLIGHT.defaultBlockState())
                    : mod("simplylight:illuminant_block", Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState());
        };
    }

    /** The nest hearts: a pale green growth the Restless have laid in the bowl. */
    public static final BlockState HEART = Blocks.VERDANT_FROGLIGHT.defaultBlockState();
    /** Where the three nests sit in the bowl (site x, z). */
    public static final int[][] NESTS = {{12, -9}, {-15, 5}, {3, 17}};

    // ---------------------------------------------------------------- palette

    private static BlockState s(Block b) { return b.defaultBlockState(); }

    private static final BlockState AIR = s(Blocks.AIR), WHITE = s(Blocks.WHITE_CONCRETE), GREY = s(Blocks.LIGHT_GRAY_CONCRETE), DARK = s(Blocks.GRAY_CONCRETE),
            STONE = s(Blocks.SMOOTH_STONE), DEEP = s(Blocks.POLISHED_DEEPSLATE), POST = s(Blocks.POLISHED_DEEPSLATE_WALL), BARS = s(Blocks.IRON_BARS),
            GLASS = s(Blocks.GLASS), MOSS = s(Blocks.MOSS_BLOCK), CARPET = s(Blocks.MOSS_CARPET), WEB = s(Blocks.COBWEB), PLANK = s(Blocks.SPRUCE_PLANKS),
            LOG = s(Blocks.STRIPPED_SPRUCE_LOG), TILE = s(Blocks.DEEPSLATE_TILES), BRICK = s(Blocks.BRICKS), COPPER = s(Blocks.WAXED_COPPER_BLOCK),
            BARREL = s(Blocks.BARREL), YELLOW = s(Blocks.YELLOW_CONCRETE);

    private static BlockState chain(Direction.Axis axis) { return s(Blocks.CHAIN).setValue(ChainBlock.AXIS, axis); }
    private static BlockState slabTop(Block b) { return s(b).setValue(SlabBlock.TYPE, SlabType.TOP); }
    private static BlockState chair(Direction look) { return s(Blocks.DARK_OAK_STAIRS).setValue(StairBlock.FACING, look.getOpposite()); }
    private static BlockState ladder(Direction face) { return turned(mod("createdeco:industrial_iron_ladder", s(Blocks.LADDER).setValue(LadderBlock.FACING, face)), face); }
    private static BlockState lever(Direction face, boolean on) {
        return s(Blocks.LEVER).setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, face).setValue(LeverBlock.POWERED, on);
    }
    private static BlockState floorLever(Direction face, boolean on) {
        return s(Blocks.LEVER).setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.FACING, face).setValue(LeverBlock.POWERED, on);
    }
    /** A hand wheel: Create's valve handle in the pack, a grindstone without it. */
    public static BlockState wheel() {
        return turned(mod("create_connected:large_crank_wheel", s(Blocks.GRINDSTONE).setValue(GrindstoneBlock.FACE, AttachFace.FLOOR).setValue(GrindstoneBlock.FACING, Direction.NORTH)), Direction.UP);
    }
    /**
     * The block a control is, thrown or not. The site's keeper rebuilds controls from this, by what they do, so
     * nothing about them is saved but where they are.
     */
    public static BlockState controlState(int id, boolean on) {
        return switch (id) {
            case FUEL -> lever(Direction.WEST, on);
            case START -> lever(Direction.EAST, on);
            case BREAKER_INCOMER, BREAKER_T1, BREAKER_FEEDER, BUS -> lever(Direction.NORTH, on);
            case CONSOLE, LOCK_RELAY -> floorLever(Direction.EAST, on);
            case NET -> s(Blocks.STONE_BUTTON).setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, Direction.EAST);
            default -> wheel();
        };
    }

    private static BlockState flywheel() {
        BlockState x = Builder.foreign("create:flywheel", "axis=x");
        return x != null ? x : s(Blocks.CHISELED_DEEPSLATE);
    }

    // ---------------------------------------------------------------- the kit: a builder, the chunk's share of the site, the variant

    private static final class K {
        final Builder b;
        final int x0, z0, x1, z1, v;
        final BlockPos origin;

        K(Builder b, int x0, int z0) {
            this.b = b;
            this.x0 = x0;
            this.z0 = z0;
            this.x1 = x0 + 15;
            this.z1 = z0 + 15;
            this.v = b.variant;
            this.origin = b.world(0, 0, 0);
        }

        boolean hits(int ax0, int az0, int ax1, int az1) { return ax0 <= x1 && ax1 >= x0 && az0 <= z1 && az1 >= z0; }
        boolean has(int x, int z) { return x >= x0 && x <= x1 && z >= z0 && z <= z1; }
        void set(int x, int y, int z, BlockState s) { if (has(x, z)) b.set(x, y, z, s); }
        void fill(int ax0, int ay0, int az0, int ax1, int ay1, int az1, BlockState s) {
            for (int x = Math.max(ax0, x0); x <= Math.min(ax1, x1); x++)
                for (int z = Math.max(az0, z0); z <= Math.min(az1, z1); z++)
                    for (int y = ay0; y <= ay1; y++) b.set(x, y, z, s);
        }
        double n(int x, int y, int z, int salt) { return HorizonDish.hash(x * 31 + y, z, salt); }

        /** A switched light: drawn as its zone stands now, and reported. */
        void lamp(int x, int y, int z, int kind, int zone, Direction face) {
            if (!has(x, z)) return;
            int meta = zone | kind << 8 | face.get3DDataValue() << 12 | Math.floorMod(x + z, 3) << 16;
            b.set(x, y, z, Horizon01.lamp(meta, on(zone, v)));
            if (REC != null) {
                REC.lamps.add(origin.offset(x, y, z).asLong());
                REC.lampMeta.add(meta);
            }
        }
        void lamp(int x, int y, int z, int kind, int zone) { lamp(x, y, z, kind, zone, Direction.UP); }

        /** Something the player works by hand: placed and reported. */
        void control(int x, int y, int z, BlockState s, int id) {
            if (!has(x, z)) return;
            b.set(x, y, z, s);
            if (REC != null) REC.controls.put(origin.offset(x, y, z).asLong(), id);
        }

        void sign(int x, int y, int z, Direction facing, String... lines) {
            if (!has(x, z)) return;
            b.set(x, y, z, s(Blocks.OAK_WALL_SIGN).setValue(WallSignBlock.FACING, facing));
            b.data(x, y, z, tag -> tag.put("front_text", signText(lines)));
        }

        /** A sign whose words glow white: the motto and the tally, and nothing else on the site. */
        void glow(int x, int y, int z, Direction facing, String... lines) {
            if (!has(x, z)) return;
            b.set(x, y, z, s(Blocks.OAK_WALL_SIGN).setValue(WallSignBlock.FACING, facing));
            b.data(x, y, z, tag -> {
                CompoundTag text = signText(lines);
                text.putString("color", "white");
                text.putBoolean("has_glowing_text", true);
                tag.put("front_text", text);
            });
        }

        /** One thing in a barrel. */
        void stock(int x, int y, int z, String item, int count) {
            if (!has(x, z)) return;
            b.set(x, y, z, BARREL);
            b.data(x, y, z, tag -> tag.put("Items", items(item, count, null, null)));
        }

        /** A named, lored thing in a barrel: what somebody left. */
        void keepsake(int x, int y, int z, String item, String name, String note) {
            if (!has(x, z)) return;
            b.set(x, y, z, BARREL);
            b.data(x, y, z, tag -> tag.put("Items", items(item, 1, name, note)));
        }

        void chest(int x, int y, int z, Direction facing, String table) {
            if (has(x, z)) b.chest(x, y, z, facing, ResourceLocation.fromNamespaceAndPath("allclear", "chests/horizon_" + table));
        }

        void lectern(int x, int y, int z, Direction facing, String title, String author, String... pages) {
            if (has(x, z)) b.lectern(x, y, z, facing, Builder.book(title, author, pages));
        }

        /** A machine from the pack, turned to face a way, or its stand-in. */
        void plant(int x, int y, int z, String id, BlockState or, Direction face) { set(x, y, z, turned(mod(id, or), face)); }
        void plant(int x, int y, int z, String id, BlockState or) { set(x, y, z, mod(id, or)); }
    }

    private static CompoundTag signText(String... lines) {
        CompoundTag text = new CompoundTag();
        ListTag messages = new ListTag();
        int pad = lines.length < 3 ? 1 : 0;
        for (int i = 0; i < 4; i++) {
            int k = i - pad;
            messages.add(StringTag.valueOf("\"" + (k >= 0 && k < lines.length ? lines[k] : "") + "\""));
        }
        text.put("messages", messages);
        text.putString("color", "black");
        text.putBoolean("has_glowing_text", false);
        return text;
    }

    private static ListTag items(String item, int count, String name, String note) {
        CompoundTag stack = new CompoundTag();
        stack.putByte("Slot", (byte) 13);
        stack.putString("id", item);
        stack.putInt("count", count);
        if (name != null) {
            CompoundTag components = new CompoundTag();
            components.putString("minecraft:custom_name", "{\"text\":\"" + name + "\",\"italic\":false,\"color\":\"gold\"}");
            ListTag lore = new ListTag();
            lore.add(StringTag.valueOf("{\"text\":\"" + note + "\",\"italic\":true,\"color\":\"gray\"}"));
            components.put("minecraft:lore", lore);
            stack.put("components", components);
        }
        ListTag items = new ListTag();
        items.add(stack);
        return items;
    }

    // ---------------------------------------------------------------- build

    @Override
    public void build(Builder b) {
        // Which chunk is this? The design is drawn unrotated, so the site frame is the world's, moved.
        BlockPos o = b.world(0, 0, 0);
        K k = null;
        find:
        for (int px = -RADIUS - 16; px <= RADIUS + 16; px += 16)
            for (int pz = -RADIUS - 16; pz <= RADIUS + 16; pz += 16)
                if (b.columnInChunk(px, pz)) {
                    k = new K(b, ((o.getX() + px) & ~15) - o.getX(), ((o.getZ() + pz) & ~15) - o.getZ());
                    break find;
                }
        if (k == null) return;
        grade(k);
        roads(k);
        trench(k);
        mount(k);
        dish(k);
        control(k);
        generator(k);
        yard(k);
        workshop(k);
        bunkhouse(k);
        garden(k);
        gatehouse(k);
        landing(k);
        outliers(k);
        standards(k);
        if (!on(CLEARED, k.v) && el(k.v) == 0) nests(k);
    }

    /** Puts the three nests back in the bowl (the dev reset and the tests): the dish must be stowed. */
    public static void nestsAgain(Builder b) {
        BlockPos o = b.world(0, 0, 0);
        for (int cx = -2; cx <= 1; cx++)
            for (int cz = -2; cz <= 1; cz++) {
                K k = new K(b, ((o.getX() + cx * 16) & ~15) - o.getX(), ((o.getZ() + cz * 16) & ~15) - o.getZ());
                nests(k);
            }
    }

    // ---------------------------------------------------------------- ground

    /** Blocks outside the graded ground (the dish's pad and the compound east of it); zero or less inside. */
    public static double outside(int x, int z) {
        double dish = Math.hypot(x, z) - 46;
        double dx = Math.max(Math.max(34 - x, x - 104), 0), dz = Math.max(Math.max(-44 - z, z - 62), 0);
        return Math.min(dish, Math.hypot(dx, dz));
    }

    private static final int BLEND = 10;

    private static void grade(K k) {
        Builder b = k.b;
        for (int x = k.x0; x <= k.x1; x++)
            for (int z = k.z0; z <= k.z1; z++) {
                double d = outside(x, z);
                if (d > BLEND) continue;
                int g = b.ground(x, z);
                BlockPos w = b.world(x, 0, z);
                int top = b.level().getHeight(Heightmap.Types.WORLD_SURFACE, w.getX(), w.getZ()) - w.getY();
                // The slope round the pad runs up to the land as it was made, so drawing a chunk twice grades it once.
                int target = d <= 0 ? 0 : (int) Math.round(generatedGround(b, x, z) * (d / BLEND));
                double r = Math.hypot(x, z);
                // Cut what stands above the new ground (hillside, trees), fill what lies below it.
                int clearTo = Math.max(top, d <= 0 && r <= 46 ? 76 : target);
                for (int y = target; y <= clearTo; y++) if (!b.get(x, y, z).isAir()) b.set(x, y, z, AIR);
                for (int y = Math.min(g, target) - 1; y < target - 1; y++) b.set(x, y, z, s(Blocks.DIRT));
                b.foundation(x, Math.min(g, target), z, s(Blocks.DIRT));
                if (d > 0 && target == g) continue;                               // untouched ground keeps its own surface
                b.set(x, target - 1, z, surface(k, x, z, r, d));
                if (b.get(x, target - 1, z).is(Blocks.GRASS_BLOCK)) {
                    double n = k.n(x, 0, z, 11);
                    if (n < 0.3) b.set(x, target, z, s(n < 0.05 ? Blocks.FERN : Blocks.SHORT_GRASS));
                } else if (b.get(x, target - 1, z).is(Blocks.MOSS_BLOCK) && k.n(x, 0, z, 12) < 0.5) b.set(x, target, z, CARPET);
            }
    }

    private static BlockState surface(K k, int x, int z, double r, double d) {
        if (d <= 0 && r <= 41) {
            // The pad: cast slabs with joints every eight blocks, cracked, mossed, and a faded swing circle.
            double n = k.n(x, 0, z, 13);
            if (r >= 37.5 && r < 38.5 && Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(z, x)) / 4), 2) == 0) return s(Blocks.YELLOW_TERRACOTTA);
            if (n < 0.05) return MOSS;
            if (n < 0.11) return s(Blocks.GRASS_BLOCK);
            if (n < 0.2) return s(Blocks.ANDESITE);
            return Math.floorMod(x, 8) == 0 || Math.floorMod(z, 8) == 0 ? DARK : GREY;
        }
        double n = k.n(x, 0, z, 14);
        return n < 0.06 ? s(Blocks.COARSE_DIRT) : n < 0.1 ? s(Blocks.PODZOL) : s(Blocks.GRASS_BLOCK);
    }

    private static BlockState asphalt(K k, int x, int z, double decay) {
        double n = k.n(x, 1, z, 15);
        if (n < decay * 0.5) return s(Blocks.GRASS_BLOCK);
        if (n < decay) return s(Blocks.COARSE_DIRT);
        return n > 0.85 ? s(Blocks.CYAN_TERRACOTTA) : DARK;
    }

    /** The first free y over the ground at a column: the pad's level on graded ground, the terrain's elsewhere. */
    private static int level(K k, int x, int z) {
        return outside(x, z) <= 0 ? 0 : k.b.ground(x, z);
    }

    private static void roads(K k) {
        Builder b = k.b;
        for (int x = k.x0; x <= k.x1; x++)
            for (int z = k.z0; z <= k.z1; z++) {
                double r = Math.hypot(x, z);
                boolean site = x >= 40 && x <= 110 && z >= 16 && z <= 20 && r < 109;
                boolean ring = r >= 106.5 && r <= 109.5;
                boolean path = x == 91 && z >= 7 && z <= 15 || x == 64 && z >= -19 && z <= -14 || z == -14 && x >= 52 && x <= 64 || x == 52 && z == -13
                        || x == 98 && z >= 29 && z <= 34 || x == 43 && z >= 21 && z <= 25 || z == 0 && x >= 8 && x <= 40 && (x & 1) == 0;
                if (!site && !ring && !path) continue;
                int y = level(k, x, z);
                for (int yy = y; yy < y + 4; yy++) {
                    BlockState s = b.get(x, yy, z);
                    if (!s.isAir() && (s.canBeReplaced() || s.is(net.minecraft.tags.BlockTags.LEAVES))) b.set(x, yy, z, AIR);
                }
                if (path) b.set(x, y - 1, z, r <= 41 ? STONE : k.n(x, 2, z, 16) < 0.3 ? s(Blocks.COARSE_DIRT) : s(Blocks.GRAVEL));
                else if (site && z == 18 && Math.floorMod(x, 4) < 2 && k.n(x, 3, z, 17) < 0.6) b.set(x, y - 1, z, s(Blocks.YELLOW_TERRACOTTA));
                else b.set(x, y - 1, z, asphalt(k, x, z, site ? 0.12 : 0.3));
                if (b.get(x, y - 1, z).is(Blocks.GRASS_BLOCK) && k.n(x, 4, z, 18) < 0.4) b.set(x, y, z, s(Blocks.SHORT_GRASS));
            }
    }

    /** The cable trench: tower to control building to yard. Cover slabs on most of it; where they have gone, the cables show. */
    private static void trench(K k) {
        if (!k.hits(-2, 6, 82, 27)) return;
        for (int x = Math.max(k.x0, -1); x <= Math.min(k.x1, 81); x++)
            for (int z = Math.max(k.z0, 7); z <= Math.min(k.z1, 26); z++) {
                boolean main = z >= 12 && z <= 14, fromTower = x <= 1 && z < 12, toYard = x >= 79 && z > 14, spur = x >= 61 && x <= 63 && z == 11;
                if (!main && !fromTower && !toYard && !spur) continue;
                int along = main ? x : z, across = main ? z - 13 : fromTower ? x : toYard ? x - 80 : x - 62;
                boolean covered = z >= 15 && z <= 21 || spur || main && x >= 54 && x <= 59 || HorizonDish.hash(Math.floorDiv(along, 5), main ? 0 : 1, 21) < 0.6;
                Direction.Axis run = main ? Direction.Axis.X : Direction.Axis.Z;
                k.set(x, -2, z, s(Blocks.STONE_BRICKS));
                k.set(x, 0, z, AIR);
                if (covered) k.set(x, -1, z, STONE);
                else if (across == 0) k.set(x, -1, z, AIR);
                else k.set(x, -1, z, mod(across < 0 ? "mekanism:advanced_universal_cable" : "powah:energy_cable_hardened", chain(run)));
                // A lifted cover left lying beside the open trench.
                if (!covered && main && Math.floorMod(x, 5) == 2 && z == 12) k.set(x, 0, 11, s(Blocks.SMOOTH_STONE_SLAB));
            }
    }

    // ---------------------------------------------------------------- the dish and its tower

    private static void mount(K k) {
        if (!k.hits(-31, -31, 31, 31)) return;
        for (int x = Math.max(k.x0, -7); x <= Math.min(k.x1, 7); x++)
            for (int z = Math.max(k.z0, -7); z <= Math.min(k.z1, 7); z++) {
                double rr = Math.sqrt(x * x + z * z);
                if (rr <= HorizonDish.TOWER_R) {
                    k.b.set(x, -1, z, STONE);
                    for (int y = 0; y <= HorizonDish.TOWER_TOP; y++) {
                        boolean wall = rr > 5.3, floor = y == 11 || y == HorizonDish.TOWER_TOP;
                        boolean slit = wall && (y == 5 || y == 6 || y == 16 || y == 17) && (x == 0 || z == 0) && !(x > 0 && y < 8);
                        BlockState s = wall ? (slit ? GLASS : y >= 20 ? WHITE : k.n(x, y, z, 22) < 0.08 ? s(Blocks.CALCITE) : y % 6 == 5 ? DARK : GREY) : floor ? STONE : AIR;
                        k.b.set(x, y, z, s);
                    }
                }
                for (int y = HorizonDish.TOWER_TOP + 1; y < HorizonDish.DECK_Y; y++)
                    if (rr <= HorizonDish.NECK_R) k.b.set(x, y, z, rr > 2.6 ? DARK : AIR);
                if (rr <= HorizonDish.DECK_R) k.b.set(x, HorizonDish.DECK_Y, z, rr > 5.4 ? YELLOW : STONE);
            }
        // The cable trunk up the middle and the ladder on its south face, from the floor to the deck; the dish carries it on.
        for (int y = 0; y <= HorizonDish.DECK_Y; y++) {
            k.set(0, y, 0, y <= HorizonDish.TOWER_TOP ? DEEP : GREY);
            k.set(0, y, 1, ladder(Direction.SOUTH));
        }
        // The door, east, toward the control building.
        k.fill(5, 0, 0, 7, 1, 0, AIR);
        k.sign(7, 2, 0, Direction.EAST, "HORIZON-01", "AZIMUTH TOWER", "STOW BEFORE", "CLIMBING");
        k.sign(7, 1, 1, Direction.EAST, "LENS WORK:", "TAKE IT UP", "WITH YOU");
        // Ground floor: the azimuth drive. A motor, a gearbox, the shaft up to the bull gear, a hand crank for barring it over.
        k.plant(-3, 0, -2, "createaddition:electric_motor", s(Blocks.BLAST_FURNACE), Direction.EAST);
        k.plant(-2, 0, -2, "create:shaft", chain(Direction.Axis.X));
        k.plant(-1, 0, -2, "create:gearbox", s(Blocks.LODESTONE));
        for (int y = 1; y <= 10; y++) k.set(-1, y, -2, turned(mod("create:shaft", chain(Direction.Axis.Y)), Direction.UP));
        k.plant(-1, 0, -3, "create:hand_crank", s(Blocks.GRINDSTONE).setValue(GrindstoneBlock.FACE, AttachFace.WALL), Direction.NORTH);
        k.plant(-3, 0, 0, "create:stressometer", s(Blocks.OBSERVER), Direction.EAST);
        k.plant(-3, 1, 0, "create:speedometer", s(Blocks.OBSERVER), Direction.EAST);
        k.sign(-2, 1, 0, Direction.EAST, "AZ DRIVE", "HAND BARRING", "500 TURNS", "PER DEGREE");
        k.plant(3, 0, -3, "mekanism:advanced_energy_cube", s(Blocks.WAXED_COPPER_BULB));
        k.plant(3, 0, 3, "factory_blocks:cables", s(Blocks.DISPENSER));
        k.stock(-3, 0, 3, "minecraft:chain", 12);
        k.set(-2, 0, 3, WEB);
        k.lamp(2, 10, 2, PANEL, CTRL);
        k.lamp(-2, 10, -1, PANEL, CTRL);
        // Upper floor: the cable wrap, hanging in loops round the trunk, and the bull gear under the roof.
        for (int[] c : new int[][]{{3, 0}, {-3, 0}, {0, -3}, {2, 2}, {-2, 2}, {2, -2}, {-2, -2}})
            for (int y = 14 + Math.floorMod(c[0] + c[1], 3); y <= 22; y++) k.set(c[0], y, c[1], chain(Direction.Axis.Y));
        for (int[] c : new int[][]{{2, 0}, {-2, 0}, {0, -2}, {0, 2}})
            k.set(c[0], 22, c[1], turned(mod("create:large_cogwheel", s(Blocks.CHISELED_DEEPSLATE)), Direction.UP));
        k.sign(0, 13, -1, Direction.NORTH, "CABLE WRAP", "ONE AND A", "HALF TURNS", "EACH WAY");
        k.lamp(3, 22, 3, PANEL, CTRL);
        // Floods on the deck, under the bowl: they come on when the dish has something.
        for (int[] c : new int[][]{{6, 0}, {-6, 0}, {0, 6}, {0, -6}, {4, 4}, {-4, 4}, {4, -4}, {-4, -4}}) k.lamp(c[0], HorizonDish.DECK_Y, c[1], PANEL, LOCK);
        // Four flood masts round the pad, clear of the dish's swing.
        for (int[] m : new int[][]{{30, 30}, {-30, 30}, {30, -30}, {-30, -30}}) {
            for (int y = 0; y <= 6; y++) k.set(m[0], y, m[1], POST);
            k.lamp(m[0], 7, m[1], PANEL, CTRL);
            k.set(m[0], 8, m[1], s(Blocks.POLISHED_DEEPSLATE_SLAB));
        }
    }

    private static void dish(K k) {
        int reach = HorizonDish.REACH;
        if (!k.hits(-reach, -reach, reach, reach)) return;
        int lens = on(LENS, k.v) ? HorizonDish.FITTED : on(OPEN, k.v) ? HorizonDish.EMPTY : HorizonDish.CRACKED;
        boolean beacons = on(LOCK, k.v);
        for (var e : HorizonDish.cells(az(k.v), el(k.v)).long2ByteEntrySet()) {
            int x = BlockPos.getX(e.getLongKey()), z = BlockPos.getZ(e.getLongKey());
            if (!k.has(x, z)) continue;
            k.b.set(x, BlockPos.getY(e.getLongKey()), z, HorizonDish.state(e.getByteValue(), lens, beacons));
        }
    }

    /** Three nests in the bowl: mud, bone and web heaped over a pale green heart. */
    private static void nests(K k) {
        var cells = HorizonDish.cells(az(k.v), 0);
        for (int i = 0; i < NESTS.length; i++) {
            int nx = NESTS[i][0], nz = NESTS[i][1];
            if (!k.hits(nx - 4, nz - 4, nx + 4, nz + 4)) continue;
            for (int dx = -4; dx <= 4; dx++)
                for (int dz = -4; dz <= 4; dz++) {
                    int x = nx + dx, z = nz + dz, out = Math.abs(dx) + Math.abs(dz);
                    if (!k.has(x, z) || dx * dx + dz * dz > 16) continue;
                    int top = HorizonDish.P + HorizonDish.V0 + 5;
                    while (top > HorizonDish.P && !cells.containsKey(BlockPos.asLong(x, top, z))) top--;
                    if (!cells.containsKey(BlockPos.asLong(x, top, z))) continue;             // past the rim: nothing to heap it on
                    int h = out == 0 ? 5 : Math.max(1, 6 - out - (out > 1 && k.n(x, 5, z, 31) < 0.4 ? 1 : 0));
                    if (out >= 4 && k.n(x, 6, z, 32) < 0.45) continue;
                    for (int y = top + 1; y <= top + h; y++) {
                        boolean heart = dx == 0 && dz == 0 && y == top + 3;            // dug for, not picked off the top
                        double n = k.n(x, y, z, 33);
                        BlockState s = heart ? HEART : n < 0.3 ? s(Blocks.MUD) : n < 0.55 ? s(Blocks.PACKED_MUD) : n < 0.75 ? s(Blocks.BONE_BLOCK) : n < 0.9 ? s(Blocks.ROOTED_DIRT) : MOSS;
                        k.b.set(x, y, z, s);
                        if (REC == null) continue;
                        long at = k.origin.offset(x, y, z).asLong();
                        if (heart) REC.hearts[i] = at;
                        else {
                            REC.nest.add(at);
                            REC.nestOf.add(i);
                        }
                    }
                    if (out >= 1 && out <= 4 && k.n(x, 7, z, 34) < 0.4) {
                        k.b.set(x, top + h + 1, z, WEB);
                        if (REC != null) {
                            REC.nest.add(k.origin.offset(x, top + h + 1, z).asLong());
                            REC.nestOf.add(i);
                        }
                    }
                }
        }
    }

    // ---------------------------------------------------------------- buildings

    /** Floor, walls and a flat roof. Walls weather by a hashed stain; the caller cuts doors and windows after. */
    private static void shell(K k, int x0, int z0, int x1, int z1, int h, BlockState wall, BlockState plinth, BlockState stain, BlockState floor, BlockState roof) {
        for (int x = Math.max(x0, k.x0); x <= Math.min(x1, k.x1); x++)
            for (int z = Math.max(z0, k.z0); z <= Math.min(z1, k.z1); z++) {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                k.b.set(x, -1, z, floor);
                for (int y = 0; y < h; y++)
                    k.b.set(x, y, z, !edge ? AIR : y == 0 ? plinth : k.n(x, y, z, 41) < 0.09 ? stain : wall);
                k.b.set(x, h, z, roof);
            }
    }

    /** A low parapet round a flat roof, a few lengths of it gone. */
    private static void parapet(K k, int x0, int z0, int x1, int z1, int y, BlockState s) {
        for (int x = Math.max(x0, k.x0); x <= Math.min(x1, k.x1); x++)
            for (int z = Math.max(z0, k.z0); z <= Math.min(z1, k.z1); z++)
                if ((x == x0 || x == x1 || z == z0 || z == z1) && k.n(x, y, z, 42) > 0.12) k.b.set(x, y, z, s);
    }

    private static void control(K k) {
        if (!k.hits(49, -13, 75, 11)) return;
        boolean up = on(CTRL, k.v);
        shell(k, 50, -12, 74, 10, 4, WHITE, GREY, s(Blocks.CALCITE), GREY, STONE);
        parapet(k, 50, -12, 74, 10, 5, GREY);
        bay(k);
        // A raised floor of tiles.
        for (int x = 51; x <= 73; x++) for (int z = -11; z <= 9; z++) if ((x + z & 1) == 0) k.set(x, -1, z, s(Blocks.POLISHED_ANDESITE));
        // The long window on the dish; two panes gone, and the weather has come in through them.
        for (int z = -9; z <= 7; z++)
            for (int y = 1; y <= 7; y++)
                k.set(50, y, z, Math.floorMod(z, 4) == 3 ? WHITE : (z == -6 || z == 4) && y < 3 ? AIR : mod("create:industrial_iron_window", GLASS));
        // The signal meter, in the two pillars that flank the bay the operator looks through: eight lamps, floor to lintel.
        for (int i = 0; i < 8; i++) {
            k.lamp(50, i, 3, AMBER, METER + i);
            k.lamp(50, i, -1, AMBER, METER + i);
        }
        k.sign(51, 3, 3, Direction.EAST, "SIGNAL", "MORE LAMPS", "CLOSER");
        for (int z : new int[]{-7, -6, -5, 3, 4, 5}) k.set(51, 0, z, CARPET);
        k.set(51, 0, 6, s(Blocks.FERN));
        k.set(51, -1, 6, MOSS);
        // Doors: south to the road, north to the bunkhouse path.
        k.fill(56, 0, 10, 57, 2, 10, AIR);
        k.fill(52, 0, -12, 52, 1, -12, AIR);
        k.sign(55, 2, 11, Direction.SOUTH, "HORIZON-01", "CONTROL");
        for (int x = 55; x <= 58; x++) k.set(x, 3, 11, slabTop(Blocks.SMOOTH_STONE_SLAB));
        // The partition, with its doors and a window into the correlator; the wall between correlator and switch room.
        k.fill(63, 0, -11, 63, 3, 9, WHITE);
        k.fill(63, 0, -6, 63, 1, -6, AIR);
        k.fill(63, 0, 4, 63, 1, 4, AIR);
        k.fill(63, 1, -9, 63, 2, -8, GLASS);
        k.fill(64, 0, -1, 73, 3, -1, WHITE);
        // Ceiling lights.
        for (int x : new int[]{53, 57, 61}) for (int z : new int[]{-8, -3, 2, 7}) k.lamp(x, 8, z, PANEL, CTRL);
        for (int x : new int[]{66, 70}) for (int z : new int[]{-8, -4, 2, 7}) k.lamp(x, 4, z, PANEL, CTRL);

        // --- the control room: a console desk under the window, the operator looking out at the dish.
        for (int z = -8; z <= 8; z++) k.plant(52, 0, z, "create:andesite_casing", s(Blocks.POLISHED_ANDESITE));
        for (int z : new int[]{-8, -7, -6, 7, 8}) k.lamp(52, 1, z, SCREEN, CTRL, Direction.EAST);
        k.plant(52, 1, -4, "create:speedometer", s(Blocks.DAYLIGHT_DETECTOR), Direction.EAST);
        k.control(52, 1, -3, controlState(CONSOLE, up), CONSOLE);
        k.sign(53, 0, -3, Direction.EAST, "PULL TO START", "THE DISH DOES", "THE REST");
        k.control(52, 1, 0, controlState(WHEEL_AZ, false), WHEEL_AZ);
        k.sign(53, 0, 0, Direction.EAST, "AZIMUTH", "SELF-DRIVEN");
        k.control(52, 1, 2, controlState(WHEEL_EL, false), WHEEL_EL);
        k.sign(53, 0, 2, Direction.EAST, "ELEVATION", "SELF-DRIVEN");
        k.control(52, 1, 1, controlState(LOCK_RELAY, on(LOCK, k.v)), LOCK_RELAY);
        k.sign(53, 0, 1, Direction.EAST, "LOCK RELAY", "CLOSES ITSELF", "ON SEVEN LAMPS");
        k.plant(52, 1, 5, "ae2:crafting_monitor", s(Blocks.LODESTONE), Direction.EAST);
        k.control(53, 1, 5, controlState(NET, false), NET);
        k.sign(53, 0, 5, Direction.EAST, "NET LINK", "PRESS", "TO LISTEN");
        for (int z : new int[]{-7, -2, 1, 4}) k.set(54, 0, z, mod("create:gray_seat", chair(Direction.WEST)));
        k.set(55, 0, 7, chair(Direction.NORTH));                             // one chair pushed back, as it was left
        // The status board on the north wall: five lamps for what the dish needs, eight for what it hears.
        int[] flags = {CLEARED, CTRL, LENS, LINK, LOCK};
        String[] names = {"DISH", "POWER", "FEED", "NET", "LOCK"};
        for (int i = 0; i < 5; i++) {
            k.lamp(54 + i, 2, -12, STATUS, flags[i]);
            k.sign(54 + i, 1, -11, Direction.SOUTH, names[i]);
        }
        // The plotting table, the observing log, cold coffee.
        k.set(57, 0, -1, s(Blocks.CARTOGRAPHY_TABLE));
        k.set(58, 0, -1, s(Blocks.CARTOGRAPHY_TABLE));
        k.set(59, 0, -1, slabTop(Blocks.SMOOTH_STONE_SLAB));
        k.set(57, 1, -1, s(Blocks.FLOWER_POT));
        k.plant(59, 1, -1, "supplementaries:globe", s(Blocks.CANDLE));
        k.lectern(58, 0, 1, Direction.SOUTH, "HORIZON-01 observing log", "Station chief",
                "HORIZON-01\nDeep space tracking\nProject Lifeboat ground segment\n\nObserving log, last book.\n\nKept by the chief, signed every night.",
                "Tracked the Lifeboat out to loss of signal. Nominal the whole way. Four of us cried and Dani said it was the dust.\n\nThey said they would call when they were down.",
                "Seven days after they were down, a carrier came up across the whole band. One tone, flat, wide as everything.\n\nIt is not theirs. Theirs had a voice in it.",
                "We turned the dish on it by hand. It is not in deep space. It is above us, and it does not move against the stars the way a ship would.\n\nIt is a ring.",
                "There is nothing to hear under it. We listen anyway. Somebody on the other end is going to try.\n\nI wired the road lamps to the lock relay. If the valley is ever lit, we have them.",
                "Feed lens cracked in the frost. No spare, and no glass left on Earth cut for their band.\n\nSun says they will have some. They took the furnace with them.\n\nNight 1 126. Nothing under it. Again.");
        k.sign(62, 2, -3, Direction.WEST, "LAST POINTING", "AZ STOWED", "EL 90");
        k.sign(62, 2, -2, Direction.WEST, "SEARCH", "ONE NOTCH DOWN", "ONCE ROUND", "THEN THE NEXT");
        k.sign(62, 2, -1, Direction.WEST, "IT IS LOUDER", "THAN THE SUN");
        k.sign(62, 2, 1, Direction.WEST, "NOBODY TOUCH", "THE WHEELS", "WITH ANYONE", "IN THE DISH");
        k.keepsake(62, 0, 8, "minecraft:spyglass", "Okonkwo's reading glasses", "One arm mended with fuse wire.");
        k.set(62, 1, 8, s(Blocks.FLOWER_POT));
        k.set(61, 3, 9, WEB);
        k.set(51, 3, -11, WEB);
        k.chest(60, 0, 9, Direction.NORTH, "control");

        // --- the correlator: two rows of racks and a clock. It needs three ears to know where a sound is.
        for (int x = 66; x <= 72; x++)
            for (int y = 0; y <= 2; y++) {
                String id = x == 69 ? "ae2:controller" : y == 0 ? "ae2:energy_cell" : (x + y) % 4 == 0 ? "ae2:crafting_accelerator" : (x + y) % 4 == 2 && y == 2 ? "ae2:64k_crafting_storage" : "ae2:drive";
                BlockState or = x == 69 ? s(Blocks.LODESTONE) : y == 0 ? s(Blocks.IRON_BLOCK) : s(Blocks.OBSERVER);
                k.plant(x, y, -11, id, or, Direction.SOUTH);
                if (x != 67) k.plant(x, y, -7, id, or, Direction.NORTH);      // one rack pulled for parts
            }
        for (int x : new int[]{66, 69, 72}) {
            k.lamp(x, 3, -11, STATUS, LINK);
            k.lamp(x, 3, -7, STATUS, LINK);
        }
        k.stock(67, 0, -7, "minecraft:quartz", 6);
        k.set(67, 1, -7, WEB);
        k.plant(73, 0, -3, "ae2:crafting_unit", s(Blocks.IRON_BLOCK));
        k.plant(73, 1, -3, "ae2:crafting_monitor", s(Blocks.LODESTONE), Direction.WEST);
        k.plant(65, 0, -3, "powah:energizing_orb", s(Blocks.GLASS));
        k.plant(65, 0, -2, "mekanism:steel_casing", s(Blocks.IRON_BLOCK));
        k.plant(65, 1, -2, "mekanism:laser_amplifier", s(Blocks.LIGHTNING_ROD), Direction.UP);
        k.sign(64, 2, -4, Direction.EAST, "STATION CLOCK", "MASER 2", "DRIFTING");
        k.sign(64, 2, -10, Direction.EAST, "CORRELATOR", "ONE EAR HEARS", "THREE KNOW", "WHERE");

        // --- the switch room: station batteries, the bus cabinet and its breaker.
        for (int z = 2; z <= 7; z++) {
            k.plant(73, 0, z, "mekanism:advanced_energy_cube", s(Blocks.WAXED_COPPER_BULB));
            k.plant(73, 1, z, z % 2 == 0 ? "mekanism:advanced_energy_cube" : "powah:energy_cell_hardened", s(Blocks.WAXED_COPPER_BULB));
        }
        for (int x = 66; x <= 69; x++)
            for (int y = 0; y <= 2; y++)
                k.plant(x, y, 8, y == 1 && x == 68 ? "mekanism:induction_port" : "mekanism:induction_casing", y == 1 && x == 68 ? s(Blocks.LODESTONE) : DARK);
        k.fill(66, 0, 9, 69, 2, 9, DARK);
        k.control(67, 1, 7, controlState(BUS, up), BUS);
        k.sign(68, 1, 7, Direction.NORTH, "STATION BUS", "CLOSE AFTER", "YARD FEEDER");
        k.plant(65, 0, 2, "createaddition:modular_accumulator", s(Blocks.WAXED_COPPER_BLOCK));
        k.plant(65, 0, 3, "createaddition:modular_accumulator", s(Blocks.WAXED_COPPER_BLOCK));
        k.sign(64, 2, 2, Direction.EAST, "BATTERY ROOM", "NO NAKED", "FLAME");
        k.set(73, 2, 8, WEB);
        // The station battery proper: a bank along the north wall under its bus bar, one cell gone dry, and a short rack on the floor.
        for (int x = 66; x <= 72; x++) {
            k.plant(x, 0, 0, "factory_blocks:megacell", s(Blocks.WAXED_OXIDIZED_CUT_COPPER));
            if (x != 68) k.plant(x, 1, 0, x % 3 == 0 ? "powah:energy_cell_basic" : "factory_blocks:megacell", s(Blocks.WAXED_WEATHERED_COPPER_BULB));
            if (x != 68) k.set(x, 2, 0, turned(s(Blocks.LIGHTNING_ROD), Direction.EAST));
        }
        k.set(68, 1, 0, WEB);
        k.sign(69, 1, 1, Direction.SOUTH, "CELL 31 DRY", "TOPPED UP", "NIGHT 1 090");
        for (int x = 69; x <= 71; x++) k.plant(x, 0, 4, "mekanism:basic_induction_cell", s(Blocks.WAXED_OXIDIZED_CUT_COPPER));
        k.set(70, 1, 4, turned(s(Blocks.LIGHTNING_ROD), Direction.EAST));
        k.set(64, 0, 8, s(Blocks.CAULDRON));
        k.sign(64, 2, 9, Direction.NORTH, "EYEWASH", "ACID BURNS", "RINSE AND", "KEEP RINSING");
        k.stock(65, 0, 9, "minecraft:glass_bottle", 4);
        // The control room's odds: filing by the door, the chart recorder under the board, a mug on the desk.
        k.set(61, 0, 9, turned(mod("functionalstorage:oak_2", BARREL), Direction.NORTH));
        k.set(61, 1, 9, turned(mod("functionalstorage:oak_4", BARREL), Direction.NORTH));
        k.plant(61, 0, -11, "ae2:cell_workbench", s(Blocks.LOOM));
        k.set(62, 0, -11, s(Blocks.JUKEBOX));
        k.sign(61, 1, -11, Direction.SOUTH, "CHART", "RECORDER", "PAPER OUT");
        k.set(52, 1, 3, s(Blocks.FLOWER_POT));

        // The roof: two whip aerials, a vent, moss.
        for (int y = 5; y <= 9; y++) k.set(72, y, -10, s(Blocks.LIGHTNING_ROD));
        for (int y = 5; y <= 7; y++) k.set(70, y, -10, s(Blocks.LIGHTNING_ROD));
        k.plant(68, 5, -10, "ae2:wireless_access_point", s(Blocks.LIGHTNING_ROD), Direction.UP);
        k.plant(66, 5, 4, "factory_blocks:fan", s(Blocks.DISPENSER), Direction.UP);
        k.plant(67, 5, 4, "factory_blocks:fan_malfunction", s(Blocks.DISPENSER), Direction.UP);
        for (int x = 52; x <= 72; x++) for (int z = -10; z <= 8; z++) if (k.n(x, 8, z, 43) < 0.1) k.set(x, x <= 63 ? 9 : 5, z, CARPET);
    }

    private static void generator(K k) {
        if (!k.hits(39, 25, 67, 58)) return;
        boolean run = on(GEN, k.v);
        BlockState sheet = mod("createdeco:industrial_iron_sheet_metal", s(Blocks.LIGHT_GRAY_TERRACOTTA));
        shell(k, 40, 26, 66, 46, 8, sheet, BRICK, s(Blocks.TERRACOTTA), s(Blocks.STONE), TILE);
        // Brick to waist height; a strip of glass under the eaves, half of it out.
        for (int x = 40; x <= 66; x++)
            for (int z = 26; z <= 46; z++) {
                if (x != 40 && x != 66 && z != 26 && z != 46) continue;
                k.set(x, 1, z, BRICK);
                k.set(x, 2, z, BRICK);
                if ((x + z) % 3 != 0 && x != 40 && x != 66) k.set(x, 6, z, k.n(x, 6, z, 44) < 0.4 ? AIR : GLASS);
            }
        // The vehicle door (its shutter long gone) and a side door, both on the road.
        k.fill(51, 0, 26, 55, 4, 26, AIR);
        k.fill(43, 0, 26, 43, 1, 26, AIR);
        k.sign(50, 3, 25, Direction.NORTH, "GENERATOR", "HALL");
        k.lamp(53, 6, 25, STREET, GEN);
        // A corner of the roof has come in.
        for (int x = 60; x <= 64; x++)
            for (int z = 28; z <= 31; z++) {
                if (k.n(x, 9, z, 45) < 0.75) k.set(x, 8, z, AIR);
                double n = k.n(x, 0, z, 46);
                if (n < 0.3) k.set(x, 0, z, s(Blocks.COBBLED_DEEPSLATE));
                else if (n < 0.5) k.set(x, 0, z, CARPET);
                else if (n < 0.6) k.set(x, 0, z, s(Blocks.FERN));
            }
        for (int x : new int[]{45, 53, 61}) for (int z : new int[]{32, 38, 43}) if (x != 61 || z != 32) k.lamp(x, 7, z, PANEL, GEN);

        // Three sets down the hall. No 1 seized, No 3 robbed for parts, No 2 the one they kept alive.
        int[] rows = {30, 35, 40};
        for (int i = 0; i < 3; i++) {
            int z = rows[i];
            k.fill(44, 0, z, 47, 1, z + 1, mod("mekanism:steel_casing", s(Blocks.NETHERITE_BLOCK)));
            k.plant(44, 1, z, "mekanismgenerators:gas_burning_generator", s(Blocks.BLAST_FURNACE), Direction.WEST);
            k.plant(44, 1, z + 1, "mekanismgenerators:heat_generator", s(Blocks.BLAST_FURNACE), Direction.WEST);
            for (int x = 44; x <= 47; x++)
                for (int dz = 0; dz <= 1; dz++)
                    k.set(x, 2, z + dz, s(Blocks.IRON_TRAPDOOR).setValue(TrapDoorBlock.HALF, Half.BOTTOM).setValue(TrapDoorBlock.OPEN, i == 2 && x % 2 == 0)
                            .setValue(TrapDoorBlock.FACING, Direction.NORTH));
            k.set(48, 0, z, s(Blocks.STONE_BRICK_WALL));
            k.set(50, 0, z, s(Blocks.STONE_BRICK_WALL));
            k.set(48, 1, z, turned(mod("create:shaft", chain(Direction.Axis.X)), Direction.EAST));
            k.set(50, 1, z, turned(mod("create:shaft", chain(Direction.Axis.X)), Direction.EAST));
            if (i != 2) k.set(49, 1, z, flywheel());
            k.fill(51, 0, z, 52, 1, z + 1, mod("mekanism:steel_casing", s(Blocks.IRON_BLOCK)));
            k.plant(51, 1, z, "createaddition:alternator", s(Blocks.LODESTONE), Direction.WEST);
            k.set(52, 1, z, COPPER);
            k.set(52, 1, z + 1, COPPER);
            // The exhaust, up through the roof into a brick stack.
            for (int y = 3; y <= 8; y++) k.set(45, y, z + 1, POST);
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if (dx != 0 || dz != 0) k.fill(45 + dx, 9, z + 1 + dz, 45 + dx, 11, z + 1 + dz, BRICK);
            if (i == 1) {
                k.set(45, 9, z + 1, s(Blocks.HAY_BLOCK));
                k.lamp(45, 10, z + 1, FIRE, GEN);
            }
        }
        k.sign(48, 0, 31, Direction.EAST, "No 1", "SEIZED", "DO NOT", "BAR OVER");
        k.sign(48, 0, 41, Direction.EAST, "No 3", "ROBBED FOR", "No 2");
        k.control(53, 1, 35, controlState(START, run), START);
        k.sign(53, 1, 36, Direction.EAST, "No 2 START", "FUEL COCK", "FIRST");
        k.set(46, 0, 43, s(Blocks.ANVIL));
        k.stock(47, 0, 43, "minecraft:iron_ingot", 6);
        // The day tank on the east side, its cock, and the line across to No 2.
        for (int x = 62; x <= 63; x++)
            for (int z = 34; z <= 35; z++) {
                k.set(x, 0, z, s(Blocks.STONE_BRICK_WALL));
                for (int y = 1; y <= 3; y++) k.plant(x, y, z, "create:fluid_tank", s(Blocks.WAXED_EXPOSED_COPPER));
            }
        k.control(61, 1, 35, controlState(FUEL, run), FUEL);
        k.sign(61, 2, 35, Direction.WEST, "DAY TANK", "FUEL COCK", "HALF FULL");
        for (int x = 54; x <= 61; x++) k.set(x, 0, 37, chain(Direction.Axis.X));
        // The switchboard on the east wall.
        String[] panel = {"factory_blocks:bcircuit", "factory_blocks:gcircuit", "factory_blocks:cables", "factory_blocks:pgcircuit"};
        for (int z = 38; z <= 43; z++)
            for (int y = 0; y <= 2; y++) {
                if (y == 1 && (z == 39 || z == 42)) k.plant(65, 1, z, z == 39 ? "create:stressometer" : "create:speedometer", s(Blocks.OBSERVER), Direction.WEST);
                else k.plant(65, y, z, panel[Math.floorMod(z + y, 4)], (z + y) % 2 == 0 ? s(Blocks.LODESTONE) : s(Blocks.DISPENSER), Direction.WEST);
            }
        k.sign(64, 2, 40, Direction.WEST, "SWITCHBOARD", "TO YARD");
        // The crane, with No 3's flywheel still on the hook where somebody left it.
        k.fill(58, 7, 27, 58, 7, 45, YELLOW);
        for (int y = 4; y <= 6; y++) k.set(58, y, 41, chain(Direction.Axis.Y));
        k.set(58, 3, 41, flywheel());
        k.set(58, 0, 41, s(Blocks.SPRUCE_SLAB));
        k.set(57, 0, 41, s(Blocks.SPRUCE_SLAB));
        // A catwalk along the south wall, and the ladder to it.
        for (int x = 41; x <= 65; x++) {
            k.set(x, 4, 45, slabTop(Blocks.SMOOTH_STONE_SLAB));
            if (x > 41) k.set(x, 4, 44, slabTop(Blocks.SMOOTH_STONE_SLAB));
            if (x % 6 != 0 && x > 42) k.set(x, 5, 44, BARS);
        }
        for (int y = 0; y <= 4; y++) k.set(41, y, 44, ladder(Direction.EAST));
        k.plant(64, 6, 45, "factory_blocks:old_vents", s(Blocks.DISPENSER), Direction.NORTH);
        k.chest(64, 0, 44, Direction.WEST, "generator");
        k.set(64, 0, 43, WEB);
        k.set(41, 0, 27, WEB);
        // Painted walkways round each set, worn through where forty years of boots went.
        for (int z0 : new int[]{29, 34, 39})
            for (int x = 43; x <= 53; x++)
                for (int z = z0; z <= z0 + 3; z++)
                    if ((x == 43 || x == 53 || z == z0 || z == z0 + 3) && k.n(x, 0, z, 48) > 0.3) k.set(x, -1, z, YELLOW);
        for (int x = 51; x <= 55; x++) k.set(x, -1, 27, mod("factory_blocks:hazard", x % 2 == 0 ? YELLOW : s(Blocks.BLACK_CONCRETE)));
        // Start air, by the door: three bottles and the pulls they hold.
        for (int x = 57; x <= 59; x++) k.plant(x, 0, 27, "mekanism:advanced_chemical_tank", s(Blocks.WAXED_WEATHERED_CUT_COPPER));
        k.plant(59, 1, 27, "mekanism:advanced_chemical_tank", s(Blocks.WAXED_WEATHERED_CUT_COPPER));
        k.sign(58, 2, 27, Direction.SOUTH, "START AIR", "SHE WANTS", "THREE PULLS");
        // What they tried when the diesel ran low.
        k.plant(65, 0, 32, "industrialforegoing:bioreactor", s(Blocks.COMPOSTER));
        k.plant(65, 0, 33, "industrialforegoing:biofuel_generator", s(Blocks.BLAST_FURNACE), Direction.WEST);
        k.plant(65, 0, 34, "create:fluid_pipe", chain(Direction.Axis.Z));
        k.sign(65, 1, 32, Direction.WEST, "BIOFUEL", "NIGHT 900", "SHE HATED IT");
        // Drums under the catwalk.
        k.set(48, 0, 45, turned(BARREL, Direction.UP));
        k.set(49, 0, 45, turned(BARREL, Direction.UP));
        k.set(49, 1, 45, turned(BARREL, Direction.UP));
        k.stock(50, 0, 45, "minecraft:coal", 8);
        // The fuel farm behind the hall: two tanks in a bund, one split open.
        k.fill(41, 0, 47, 63, 2, 55, AIR);
        k.fill(41, -1, 48, 63, -1, 54, s(Blocks.GRAVEL));
        for (int t = 0; t < 2; t++) {
            int x0 = 43 + t * 11;
            for (int x = x0; x <= x0 + 7; x++)
                for (int dz = 0; dz <= 2; dz++)
                    for (int y = 0; y <= 2; y++) {
                        if (dz != 1 && y == 2) continue;
                        if (t == 1 && x >= x0 + 5 && y >= 1 && k.n(x, y, dz, 47) < 0.6) continue;
                        k.plant(x, y, 50 + dz, "mekanism:dynamic_tank", s(Blocks.WHITE_TERRACOTTA));
                    }
        }
        for (int x = 41; x <= 63; x++) {
            k.set(x, 0, 48, s(Blocks.STONE_BRICK_WALL));
            k.set(x, 0, 54, s(Blocks.STONE_BRICK_WALL));
        }
        for (int z = 49; z <= 53; z++) {
            k.set(41, 0, z, s(Blocks.STONE_BRICK_WALL));
            k.set(63, 0, z, s(Blocks.STONE_BRICK_WALL));
        }
        k.sign(52, 1, 49, Direction.NORTH, "DIESEL", "NO SMOKING", "(DANI)");
        k.set(52, 0, 50, s(Blocks.STONE_BRICKS));
        k.set(52, 1, 50, s(Blocks.STONE_BRICKS));
        for (int z = 47; z <= 49; z++) k.set(47, 1, z, chain(Direction.Axis.Z));
    }

    private static void yard(K k) {
        if (!k.hits(71, 24, 93, 47)) return;
        boolean closed = on(YARD, k.v);
        for (int x = 72; x <= 92; x++)
            for (int z = 26; z <= 46; z++) {
                boolean edge = x == 72 || x == 92 || z == 26 || z == 46, corner = (x == 72 || x == 92) && (z == 26 || z == 46);
                k.set(x, -1, z, k.n(x, 0, z, 51) < 0.12 ? s(Blocks.COARSE_DIRT) : s(Blocks.GRAVEL));
                k.set(x, 0, z, AIR);
                if (!edge) continue;
                if (z == 26 && x >= 80 && x <= 82) continue;                      // the gate, off its hinges
                for (int y = 0; y <= 2; y++) k.set(x, y, z, corner ? DEEP : k.n(x, 1, z, 52) < 0.08 ? AIR : mod("createdeco:industrial_iron_mesh_fence", BARS));
                if (corner) k.set(x, 3, z, DEEP);
            }
        k.set(83, 0, 25, BARS);
        k.set(84, 0, 25, BARS);
        k.fill(79, 0, 26, 79, 1, 26, DEEP);
        k.sign(79, 1, 25, Direction.NORTH, "DANGER", "11 000 VOLTS");
        // Two transformers under a bus gantry. T2 has dropped its oil and burned.
        for (int t = 0; t < 2; t++) {
            int x0 = 76 + t * 10;
            for (int x = x0; x <= x0 + 2; x++)
                for (int z = 34; z <= 36; z++)
                    for (int y = 0; y <= 2; y++) {
                        boolean port = y == 1 && x == x0 + 1 && z != 35;
                        BlockState or = t == 1 && k.n(x, y, z, 53) < 0.4 ? s(Blocks.BLACKSTONE) : DARK;
                        k.plant(x, y, z, port ? "mekanism:induction_port" : "mekanism:induction_casing", port ? s(Blocks.LODESTONE) : or);
                    }
            for (int z = 34; z <= 36; z++)
                for (int y = 0; y <= 2; y++) {
                    k.set(x0 - 1, y, z, BARS);
                    k.set(x0 + 3, y, z, BARS);
                }
            for (int x = x0; x <= x0 + 2; x++) {
                k.plant(x, 3, 35, "createaddition:large_connector", s(Blocks.LIGHTNING_ROD), Direction.UP);
                if (t == 0 || x != x0 + 1) for (int y = 4; y <= 6; y++) k.set(x, y, 35, chain(Direction.Axis.Y));
            }
            if (t == 0) k.sign(x0 + 1, 1, 33, Direction.NORTH, "T1", "IN SERVICE");
            else k.sign(x0 + 1, 1, 33, Direction.NORTH, "T2", "OIL LOST", "DO NOT CLOSE");
        }
        for (int x = 86; x <= 88; x++) for (int z = 37; z <= 38; z++) if (k.n(x, 0, z, 54) < 0.7) k.set(x, -1, z, s(Blocks.BLACKSTONE));
        for (int y = 0; y <= 6; y++) {
            k.set(73, y, 35, POST);
            k.set(91, y, 35, POST);
        }
        k.fill(73, 7, 35, 91, 7, 35, mod("create:metal_girder", DEEP));
        k.set(82, 0, 35, DEEP);
        k.plant(82, 1, 35, "createaddition:tesla_coil", s(Blocks.LIGHTNING_ROD));
        k.sign(82, 0, 34, Direction.NORTH, "SURGE", "ARRESTER");
        // Three breakers facing the gate, and what is left of the placard that says how.
        int[] at = {78, 82, 86}, ids = {BREAKER_FEEDER, BREAKER_INCOMER, BREAKER_T1};
        String[][] label = {{"SITE", "FEEDER"}, {"GEN", "INCOMER"}, {"TRANSFORMER", "T1"}};
        for (int i = 0; i < 3; i++) {
            k.fill(at[i], 0, 30, at[i], 1, 30, mod("mekanism:steel_casing", s(Blocks.IRON_BLOCK)));
            k.set(at[i], 2, 30, s(Blocks.POLISHED_DEEPSLATE_SLAB));
            k.control(at[i], 1, 29, controlState(ids[i], closed), ids[i]);
            k.sign(at[i], 0, 29, Direction.NORTH, label[i]);
        }
        k.fill(90, 0, 30, 90, 1, 30, DEEP);
        k.sign(90, 1, 29, Direction.NORTH, "CLOSING ORDER", "1 .......", "2 T1", "3 ......");
        for (int[] p : new int[][]{{73, 27}, {91, 27}, {73, 45}, {91, 45}}) {
            for (int y = 0; y <= 4; y++) k.set(p[0], y, p[1], POST);
            k.lamp(p[0], 5, p[1], STREET, YARD);
        }
        k.set(74, 0, 44, s(Blocks.DEAD_BUSH));
        k.set(89, -1, 43, s(Blocks.COARSE_DIRT));
        k.set(89, 0, 43, s(Blocks.FERN));
    }

    private static void workshop(K k) {
        if (!k.hits(83, -9, 99, 11)) return;
        shell(k, 84, -8, 98, 6, 4, PLANK, s(Blocks.STONE_BRICKS), s(Blocks.MOSSY_STONE_BRICKS), s(Blocks.STONE), TILE);
        for (int[] c : new int[][]{{84, -8}, {98, -8}, {84, 6}, {98, 6}}) k.fill(c[0], 0, c[1], c[0], 3, c[1], LOG);
        k.fill(91, 0, 6, 91, 1, 6, AIR);
        k.sign(92, 2, 7, Direction.SOUTH, "WORKSHOP", "IF YOU TOOK IT", "PUT IT BACK");
        for (int x : new int[]{87, 88, 94, 95}) k.fill(x, 1, 6, x, 2, 6, x == 94 ? AIR : GLASS);
        for (int z : new int[]{-4, -3, 2, 3}) k.fill(84, 1, z, 84, 2, z, GLASS);
        // An oak has come up through the floor and out through the roof.
        k.fill(94, 4, -6, 96, 4, -4, AIR);
        k.set(95, -1, -5, s(Blocks.ROOTED_DIRT));
        for (int y = 0; y <= 7; y++) k.set(95, y, -5, s(Blocks.OAK_LOG));
        BlockState leaf = s(Blocks.OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
        for (int dx = -3; dx <= 3; dx++)
            for (int dz = -3; dz <= 3; dz++)
                for (int dy = 0; dy <= 4; dy++) {
                    int x = 95 + dx, z = -5 + dz, y = 6 + dy;
                    if (dx * dx + dz * dz + (dy - 1) * (dy - 1) * 2 > 11 || dx == 0 && dz == 0 && y <= 7) continue;
                    if (k.has(x, z) && k.b.get(x, y, z).isAir() && k.n(x, y, z, 61) < 0.85) k.b.set(x, y, z, leaf);
                }
        for (int[] c : new int[][]{{94, -5}, {96, -6}, {95, -3}, {93, -4}}) k.set(c[0], 0, c[1], CARPET);
        k.set(96, -1, -4, MOSS);
        k.set(96, 0, -4, s(Blocks.FERN));
        // The bench along the north wall.
        Block[] bench = {Blocks.CRAFTING_TABLE, Blocks.SMITHING_TABLE, Blocks.ANVIL, Blocks.GRINDSTONE, Blocks.STONECUTTER, Blocks.BLAST_FURNACE};
        for (int i = 0; i < bench.length; i++) k.set(85 + i, 0, -7, s(bench[i]));
        k.plant(91, 0, -7, "create:mechanical_saw", s(Blocks.STONECUTTER), Direction.UP);
        k.stock(85, 0, -5, "minecraft:copper_ingot", 12);
        k.stock(85, 0, -4, "minecraft:redstone", 16);
        k.stock(85, 1, -5, "minecraft:iron_ingot", 8);
        k.plant(85, 0, -2, "functionalstorage:oak_4", BARREL, Direction.EAST);
        k.plant(85, 1, -2, "functionalstorage:oak_2", BARREL, Direction.EAST);
        // Feed 2 on its stand, stripped down, with nothing to put in it.
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                k.set(90 + dx, 0, -1 + dz, dx == 0 && dz == 0 ? s(Blocks.STONE_BRICKS) : (dx + dz & 1) == 0 ? s(Blocks.STONE_BRICK_WALL) : AIR);
                if (dx != 0 || dz != 0) k.set(90 + dx, 1, -1 + dz, COPPER);
            }
        k.sign(90, 0, 0, Direction.SOUTH, "FEED 2", "LENS CRACKED", "NO SPARE");
        k.sign(85, 2, 0, Direction.EAST, "NO GLASS LEFT", "ON EARTH", "IS CUT FOR", "THEIR BAND");
        k.set(89, 0, 2, s(Blocks.ORANGE_STAINED_GLASS_PANE));                 // what is left of the old lens
        k.lectern(86, 0, 4, Direction.NORTH, "Yard closing order", "D. Reyes",
                "YARD CLOSING ORDER\n\nFor whoever is on nights, since the placard has gone the way of everything else out there.",
                "1. Generator INCOMER.\n2. Transformer T1.\n3. Site FEEDER.\n\nIn that order. Never the feeder first.\n\nAsk me how I know. (Do not ask me how I know.)\n\nD.",
                "Start No 2 before any of it. Fuel cock first or she turns over and dies.\n\nShe takes three pulls. She has always taken three pulls.");
        k.chest(97, 0, 4, Direction.WEST, "workshop");
        k.set(97, 0, 5, WEB);
        k.set(85, 3, 5, WEB);
        k.lamp(88, 4, -1, PANEL, CTRL);
        k.lamp(88, 4, 3, PANEL, CTRL);
        // The pegboard over the bench, a drill press, parts shelves, the waveguide rack, a hoist over Feed 2.
        for (int x = 86; x <= 90; x++) if (x != 88) k.set(x, 2, -7, turned(s(Blocks.TRIPWIRE_HOOK), Direction.SOUTH));
        k.plant(92, 0, -7, "create:depot", s(Blocks.SMOOTH_STONE_SLAB));
        k.set(92, 2, -7, turned(mod("create:mechanical_press", s(Blocks.PISTON)), Direction.DOWN));
        for (int z = -2; z <= 2; z++)
            for (int y = 0; y <= 1; y++) {
                if (z == 0 && y == 1) k.set(97, 1, 0, WEB);
                else k.set(97, y, z, turned(mod((z + y) % 2 == 0 ? "functionalstorage:oak_4" : "functionalstorage:oak_2", s(Blocks.CHISELED_BOOKSHELF)), Direction.WEST));
            }
        for (int x = 93; x <= 96; x++)
            for (int y = 0; y <= 1; y++)
                if (x != 96 || y != 1) k.set(x, y, 5, turned(s(Blocks.LIGHTNING_ROD), Direction.EAST));
        k.sign(93, 2, 5, Direction.NORTH, "WAVEGUIDE", "KEEP DRY");
        k.set(90, 2, -1, chain(Direction.Axis.Y));
        k.set(90, 3, -1, chain(Direction.Axis.Y));
        k.set(93, 0, 1, slabTop(Blocks.SPRUCE_SLAB));
        k.set(94, 0, 1, slabTop(Blocks.SPRUCE_SLAB));
        k.set(94, 1, 1, s(Blocks.CANDLE));
        k.stock(94, 0, 2, "minecraft:iron_nugget", 9);
        // A spare reflector panel on trestles outside, never fitted.
        for (int x = 86; x <= 89; x++) {
            if (x == 86 || x == 89) k.set(x, 0, 9, s(Blocks.SPRUCE_FENCE));
            k.set(x, 1, 9, WHITE);
            k.set(x, 1, 10, WHITE);
        }
    }

    private static void bunkhouse(K k) {
        if (!k.hits(53, -37, 75, -19)) return;
        shell(k, 54, -36, 74, -20, 4, PLANK, s(Blocks.STONE_BRICKS), s(Blocks.MOSSY_STONE_BRICKS), PLANK, TILE);
        for (int[] c : new int[][]{{54, -36}, {74, -36}, {54, -20}, {74, -20}}) k.fill(c[0], 0, c[1], c[0], 3, c[1], LOG);
        // An overhanging roof, one corner of it down.
        for (int x = 53; x <= 75; x++)
            for (int z = -37; z <= -19; z++)
                if ((x == 53 || x == 75 || z == -37 || z == -19) && !(x >= 72 && z <= -34)) k.set(x, 4, z, s(Blocks.DEEPSLATE_TILE_SLAB));
        k.fill(72, 4, -35, 73, 4, -34, AIR);
        k.set(73, 0, -34, s(Blocks.DEEPSLATE_TILE_SLAB));
        k.set(72, 0, -33, CARPET);
        k.fill(64, 0, -20, 64, 1, -20, AIR);
        k.sign(65, 2, -19, Direction.SOUTH, "BUNKHOUSE", "BOOTS OFF");
        // The window that looks at the dish, and the words over it.
        k.fill(54, 1, -30, 54, 3, -26, GLASS);
        k.fill(54, 4, -30, 58, 4, -26, GLASS);
        k.glow(55, 0, -27, Direction.EAST, "WHEN", "THE VALLEY");
        k.glow(55, 0, -28, Direction.EAST, "IS LIT");
        k.glow(55, 0, -29, Direction.EAST, "WE HAVE", "THEM");
        for (int x : new int[]{58, 59, 69, 70}) k.fill(x, 1, -20, x, 2, -20, GLASS);
        // Six bunks along the north wall, each with a locker and what its owner left in it.
        int[] bx = {56, 59, 62, 65, 68, 71};
        Block[] beds = {Blocks.WHITE_BED, Blocks.GRAY_BED, Blocks.LIGHT_BLUE_BED, Blocks.RED_BED, Blocks.BROWN_BED, Blocks.GREEN_BED};
        String[] who = {"OKONKWO", "D. REYES", "R. ABARA", "M. KOWAL", "SUN", "T. HALVORSEN"};
        String[][] kept = {
                {"minecraft:feather", "Station log pen", "It signed every night's log. Every night."},
                {"minecraft:leather", "Singed work gloves", "Feeder first. Once."},
                {"minecraft:amethyst_shard", "Tuning fork", "Concert A. She said the carrier was flat of it."},
                {"minecraft:quartz", "Chess king, white", "The black one is still on the board."},
                {"minecraft:paper", "Paper lantern, folded", "For the night the valley lights."},
                {"minecraft:paper", "Lifeboat boarding pass", "Row 22, seat 14. Unused. Given up."}};
        for (int i = 0; i < 6; i++) {
            int x = bx[i];
            if (i == 4) {                                                        // one bunk stripped: somebody left earlier than the rest
                k.set(x, 0, -35, slabTop(Blocks.SPRUCE_SLAB));
                k.set(x, 0, -34, slabTop(Blocks.SPRUCE_SLAB));
            } else {
                k.set(x, 0, -34, s(beds[i]).setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
                k.set(x, 0, -35, s(beds[i]).setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
            }
            k.keepsake(x + 1, 0, -35, kept[i][0], kept[i][1], kept[i][2]);
            k.sign(x, 2, -35, Direction.SOUTH, who[i]);
        }
        // The table, six seats, a game nobody finished.
        for (int x = 62; x <= 66; x++) for (int z = -28; z <= -27; z++) k.set(x, 0, z, slabTop(Blocks.SPRUCE_SLAB));
        for (int x : new int[]{62, 64, 66}) {
            k.set(x, 0, -29, chair(Direction.SOUTH));
            k.set(x, 0, -26, chair(Direction.NORTH));
        }
        k.set(64, 1, -28, s(Blocks.BLACK_CARPET));
        k.set(65, 1, -28, s(Blocks.WHITE_CARPET));
        k.set(64, 1, -27, s(Blocks.WHITE_CARPET));
        k.set(65, 1, -27, s(Blocks.BLACK_CARPET));
        k.set(62, 1, -27, s(Blocks.FLOWER_POT));
        k.set(66, 1, -28, s(Blocks.CANDLE));
        // The galley corner.
        k.plant(73, 0, -32, "farmersdelight:stove", s(Blocks.SMOKER), Direction.WEST);
        k.plant(73, 1, -32, "farmersdelight:cooking_pot", s(Blocks.CAULDRON));
        k.set(73, 0, -31, s(Blocks.CAULDRON));
        k.stock(73, 0, -30, "minecraft:honey_bottle", 3);
        k.set(73, 1, -30, s(Blocks.FLOWER_POT));
        k.sign(73, 2, -29, Direction.WEST, "ROTA", "TONIGHT: SUN", "(CROSSED OUT)", "TONIGHT: ALL");
        // The tally and the night log by the door.
        k.glow(57, 2, -21, Direction.NORTH, "NIGHTS", "LISTENED");
        k.glow(56, 2, -21, Direction.NORTH, "1 126", "AND", "TONIGHT");
        k.lectern(61, 0, -22, Direction.NORTH, "Night log", "Whoever was awake",
                "Night log. Write what you hear. If you hear nothing, write that.\n\n1 119: nothing under it.\n1 120: nothing under it.\n1 121: Ruth thought something. It was the pump.",
                "1 122: nothing under it.\n1 123: nothing.\n1 124: Sun has gone down the valley to see who is left. Did not say when back.\n1 125: nothing under it.",
                "1 126: The chief says keep listening and I say to what, and he says somebody up there is going to say our name one day, and it would be rude to be out.\n\nSo. Nothing under it. Again.");
        k.chest(72, 0, -22, Direction.WEST, "bunkhouse");
        k.set(73, 3, -21, WEB);
        k.set(55, 3, -35, WEB);
        k.set(55, -1, -22, MOSS);
        k.set(55, 0, -22, s(Blocks.FERN));
        k.set(56, 0, -22, CARPET);
        k.lamp(59, 4, -28, PANEL, VALLEY + 3);
        k.lamp(69, 4, -28, PANEL, VALLEY + 3);
        k.lamp(64, 3, -19, STREET, VALLEY + 3);
        k.set(55, 3, -28, AIR);
        k.lamp(55, 3, -28, PAPER, VALLEY + 3);
        // A rug under the table, two chairs at the window, the stove, books, coats, the darts.
        for (int x = 61; x <= 67; x++)
            for (int z = -30; z <= -25; z++)
                if (k.has(x, z) && k.b.get(x, 0, z).isAir() && k.n(x, 0, z, 62) > 0.15) k.b.set(x, 0, z, s(Blocks.RED_CARPET));
        k.set(57, 0, -29, chair(Direction.WEST));
        k.set(57, 0, -27, chair(Direction.WEST));
        k.set(57, 0, -28, slabTop(Blocks.SPRUCE_SLAB));
        k.set(57, 1, -28, s(Blocks.CANDLE));
        k.set(69, 0, -24, turned(s(Blocks.BLAST_FURNACE), Direction.WEST));
        for (int y = 1; y <= 5; y++) k.set(69, y, -24, POST);
        k.stock(70, 0, -24, "minecraft:spruce_log", 5);
        k.fill(66, 0, -21, 67, 1, -21, s(Blocks.BOOKSHELF));
        k.set(62, 1, -21, turned(s(Blocks.TRIPWIRE_HOOK), Direction.NORTH));
        k.set(63, 1, -21, turned(s(Blocks.TRIPWIRE_HOOK), Direction.NORTH));
        k.set(74, 2, -25, s(Blocks.TARGET));
        k.sign(73, 1, -25, Direction.WEST, "DARTS LADDER", "1 RUTH", "2 DANI", "6 THE CHIEF");
    }

    private static void gatehouse(K k) {
        if (!k.hits(98, 13, 106, 28)) return;
        shell(k, 99, 22, 103, 26, 3, BRICK, BRICK, s(Blocks.MOSSY_STONE_BRICKS), STONE, STONE);
        k.fill(101, 0, 22, 101, 1, 22, AIR);
        k.fill(99, 1, 23, 99, 1, 25, GLASS);
        k.fill(100, 1, 26, 102, 1, 26, GLASS);
        k.sign(103, 2, 21, Direction.NORTH, "HORIZON-01", "DEEP SPACE", "TRACKING");
        k.sign(102, 2, 21, Direction.NORTH, "PROJECT", "LIFEBOAT", "GROUND SEGMENT");
        k.sign(100, 2, 21, Direction.NORTH, "NO", "UNAUTHORISED", "TRANSMISSIONS");
        // The site board: where everything is, for whoever comes in by the gate.
        k.sign(103, 1, 21, Direction.NORTH, "CONTROL", "NORTH SIDE", "BY THE DISH");
        k.sign(102, 1, 21, Direction.NORTH, "GENERATOR HALL", "SOUTH SIDE", "FAR END");
        k.sign(100, 1, 21, Direction.NORTH, "YARD", "SOUTH SIDE", "FIRST GATE");
        k.sign(99, 1, 21, Direction.NORTH, "WORKSHOP", "NORTH SIDE", "FIRST DOOR");
        k.sign(99, 2, 21, Direction.NORTH, "BUNKHOUSE", "NORTH, BEHIND", "CONTROL");
        k.set(102, 0, 25, slabTop(Blocks.SPRUCE_SLAB));
        k.set(102, 0, 24, chair(Direction.SOUTH));
        k.plant(102, 1, 25, "create:desk_bell", s(Blocks.STONE_BUTTON).setValue(net.minecraft.world.level.block.ButtonBlock.FACE, AttachFace.FLOOR));
        k.lectern(100, 0, 25, Direction.NORTH, "Visitors' book", "Gate",
                "VISITORS\nName, to see, time in, time out.\n\nFuel lorry, the yard, 0910, 0940.\nMet office, the chief, 1100, 1500 (lunch).",
                "Nobody, nobody, never.\n\n(D.R. wrote that. It is not funny. It is a little funny.)\n\nIf you are reading this: sign in. Somebody will want to know you came.");
        k.lamp(101, 3, 24, PANEL, YARD);
        // The barrier, down across the road and snapped at one end.
        for (int z = 16; z <= 19; z++) k.set(104, 0, z, s(z % 2 == 0 ? Blocks.RED_NETHER_BRICK_WALL : Blocks.DIORITE_WALL));
        k.fill(104, 0, 15, 104, 1, 15, DEEP);
        k.fill(104, 0, 21, 104, 1, 21, DEEP);
    }

    /** The middle of the lighter's pad, on the open ground south of the gate. */
    public static final int[] PAD = {98, 0, 38};

    /** A paved square with a lamp at each corner, where the Porchlight's lighter can set down. */
    private static void landing(K k) {
        if (!k.hits(PAD[0] - 4, PAD[2] - 6, PAD[0] + 4, PAD[2] + 4)) return;
        NetStations.landingPad(k.b, PAD[0], PAD[2]);
        k.set(PAD[0] + 4, 0, PAD[2] - 5, DEEP);
        k.set(PAD[0] + 4, 1, PAD[2] - 5, DEEP);
        k.sign(PAD[0] + 4, 1, PAD[2] - 6, Direction.NORTH, "LANDING", "KEEP CLEAR", "CREW TRANSFER");
    }

    /** Five small reference antennas out on the slopes, each with a lamp at its foot. */
    private static void outliers(K k) {
        int[][] at = {{-62, -44}, {-74, 22}, {-18, -80}, {-30, 76}, {40, -72}};
        for (int i = 0; i < at.length; i++) {
            int cx = at[i][0], cz = at[i][1];
            if (!k.hits(cx - 2, cz - 2, cx + 2, cz + 2)) continue;
            Builder b = k.b;
            // The pad's level comes from the terrain generator, so every chunk the antenna touches agrees on it.
            int g = generatedGround(b, cx, cz);
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    if (!k.has(cx + dx, cz + dz)) continue;
                    for (int y = g; y < g + 8; y++) b.set(cx + dx, y, cz + dz, AIR);
                    b.set(cx + dx, g - 1, cz + dz, STONE);
                    b.foundation(cx + dx, g - 1, cz + dz, s(Blocks.STONE_BRICKS));
                }
            for (int y = g; y <= g + 2; y++) k.set(cx, y, cz, POST);
            for (int dx = -2; dx <= 2; dx++)
                for (int dz = -2; dz <= 2; dz++) {
                    if (!k.has(cx + dx, cz + dz)) continue;
                    int m = Math.max(Math.abs(dx), Math.abs(dz)), sum = Math.abs(dx) + Math.abs(dz);
                    for (int y = g + 2; y < g + 9; y++) if (m > 1 && !b.get(cx + dx, y, cz + dz).isAir()) b.set(cx + dx, y, cz + dz, AIR);
                    if (m <= 1) b.set(cx + dx, g + 3, cz + dz, m == 0 ? GREY : WHITE);
                    else if (sum <= 3) b.set(cx + dx, g + 4, cz + dz, k.n(cx + dx, i, cz + dz, 71) < 0.15 ? AIR : WHITE);
                }
            k.set(cx, g + 4, cz, s(Blocks.LIGHTNING_ROD));
            k.set(cx, g + 5, cz, s(Blocks.LIGHTNING_ROD));
            k.lamp(cx + 1, g, cz + 1, STREET, VALLEY + 3);
            k.sign(cx, g + 1, cz + 1, Direction.SOUTH, "REF " + (i + 1), "KEEP CLEAR");
        }
    }

    /** The first free y over the generated terrain at a column (site frame), whatever chunk is being drawn. */
    private static int generatedGround(Builder b, int x, int z) {
        BlockPos w = b.world(x, 0, z);
        var level = b.level().getLevel();
        var source = level.getChunkSource();
        return source.getGenerator().getBaseHeight(w.getX(), w.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, level, source.randomState()) - w.getY();
    }

    /** Whether ring standard {@code i} of thirty-two still stands. Three have come down, and stay dark. */
    public static boolean stands(int i) {
        return i != 10 && i != 24 && i != 25;
    }

    /**
     * Lamp standards along the site road (lit with the yard), and everything the chief wired to the lock relay. That
     * lights outward in four waves: the pad path, the survey pegs on the near slopes, the ring road, then the outer
     * ring, the reference antennas and the bunkhouse.
     */
    private static void standards(K k) {
        for (int x = 50; x <= 95; x += 15) standard(k, x, 22, YARD, true);
        for (int x = 58; x <= 88; x += 15) standard(k, x, 15, YARD, true);
        for (int x = 8; x <= 40; x += 4) k.lamp(x, -1, 2, STREET, VALLEY);
        for (int i = 0; i < 12; i++) {
            double a = Math.toRadians(i * 30 + 15);
            k.lamp((int) Math.round(Math.cos(a) * 44), -1, (int) Math.round(Math.sin(a) * 44), STREET, VALLEY);
        }
        for (int i = 0; i < 40; i++) {
            double a = Math.toRadians(i * 9 + 4.5);
            int r = 60 + i * 17 % 41;
            marker(k, (int) Math.round(Math.cos(a) * r), (int) Math.round(Math.sin(a) * r), VALLEY + 1, 1);
        }
        for (int i = 0; i < 32; i++) {
            double a = Math.toRadians(i * 11.25 + 11.25);
            standard(k, (int) Math.round(Math.cos(a) * 112), (int) Math.round(Math.sin(a) * 112), VALLEY + 2, stands(i));
        }
        for (int i = 0; i < 40; i++) {
            double a = Math.toRadians(i * 9);
            marker(k, (int) Math.round(Math.cos(a) * 150), (int) Math.round(Math.sin(a) * 150), VALLEY + 3, 2);
        }
    }

    /** A marker lamp on a survey peg, out on the natural slopes. */
    private static void marker(K k, int x, int z, int zone, int post) {
        if (!k.has(x, z) || outside(x, z) < 8) return;
        int y = level(k, x, z);
        for (int yy = y; yy < y + post + 3; yy++) if (!k.b.get(x, yy, z).isAir()) k.b.set(x, yy, z, AIR);
        k.b.set(x, y - 1, z, s(Blocks.STONE_BRICKS));
        k.b.foundation(x, y - 1, z, s(Blocks.STONE_BRICKS));
        for (int yy = y; yy < y + post; yy++) k.b.set(x, yy, z, POST);
        k.lamp(x, y + post, z, STREET, zone);
    }

    /** The control room's bay stands twice the height of the rest and is glazed to the lintel, so the dish can be watched from the wheels. */
    private static void bay(K k) {
        for (int x = 50; x <= 63; x++)
            for (int z = -12; z <= 10; z++) {
                boolean wall = x == 50 || x == 63 || z == -12 || z == 10;
                for (int y = 4; y <= 7; y++) k.set(x, y, z, wall ? k.n(x, y, z, 41) < 0.06 ? s(Blocks.CALCITE) : WHITE : AIR);
                k.set(x, 8, z, STONE);
            }
        parapet(k, 50, -12, 63, 10, 9, GREY);
    }

    /** What six people grew behind the bunkhouse, gone wild. */
    private static void garden(K k) {
        if (!k.hits(57, -45, 71, -38)) return;
        for (int x = 58; x <= 70; x++)
            for (int z = -44; z <= -39; z++) {
                boolean edge = x == 58 || x == 70 || z == -44 || z == -39;
                double n = k.n(x, 0, z, 81);
                if (edge) {
                    if (n < 0.45) k.set(x, 0, z, s(Blocks.SPRUCE_FENCE));
                    continue;
                }
                k.set(x, -1, z, n < 0.5 ? s(Blocks.COARSE_DIRT) : s(Blocks.ROOTED_DIRT));
                if (n < 0.18) k.plant(x, 0, z, "farmersdelight:wild_cabbages", s(Blocks.FERN));
                else if (n < 0.34) k.plant(x, 0, z, "farmersdelight:wild_tomatoes", s(Blocks.SWEET_BERRY_BUSH));
                else if (n < 0.5) k.set(x, 0, z, s(Blocks.SHORT_GRASS));
                else if (n < 0.56) k.set(x, 0, z, s(Blocks.DEAD_BUSH));
            }
        k.plant(69, 0, -40, "industrialforegoing:water_condensator", s(Blocks.CAULDRON));
        k.set(64, 0, -39, AIR);
        k.sign(64, 1, -38, Direction.SOUTH, "GARDEN", "WATER BEFORE", "YOUR SHIFT");
        k.set(64, 0, -38, s(Blocks.SPRUCE_FENCE));
    }

    private static void standard(K k, int x, int z, int zone, boolean stands) {
        if (!k.has(x, z)) return;
        Builder b = k.b;
        int y = level(k, x, z);
        for (int yy = y; yy < y + 7; yy++) if (!b.get(x, yy, z).isAir()) b.set(x, yy, z, AIR);
        b.set(x, y - 1, z, s(Blocks.STONE_BRICKS));
        b.foundation(x, y - 1, z, s(Blocks.STONE_BRICKS));
        if (!stands) {
            b.set(x, y, z, POST);
            b.set(x, y + 1, z, POST);
            return;
        }
        for (int yy = y; yy <= y + 3; yy++) b.set(x, yy, z, POST);
        k.lamp(x, y + 4, z, STREET, zone);
        b.set(x, y + 5, z, s(Blocks.POLISHED_DEEPSLATE_SLAB));
    }
}
