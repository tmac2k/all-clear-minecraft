package com.tmac2k.allclear.cradle;

import com.tmac2k.allclear.AllClear;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.apache.commons.lang3.tuple.Pair;

/**
 * A lift nobody has ridden yet must open its door after the world is loaded again. Create keeps a contraption's doors
 * shut until it has moved once, and remembers in the save that it has not: the cabin then stands behind a shut door,
 * and calling it does nothing, for it is already there.
 */
@EventBusSubscriber(modid = AllClear.MODID)
final class LiftDoors {
    private LiftDoors() {}

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || event.getLevel().isClientSide()) return;
        var entity = event.getEntity();
        if (!BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals("create")) return;
        try {
            Object contraption;
            try {
                contraption = entity.getClass().getMethod("getContraption").invoke(entity);
            } catch (NoSuchMethodException e) {
                return;   // Create's other entities
            }
            if (contraption == null || !contraption.getClass().getSimpleName().equals("ElevatorContraption")) return;
            for (Object actor : (Iterable<?>) contraption.getClass().getMethod("getActors").invoke(contraption)) {
                var pair = (Pair<?, ?>) actor;
                if (pair.getRight() == null || !(((StructureBlockInfo) pair.getLeft()).state().getBlock() instanceof net.minecraft.world.level.block.DoorBlock)) continue;
                pair.getRight().getClass().getField("firstMovement").setBoolean(pair.getRight(), false);
            }
        } catch (ReflectiveOperationException e) {
            AllClear.LOGGER.warn("Could not ready the doors of the lift at {}", entity.blockPosition(), e);
        }
    }
}
