package com.tmac2k.allclear.story;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * E S2: how the nights go, world-wide. <b>Story</b>: the nights still come, with fewer teeth. <b>Survivor</b>: the
 * game as made (the default, and every world from before). <b>Hunted</b>: bigger packs, every blood moon a hunt, no
 * sleeping through any of them. STEWARD's perimeter is identical on every profile: a locked door, not a fight.
 * Changing it affects new spawns and new nights only.
 */
public enum MissionProfile {
    STORY, SURVIVOR, HUNTED;

    /** A new world's profile from the Create World screen (integrated server; same JVM), or the server config. */
    public static volatile MissionProfile pendingNew = null;
    public static volatile Boolean pendingToolbox = null;
    /** E S8: the landing point picked on the Create World screen, until the world exists. */
    public static volatile String pendingLanding = null;
    /** E S8: From the Facility, what you told Marian ("WELL" or "TRUTH"). */
    public static volatile String pendingReport = null;

    public static MissionProfile of(Level level) {
        if (level.isClientSide) return SURVIVOR;
        try {
            return valueOf(AllClearState.get(level).getProfile());
        } catch (IllegalArgumentException e) {
            return SURVIVOR;
        }
    }

    public static MissionProfile of(MinecraftServer server) { return of(server.overworld()); }

    /** The natural pack cap for an act, from Survivor's. */
    public int packCap(int survivor) {
        return switch (this) { case STORY -> Math.max(2, survivor - 1); case HUNTED -> survivor + 1; default -> survivor; };
    }

    public int huntBonus() { return switch (this) { case STORY -> 2; case HUNTED -> 4; default -> 3; }; }

    /** Night one's pack: 3 up to 5 / 6 / 7 (Hunted starts at 4). */
    public int nightOne(int survivor) {
        return switch (this) { case STORY -> Math.min(5, survivor); case HUNTED -> Math.min(7, survivor + 1); default -> survivor; };
    }

    /** The first hunt night's pack, before its Packleader. */
    public int firstHunt() { return switch (this) { case STORY -> 3; case HUNTED -> 5; default -> 4; }; }

    public int heatPack() { return switch (this) { case STORY -> 300; case HUNTED -> 150; default -> 200; }; }

    public double healthStep() { return this == STORY ? 0.20 : 0.25; }

    public double damageStep() { return this == STORY ? 0.20 : 0.30; }

    /** STEWARD's relay squads: Story brings one fewer (at least one), at most four. */
    public int squad(int n) { return this == STORY ? Math.max(1, Math.min(4, n - 1)) : Math.min(5, n); }

    public float bossHealth() { return this == STORY ? 0.75F : 1F; }

    /** Whether this blood moon is a hunt: Story counts every other one. */
    public boolean countsHuntMoon(Level level) {
        if (this != STORY) return true;
        return AllClearState.get(level).huntMoonSeen(level.getDayTime() / 24000L) % 2 == 1;
    }

    /** Hunted: no sleeping through any hunt night. */
    public boolean noSleepAllHunts() { return this == HUNTED; }

    // ---------------------------------------------------------------- choosing it

    public static void set(MinecraftServer server, MissionProfile p) {
        AllClearState.get(server.overworld()).setProfile(p.name());
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            sp.sendSystemMessage(Component.translatable("message.allclear.mission.changed",
                    Component.translatable("screen.allclear.mission." + p.name().toLowerCase())).withStyle(ChatFormatting.GRAY));
            StoryRecord.emit(sp, "profile", "profile", p.name());   // E S1
        }
    }

    /** {@code /allclear_mission}: the three profiles (and the toolbox) as buttons; {@code /allclear_mission <profile>} sets it. Ops only. */
    public static void registerCommand(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("allclear_mission").requires(s -> s.hasPermission(2))
                .executes(ctx -> { menu(ctx.getSource().getPlayerOrException()); return 1; })
                .then(Commands.literal("toolbox").then(Commands.argument("on", com.mojang.brigadier.arguments.BoolArgumentType.bool()).executes(ctx -> {
                    boolean on = com.mojang.brigadier.arguments.BoolArgumentType.getBool(ctx, "on");
                    AllClearState.get(ctx.getSource().getServer().overworld()).setToolbox(on);
                    ctx.getSource().sendSuccess(() -> Component.translatable(on ? "message.allclear.mission.toolbox_on" : "message.allclear.mission.toolbox_off").withStyle(ChatFormatting.GRAY), true);
                    StoryGates.syncAll(ctx.getSource().getServer());
                    return 1;
                })))
                .then(Commands.argument("profile", StringArgumentType.word()).executes(ctx -> {
                    try {
                        set(ctx.getSource().getServer(), valueOf(StringArgumentType.getString(ctx, "profile").toUpperCase()));
                        return 1;
                    } catch (IllegalArgumentException e) {
                        return 0;
                    }
                })));
    }

    static void menu(ServerPlayer p) {
        MissionProfile now = of(p.server);
        p.sendSystemMessage(Component.translatable("screen.allclear.mission.title").withStyle(ChatFormatting.GOLD));
        for (MissionProfile m : values()) {
            String k = m.name().toLowerCase();
            MutableComponent line = Component.literal(m == now ? "▶ " : "   ").append(Component.translatable("screen.allclear.mission." + k)
                    .withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withUnderlined(true)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/allclear_mission " + k))
                            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("screen.allclear.mission." + k + ".desc")))));
            line.append(Component.literal("  ")).append(Component.translatable("screen.allclear.mission." + k + ".desc").withStyle(ChatFormatting.GRAY));
            p.sendSystemMessage(line);
        }
        p.sendSystemMessage(Component.translatable("screen.allclear.mission.perimeter").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }

    /** New world: the Create World screen's choice, else the server config's default. */
    public static void onNewWorld(MinecraftServer server) {
        AllClearState st = AllClearState.get(server.overworld());
        MissionProfile p = pendingNew;
        if (p == null) {
            try { p = valueOf(MissionConfig.DEFAULT_PROFILE.get().toUpperCase()); } catch (Exception e) { p = SURVIVOR; }
        }
        st.setProfile(p.name());
        Boolean tb = pendingToolbox;
        st.setToolbox(tb != null ? tb : MissionConfig.TOOLBOX.get());
        String landing = pendingLanding;   // E S8
        if (landing == null) try { landing = MissionConfig.LANDING.get(); } catch (Exception e) { landing = "WAKE"; }
        LandingPoint.choose(st, landing);
        String told = pendingReport;
        if (told == null) try { told = MissionConfig.LANDING_REPORT.get(); } catch (Exception e) { told = "WELL"; }
        LandingPoint.chooseReport(st, told);
        pendingReport = null;
        pendingLanding = null;
        pendingNew = null;
        pendingToolbox = null;
    }
}
