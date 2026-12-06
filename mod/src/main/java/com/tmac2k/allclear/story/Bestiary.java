package com.tmac2k.allclear.story;

import com.tmac2k.allclear.entity.CustodianEntity;
import com.tmac2k.allclear.entity.FacsimileEntity;
import com.tmac2k.allclear.entity.ListenerEntity;
import com.tmac2k.allclear.entity.PackleaderEntity;
import com.tmac2k.allclear.entity.RestlessEntity;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Bestiary perks (fun review r2): knowing an enemy is a small, real edge. Each player's kills are
 * counted by kind in their story data (so they survive death with it). Past a kind's threshold the
 * player "knows" it: one thought naming what they learned, and +15% damage to that kind from then on.
 * Nothing else is shown.
 */
public final class Bestiary {
    private Bestiary() {}

    /** What the player can learn, and how many kills it takes. */
    public enum Kind {
        // The Restless are everywhere, so knowing them takes many (design review P2).
        RESTLESS(25), PACKLEADER(5), ELDER(5), LISTENER(5), FACSIMILE(10), WILDEN(10),
        // Fun review P1-11: the three new Restless kinds from chapter 3.
        THROWER(5), CALLER(5), BURROWER(5),
        // One Custodian wakes per story: putting it down is knowing it.
        CUSTODIAN(1);

        public final int threshold;

        Kind(int threshold) { this.threshold = threshold; }

        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final float BONUS = 1.15F;
    private static final String KEY = "Bestiary";
    private static final Set<String> WILDEN_IDS = Set.of("wilden_hunter", "wilden_stalker", "wilden_guardian");

    public static void register(IEventBus bus) {
        bus.addListener(Bestiary::onDeath);
        bus.addListener(Bestiary::onIncomingDamage);
    }

    /** The kind an entity counts as, or null for anything the bestiary doesn't track. */
    public static Kind kindOf(Entity e) {
        // Not counted, no bonus: the Seventh (a boss, not a Restless), STEWARD's fight figures, and hunters a sentry called in.
        if (e instanceof com.tmac2k.allclear.entity.SeventhEntity) return null;
        var pd = e.getPersistentData();
        if (pd.contains(StewardFight.TAG) || pd.contains(Endings.SQUAD_TAG)
                || pd.getBoolean(com.tmac2k.allclear.entity.ai.facsimile.SentryWatchGoal.CALLED_TAG)) return null;
        if (e instanceof PackleaderEntity p) return p.getPersistentData().getBoolean("allclear_elder") ? Kind.ELDER : Kind.PACKLEADER;
        if (e instanceof ListenerEntity) return Kind.LISTENER;
        if (e instanceof com.tmac2k.allclear.entity.ThrowerEntity) return Kind.THROWER;
        if (e instanceof com.tmac2k.allclear.entity.CallerEntity) return Kind.CALLER;
        if (e instanceof com.tmac2k.allclear.entity.BurrowerEntity) return Kind.BURROWER;
        if (e instanceof RestlessEntity) return Kind.RESTLESS;
        if (e instanceof FacsimileEntity) return Kind.FACSIMILE;
        if (e instanceof CustodianEntity) return Kind.CUSTODIAN;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        if (id.getNamespace().equals("ars_nouveau") && WILDEN_IDS.contains(id.getPath())) return Kind.WILDEN;
        return null;
    }

    private static CompoundTag tag(ServerPlayer player) {
        CompoundTag d = StoryEvents.data(player);
        CompoundTag b = d.getCompound(KEY);
        d.put(KEY, b);
        return b;
    }

    public static int kills(ServerPlayer player, Kind kind) {
        return tag(player).getInt(kind.id());
    }

    public static boolean knows(ServerPlayer player, Kind kind) {
        return kills(player, kind) >= kind.threshold;
    }

    /** Counts one kill; the kill that crosses the threshold brings the thought. */
    public static void record(ServerPlayer player, Kind kind) {
        CompoundTag b = tag(player);
        int n = b.getInt(kind.id()) + 1;
        b.putInt(kind.id(), n);
        if (n == kind.threshold) Thoughts.think(player, "bestiary_" + kind.id());
    }

    /** The damage multiplier this player gets against this entity. */
    public static float multiplier(ServerPlayer player, Entity target) {
        Kind kind = kindOf(target);
        return kind != null && knows(player, kind) ? BONUS : 1.0F;
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        Kind kind = kindOf(event.getEntity());
        if (kind != null) record(player, kind);
        if (kind == Kind.ELDER) Story.award(player, "elder_killed");   // the quest book's ch4.elder
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player) {
            float m = multiplier(player, event.getEntity());
            if (m != 1.0F) event.setAmount(event.getAmount() * m);
        }
    }
}
