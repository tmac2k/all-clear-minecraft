package com.tmac2k.allclear.port;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * Lifeboat Field's saved state, one per world (in the overworld's data folder as {@code allclear_port.dat}):
 * where the port stands, what state each of its chunks was last drawn in, which stand each lander was
 * given, the colony's open requests and the ledger.
 */
public class PortData extends SavedData {
    private static final String NAME = "allclear_port";

    /** One lot the colony has asked for. {@code by} is what each player has delivered toward it. */
    public static final class Request {
        public int id;
        public String key;
        public int need, have, batch;
        public final Map<UUID, Integer> by = new HashMap<>();
    }

    public record Reservation(UUID lander, long time) {}

    @Nullable private ResourceKey<Level> dimension;
    @Nullable private BlockPos origin;
    private boolean built;
    private final Map<Long, Integer> applied = new HashMap<>();
    /** Chunks tidied once after the world generator drew them (features of neighbouring chunks spill onto the apron). */
    private final java.util.Set<Long> tidied = new java.util.HashSet<>();
    private final Map<Integer, Reservation> reservations = new HashMap<>();
    private final List<Request> requests = new ArrayList<>();
    private final Map<UUID, List<String>> owed = new HashMap<>();
    /** Who delivered toward a request completed in the current ledger stage. */
    private final List<UUID> stageContributors = new ArrayList<>();
    /** Requests each player has completed, per batch: "batch:uuid" -> count. */
    private final Map<String, Integer> batchDone = new HashMap<>();
    private int ledger, nextId = 1, batch, poolAt;
    private long nextRequests = -1;
    /** The ledger stage shown on the ground: frozen when the colony launches. */
    private int shownStage;

    public static PortData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(PortData::new, PortData::load), NAME);
    }

    // ---------------------------------------------------------------- the site

    @Nullable
    public ResourceKey<Level> dimension() {
        return dimension;
    }

    @Nullable
    public BlockPos origin() {
        return origin;
    }

    public boolean hasSite() {
        return dimension != null && origin != null;
    }

    /** True when {@code level} is the port's dimension. */
    public boolean isHere(Level level) {
        return hasSite() && level.dimension().equals(dimension);
    }

    public void setSite(ResourceKey<Level> dimension, BlockPos origin) {
        this.dimension = dimension;
        this.origin = origin.immutable();
        tidied.clear();
        applied.clear();
        reservations.clear();
        built = false;
        setDirty();
    }

    /** Forgets the site and everything saved about it (tests). */
    public void clearSite() {
        dimension = null;
        origin = null;
        built = false;
        tidied.clear();
        applied.clear();
        reservations.clear();
        requests.clear();
        owed.clear();
        stageContributors.clear();
        batchDone.clear();
        ledger = 0;
        nextId = 1;
        batch = 0;
        poolAt = 0;
        nextRequests = -1;
        shownStage = 0;
        setDirty();
    }

    public boolean built() {
        return built;
    }

    public void setBuilt(boolean built) {
        this.built = built;
        setDirty();
    }

    /** The state number a chunk was last drawn in (0, the default the world generator draws, if never redrawn). */
    public int applied(long chunk) {
        return applied.getOrDefault(chunk, 0);
    }

    public boolean tidied(long chunk) {
        return tidied.contains(chunk);
    }

    public void setTidied(long chunk) {
        if (tidied.add(chunk)) setDirty();
    }

    public void setApplied(long chunk, int number) {
        if (number == 0) applied.remove(chunk);
        else applied.put(chunk, number);
        setDirty();
    }

    // ---------------------------------------------------------------- stands

    public Map<Integer, Reservation> reservations() {
        return reservations;
    }

    public void reserve(int stand, UUID lander, long time) {
        reservations.put(stand, new Reservation(lander, time));
        setDirty();
    }

    public void release(int stand) {
        if (reservations.remove(stand) != null) setDirty();
    }

    // ---------------------------------------------------------------- requests and the ledger

    public List<Request> requests() {
        return requests;
    }

    public Request addRequest(String key, int need) {
        Request r = new Request();
        r.id = nextId++;
        r.key = key;
        r.need = need;
        r.batch = batch;
        requests.add(r);
        setDirty();
        return r;
    }

    public int batch() {
        return batch;
    }

    public void nextBatch() {
        batch++;
        setDirty();
    }

    /** The next position in the request pool, moving on by one each call. */
    public int takePoolIndex() {
        setDirty();
        return poolAt++;
    }

    public long nextRequests() {
        return nextRequests;
    }

    public void setNextRequests(long time) {
        nextRequests = time;
        setDirty();
    }

    public int ledger() {
        return ledger;
    }

    public void addLedger() {
        ledger++;
        setDirty();
    }

    public void setLedger(int ledger) {
        this.ledger = Math.max(0, ledger);
        setDirty();
    }

    public int shownStage() {
        return shownStage;
    }

    public void setShownStage(int stage) {
        if (stage != shownStage) {
            shownStage = stage;
            setDirty();
        }
    }

    public List<UUID> stageContributors() {
        return stageContributors;
    }

    public int batchDone(int batch, UUID player) {
        return batchDone.getOrDefault(batch + ":" + player, 0);
    }

    public void addBatchDone(int batch, UUID player) {
        batchDone.merge(batch + ":" + player, 1, Integer::sum);
        setDirty();
    }

    /** Pay waiting for a player who was offline: "item_id count" lines. */
    public List<String> owed(UUID player) {
        return owed.computeIfAbsent(player, k -> new ArrayList<>());
    }

    public boolean hasOwed(UUID player) {
        List<String> l = owed.get(player);
        return l != null && !l.isEmpty();
    }

    public void changed() {
        setDirty();
    }

    // ---------------------------------------------------------------- saving

    public static PortData load(CompoundTag tag, HolderLookup.Provider registries) {
        PortData d = new PortData();
        if (tag.contains("Dimension")) {
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("Dimension"));
            if (id != null) d.dimension = ResourceKey.create(Registries.DIMENSION, id);
        }
        NbtUtils.readBlockPos(tag, "Origin").ifPresent(p -> d.origin = p);
        d.built = tag.getBoolean("Built");
        for (long k : tag.getLongArray("Tidied")) d.tidied.add(k);
        CompoundTag applied = tag.getCompound("Applied");
        for (String k : applied.getAllKeys()) {
            try {
                d.applied.put(Long.parseLong(k), applied.getInt(k));
            } catch (NumberFormatException ignored) {
            }
        }
        for (Tag t : tag.getList("Reservations", Tag.TAG_COMPOUND)) {
            CompoundTag r = (CompoundTag) t;
            d.reservations.put(r.getInt("Stand"), new Reservation(r.getUUID("Lander"), r.getLong("Time")));
        }
        for (Tag t : tag.getList("Requests", Tag.TAG_COMPOUND)) {
            CompoundTag r = (CompoundTag) t;
            Request q = new Request();
            q.id = r.getInt("Id");
            q.key = r.getString("Key");
            q.need = r.getInt("Need");
            q.have = r.getInt("Have");
            q.batch = r.getInt("Batch");
            CompoundTag by = r.getCompound("By");
            for (String k : by.getAllKeys()) {
                try {
                    q.by.put(UUID.fromString(k), by.getInt(k));
                } catch (IllegalArgumentException ignored) {
                }
            }
            d.requests.add(q);
        }
        CompoundTag owed = tag.getCompound("Owed");
        for (String k : owed.getAllKeys()) {
            try {
                List<String> lines = new ArrayList<>();
                for (Tag t : owed.getList(k, Tag.TAG_STRING)) lines.add(t.getAsString());
                d.owed.put(UUID.fromString(k), lines);
            } catch (IllegalArgumentException ignored) {
            }
        }
        for (Tag t : tag.getList("StageContributors", Tag.TAG_STRING)) {
            try {
                d.stageContributors.add(UUID.fromString(t.getAsString()));
            } catch (IllegalArgumentException ignored) {
            }
        }
        CompoundTag done = tag.getCompound("BatchDone");
        for (String k : done.getAllKeys()) d.batchDone.put(k, done.getInt(k));
        d.ledger = tag.getInt("Ledger");
        d.nextId = Math.max(1, tag.getInt("NextId"));
        d.batch = tag.getInt("Batch");
        d.poolAt = tag.getInt("PoolAt");
        d.nextRequests = tag.contains("NextRequests") ? tag.getLong("NextRequests") : -1;
        d.shownStage = tag.getInt("ShownStage");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (dimension != null) tag.putString("Dimension", dimension.location().toString());
        if (origin != null) tag.put("Origin", NbtUtils.writeBlockPos(origin));
        tag.putBoolean("Built", built);
        tag.putLongArray("Tidied", tidied.stream().mapToLong(Long::longValue).toArray());
        CompoundTag appliedTag = new CompoundTag();
        applied.forEach((k, v) -> appliedTag.putInt(Long.toString(k), v));
        tag.put("Applied", appliedTag);
        ListTag res = new ListTag();
        reservations.forEach((stand, r) -> {
            CompoundTag t = new CompoundTag();
            t.putInt("Stand", stand);
            t.putUUID("Lander", r.lander());
            t.putLong("Time", r.time());
            res.add(t);
        });
        tag.put("Reservations", res);
        ListTag reqs = new ListTag();
        for (Request q : requests) {
            CompoundTag t = new CompoundTag();
            t.putInt("Id", q.id);
            t.putString("Key", q.key);
            t.putInt("Need", q.need);
            t.putInt("Have", q.have);
            t.putInt("Batch", q.batch);
            CompoundTag by = new CompoundTag();
            q.by.forEach((k, v) -> by.putInt(k.toString(), v));
            t.put("By", by);
            reqs.add(t);
        }
        tag.put("Requests", reqs);
        CompoundTag owedTag = new CompoundTag();
        owed.forEach((k, lines) -> {
            if (lines.isEmpty()) return;
            ListTag l = new ListTag();
            lines.forEach(s -> l.add(net.minecraft.nbt.StringTag.valueOf(s)));
            owedTag.put(k.toString(), l);
        });
        tag.put("Owed", owedTag);
        ListTag contributors = new ListTag();
        stageContributors.forEach(u -> contributors.add(net.minecraft.nbt.StringTag.valueOf(u.toString())));
        tag.put("StageContributors", contributors);
        CompoundTag done = new CompoundTag();
        batchDone.forEach(done::putInt);
        tag.put("BatchDone", done);
        tag.putInt("Ledger", ledger);
        tag.putInt("NextId", nextId);
        tag.putInt("Batch", batch);
        tag.putInt("PoolAt", poolAt);
        tag.putLong("NextRequests", nextRequests);
        tag.putInt("ShownStage", shownStage);
        return tag;
    }
}
