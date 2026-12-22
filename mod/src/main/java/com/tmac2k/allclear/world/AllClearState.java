package com.tmac2k.allclear.world;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.cinematic.IntroLedger;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * World-wide story state, saved with the world (in the overworld's data folder as
 * {@code allclear_state.dat}). Read it from anywhere with {@link #get(Level)}.
 *
 * <ul>
 *   <li><b>act</b> (1–5): the story act. Set by {@code /allclear act <n>}; FTB Quests will set it
 *       later through the same command.</li>
 *   <li><b>stewardDestroyed</b>: STEWARD's core is gone, so every Facsimile is dark (F7).</li>
 *   <li><b>huntNight</b>: forced hunt night on/off, or follow Enhanced Celestials (R4).</li>
 *   <li><b>intro</b>: who has seen the Act 0 opening cinematic, and whether this world plays it at
 *       all ({@link IntroLedger}).</li>
 * </ul>
 */
public class AllClearState extends SavedData {
    public static final int MIN_ACT = 1, MAX_ACT = 5;
    private static final String NAME = "allclear_state";

    public enum HuntMode { AUTO, ON, OFF }

    private int act = MIN_ACT;
    private int chapter = 0;
    /** Marian's launch readiness, 0-100 (game plan 7.2): how close the colony is to flying home. */
    private int readiness = 0;
    private boolean stewardDestroyed;
    private HuntMode huntMode = HuntMode.AUTO;
    /** E S2: the mission profile (Story, Survivor, Hunted); a world without one is Survivor. And the open toolbox. */
    private String profile = "SURVIVOR";
    private boolean toolbox;
    private String landing = "WAKE";   // E S8: where this world picked up the story
    private int huntMoons;
    private long lastHuntMoonDay = -1;
    private int nextCrewVariant = 1;
    private final IntroLedger intro = new IntroLedger();
    @Nullable private BlockPos landerSpawn;
    private float landerSpawnYaw;

    public static AllClearState get(Level level) {
        MinecraftServer server = level.getServer();
        if (server == null) {
            throw new IllegalStateException("AllClearState is server-side only");
        }
        return get(server);
    }

    public static AllClearState get(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(AllClearState::new, AllClearState::load), NAME);
    }

    /** The state, read from the overworld itself (for its load event, before the server lists it). */
    public static AllClearState ofOverworld(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(AllClearState::new, AllClearState::load), NAME);
    }

    /** The act, or 1 on the client (where the state isn't available). */
    public static int actOf(Level level) {
        return level.isClientSide ? MIN_ACT : get(level).getAct();
    }

    // ---------------------------------------------------------------- act

    public int getAct() {
        return act;
    }

    public void setAct(int act) {
        this.act = Math.max(MIN_ACT, Math.min(MAX_ACT, act));
        setDirty();
    }

    // ---------------------------------------------------------------- story chapter

    public static final int MIN_CHAPTER = 0, MAX_CHAPTER = 9;

    /** The story chapter the world has reached (0–9, the quest book's spine). Opens mod gates. */
    public int getChapter() {
        return chapter;
    }

    /** Sets the chapter and raises the act to match (never lowers it, so the act command still works). */
    public void setChapter(int chapter) {
        this.chapter = Math.max(MIN_CHAPTER, Math.min(MAX_CHAPTER, chapter));
        int forChapter = actForChapter(this.chapter);
        if (forChapter > act) act = forChapter;
        setDirty();
    }

    public int getReadiness() {
        return readiness;
    }

    public void setReadiness(int readiness) {
        this.readiness = Math.max(0, Math.min(100, readiness));
        setDirty();
    }

    /** World-wide one-offs (each mission objective moves readiness once, however many players finish it). */
    private final java.util.Set<String> once = new java.util.HashSet<>();
    /** D1: bases a STEWARD watcher stands guard over (no night pack comes for them while STEWARD stands). */
    private final java.util.List<Long> watchedBases = new java.util.ArrayList<>();

    public void watch(BlockPos pos) {
        if (!watchedBases.contains(pos.asLong())) watchedBases.add(pos.asLong());
        setDirty();
    }

    public void unwatch(BlockPos pos) {
        if (watchedBases.remove((Long) pos.asLong())) setDirty();
    }

    /** A watched base within {@code r} blocks of {@code pos}, or null. Checked against STEWARD standing by the caller. */
    @Nullable
    public BlockPos watchedNear(BlockPos pos, double r) {
        for (long l : watchedBases) {
            BlockPos b = BlockPos.of(l);
            if (b.distSqr(pos) <= r * r) return b;
        }
        return null;
    }


    /** Forgets a one-off (tests). */
    public void forgetOnce(String key) {
        if (once.remove(key)) setDirty();
    }

    /** True if {@code key} has been recorded for this world. */
    public boolean has(String key) {
        return once.contains(key);
    }

    /** Every recorded one-off starting with {@code prefix}. */
    public java.util.List<String> keysStarting(String prefix) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String k : once) if (k.startsWith(prefix)) out.add(k);
        return out;
    }

    /** True the first time {@code key} is passed for this world. */
    public boolean firstTime(String key) {
        boolean first = once.add(key);
        if (first) setDirty();
        return first;
    }

    /** Chapters 0–1 are act 1, 2–4 act 2, 5–6 act 3, 7 act 4, 8–9 act 5. */
    public static int actForChapter(int chapter) {
        if (chapter <= 1) return 1;
        if (chapter <= 4) return 2;
        if (chapter <= 6) return 3;
        if (chapter == 7) return 4;
        return 5;
    }

    // ---------------------------------------------------------------- STEWARD

    public boolean isStewardDestroyed() {
        return stewardDestroyed;
    }

    public void setStewardDestroyed(boolean destroyed) {
        this.stewardDestroyed = destroyed;
        setDirty();
    }

    // ---------------------------------------------------------------- hunt night

    public String getProfile() { return profile; }
    public void setProfile(String p) { profile = p; setDirty(); }
    public boolean isToolbox() { return toolbox; }
    public String getLanding() { return landing; }
    public void setLanding(String l) { landing = l; setDirty(); }
    public void setToolbox(boolean on) { toolbox = on; setDirty(); }
    /** E S2: blood moons seen, counted once a night (Story counts every other one). */
    public int huntMoonSeen(long day) {
        if (day != lastHuntMoonDay) { lastHuntMoonDay = day; huntMoons++; setDirty(); }
        return huntMoons;
    }

    public HuntMode getHuntMode() {
        return huntMode;
    }

    public void setHuntMode(HuntMode mode) {
        this.huntMode = mode;
        setDirty();
    }

    // ---------------------------------------------------------------- the Custodian

    @Nullable private UUID custodian;

    /** The bunker guard now standing (Keystone.guard), or null before one has woken. */
    @Nullable
    public UUID getCustodian() {
        return custodian;
    }

    public void setCustodian(@Nullable UUID id) {
        if (java.util.Objects.equals(custodian, id)) return;
        custodian = id;
        setDirty();
    }

    // ---------------------------------------------------------------- crew

    /** Crew variants 1–5 in turn, so placing pods one after another gives all five faces. */
    public int takeNextCrewVariant() {
        int v = nextCrewVariant;
        nextCrewVariant = v % 5 + 1;
        setDirty();
        return v;
    }

    // ---------------------------------------------------------------- story site anchors

    /** Where the story set pieces go (Anchors), saved once found so a reload doesn't search again (fixes plan 4.2). */
    private final java.util.Map<String, Long> anchors = new java.util.LinkedHashMap<>();
    private long anchorSeed;

    /** The saved anchors for this seed (chunk positions by name), or an empty map if none are saved. */
    public java.util.Map<String, net.minecraft.world.level.ChunkPos> getAnchors(long seed) {
        java.util.Map<String, net.minecraft.world.level.ChunkPos> out = new java.util.LinkedHashMap<>();
        if (seed == anchorSeed) anchors.forEach((k, v) -> out.put(k, new net.minecraft.world.level.ChunkPos(v)));
        return out;
    }

    public void setAnchors(long seed, java.util.Map<String, net.minecraft.world.level.ChunkPos> found) {
        anchors.clear();
        found.forEach((k, v) -> anchors.put(k, v.toLong()));
        anchorSeed = seed;
        setDirty();
    }

    // ---------------------------------------------------------------- lander spawn

    /** Where new players wake, inside the crash-site lander, or null (an older world, or no crash site). */
    @Nullable
    public BlockPos getLanderSpawn() {
        return landerSpawn;
    }

    public float getLanderSpawnYaw() {
        return landerSpawnYaw;
    }

    public void setLanderSpawn(@Nullable BlockPos pos, float yaw) {
        this.landerSpawn = pos == null ? null : pos.immutable();
        this.landerSpawnYaw = yaw;
        setDirty();
    }

    // ---------------------------------------------------------------- Act 0 opening

    /** Read-only use; change it through the methods below so the save is marked dirty. */
    public IntroLedger intro() {
        return intro;
    }

    /** Changes the intro ledger and marks the state for saving. */
    public void editIntro(java.util.function.Consumer<IntroLedger> edit) {
        edit.accept(intro);
        setDirty();
    }

    // ---------------------------------------------------------------- saving

    /** Reads a save (public so GameTests can check old save formats load as intended). */
    public static AllClearState load(CompoundTag tag, HolderLookup.Provider registries) {
        AllClearState state = new AllClearState();
        state.act = Math.max(MIN_ACT, Math.min(MAX_ACT, tag.getInt("Act")));
        state.chapter = Math.max(MIN_CHAPTER, Math.min(MAX_CHAPTER, tag.getInt("Chapter")));
        state.readiness = Math.max(0, Math.min(100, tag.getInt("Readiness")));
        for (var t : tag.getList("Once", net.minecraft.nbt.Tag.TAG_STRING)) state.once.add(t.getAsString());
        state.stewardDestroyed = tag.getBoolean("StewardDestroyed");
        for (long l : tag.getLongArray("WatchedBases")) state.watchedBases.add(l);
        try {
            state.huntMode = HuntMode.valueOf(tag.getString("HuntMode"));
        } catch (IllegalArgumentException e) {
            state.huntMode = HuntMode.AUTO;
        }
        if (tag.contains("Profile")) state.profile = tag.getString("Profile");
        state.toolbox = tag.getBoolean("Toolbox");
        if (tag.hasUUID("Custodian")) state.custodian = tag.getUUID("Custodian");
        if (tag.contains("Landing")) state.landing = tag.getString("Landing");
        state.huntMoons = tag.getInt("HuntMoons");
        state.lastHuntMoonDay = tag.contains("LastHuntMoonDay") ? tag.getLong("LastHuntMoonDay") : -1;
        if (tag.contains("NextCrewVariant")) state.nextCrewVariant = tag.getInt("NextCrewVariant");
        NbtUtils.readBlockPos(tag, "LanderSpawn").ifPresent(p -> state.landerSpawn = p);
        state.landerSpawnYaw = tag.getFloat("LanderSpawnYaw");
        CompoundTag anchorTag = tag.getCompound("Anchors");
        state.anchorSeed = anchorTag.getLong("Seed");
        for (String key : anchorTag.getAllKeys()) if (!key.equals("Seed")) state.anchors.put(key, anchorTag.getLong(key));
        // Saves from before Act 0 have no Intro tag: not eligible, so no surprise cinematic.
        CompoundTag introTag = tag.getCompound("Intro");
        state.intro.setWorldEligible(introTag.getBoolean("WorldEligible"));
        CompoundTag players = introTag.getCompound("Players");
        for (String key : players.getAllKeys()) {
            try {
                CompoundTag p = players.getCompound(key);
                IntroLedger.Record r = new IntroLedger.Record();
                try {
                    r.status = IntroLedger.Status.valueOf(p.getString("Status"));
                } catch (IllegalArgumentException e) {
                    r.status = IntroLedger.Status.NOT_STARTED;
                }
                r.completionVersion = p.getInt("CompletionVersion");
                r.lastScene = Math.max(0, Math.min(IntroLedger.MAX_SCENE_INDEX, p.getInt("LastScene")));
                if (p.contains("LastSceneId")) {
                    String sid = p.getString("LastSceneId");
                    r.lastSceneId = IntroLedger.validSceneId(sid) ? sid : "";
                } else if (r.status == IntroLedger.Status.IN_PROGRESS) {
                    // older builds saved only the position in the 13-scene cut; the revised cut inserts scenes
                    // before it, so resume by that scene's id instead. Completed records are untouched.
                    r.lastSceneId = IntroLedger.legacySceneId(r.lastScene);
                }
                r.skipped = p.getBoolean("Skipped");
                r.failed = p.getBoolean("Failed");
                r.starts = p.getInt("Starts");
                state.intro.put(UUID.fromString(key), r);
            } catch (IllegalArgumentException e) {
                AllClear.LOGGER.warn("Skipping bad intro entry {}", key);
            }
        }
        return state;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Act", act);
        tag.putInt("Chapter", chapter);
        tag.putInt("Readiness", readiness);
        var onceList = new net.minecraft.nbt.ListTag();
        once.forEach(k -> onceList.add(net.minecraft.nbt.StringTag.valueOf(k)));
        tag.put("Once", onceList);
        tag.putBoolean("StewardDestroyed", stewardDestroyed);
        tag.putLongArray("WatchedBases", watchedBases.stream().mapToLong(Long::longValue).toArray());
        tag.putString("HuntMode", huntMode.name());
        tag.putString("Profile", profile);
        tag.putBoolean("Toolbox", toolbox);
        if (custodian != null) tag.putUUID("Custodian", custodian);
        tag.putString("Landing", landing);
        tag.putInt("HuntMoons", huntMoons);
        tag.putLong("LastHuntMoonDay", lastHuntMoonDay);
        tag.putInt("NextCrewVariant", nextCrewVariant);
        if (landerSpawn != null) {
            tag.put("LanderSpawn", NbtUtils.writeBlockPos(landerSpawn));
            tag.putFloat("LanderSpawnYaw", landerSpawnYaw);
        }
        if (!anchors.isEmpty()) {
            CompoundTag anchorTag = new CompoundTag();
            anchorTag.putLong("Seed", anchorSeed);
            anchors.forEach(anchorTag::putLong);
            tag.put("Anchors", anchorTag);
        }
        CompoundTag introTag = new CompoundTag();
        introTag.putBoolean("WorldEligible", intro.isWorldEligible());
        CompoundTag players = new CompoundTag();
        intro.records().forEach((id, r) -> {
            CompoundTag p = new CompoundTag();
            p.putString("Status", r.status.name());
            p.putInt("CompletionVersion", r.completionVersion);
            p.putInt("LastScene", r.lastScene);
            p.putString("LastSceneId", r.lastSceneId);
            p.putBoolean("Skipped", r.skipped);
            p.putBoolean("Failed", r.failed);
            p.putInt("Starts", r.starts);
            players.put(id.toString(), p);
        });
        introTag.put("Players", players);
        tag.put("Intro", introTag);
        return tag;
    }
}
