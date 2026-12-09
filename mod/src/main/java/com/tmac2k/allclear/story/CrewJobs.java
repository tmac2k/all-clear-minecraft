package com.tmac2k.allclear.story;

import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.registry.KeystoneParts;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.world.AllClearState;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * C3: crew specialist jobs at the base. A freed crew member settled near a machine of their trade does one real job a
 * day from a chest beside them, speeding up one Keystone part's slowest step without skipping the mod:
 * Castillo draws polonium by a fission reactor, Haddad finishes precision mechanisms by a press, Voss tunes the Uplink
 * by your relay (the Quantum Computer still formed), Mori grows nitro crystals by an energizing orb, and Adeyemi strips
 * desh from the Pilgrim's heat shield. Crew-made parts are not STEWARD-made: no bribe, no cost.
 *
 * <p>Entity data: {@code JobDay} (the last day worked), {@code JobLast} (the day of the last output), {@code JobDone}.
 */
public final class CrewJobs {
    private CrewJobs() {}

    public static final int STATION = 8, CHEST = 6, CASTILLO_EVERY = 3, ADEYEMI_CAP = 3;

    /** Chapter gates: Castillo, Haddad, Mori and Voss from chapter 7, Adeyemi from chapter 8 with ARGUS down. */
    public static boolean open(ServerLevel level, int variant) {
        AllClearState state = AllClearState.get(level);
        if (variant == 1) return state.getChapter() >= 8 && state.has("argus_down");
        return state.getChapter() >= 7;
    }

    /** Every 200 ticks from a settled crew member. */
    public static void tick(CrewEntity crew) {
        if (!(crew.level() instanceof ServerLevel level) || crew.getCrewState() != CrewEntity.State.SETTLED
                || !CrewTalk.present(crew) || crew.isFighting() || crew.getHome() == null) return;
        var data = crew.getPersistentData();
        long day = level.getDayTime() / 24000L;
        if (data.contains("JobDay") && data.getLong("JobDay") >= day) return;
        int n = Math.max(1, Math.min(5, crew.getVariant()));
        if (!open(level, n)) return;
        if (work(level, crew, n, day)) {
            data.putLong("JobDay", day);
            data.putLong("JobLast", day);
            data.putInt("JobDone", data.getInt("JobDone") + 1);
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, crew.getBoundingBox().inflate(32))) {
                Thoughts.say(p, "crew_" + CrewTalk.name(n) + "_job_done", CrewTalk.voice(n));
                Story.award(p, "crew_job_" + CrewTalk.name(n));
            }
        }
    }

    /** The day's job, if the station's there, the inputs are in the chest and the output fits. Public for the tests. */
    public static boolean work(ServerLevel level, CrewEntity crew, int n, long day) {
        BlockPos home = crew.getHome();
        Container chest = chest(level, crew.blockPosition());
        return switch (n) {
            case 3 -> { // Castillo: polonium by a fission reactor, one every three days
                Item out = item("mekanism:pellet_polonium");
                if (out == null || chest == null || !station(level, home, id -> id.getNamespace().equals("mekanismgenerators") && id.getPath().startsWith("fission_reactor"))) yield false;
                var data = crew.getPersistentData();
                if (data.contains("JobLast") && day - data.getLong("JobLast") < CASTILLO_EVERY) yield false;
                TagKey<Item> lead = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:ingots/lead"));
                yield trade(chest, 1, new ItemStack(out), new Need(s -> s.is(lead), 4), new Need(s -> s.is(StoryItems.HEXIUM_SHARD.get()), 1));
            }
            case 5 -> { // Haddad: precision mechanisms finished by hand, never the junk roll
                Item out = item("create:precision_mechanism"), part = item("create:incomplete_precision_mechanism"), sheet = item("create:golden_sheet");
                if (out == null || part == null || sheet == null || chest == null
                        || !station(level, home, id -> id.toString().equals("create:mechanical_press") || id.toString().equals("create:deployer"))) yield false;
                yield trade(chest, 4, new ItemStack(out), new Need(s -> s.is(part), 1), new Need(s -> s.is(sheet), 1));
            }
            case 2 -> { // Voss: tunes the Uplink by your relay; the Quantum Computer must be formed
                if (chest == null || !AllClearState.get(level).has(UplinkTuning.QUANTUM)
                        || !station(level, home, id -> id.equals(BuiltInRegistries.BLOCK.getKey(StoryItems.RELAY.get())))) yield false;
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    ItemStack s = chest.getItem(i);
                    if (s.is(KeystoneParts.MARIAN_UPLINK.get()) && !UplinkTuning.isTuned(s)) {
                        UplinkTuning.tune(s);
                        chest.setChanged();
                        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) Story.award(p, "uplink_tuned_crew");
                        yield true;
                    }
                }
                yield false;
            }
            case 4 -> { // Mori: nitro crystals by an energizing orb (or Oritech's overcharged crystal if only Oritech is near)
                if (chest == null) yield false;
                boolean orb = station(level, home, id -> id.toString().equals("powah:energizing_orb"));
                boolean oritech = !orb && station(level, home, id -> id.getNamespace().equals("oritech"));
                Item out = orb ? item("powah:crystal_nitro") : oritech ? item("oritech:overcharged_crystal") : null;
                if (out == null) yield false;
                yield trade(chest, 2, new ItemStack(out), new Need(s -> s.is(Items.DIAMOND), 1),
                        new Need(s -> s.is(StoryItems.VIGILITE_SHARD.get()), 1), new Need(s -> s.is(Items.REDSTONE_BLOCK), 1));
            }
            case 1 -> { // Adeyemi: a desh tile off the Pilgrim's heat shield, three in the world
                Item out = item("ad_astra:desh_plate");
                AllClearState state = AllClearState.get(level);
                if (out == null || chest == null || deshTaken(state) >= ADEYEMI_CAP) yield false;
                var crash = com.tmac2k.allclear.worldgen.Anchors.block(level.getSeed(), com.tmac2k.allclear.worldgen.Anchors.CRASH_SITE);
                if (crash.isEmpty() || !crash.get().atY(home.getY()).closerThan(home, 32)) yield false;
                if (!fits(chest, new ItemStack(out))) yield false;
                state.firstTime("adeyemi_desh_" + (deshTaken(state) + 1));
                put(chest, new ItemStack(out));
                yield true;
            }
            default -> false;
        };
    }

    public static int deshTaken(AllClearState state) {
        int n = 0;
        while (n < ADEYEMI_CAP && state.has("adeyemi_desh_" + (n + 1))) n++;
        return n;
    }

    public record Need(Predicate<ItemStack> is, int count) {}

    /** Up to {@code max} units: each takes every need once and makes one of {@code out}. Only takes what it can pay for. */
    public static boolean trade(Container chest, int max, ItemStack out, Need... needs) {
        int units = max;
        for (Need need : needs) units = Math.min(units, count(chest, need.is()) / need.count());
        while (units > 0 && !fits(chest, out.copyWithCount(units))) units--;
        if (units <= 0) return false;
        for (Need need : needs) take(chest, need.is(), need.count() * units);
        put(chest, out.copyWithCount(units));
        return true;
    }

    @Nullable
    static Container chest(ServerLevel level, BlockPos at) {
        Container best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-CHEST, -2, -CHEST), at.offset(CHEST, 2, CHEST))) {
            if (level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity
                    || level.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity) {
                double d = p.distSqr(at);
                if (d < bestD) {
                    bestD = d;
                    best = (Container) level.getBlockEntity(p);
                }
            }
        }
        return best;
    }

    static boolean station(ServerLevel level, BlockPos home, Predicate<ResourceLocation> is) {
        for (BlockPos p : BlockPos.betweenClosed(home.offset(-STATION, -3, -STATION), home.offset(STATION, 3, STATION))) {
            var s = level.getBlockState(p);
            if (!s.isAir() && is.test(BuiltInRegistries.BLOCK.getKey(s.getBlock()))) return true;
        }
        return false;
    }

    @Nullable
    static Item item(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).filter(i -> i != Items.AIR).orElse(null);
    }

    static int count(Container c, Predicate<ItemStack> is) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (is.test(c.getItem(i))) n += c.getItem(i).getCount();
        return n;
    }

    static void take(Container c, Predicate<ItemStack> is, int n) {
        for (int i = 0; i < c.getContainerSize() && n > 0; i++) {
            ItemStack s = c.getItem(i);
            if (!is.test(s)) continue;
            int k = Math.min(n, s.getCount());
            s.shrink(k);
            n -= k;
        }
        c.setChanged();
    }

    static boolean fits(Container c, ItemStack out) {
        int room = 0;
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack s = c.getItem(i);
            if (s.isEmpty()) room += out.getMaxStackSize();
            else if (ItemStack.isSameItemSameComponents(s, out)) room += s.getMaxStackSize() - s.getCount();
        }
        return room >= out.getCount();
    }

    static void put(Container c, ItemStack out) {
        ItemStack left = out.copy();
        for (int i = 0; i < c.getContainerSize() && !left.isEmpty(); i++) {
            ItemStack s = c.getItem(i);
            if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, left)) {
                int k = Math.min(left.getCount(), s.getMaxStackSize() - s.getCount());
                s.grow(k);
                left.shrink(k);
            }
        }
        for (int i = 0; i < c.getContainerSize() && !left.isEmpty(); i++) {
            if (c.getItem(i).isEmpty()) {
                c.setItem(i, left.copy());
                left.setCount(0);
            }
        }
        c.setChanged();
    }

    /** The finished part: the crew member whose job went into it says so (from {@link Milestones}). */
    static void onPart(ServerPlayer player, ItemStack stack) {
        int n = stack.is(KeystoneParts.VESPER_SEAL.get()) ? 3 : stack.is(KeystoneParts.MANDATE_SEAL.get()) ? 5
                : stack.is(KeystoneParts.MARIAN_UPLINK.get()) ? 2 : stack.is(KeystoneParts.KEYSTONE_CELL.get()) ? 4
                : stack.is(KeystoneParts.SKY_VANE.get()) ? 1 : 0;
        if (n == 0 || !Story.has(player, "crew_job_" + CrewTalk.name(n)) && !(n == 2 && Story.has(player, "uplink_tuned_crew"))) return;
        Thoughts.say(player, "crew_" + CrewTalk.name(n) + "_part", CrewTalk.voice(n));
    }
}
