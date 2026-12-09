package com.tmac2k.allclear.story;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.tmac2k.allclear.entity.CallerEntity;
import com.tmac2k.allclear.entity.CrewEntity;
import com.tmac2k.allclear.world.AllClearState;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * D9: voiced bounties, two per voice, on the Bounties page. Each repeating bounty completes on its own
 * {@code bounty_*} event, which the quest's reward revokes so it can come round again. Rewards run through
 * {@code /allclear_bounty <kind> <player>} (permission 2; FTB runs it elevated). No emeralds.
 */
public final class VoicedBounties {
    public static final int SITE_GAP = 128;
    static final String COMPLETE = "CompleteBases", HURT_NIGHT = "allclear_hurt_night", SLOT_CHAPTER = "BountySlotChapter";

    private VoicedBounties() {}

    public static void register(IEventBus bus) {
        bus.addListener(VoicedBounties::onDeath);
        bus.addListener(VoicedBounties::onDamage);
    }

    /** A Second Site: a base completes at least 128 blocks from every base this player completed before. */
    public static boolean baseComplete(ServerPlayer p, BlockPos at) {
        CompoundTag d = StoryEvents.data(p);
        ListTag bases = d.getList(COMPLETE, Tag.TAG_LONG);
        boolean far = !bases.isEmpty();
        for (Tag t : bases) {
            BlockPos b = BlockPos.of(((LongTag) t).getAsLong());
            if (b.equals(at)) return false;   // this one was already counted
            if (b.distSqr(at) < (double) SITE_GAP * SITE_GAP) far = false;
        }
        bases.add(LongTag.valueOf(at.asLong()));
        d.put(COMPLETE, bases);
        return far && Story.award(p, "bounty_site");
    }

    /** Before It Calls: a Caller killed before it ever called. A hold of a new kind: Somewhere New. */
    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof CallerEntity c && c.calls() == 0 && event.getSource().getEntity() instanceof ServerPlayer p)
            Story.award(p, "bounty_caller");
    }

    static void newHold(ServerPlayer p) {
        Story.award(p, "bounty_hold");
    }

    /** Night Watch: a settled crew member hurt at night is marked with that night. */
    private static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof CrewEntity crew) || crew.level().isClientSide) return;
        long t = crew.level().getDayTime();
        long tod = t % 24000L;
        if (tod >= StoryEvents.SUNSET) crew.getPersistentData().putLong(HURT_NIGHT, t / 24000L);
        else if (tod < 1000) crew.getPersistentData().putLong(HURT_NIGHT, t / 24000L - 1);
    }

    /** At dawn: a settled crew member within 32 came through last night untouched. */
    static void dawn(ServerPlayer p, ServerLevel level, long day) {
        long night = day - 1;
        List<CrewEntity> near = level.getEntitiesOfClass(CrewEntity.class, new AABB(p.blockPosition()).inflate(32),
                c -> c.getCrewState() == CrewEntity.State.SETTLED && c.isAlive());
        for (CrewEntity c : near) {
            var pd = c.getPersistentData();
            if (!pd.contains(HURT_NIGHT) || pd.getLong(HURT_NIGHT) != night) {
                Story.award(p, "bounty_watch");
                return;
            }
        }
    }

    // ---------------------------------------------------------------- the rewards

    public static void registerCommand(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("allclear_bounty").requires(s -> s.hasPermission(2))
                .then(Commands.argument("kind", StringArgumentType.word())
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> pay(EntityArgument.getPlayer(ctx, "player"), StringArgumentType.getString(ctx, "kind")) ? 1 : 0))));
    }

    /** Pays one bounty: steward, marian_cache, marian_slot, crew_keepsake or crew_watch. */
    public static boolean pay(ServerPlayer p, String kind) {
        ServerLevel level = p.serverLevel();
        AllClearState st = AllClearState.get(level);
        int chapter = st.getChapter();
        switch (kind) {
            case "steward" -> {
                if (st.isStewardDestroyed() || st.has("argus_down")) { loot(p, "tier2"); return true; }
                MiningBase.gift(level, p.blockPosition(), Math.max(chapter, 6));
                OwnVoice.forge(p.server, 5);
                Thoughts.speak(p, "steward_bounty_paid", Thoughts.STEWARD);
                return true;
            }
            case "marian_cache" -> {
                cache(p, chapter);
                return true;
            }
            case "marian_slot" -> {
                CompoundTag d = StoryEvents.data(p);
                if (d.getInt(SLOT_CHAPTER) != chapter) {
                    d.putInt(SLOT_CHAPTER, chapter);
                    OwnVoice.freshSlot(p);
                    Thoughts.speak(p, "marian_bounty_slot", Thoughts.MARIAN);
                } else cache(p, chapter);
                return true;
            }
            case "crew_keepsake", "crew_watch" -> {
                int v = 1 + p.getRandom().nextInt(5);
                Thoughts.speak(p, (kind.equals("crew_keepsake") ? "crew_keepsake_" : "crew_watch_") + v, Thoughts.crew(v));
                loot(p, "crew");
                return true;
            }
            default -> { return false; }
        }
    }

    static void cache(ServerPlayer p, int chapter) {
        loot(p, "tier" + Math.max(1, Math.min(4, chapter - 4)));
        Thoughts.speak(p, "marian_bounty_cache", Thoughts.MARIAN);
    }

    static void loot(ServerPlayer p, String table) {
        var key = ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("allclear", "rewards/" + table));
        LootTable t = p.server.reloadableRegistries().getLootTable(key);
        LootParams params = new LootParams.Builder(p.serverLevel()).withParameter(LootContextParams.THIS_ENTITY, p)
                .withParameter(LootContextParams.ORIGIN, p.position()).create(LootContextParamSets.GIFT);
        for (var s : t.getRandomItems(params)) if (!p.getInventory().add(s)) p.drop(s, false);
    }
}
