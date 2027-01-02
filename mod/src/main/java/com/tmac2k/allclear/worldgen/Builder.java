package com.tmac2k.allclear.worldgen;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.decoration.PaintingVariant;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/**
 * What a {@link Design} draws with. Coordinates are local to the piece: x and z run from the piece's
 * origin, rotated by the piece's rotation; y is relative to the origin's height. Every write is clipped
 * to the chunk being generated, so a design is run once per chunk it touches and must draw the same
 * thing each time: use {@link #chance}/{@link #pick} (hashed from the position) for per-block
 * randomness, and only use {@link #layout} for decisions that don't depend on the terrain.
 */
public final class Builder {
    /** Tell clients, but skip neighbor shape updates and drops, as structure placement does. */
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private final WorldGenLevel level;
    private final BoundingBox chunkBox;
    private final BlockPos origin;
    private final Rotation rotation;
    private final long seed;
    /** Sequential randomness for layout. Re-seeded identically for every chunk. */
    public final java.util.Random layout;
    public final int variant;
    /** A {@link #widened} builder: its box reaches into neighbouring chunks, so it also checks they're there. */
    private final boolean widened;

    /**
     * Dev and test helper: runs design {@code name} on a live level at {@code origin}, chunk by chunk
     * over {@code radius} blocks round it, the way world generation would. False if no such design.
     */
    public static boolean buildNow(net.minecraft.server.level.ServerLevel level, String name, BlockPos origin,
                                   Rotation rotation, long seed, int variant, int radius) {
        Design d = Designs.get(name);
        if (d == null) return false;
        for (int cx = (origin.getX() - radius) >> 4; cx <= (origin.getX() + radius) >> 4; cx++)
            for (int cz = (origin.getZ() - radius) >> 4; cz <= (origin.getZ() + radius) >> 4; cz++) {
                BoundingBox box = new BoundingBox(cx << 4, level.getMinBuildHeight(), cz << 4,
                        (cx << 4) + 15, level.getMaxBuildHeight() - 1, (cz << 4) + 15);
                d.build(new Builder(level, box, origin, rotation, seed, variant));
            }
        return true;
    }

    /**
     * Runs design {@code name} on one chunk of a live level (the port redraws its lights this way, a loaded
     * chunk at a time). False if there is no such design.
     */
    public static boolean buildChunk(net.minecraft.server.level.ServerLevel level, String name, BlockPos origin,
                                     Rotation rotation, long seed, int variant, int chunkX, int chunkZ) {
        Design d = Designs.get(name);
        if (d == null) return false;
        BoundingBox box = new BoundingBox(chunkX << 4, level.getMinBuildHeight(), chunkZ << 4,
                (chunkX << 4) + 15, level.getMaxBuildHeight() - 1, (chunkZ << 4) + 15);
        d.build(new Builder(level, box, origin, rotation, seed, variant));
        return true;
    }

    /** How long one pass may go on drawing chunks into a live level: well inside a 50 ms tick. */
    private static final long PASS_NANOS = 30_000_000L;

    /** Whether a pass that began at {@code since} (nano time) has drawn long enough. Ask after each chunk, so every pass draws at least one. */
    public static boolean passSpent(long since) {
        return System.nanoTime() - since > PASS_NANOS;
    }

    /**
     * Whether a chunk of a live level can be drawn into without waiting: it and the eight round it are loaded. A block
     * set on a chunk's edge makes Sable (and anything else that looks at a block's neighbours) read the chunk next
     * door, and reading one that isn't loaded holds the whole server until it is.
     */
    public static boolean canDraw(net.minecraft.server.level.ServerLevel level, int chunkX, int chunkZ) {
        var chunks = level.getChunkSource();
        if (chunks.getChunkNow(chunkX, chunkZ) == null) return false;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) if (chunks.getChunkNow(chunkX + dx, chunkZ + dz) == null) return false;
        return true;
    }

    Builder(WorldGenLevel level, BoundingBox chunkBox, BlockPos origin, Rotation rotation, long seed, int variant) {
        this(level, chunkBox, origin, rotation, seed, variant, false);
    }

    private Builder(WorldGenLevel level, BoundingBox chunkBox, BlockPos origin, Rotation rotation, long seed, int variant, boolean widened) {
        this.widened = widened;
        this.level = level;
        this.chunkBox = chunkBox;
        this.origin = origin;
        this.rotation = rotation;
        this.seed = seed;
        this.layout = new java.util.Random(seed);
        this.variant = variant;
    }

    /**
     * A builder over a live level, not a chunk being generated: writes land anywhere inside {@code box}, which must
     * be loaded. For putting a set piece's part back after worldgen (the skiff's integrity pass).
     */
    public static Builder live(net.minecraft.server.level.ServerLevel level, BoundingBox box, BlockPos origin, Rotation rotation) {
        return new Builder(level, box, origin, rotation, level.getSeed(), 0);
    }

    /**
     * This builder with its clip widened by {@code margin} (at most 16) blocks round the chunk. A chunk's
     * decoration may write one chunk out (trees do: a tree grown later in a neighbour spills its crown over
     * this chunk's edge after this chunk was drawn), so a pass that must tidy what neighbours left behind
     * uses this. Columns in chunks that aren't there read as air and take no writes.
     */
    public Builder widened(int margin) {
        BoundingBox box = new BoundingBox(chunkBox.minX() - margin, chunkBox.minY(), chunkBox.minZ() - margin,
                chunkBox.maxX() + margin, chunkBox.maxY(), chunkBox.maxZ() + margin);
        return new Builder(level, box, origin, rotation, seed, variant, true);
    }

    private boolean in(BlockPos p) {
        return chunkBox.isInside(p) && (!widened || level.hasChunk(p.getX() >> 4, p.getZ() >> 4));
    }

    public WorldGenLevel level() {
        return level;
    }

    public Rotation rotation() {
        return rotation;
    }

    /** Local to world position. */
    public BlockPos world(int x, int y, int z) {
        return origin.offset(new BlockPos(x, y, z).rotate(rotation));
    }

    public boolean inChunk(int x, int y, int z) {
        return in(world(x, y, z));
    }

    /** Whether this column is in the chunk being drawn (cheap skip for big designs). */
    public boolean columnInChunk(int x, int z) {
        BlockPos p = world(x, 0, z);
        return p.getX() >= chunkBox.minX() && p.getX() <= chunkBox.maxX() && p.getZ() >= chunkBox.minZ() && p.getZ() <= chunkBox.maxZ()
                && (!widened || level.hasChunk(p.getX() >> 4, p.getZ() >> 4));
    }

    // ---------------------------------------------------------------- randomness

    /** A number in [0, 1) fixed by the position and a salt: the same in every chunk. */
    public double noise(int x, int y, int z, int salt) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L) ^ (salt * 0x27D4EB2F165667C5L);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    public boolean chance(int x, int y, int z, double p) {
        return noise(x, y, z, 0) < p;
    }

    public boolean chance(int x, int y, int z, int salt, double p) {
        return noise(x, y, z, salt) < p;
    }

    @SafeVarargs
    public final <T> T pick(int x, int y, int z, int salt, T... options) {
        return options[(int) (noise(x, y, z, salt) * options.length)];
    }

    // ---------------------------------------------------------------- blocks

    public void set(int x, int y, int z, BlockState state) {
        BlockPos p = world(x, y, z);
        if (!in(p)) return;
        level.setBlock(p, rotation != Rotation.NONE && Drawers.is(state) ? Drawers.rotated(state, rotation) : state.rotate(level, p, rotation), FLAGS);
        // Structure placement skips shape updates, so bars and panes would stand as lone posts:
        // reconnect this block and its neighbors to whatever is beside them now.
        connect(p);
        for (Direction d : Direction.Plane.HORIZONTAL) connect(p.relative(d));
    }

    private void connect(BlockPos p) {
        if (!in(p)) return;
        BlockState s = level.getBlockState(p);
        if (!(s.getBlock() instanceof net.minecraft.world.level.block.CrossCollisionBlock)) return;
        BlockState t = s;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos n = p.relative(d);
            if (in(n)) t = t.updateShape(d, level.getBlockState(n), level, p, n);
        }
        if (t != s) level.setBlock(p, t, FLAGS);
    }

    /**
     * Sets another mod's block exactly as given: no rotation of the state (not every mod's block turns with
     * {@link BlockState#rotate}), so the caller aims it with {@link #face}.
     */
    public void raw(int x, int y, int z, BlockState state) {
        BlockPos p = world(x, y, z);
        if (in(p)) level.setBlock(p, state, FLAGS);
    }

    /** A local direction in the world, under this builder's rotation. */
    public Direction face(Direction local) {
        return rotation.rotate(local);
    }

    /** Sets the block only if the spot is air or replaceable (plants, snow, water). */
    public void soft(int x, int y, int z, BlockState state) {
        BlockPos p = world(x, y, z);
        if (!in(p)) return;
        BlockState old = level.getBlockState(p);
        if (old.isAir() || old.canBeReplaced()) level.setBlock(p, state.rotate(level, p, rotation), FLAGS);
    }

    public BlockState get(int x, int y, int z) {
        BlockPos p = world(x, y, z);
        return in(p) ? level.getBlockState(p) : Blocks.AIR.defaultBlockState();
    }

    public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++)
                for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) set(x, y, z, state);
    }

    public void air(int x0, int y0, int z0, int x1, int y1, int z1) {
        fill(x0, y0, z0, x1, y1, z1, Blocks.AIR.defaultBlockState());
    }

    /** Walls of a box (no floor or ceiling). */
    public void walls(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        fill(x0, y0, z0, x1, y1, z0, state);
        fill(x0, y0, z1, x1, y1, z1, state);
        fill(x0, y0, z0, x0, y1, z1, state);
        fill(x1, y0, z0, x1, y1, z1, state);
    }

    // ---------------------------------------------------------------- other mods' blocks

    /**
     * A block from another mod, by id, with properties as {@code "facing=up,receiver=true"} (null for the
     * default state). Null when that mod isn't loaded (the dev environment runs without the pack), so a
     * design can fall back to a block of its own.
     */
    @org.jetbrains.annotations.Nullable
    public static BlockState foreign(String id, @org.jetbrains.annotations.Nullable String props) {
        Block block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).orElse(null);
        if (block == null) return null;
        BlockState state = block.defaultBlockState();
        if (props == null || props.isEmpty()) return state;
        for (String kv : props.split(",")) {
            int eq = kv.indexOf('=');
            var property = block.getStateDefinition().getProperty(kv.substring(0, eq));
            if (property != null) state = with(state, property, kv.substring(eq + 1));
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState state, net.minecraft.world.level.block.state.properties.Property<T> property, String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }

    /**
     * Edits the saved data of the block entity at (x, y, z): the entity is saved, {@code edit} changes the
     * tag, and the entity loads it back. For other mods' machines (a fuel tank's contents, a link's frequency).
     */
    public void data(int x, int y, int z, java.util.function.Consumer<net.minecraft.nbt.CompoundTag> edit) {
        BlockPos p = world(x, y, z);
        if (!in(p)) return;
        var be = level.getBlockEntity(p);
        if (be == null) return;
        try {
            var tag = be.saveWithoutMetadata(level.registryAccess());
            edit.accept(tag);
            be.loadWithComponents(tag, level.registryAccess());
            be.setChanged();
        } catch (RuntimeException e) {
            com.tmac2k.allclear.AllClear.LOGGER.warn("Could not set block entity data at {}", p, e);
        }
    }

    /**
     * Loads {@code tag} into the block entity at (x, y, z) without saving it first: some block entities (Titanium's)
     * can't be saved while their chunk is still being generated. Keys the tag leaves out keep their defaults.
     */
    public void load(int x, int y, int z, net.minecraft.nbt.CompoundTag tag) {
        BlockPos p = world(x, y, z);
        if (!in(p)) return;
        var be = level.getBlockEntity(p);
        if (be == null) return;
        try {
            be.loadWithComponents(tag, level.registryAccess());
            be.setChanged();
        } catch (RuntimeException e) {
            com.tmac2k.allclear.AllClear.LOGGER.warn("Could not load block entity data at {}", p, e);
        }
    }

    /**
     * Create Super Glue over the box of blocks from (x0, y0, z0) to (x1, y1, z1), both included: the blocks
     * inside move as one when a contraption (or a Simulated physics assembler) picks any of them up. Added
     * once, from the chunk that holds the box's centre; nothing happens without Create.
     */
    public void glue(int x0, int y0, int z0, int x1, int y1, int z1) {
        BlockPos a = world(x0, y0, z0), c = world(x1, y1, z1);
        double minX = Math.min(a.getX(), c.getX()), minY = Math.min(a.getY(), c.getY()), minZ = Math.min(a.getZ(), c.getZ());
        double maxX = Math.max(a.getX(), c.getX()) + 1, maxY = Math.max(a.getY(), c.getY()) + 1, maxZ = Math.max(a.getZ(), c.getZ()) + 1;
        double px = (minX + maxX) / 2, pz = (minZ + maxZ) / 2;
        if (!in(BlockPos.containing(px, minY, pz))) return;
        if (!net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse("create:super_glue"))) return;
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("id", "create:super_glue");
        tag.put("Pos", doubles(px, minY, pz));
        tag.put("From", doubles(minX - px, 0, minZ - pz));            // the box is saved relative to the entity
        tag.put("To", doubles(maxX - px, maxY - minY, maxZ - pz));
        Entity glue = net.minecraft.world.entity.EntityType.loadEntityRecursive(tag, level.getLevel(), e -> e);
        if (glue != null) level.addFreshEntity(glue);
    }

    private static net.minecraft.nbt.ListTag doubles(double... values) {
        var list = new net.minecraft.nbt.ListTag();
        for (double v : values) list.add(net.minecraft.nbt.DoubleTag.valueOf(v));
        return list;
    }

    // ---------------------------------------------------------------- terrain

    /**
     * Local y of the first free block above the ground at this column, ignoring trees, plants and
     * water, or 0 when the column is outside the chunk being drawn (nothing is drawn there anyway).
     * Works both during world generation and on a live world ({@code /place structure}).
     */
    public int ground(int x, int z) {
        BlockPos p = world(x, 0, z);
        if (!in(new BlockPos(p.getX(), chunkBox.minY(), p.getZ()))) return 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(p.getX(),
                level.getHeight(Heightmap.Types.OCEAN_FLOOR, p.getX(), p.getZ()), p.getZ());
        while (m.getY() > level.getMinBuildHeight()) {
            BlockState below = level.getBlockState(m.below());
            if (below.isAir() || below.canBeReplaced() || below.is(BlockTags.LOGS) || below.is(BlockTags.LEAVES)
                    || below.is(Blocks.MUSHROOM_STEM) || below.is(Blocks.BROWN_MUSHROOM_BLOCK) || below.is(Blocks.RED_MUSHROOM_BLOCK)
                    || below.is(Blocks.BAMBOO) || below.is(Blocks.VINE)) {
                m.move(0, -1, 0);
            } else break;
        }
        return m.getY() - origin.getY();
    }

    /** Fills from just below {@code y} down to the ground so a floor doesn't float. */
    public void foundation(int x, int y, int z, BlockState state) {
        if (!inChunk(x, y, z)) return;
        for (int yy = y - 1; yy > y - 40; yy--) {
            BlockState here = get(x, yy, z);
            if (!here.isAir() && !here.canBeReplaced() && here.getFluidState().isEmpty()) break;
            set(x, yy, z, state);
        }
    }

    /** Clears everything from {@code y} up {@code height} blocks (trees, terrain) in a column. */
    public void clearAbove(int x, int y, int z, int height) {
        for (int yy = y; yy < y + height; yy++) set(x, yy, z, Blocks.AIR.defaultBlockState());
    }

    // ---------------------------------------------------------------- containers and entities

    /** A chest with a loot table. Lootr turns it into a per-player chest. */
    public void chest(int x, int y, int z, Direction facing, ResourceLocation lootTable) {
        BlockPos p = world(x, y, z);
        if (!in(p)) return;
        level.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, rotation.rotate(facing)), 2);
        RandomizableContainer.setBlockEntityLootTable(level, level.getRandom(), p,
                ResourceKey.create(Registries.LOOT_TABLE, lootTable));
    }

    /** Adds an entity once, from the chunk that holds its position. */
    public <E extends Entity> void entity(double x, double y, double z, Function<net.minecraft.world.level.Level, E> factory,
                                          java.util.function.Consumer<E> setup) {
        BlockPos bp = world((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        if (!in(bp)) return;
        E e = factory.apply(level.getLevel());
        if (e == null) return;
        Vec3 local = new Vec3(x - Math.floor(x), 0, z - Math.floor(z));
        e.moveTo(bp.getX() + local.x, origin.getY() + y, bp.getZ() + local.z, level.getRandom().nextFloat() * 360F, 0F);
        setup.accept(e);
        if (e instanceof Mob mob) {
            mob.setPersistenceRequired();
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(bp), MobSpawnType.STRUCTURE, null);
        }
        level.addFreshEntityWithPassengers(e);
    }

    /**
     * A painting hung on the wall behind (x, y, z), facing {@code facing} (local). The painting's
     * bottom-left block is at (x, y, z) as seen from the front.
     */
    public void painting(int x, int y, int z, Direction facing, ResourceLocation variant) {
        BlockPos p = world(x, y, z);
        if (!in(p)) return;
        var holder = level.registryAccess().registryOrThrow(Registries.PAINTING_VARIANT)
                .getHolder(ResourceKey.create(Registries.PAINTING_VARIANT, variant));
        if (holder.isEmpty()) return;
        Direction dir = rotation.rotate(facing);
        Painting painting = new Painting(level.getLevel(), p, dir, holder.get());
        level.addFreshEntity(painting);   // walls in a neighboring chunk may not exist yet, so no survives() check
    }

    /**
     * A4: a poster (painting) {@code w} x {@code h} blocks centered near (x, y, z), facing {@code facing}
     * (local). The wall behind every block of it is made solid with {@code wall} and the space in front is
     * cleared, so a ruined wall full of holes can still hold it (a painting with a gap behind it falls off).
     * Cell layout follows vanilla: along the facing's counter-clockwise side from -((w-1)/2) to w/2,
     * and vertically from -((h-1)/2) to h/2.
     */
    public void poster(int x, int y, int z, Direction facing, ResourceLocation variant, int w, int h, BlockState wall) {
        Direction side = facing.getCounterClockWise();
        for (int k = -((w - 1) / 2); k <= w / 2; k++)
            for (int v = -((h - 1) / 2); v <= h / 2; v++) {
                int cx = x + side.getStepX() * k, cz = z + side.getStepZ() * k, cy = y + v;
                set(cx - facing.getStepX(), cy, cz - facing.getStepZ(), wall);
                set(cx, cy, cz, Blocks.AIR.defaultBlockState());
            }
        painting(x, y, z, facing, variant);
    }

    /** An item frame on the face of the block behind (x, y, z), facing {@code facing}, holding {@code item}. */
    public void itemFrame(int x, int y, int z, Direction facing, net.minecraft.world.item.ItemStack item) {
        BlockPos p = world(x, y, z);
        if (!in(p)) return;
        var frame = new net.minecraft.world.entity.decoration.ItemFrame(level.getLevel(), p, rotation.rotate(facing));
        frame.setItem(item, false);
        level.addFreshEntity(frame);
    }

    /** A lectern facing {@code facing} (local) holding {@code book}. */
    public void lectern(int x, int y, int z, Direction facing, net.minecraft.world.item.ItemStack book) {
        BlockPos p = world(x, y, z);
        if (!in(p)) return;
        level.setBlock(p, Blocks.LECTERN.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LecternBlock.FACING, rotation.rotate(facing))
                .setValue(net.minecraft.world.level.block.LecternBlock.HAS_BOOK, true), FLAGS);
        if (level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern)
            lectern.setBook(book);
    }

    /** A written book with the given title, author and pages (plain text, one string per page). */
    public static net.minecraft.world.item.ItemStack book(String title, String author, String... pages) {
        var stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WRITTEN_BOOK);
        java.util.List<net.minecraft.server.network.Filterable<net.minecraft.network.chat.Component>> list = new java.util.ArrayList<>();
        for (String page : pages) list.add(net.minecraft.server.network.Filterable.passThrough(net.minecraft.network.chat.Component.literal(page)));
        stack.set(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT,
                new net.minecraft.world.item.component.WrittenBookContent(
                        net.minecraft.server.network.Filterable.passThrough(title), author, 0, list, true));
        // Marks it as the story's own: a player who signs a book with the same title doesn't trigger anything.
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putBoolean("allclear_doc", true);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        return stack;
    }

    static ResourceKey<PaintingVariant> painting(ResourceLocation id) {
        return ResourceKey.create(Registries.PAINTING_VARIANT, id);
    }
}
