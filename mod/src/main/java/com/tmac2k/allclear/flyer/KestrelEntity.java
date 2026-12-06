package com.tmac2k.allclear.flyer;

import com.tmac2k.allclear.registry.ModItems;
import immersive_aircraft.Sounds;
import immersive_aircraft.entity.AircraftEntity;
import immersive_aircraft.entity.AirplaneEntity;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * The M-01 Kestrel (docs/kestrel-plan.md): a one-seat reconnaissance aircraft with a sealed-looking canopy,
 * a split nose and twin aft engines. All flight comes from Immersive Aircraft's airplane (forward flight,
 * banking, takeoff and landing, no hover); its stats, seat and hitboxes are read from
 * data/allclear/aircraft/kestrel.json through this entity type's id.
 */
public class KestrelEntity extends AirplaneEntity {
    public KestrelEntity(EntityType<? extends AircraftEntity> type, Level level) {
        super(type, level, true);
    }

    @Override
    public Item asItem() {
        return ModItems.KESTREL.get();
    }

    /** Twin jets, not a propeller. */
    @Override
    protected SoundEvent getEngineSound() {
        return Sounds.WOOSH.get();
    }

    @Override
    public double getZoom() {
        return 5.0;
    }
}
