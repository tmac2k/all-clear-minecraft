package com.tmac2k.allclear.port;

import com.tmac2k.allclear.block.PortFixtureBlock;
import com.tmac2k.allclear.block.PortScreenBlock;
import com.tmac2k.allclear.block.PortScreenBlock.Feed;
import com.tmac2k.allclear.item.CrewPatchItem;
import com.tmac2k.allclear.registry.ModBlocks;
import com.tmac2k.allclear.registry.ModItems;
import com.tmac2k.allclear.registry.StoryItems;
import com.tmac2k.allclear.story.Endings;
import com.tmac2k.allclear.story.Story;
import com.tmac2k.allclear.story.Thoughts;
import com.tmac2k.allclear.world.AllClearState;
import com.tmac2k.allclear.worldgen.Builder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.LightBlock;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Lifeboat Field after the story (game plan 10.5): the port reacts to how each player's story ended.
 * The port's physical state stays world-wide ({@link PortState}); what is personal is shown to that
 * player alone.
 *
 * <ul>
 *   <li><b>The relay screen</b> in the arrivals room shows the world's feed (STEWARD's clear skies, the
 *       hold, static once they've launched) and, to a player whose story has ended, their ending: Earth's
 *       night side with no lights (destroy), the Restless kneeling (cure), STEWARD's honest report
 *       (amend), volunteers packing (stay and fight), the ship stood down (leave). Sent per player as block
 *       updates, so two players at one screen each see their own.</li>
 *   <li><b>The light left on</b>: once a player's story has ended, a window beside the lock, over their
 *       bunk, is lit for them, and their berth opens: their own crew patch and Marian's copy of the
 *       captain's log, with a page added for how it ended.</li>
 *   <li><b>Keepsakes</b>: after an ending, the hatch takes one of each of a few things from Earth, and Noor
 *       says what the colony will do with it.</li>
 *   <li><b>Volunteers</b>: once anyone in the world has chosen to stay and fight, crates for the convoy are
 *       stacked by the colony door (world-wide, as the convoy is).</li>
 * </ul>
 */
public final class PortEpilogue {
    private PortEpilogue() {}

    /** Players this close (flat, in blocks) to the wing are sent their own screen and window. */
    static final int SHOW_RANGE = 112;
    /** World flag: somebody in this world chose to stay and fight, so the colony is packing for the convoy. */
    public static final String VOLUNTEERS = "port_volunteers";
    /** The convoy's crates by the colony door, clear of its path: {x, y, z, kind (0 grimy, 1 dark, 2 supply case, 3 barrel)}. */
    static final int[][] VOLUNTEER_CRATES = {
            {41, 0, -22, 0}, {42, 0, -22, 1}, {41, 1, -22, 2}, {41, 0, -21, 3}, {42, 0, -21, 0},
            {50, 0, -22, 1}, {51, 0, -22, 0}, {51, 1, -22, 0}, {51, 0, -21, 2}, {50, 0, -21, 3},
    };

    // ---------------------------------------------------------------- whose ending

    /** How this player's story ended: one of {@link Endings#ALL}, "too_late" for the launch, or null. */
    @Nullable
    public static String ending(ServerPlayer p) {
        for (String e : Endings.ALL) if (Story.has(p, "ending_" + e)) return e;
        return Story.has(p, "ending_too_late") ? "too_late" : null;
    }

    public static Feed worldFeed(MinecraftServer server) {
        return switch (PortState.state(server)) {
            case PortSite.LAUNCHED -> Feed.DEPARTED;
            case PortSite.HOLDING -> Feed.HOLD;
            default -> Feed.CLEAR;
        };
    }

    /** What the screen shows this player: their ending if they have one (unless the colony has gone), else the world's feed. */
    public static Feed feedFor(ServerPlayer p) {
        Feed world = worldFeed(p.server);
        if (world == Feed.DEPARTED) return world;
        String e = ending(p);
        if (e == null) return world;
        return switch (e) {
            case "leave" -> Feed.SCRUBBED;
            case "destroy" -> Feed.DARK;
            case "fight" -> Feed.CONVOY;
            case "cure" -> Feed.KNEEL;
            case "amend" -> Feed.TRUTH;
            default -> world;
        };
    }

    public static BlockState screenState(Feed feed, int part) {
        return ModBlocks.PORT_SCREEN.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH)
                .setValue(PortScreenBlock.FEED, feed).setValue(PortScreenBlock.PART, part);
    }

    /** The window's glass and its lamp, as a player whose story has ended sees them. */
    static BlockState windowLit() {
        return Blocks.ORANGE_STAINED_GLASS.defaultBlockState();
    }

    /**
     * The lamp behind the window, shown to that player alone. Light only (no collision, nothing to see), so a
     * block the server doesn't have can never stop anyone or be stood on.
     */
    public static BlockState windowLamp() {
        return Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13);
    }

    /** World flag: the screen and berth have been fitted into (or found in) this world's port. Done once. */
    public static final String FIXTURES = "port_epilogue_fixtures";
    /** What each player was last sent: world feed, their feed, and whether their window is lit. */
    private static final Map<ServerPlayer, String> SHOWN = new WeakHashMap<>();

    // ---------------------------------------------------------------- once a second

    static void tick(ServerLevel level, PortData d) {
        if (!d.isHere(level)) return;
        BlockPos anchor = Port.world(d, PortSite.screen(0));
        if (!level.isLoaded(anchor)) return;
        Feed world = worldFeed(level.getServer());
        fixtures(level, d, world);
        volunteers(level, d);
        for (ServerPlayer p : level.players()) if (inRange(p, d)) refresh(p, d, world, false);
    }

    /** Keeps the screen on the world's feed, and (once per world) fits the screen and berth into a port built before they existed. */
    public static void fixtures(ServerLevel level, PortData d, Feed world) {
        for (int part = 0; part < 6; part++) {
            BlockPos at = Port.world(d, PortSite.screen(part));
            BlockState now = level.getBlockState(at);
            if (now.getBlock() instanceof PortScreenBlock && now.getValue(PortScreenBlock.FEED) != world)
                level.setBlock(at, screenState(world, part).setValue(PortScreenBlock.PART, now.getValue(PortScreenBlock.PART)), Block.UPDATE_ALL);
        }
        if (AllClearState.get(level.getServer()).has(FIXTURES)) return;
        BlockPos berth = Port.world(d, PortSite.BERTH);
        if (!level.isLoaded(berth) || !level.isLoaded(Port.world(d, PortSite.screen(2)))) return;
        AllClearState.get(level.getServer()).firstTime(FIXTURES);
        retrofit(level, d, world);
    }

    /**
     * An older port: the screen and berth go in only where that port left room for them, open air against the
     * north wall's solid face. Anything else there (a doorway, a player's build) and that fixture is left out.
     * Returns how many blocks were placed.
     */
    public static int retrofit(ServerLevel level, PortData d, Feed world) {
        int placed = 0;
        boolean fits = true;
        for (int part = 0; part < 6; part++) {
            BlockPos at = Port.world(d, PortSite.screen(part));
            fits &= level.getBlockState(at).isAir() && wall(level, at.north());
        }
        if (fits) for (int part = 0; part < 6; part++, placed++) level.setBlock(Port.world(d, PortSite.screen(part)), screenState(world, part), Block.UPDATE_ALL);
        BlockPos berth = Port.world(d, PortSite.BERTH), under = berth.below();
        boolean underOpen = level.getBlockState(under).isAir();
        if (level.getBlockState(berth).isAir() && wall(level, berth.north())
                && (!underOpen || wall(level, under.north()) && !level.getBlockState(under.below()).isAir())) {
            if (underOpen) {
                level.setBlock(under, ModBlocks.HULL_PLATE_DARK.get().defaultBlockState(), Block.UPDATE_ALL);
                placed++;
            }
            level.setBlock(berth, ModBlocks.portFixture(PortFixtureBlock.Kind.BERTH, Direction.SOUTH), Block.UPDATE_ALL);
            placed++;
        }
        return placed;
    }

    /** A wall's face toward the room (south), solid all over: not a door, not glass with a gap, not air. */
    private static boolean wall(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return !(s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) && s.isFaceSturdy(level, pos, Direction.SOUTH);
    }

    /** Somebody chose to stay and fight: the colony packs for the convoy by its door. Nothing is packed for a colony that has gone. */
    static void volunteers(ServerLevel level, PortData d) {
        AllClearState st = AllClearState.get(level.getServer());
        if (!st.has(VOLUNTEERS)) {
            boolean any = false;
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) any |= Story.has(p, "ending_fight");
            if (!any) return;
            st.firstTime(VOLUNTEERS);
        }
        if (PortState.state(level.getServer()) == PortSite.LAUNCHED) return;
        packCrates(level, d);
    }

    /** Stacks the convoy's crates where there is room for them: open air over something solid. Returns how many stand there. */
    public static int packCrates(ServerLevel level, PortData d) {
        int standing = 0;
        for (int[] c : VOLUNTEER_CRATES) {
            BlockPos at = Port.world(d, new BlockPos(c[0], c[1], c[2]));
            BlockState crate = crate(c[3]);
            if (level.getBlockState(at).is(crate.getBlock())) {
                standing++;
                continue;
            }
            if (!level.getBlockState(at).isAir() || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) continue;
            level.setBlock(at, crate, Block.UPDATE_ALL);
            standing++;
        }
        return standing;
    }

    private static BlockState crate(int kind) {
        return switch (kind) {
            case 0 -> ModBlocks.HULL_PLATE_GRIMY.get().defaultBlockState();
            case 1 -> ModBlocks.HULL_PLATE_DARK.get().defaultBlockState();
            case 2 -> ModBlocks.SUPPLY_CASE.get().defaultBlockState();
            default -> Blocks.BARREL.defaultBlockState();
        };
    }

    static boolean inRange(ServerPlayer p, PortData d) {
        BlockPos o = d.origin();
        double dx = p.getX() - (o.getX() + 43), dz = p.getZ() - o.getZ();
        return dx * dx + dz * dz <= SHOW_RANGE * SHOW_RANGE;
    }

    /** What this player should be seeing, in one string: changes whenever anything they're sent would. */
    static String view(ServerPlayer p, Feed world) {
        return world + "/" + feedFor(p) + "/" + (ending(p) != null);
    }

    /**
     * Sends this player their own screen and window if what they should see has changed since they were last
     * sent it (or always, when {@code force}: their client has just been sent the chunk). Returns whether it sent.
     */
    public static boolean refresh(ServerPlayer p, PortData d, Feed world, boolean force) {
        String v = view(p, world);
        if (!force && v.equals(SHOWN.get(p))) return false;
        SHOWN.put(p, v);
        show(p, d, world);
        return true;
    }

    /** A chunk holding the screen or the window has just reached this player's client: give them their own view of it. */
    static void onChunkSent(ChunkWatchEvent.Sent e) {
        MinecraftServer server = e.getLevel().getServer();
        PortData d = PortData.get(server);
        if (!d.hasSite() || !d.isHere(e.getLevel())) return;
        boolean ours = false;
        for (int part = 0; part < 6 && !ours; part++) ours = e.getPos().equals(new ChunkPos(Port.world(d, PortSite.screen(part))));
        for (BlockPos w : PortSite.WINDOW) ours |= e.getPos().equals(new ChunkPos(Port.world(d, w)));
        ours |= e.getPos().equals(new ChunkPos(Port.world(d, PortSite.WINDOW_LAMP)));
        if (ours) refresh(e.getPlayer(), d, worldFeed(server), true);
    }

    /** What this one player sees that nobody else does: their screen, and their window. */
    static void show(ServerPlayer p, PortData d, Feed world) {
        Feed mine = feedFor(p);
        if (mine != world)
            for (int part = 0; part < 6; part++) send(p, Port.world(d, PortSite.screen(part)), screenState(mine, part));
        if (ending(p) == null) return;
        for (BlockPos w : PortSite.WINDOW) send(p, Port.world(d, w), windowLit());
        BlockPos lamp = Port.world(d, PortSite.WINDOW_LAMP);
        if (p.level().getBlockState(lamp).isAir()) send(p, lamp, windowLamp());
    }

    private static void send(ServerPlayer p, BlockPos pos, BlockState state) {
        p.connection.send(new ClientboundBlockUpdatePacket(pos, state));
    }

    // ---------------------------------------------------------------- the screen

    /** Using the screen: what it shows you, in words. The first time it shows your own ending, a thought. */
    public static void screen(ServerPlayer p) {
        Feed feed = feedFor(p);
        Port.tell(p, "screen." + feed.getSerializedName());
        if (feed != worldFeed(p.server)) Thoughts.think(p, "port_screen_ending");
    }

    // ---------------------------------------------------------------- the berth

    /**
     * Your berth: locked until your story has ended. Then, once: your patch and Marian's copy of the log,
     * with a page for how it ended. After that, another copy of the log if you've lost yours.
     */
    public static void berth(ServerPlayer p) {
        String e = ending(p);
        if (e == null) {
            Port.tell(p, "berth.locked");
            return;
        }
        CompoundTag pd = Port.data(p);
        p.level().playSound(null, p.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 1.1F);
        if (!pd.getBoolean("Berth")) {
            pd.putBoolean("Berth", true);
            PortTalk.give(p, new ItemStack(ModItems.PILGRIM_PATCH.get()));
            PortTalk.give(p, logCopy(p, e));
            Port.tell(p, "berth.open");
            Thoughts.think(p, "port_berth_self");
            Story.award(p, "berth_claimed");
            return;
        }
        if (!hasLogCopy(p)) {
            PortTalk.give(p, logCopy(p, e));
            Port.tell(p, "berth.again");
        } else Port.tell(p, "berth.kept");
    }

    static final String LOG_TAG = "allclear_marian_log";

    /** The Pilgrim's flight log as Marian printed it: Noor's note, the captain's three pages, and the page added for you. */
    public static ItemStack logCopy(ServerPlayer p, String ending) {
        List<String> pages = new ArrayList<>();
        pages.add(Component.translatable(noteKey(p.server), p.getGameProfile().getName()).getString());
        // Haddad, once freed, re-sent his own last page over your relay: Marian's copy keeps his word, not STEWARD's.
        for (int i = 1; i <= 3; i++) pages.add(Component.translatable("book.allclear.captains_log." + i
                + (i == 3 && com.tmac2k.allclear.story.Story.has(p, "haddad_log") ? "_true" : "")).getString());
        pages.add(Component.translatable(addedKey(p.server, ending)).getString());
        ItemStack book = Builder.book(Component.translatable("book.allclear.marian_log.title").getString(),
                Component.translatable("book.allclear.marian_log.author").getString(), pages.toArray(String[]::new));
        var data = book.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
        tag.putBoolean(LOG_TAG, true);
        book.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        return book;
    }

    static boolean launched(MinecraftServer server) {
        return PortState.state(server) == PortSite.LAUNCHED;
    }

    /** Noor's note at the front: to a crew member she expects to meet, or, once they've launched, left by the last one out. */
    public static String noteKey(MinecraftServer server) {
        return "book.allclear.marian_log.note" + (launched(server) ? "_launched" : "");
    }

    /** The page added for this ending: Marian's entry, or, to an empty port, what the printer logged off the relay. */
    public static String addedKey(MinecraftServer server, String ending) {
        // Too late is the launch itself: its page was always written for an empty field.
        if ("amend".equals(ending) && !launched(server) && com.tmac2k.allclear.world.AllClearState.get(server.overworld()).has("amend_flawed")) return "book.allclear.marian_log.added_amend_flawed";   // C10
        return "book.allclear.marian_log.added_" + ending + (launched(server) && !"too_late".equals(ending) ? "_launched" : "");
    }

    static boolean hasLogCopy(ServerPlayer p) {
        for (ItemStack s : p.getInventory().items) {
            var data = s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            if (data != null && data.copyTag().getBoolean(LOG_TAG)) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- keepsakes

    /** What kind of keepsake from Earth this is, or null. */
    @Nullable
    public static String keepsakeKind(ItemStack s) {
        if (s.isEmpty()) return null;
        if (s.is(ModBlocks.MONITOR.get().asItem())) return "monitor";
        // A name tag with a name written on it: a blank one is just stock.
        if (s.is(Items.NAME_TAG)) return s.has(DataComponents.CUSTOM_NAME) ? "name" : null;
        if (s.is(StoryItems.CONCORD_BELL.get())) return "bell";
        if (s.is(StoryItems.HEXIUM_SHARD.get())) return "hexium";
        if (s.getItem() instanceof CrewPatchItem) return "patch";
        if (s.is(ItemTags.SMALL_FLOWERS)) return "flower";
        return null;
    }

    /**
     * The hatch, after an ending: one of each kind of keepsake, held in the hand. Noor says what the colony will
     * do with it (or, once they've gone, the vault files it). Returns false when the hatch should treat the
     * stack as an ordinary delivery.
     */
    /**
     * C8: A Letter to Ana, fed through the hatch once Noor has met you, any time (no ending needed). Noor finds Ana
     * by the next visit. After a launch the vault files it: nobody is there to read it.
     */
    public static boolean letter(ServerPlayer p, ItemStack held) {
        var book = held.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
        if (book == null || !"A Letter to Ana".equals(book.title().raw())) return false;
        if (!Story.has(p, "noor_met")) return false;
        CompoundTag pd = Port.data(p);
        if (pd.getBoolean("LetterToAna")) return false;
        pd.putBoolean("LetterToAna", true);
        pd.putInt("LetterVisit", pd.getInt("Visits"));
        held.shrink(1);
        p.level().playSound(null, p.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 1.0F);
        if (launched(p.server)) {
            Port.tell(p, "letter.filed");
        } else {
            Port.tell(p, "letter.took");
            Thoughts.speak(p, "noor_letter_1", Thoughts.MARIAN);
        }
        Story.award(p, "ana_letter");
        return true;
    }

    public static boolean keepsake(ServerPlayer p, ItemStack held) {
        if (ending(p) == null) return false;
        String kind = keepsakeKind(held);
        if (kind == null) return false;
        CompoundTag pd = Port.data(p);
        if (pd.getBoolean("Keepsake_" + kind)) return false;
        pd.putBoolean("Keepsake_" + kind, true);
        // "The hatch takes the name tag", not the name written on it.
        Component name = "name".equals(kind) ? held.getItem().getDescription().copy() : held.getHoverName().copy();
        held.shrink(1);
        p.level().playSound(null, p.blockPosition(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 1.0F);
        if (launched(p.server)) {
            Port.tell(p, "keepsake.took_launched", name);
            Port.tell(p, "keepsake.stored");
        } else {
            Port.tell(p, "keepsake.took", name);
            Thoughts.speak(p, keepsakeLine(p, kind), Thoughts.MARIAN);
        }
        Story.award(p, "keepsake_delivered");
        return true;
    }

    /** What Noor says of it. The bell and the name are what the cure was made of; after any other ending she says them plainer. */
    public static String keepsakeLine(ServerPlayer p, String kind) {
        boolean cureOnly = "bell".equals(kind) || "name".equals(kind);
        return "noor_keepsake_" + kind + (cureOnly && "cure".equals(ending(p)) ? "_cure" : "");
    }
}
