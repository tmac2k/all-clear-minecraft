package com.tmac2k.allclear.story;

import com.tmac2k.allclear.AllClear;
import com.tmac2k.allclear.entity.RestlessEntity;
import com.tmac2k.allclear.world.AllClearState;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * The Restless grow with the story (docs/questline-review.md, decision 6: keep the armour's numbers, scale
 * the Restless). Each spawn reads the world's milestone (0-9): health and bite go up a step each, so
 * a chapter 3 pack still means something to a player in a Vigil suit. A Restless keeps the numbers it
 * spawned with.
 */
public final class RestlessScaling {
    private RestlessScaling() {}

    /** Per milestone, added to the base: +25% health and +30% damage, so milestone 9 is 3.25x health, 3.7x damage. */
    static final double HEALTH_STEP = 0.25, DAMAGE_STEP = 0.30;
    static final net.minecraft.resources.ResourceLocation STORY_BOSS = com.tmac2k.allclear.AllClear.id("story_profile_boss");
    static final net.minecraft.resources.ResourceLocation ID = AllClear.id("chapter_scaling");

    public static void register(IEventBus bus) {
        bus.addListener(RestlessScaling::onSpawn);
    }

    private static void onSpawn(FinalizeSpawnEvent event) {
        // E S2: the Story profile softens the bosses that hunt you (Packleader, Custodian) to three quarters.
        if ((event.getEntity() instanceof com.tmac2k.allclear.entity.PackleaderEntity || event.getEntity() instanceof com.tmac2k.allclear.entity.CustodianEntity)
                && MissionProfile.of(event.getLevel().getLevel()) == MissionProfile.STORY) {
            var hp = event.getEntity().getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) {
                hp.addOrReplacePermanentModifier(new AttributeModifier(STORY_BOSS, -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                event.getEntity().setHealth(event.getEntity().getMaxHealth());
            }
        }
        if (!(event.getEntity() instanceof RestlessEntity r)) return;
        var level = event.getLevel().getLevel();
        // After the launch STEWARD burns the old Keystone beacon bright to bring the ships down, and every Restless hears it.
        apply(r, milestone(level));
        // A hunt night brings a Packleader with the first natural pack, not only the scripted ones (fun review r1, P1-11).
        if (event.getSpawnType() == net.minecraft.world.entity.MobSpawnType.NATURAL && !(r instanceof com.tmac2k.allclear.entity.PackleaderEntity)
                && com.tmac2k.allclear.world.HuntNight.isActive(level)
                && AllClearState.get(level).firstTime("hunt_leader:" + level.getDayTime() / 24000L)) {
            net.minecraft.core.BlockPos at = r.blockPosition();
            Scenes.after(1, () -> com.tmac2k.allclear.registry.StoryItems.PACKLEADER.get().spawn(level, at, net.minecraft.world.entity.MobSpawnType.EVENT));
        }
    }

    /** The world's milestone, one step higher once Marian has launched. */
    public static int milestone(net.minecraft.world.level.Level level) {
        return AllClearState.get(level).getChapter() + (Endings.launched(level) ? 1 : 0);
    }

    public static void apply(RestlessEntity r, int milestone) {
        if (milestone <= 0) return;
        var health = r.getAttribute(Attributes.MAX_HEALTH);
        var damage = r.getAttribute(Attributes.ATTACK_DAMAGE);
        if (health == null || damage == null) return;
        health.addOrReplacePermanentModifier(new AttributeModifier(ID, MissionProfile.of(r.level()).healthStep() * milestone, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        damage.addOrReplacePermanentModifier(new AttributeModifier(ID, MissionProfile.of(r.level()).damageStep() * milestone, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        r.setHealth(r.getMaxHealth());
    }
}
