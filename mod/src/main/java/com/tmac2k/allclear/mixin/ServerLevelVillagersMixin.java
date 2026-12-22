package com.tmac2k.allclear.mixin;

import com.tmac2k.allclear.story.FirstSettlers;
import java.util.stream.Stream;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Villagers generated with a village never arrive ({@link FirstSettlers}). They have to be caught here: by the time
 * they join the level, the game reports them the same way as one a player just spawned.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelVillagersMixin {
    @ModifyVariable(method = "addWorldGenChunkEntities", at = @At("HEAD"), argsOnly = true)
    private Stream<Entity> allclear$noVillagers(Stream<Entity> entities) {
        return entities.filter(e -> !FirstSettlers.recast(e));
    }
}
