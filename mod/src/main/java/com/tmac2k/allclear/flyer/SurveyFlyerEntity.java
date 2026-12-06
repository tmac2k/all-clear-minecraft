package com.tmac2k.allclear.flyer;

import com.tmac2k.allclear.registry.ModItems;
import immersive_aircraft.Sounds;
import immersive_aircraft.entity.AircraftEntity;
import immersive_aircraft.entity.QuadrocopterEntity;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * The survey flyer (docs/survey-flyer-spec.md): a one-seat VTOL craft in the Pilgrim lander's look.
 * All flight comes from Immersive Aircraft's quadrocopter (hover, strafe, climb); its stats, seat and hitboxes
 * are read from data/allclear/aircraft/survey_flyer.json through this entity type's id.
 */
public class SurveyFlyerEntity extends QuadrocopterEntity {
    public SurveyFlyerEntity(EntityType<? extends AircraftEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public Item asItem() {
        return ModItems.SURVEY_FLYER.get();
    }

    @Override
    protected SoundEvent getEngineSound() {
        return Sounds.PROPELLER_SMALL.get();
    }

    @Override
    public double getZoom() {
        return 3.0;
    }
}
