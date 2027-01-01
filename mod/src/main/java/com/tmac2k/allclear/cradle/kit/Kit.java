package com.tmac2k.allclear.cradle.kit;

import com.tmac2k.allclear.cradle.CradleControls;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * The hand every part of CRADLE-01 is drawn with. Stand in the room and look at a wall: {@code u} runs to the right along
 * it, {@code v} up, {@code d} out of it towards you. d = 0 is the first cell inside the room, d = -1 the wall's own skin.
 * Blocks are written for a wall on the north side: {@code facing=south} looks into the room, {@code axis=x} runs along
 * the wall. The kit turns them, so a part is written once and stands against any wall.
 *
 * <p>{@code "a:b[c=d]|e:f"} takes the first block that exists. One that doesn't is left out and remembered in
 * {@link #MISSING}; a property or value that doesn't exist is remembered in {@link #WRONG}. Both must be empty with the
 * full pack: the kit check sees to it.
 */
public final class Kit {
    public static final Set<String> MISSING = new ConcurrentSkipListSet<>(), WRONG = new ConcurrentSkipListSet<>();
    private static final Map<String, java.util.Optional<BlockState>> STATES = new ConcurrentHashMap<>();

    public final Builder b;
    final int x, y, z;
    /** Which way is out of the wall. */
    public final Direction out;
    private final Rotation turn;
    /** Over 0: drawn as in a mirror, this many blocks wide. */
    private final int flip;

    private Kit(Builder b, int x, int y, int z, Direction out, int flip) {
        this.flip = flip;
        this.b = b;
        this.x = x;
        this.y = y;
        this.z = z;
        this.out = out;
        turn = switch (out) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** A hand at a spot of the design, with {@code out} (local to the design) pointing into the room. */
    public static Kit at(Builder b, int x, int y, int z, Direction out) { return new Kit(b, x, y, z, out, 0); }

    /** The same hand drawing as in a mirror: what was at u stands at wide - 1 - u. For a second one that is not a copy. */
    public Kit mirrored(int wide) { return new Kit(b, x, y, z, out, wide); }

    /** The same hand, moved. */
    public Kit to(int u, int v, int d) {
        BlockPos p = spot(u, v, d);
        return new Kit(b, p.getX(), p.getY(), p.getZ(), out, flip > 0 ? 1 : 0);
    }

    /** The same spot, facing the other way, or left or right as seen from the room. */
    public Kit turned(Rotation r) { return new Kit(b, x, y, z, r.rotate(out), flip > 0 ? 1 : 0); }

    /** Where that is in the design. */
    public BlockPos spot(int u, int v, int d) { return new BlockPos(x, y, z).offset(new BlockPos(flip > 0 ? flip - 1 - u : u, v, d).rotate(turn)); }

    /** A number in [0, n) fixed by the place: the same each time it is drawn. */
    public int roll(int u, int v, int d, int salt, int n) {
        BlockPos p = spot(u, v, d);
        return (int) (b.noise(p.getX(), p.getY(), p.getZ(), salt) * n);
    }

    // ---------------------------------------------------------------- blocks

    /** The state a spec names, or null if there is no such block here. */
    @Nullable
    public static BlockState state(String spec) {
        return STATES.computeIfAbsent(spec, Kit::read).orElse(null);
    }

    private static java.util.Optional<BlockState> read(String spec) {
        for (String one : spec.split("\\|")) {
            int i = one.indexOf('[');
            String id = i < 0 ? one : one.substring(0, i), props = i < 0 ? null : one.substring(i + 1, one.length() - 1);
            BlockState s = Builder.foreign(id, props);
            if (s == null) {
                MISSING.add(id);
                continue;
            }
            if (props != null) for (String kv : props.split(",")) {
                var p = s.getBlock().getStateDefinition().getProperty(kv.substring(0, kv.indexOf('=')));
                if (p == null || p.getValue(kv.substring(kv.indexOf('=') + 1)).isEmpty()) WRONG.add(id + " " + kv);
            }
            return java.util.Optional.of(s);
        }
        return java.util.Optional.empty();
    }

    public Kit set(int u, int v, int d, String spec) {
        BlockState s = state(spec);
        if (s != null) set(u, v, d, s);
        return this;
    }

    /** A state written for a north wall. */
    public Kit set(int u, int v, int d, BlockState s) {
        BlockPos p = spot(u, v, d);
        if (!b.columnInChunk(p.getX(), p.getZ())) return this;
        BlockPos w = b.world(p.getX(), p.getY(), p.getZ());
        s = hand(s);
        BlockState plain = s.rotate(b.level(), w, turn), aimed = aimed(s, w);
        // A case that something else is drawn over leaves nothing on the floor.
        if (here(u, v, d) && b.level().getBlockEntity(world(u, v, d)) instanceof com.tmac2k.allclear.block.LabCaseBlock.Case old) old.clearContent();
        b.set(p.getX(), p.getY(), p.getZ(), plain);
        if (aimed != plain.rotate(b.level(), w, b.rotation())) b.raw(p.getX(), p.getY(), p.getZ(), aimed);
        // A Mekanism machine has its sides and settings from the item it was placed from; without them nothing goes in or out of it.
        if (here(u, v, d) && BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace().equals("mekanism") && b.level().getBlockEntity(world(u, v, d)) instanceof net.minecraft.world.level.block.entity.BlockEntity be)
            be.applyComponentsFromItemStack(new ItemStack(s.getBlock()));
        if (here(u, v, d) && s.getBlock() instanceof com.tmac2k.allclear.block.LabCaseBlock) stock(p, world(u, v, d));
        return this;
    }

    /** What lay about in a lab of forty-eight: a case nobody gives anything else holds three of these, always the same three in the same place. */
    private static final String[] STOCK = {"create:andesite_alloy*6", "create:shaft*8", "create:cogwheel*6", "minecraft:iron_ingot*5", "minecraft:copper_ingot*8", "minecraft:redstone*12", "minecraft:coal*12",
            "minecraft:glass*8", "minecraft:lantern*2", "minecraft:bread*4", "create:iron_sheet*4", "create:copper_sheet*4", "minecraft:string*5", "minecraft:paper*6", "minecraft:lapis_lazuli*6", "create:belt_connector*2", "minecraft:dried_kelp*8", "create:fluid_pipe*6"};

    private void stock(BlockPos p, BlockPos w) {
        if (!(b.level().getBlockEntity(w) instanceof Container c) || !c.isEmpty()) return;
        int n = Math.floorMod(p.getX() * 31 + p.getY() * 17 + p.getZ() * 7, STOCK.length);
        for (int i = 0; i < 3; i++) c.setItem(new int[]{1, 3, 7}[i], item(STOCK[(n + i * 5) % STOCK.length]));
    }

    /** The state as it stands in the world, turned with this wall and the whole site. Some mods' blocks don't turn by themselves: those are turned here. */
    private BlockState aimed(BlockState s, BlockPos w) {
        BlockState r = s.rotate(b.level(), w, turn).rotate(b.level(), w, b.rotation());
        Rotation all = turn.getRotated(b.rotation());
        boolean quarter = all == Rotation.CLOCKWISE_90 || all == Rotation.COUNTERCLOCKWISE_90;
        BooleanProperty x = null, z = null;
        for (var p : s.getProperties()) {
            if (p instanceof DirectionProperty f) {
                Direction want = all.rotate(s.getValue(f));
                if (r.getValue(f) == s.getValue(f) && f.getPossibleValues().contains(want)) r = r.setValue(f, want);
            } else if (p == BlockStateProperties.AXIS || p == BlockStateProperties.HORIZONTAL_AXIS) {
                @SuppressWarnings("unchecked") var a = (net.minecraft.world.level.block.state.properties.EnumProperty<Direction.Axis>) p;
                if (quarter && s.getValue(a) != Direction.Axis.Y && r.getValue(a) == s.getValue(a)) r = r.setValue(a, s.getValue(a) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
            } else if (p instanceof BooleanProperty q) {
                if (q.getName().equals("x")) x = q;
                if (q.getName().equals("z")) z = q;
            }
        }
        if (x != null && z != null) r = r.setValue(x, s.getValue(quarter ? z : x)).setValue(z, s.getValue(quarter ? x : z));
        return r;
    }

    /** The state as this hand has it: mirrored if it draws in a mirror. */
    private BlockState hand(BlockState s) {
        if (flip == 0) return s;
        BlockState was = s;
        s = s.mirror(net.minecraft.world.level.block.Mirror.FRONT_BACK);
        // Some mods' blocks don't know mirrors: turn those that look left or right by hand.
        if (s == was) for (var p : s.getProperties()) if (p instanceof DirectionProperty f && s.getValue(f).getAxis() == Direction.Axis.X)
            s = s.setValue(f, s.getValue(f).getOpposite());
        var d = s.getBlock().getStateDefinition();
        if (d.getProperty("left_arm") instanceof BooleanProperty l
                && d.getProperty("right_arm") instanceof BooleanProperty r) {
            boolean left = s.getValue(l);
            s = s.setValue(l, s.getValue(r)).setValue(r, left);
        }
        return s;
    }

    public Kit fill(int u0, int v0, int d0, int u1, int v1, int d1, String spec) {
        BlockState s = state(spec);
        if (s != null) for (int u = Math.min(u0, u1); u <= Math.max(u0, u1); u++) for (int d = Math.min(d0, d1); d <= Math.max(d0, d1); d++) {
            BlockPos p = spot(u, 0, d);
            if (b.columnInChunk(p.getX(), p.getZ())) for (int v = Math.min(v0, v1); v <= Math.max(v0, v1); v++) set(u, v, d, s);
        }
        return this;
    }

    public Kit air(int u0, int v0, int d0, int u1, int v1, int d1) { return fill(u0, v0, d0, u1, v1, d1, "minecraft:air"); }

    // ---------------------------------------------------------------- insides

    private BlockPos world(int u, int v, int d) {
        BlockPos p = spot(u, v, d);
        return b.world(p.getX(), p.getY(), p.getZ());
    }

    private boolean here(int u, int v, int d) {
        BlockPos p = spot(u, v, d);
        return b.inChunk(p.getX(), p.getY(), p.getZ());
    }

    /** An item by id, {@code "id*3"} for three of them; empty if there is none. */
    public static ItemStack item(String spec) {
        for (int bar; (bar = spec.indexOf('|')) >= 0; spec = spec.substring(bar + 1)) {
            int s = spec.indexOf('*');
            if (BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(spec.substring(0, s >= 0 && s < bar ? s : bar)))) spec = spec.substring(0, bar) + "";
            if (spec.indexOf('|') < 0) break;
        }
        if (spec.isEmpty()) return ItemStack.EMPTY;
        int star = spec.indexOf('*');
        String id = star < 0 ? spec : spec.substring(0, star);
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(null);
        if (item == null) MISSING.add("item " + id);
        return item == null ? ItemStack.EMPTY : new ItemStack(item, star < 0 ? 1 : Integer.parseInt(spec.substring(star + 1)));
    }

    /** Puts things in the shelf, jar, chest or drawer at that spot, a slot each. */
    public Kit put(int u, int v, int d, String... items) {
        if (!here(u, v, d)) return this;
        BlockPos p = world(u, v, d);
        var be = b.level().getBlockEntity(p);
        if (be instanceof Container c) {
            if (be instanceof com.tmac2k.allclear.block.LabCaseBlock.Case) c.clearContent();
            for (int i = 0; i < items.length && i < c.getContainerSize(); i++) c.setItem(i, item(items[i]));
            be.setChanged();
        } else if (be != null) {
            var h = b.level().getLevel().getCapability(Capabilities.ItemHandler.BLOCK, p, be.getBlockState(), be, null);
            if (h != null) for (int i = 0; i < items.length && i < h.getSlots(); i++) h.insertItem(i, item(items[i]), false);
        }
        return this;
    }

    /** Edits a block entity's saved data: another mod's machine, a filter, a tank. */
    public Kit data(int u, int v, int d, java.util.function.Consumer<CompoundTag> edit) {
        BlockPos p = spot(u, v, d);
        b.data(p.getX(), p.getY(), p.getZ(), edit);
        return this;
    }

    /** Writes on the sign at that spot: up to four lines split by {@code /}, 15 characters each. */
    public Kit write(int u, int v, int d, String text, DyeColor ink, boolean glow) {
        String[] lines = text.split("/", -1);
        for (String l : lines) if (l.length() > 15) WRONG.add("sign too long: " + l);
        if (lines.length > 4) WRONG.add("sign has too many lines: " + text);
        if (!here(u, v, d) || !(b.level().getBlockEntity(world(u, v, d)) instanceof SignBlockEntity sign)) return this;
        SignText t = new SignText().setColor(ink).setHasGlowingText(glow);
        int from = lines.length <= 2 ? 1 : 0;                    // one or two lines sit in the middle
        for (int i = 0; i < lines.length && i < 4; i++) t = t.setMessage(from + i, Component.literal(lines[i]));
        sign.setText(t, true);
        sign.setWaxed(true);                                     // a stray click must not open an editor
        return this;
    }

    // ---------------------------------------------------------------- things that aren't blocks

    /**
     * An item lying or hanging there, on nothing you can see: a frame that is invisible and fixed. {@code side} is the
     * way it faces: up on a table, south (out) on a wall. {@code spin} is eighths of a turn.
     */
    public Kit lay(int u, int v, int d, Direction side, String item, int spin) {
        if (!here(u, v, d)) return this;
        ItemStack stack = item(item);
        if (stack.isEmpty()) return this;
        Direction way = side.getAxis() == Direction.Axis.Y ? side : b.face(turn.rotate(side));
        ItemFrame f = new ItemFrame(b.level().getLevel(), world(u, v, d), way);
        var tag = new CompoundTag();
        f.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Fixed", true);
        f.readAdditionalSaveData(tag);
        f.setItem(stack, false);
        f.setRotation(spin);
        b.level().addFreshEntity(f);
        return this;
    }

    public Kit lay(int u, int v, int d, String item, int spin) { return lay(u, v, d, Direction.UP, item, spin); }

    public Kit hang(int u, int v, int d, String item, int spin) { return lay(u, v, d, Direction.SOUTH, item, spin); }

    /** A coat on a hook: a dyed tunic with nobody in it. {@code v} is the hook's height; it hangs below. */
    public Kit coat(int u, int v, int d, int rgb) { return worn(u, v - 1, d, 0.15, rgb, "minecraft:leather_chestplate"); }

    /** Clothes hanging against the wall with nobody in them. {@code drop} moves them down a little. */
    public Kit worn(int u, int v, int d, double drop, int rgb, String... clothes) {
        if (!here(u, v, d)) return this;
        BlockPos p = world(u, v, d);
        Direction way = b.face(out);
        ArmorStand s = new ArmorStand(b.level().getLevel(), p.getX() + 0.5 - way.getStepX() * 0.38, p.getY() - 0.35 - drop, p.getZ() + 0.5 - way.getStepZ() * 0.38);
        var tag = new CompoundTag();
        s.addAdditionalSaveData(tag);
        tag.putBoolean("Invisible", true);
        tag.putBoolean("Marker", true);
        tag.putBoolean("NoBasePlate", true);
        tag.putInt("DisabledSlots", 0x3F3F3F);
        s.readAdditionalSaveData(tag);
        s.setNoGravity(true);
        s.setInvulnerable(true);
        s.moveTo(s.getX(), s.getY(), s.getZ(), way.toYRot(), 0);
        s.setYBodyRot(way.toYRot());
        for (String c : clothes) {
            ItemStack i = item(c);
            if (i.isEmpty()) continue;
            if (rgb >= 0) i.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb, false));
            EquipmentSlot slot = s.getEquipmentSlotForItem(i);
            s.setItemSlot(slot, i);
        }
        b.level().addFreshEntity(s);
        return this;
    }

    /** A lectern with a note or book in it. */
    public Kit lectern(int u, int v, int d, Direction facing, ItemStack book) {
        BlockPos p = spot(u, v, d);
        b.lectern(p.getX(), p.getY(), p.getZ(), turn.rotate(facing), book);
        return this;
    }

    // ---------------------------------------------------------------- switches

    /** The block already standing there works the switch {@code id} (see {@link CradleControls}). */
    public Kit works(int u, int v, int d, String id, CradleControls.How how) {
        if (here(u, v, d)) CradleControls.bind(b.level().getLevel(), world(u, v, d), id, how);
        return this;
    }

    /** That spot shows {@code off} or {@code on} as the switch {@code id} stands. */
    public Kit shows(int u, int v, int d, String id, String off, String on) {
        BlockState a = state(off), z = state(on);
        if (a == null || z == null || !here(u, v, d)) return this;
        a = hand(a);
        z = hand(z);
        BlockPos p = world(u, v, d);
        var level = b.level();
        CradleControls.show(level.getLevel(), p, id, aimed(a, p), aimed(z, p));
        return this;
    }

    static final BlockState AIR = Blocks.AIR.defaultBlockState();
    static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
}
