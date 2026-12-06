package com.tmac2k.allclear.entity;

import com.tmac2k.allclear.registry.StoryItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Fun review P1-11: what a Thrower lobs. A clod of dirt (or cobble, if it stood on stone) that does
 * {@link #DAMAGE} to a player or hostile mob it hits ({@link #hurts}), knocks a glass pane it lands on out
 * of its frame (the pane drops), and knocks out a torch in its path, one a night per Thrower (the torch
 * drops and lies {@link #TORCH_LIFE} ticks, so it can go back up). Every block is asked of claims first.
 * Never hurts a Restless. Drawn as the item it carries.
 */
public class ClodEntity extends ThrowableItemProjectile {
    public static final float DAMAGE = 3.0F;
    /** How long a knocked-down torch lies before it despawns: 30 minutes. */
    public static final int TORCH_LIFE = 36000;

    public ClodEntity(EntityType<? extends ClodEntity> type, Level level) {
        super(type, level);
    }

    public ClodEntity(Level level, LivingEntity thrower) {
        super(StoryItems.CLOD.get(), thrower, level);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.DIRT;
    }

    @Override
    public void tick() {
        // Torches have no collision box, so the usual hit test flies through them: look along this tick's flight.
        if (!level().isClientSide && !isRemoved()) smashTorches(position(), position().add(getDeltaMovement()));
        if (isRemoved()) return;
        super.tick();
        if (!level().isClientSide && tickCount > 200) discard();
    }

    private void smashTorches(Vec3 from, Vec3 to) {
        double len = from.distanceTo(to);
        int steps = Math.max(1, (int) Math.ceil(len / 0.25));
        BlockPos last = null;
        for (int i = 0; i <= steps; i++) {
            BlockPos p = BlockPos.containing(from.lerp(to, i / (double) steps));
            if (p.equals(last)) continue;
            last = p;
            BlockState s = level().getBlockState(p);
            if (s.getBlock() instanceof BaseTorchBlock && torchLeft() && mayBreak(p)) {
                knockTorch(p, s);
                splat();
                return;
            }
        }
    }

    /** Its Thrower hasn't had its one torch tonight yet (a clod thrown by anything else isn't counted). */
    private boolean torchLeft() {
        return !(getOwner() instanceof ThrowerEntity t) || t.mayKnockTorch();
    }

    /** The torch comes down and lies there for {@link #TORCH_LIFE} ticks, so it can go back up in the morning. */
    private void knockTorch(BlockPos p, BlockState s) {
        if (!(level() instanceof net.minecraft.server.level.ServerLevel sl)) return;
        if (getOwner() instanceof ThrowerEntity t) t.knockedTorch();
        var drops = net.minecraft.world.level.block.Block.getDrops(s, sl, p, null);
        level().destroyBlock(p, false, this);
        for (ItemStack stack : drops) {
            ItemEntity item = new ItemEntity(sl, p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, stack);
            item.lifespan = TORCH_LIFE;
            item.setDefaultPickUpDelay();
            sl.addFreshEntity(item);
        }
    }

    /** Claims and mob griefing, asked for the very block this clod would break, as the clod. */
    private boolean mayBreak(BlockPos p) {
        return com.tmac2k.allclear.entity.ai.BurrowGoal.mayBreakAt(this, p);
    }

    /** Clods hurt players and hostile mobs only: not their own, not armor stands, animals, villagers or our people. */
    public static boolean hurts(Entity e) {
        if (e instanceof RestlessEntity) return false;   // they don't hurt their own
        return e instanceof Player || e instanceof Enemy;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!hurts(result.getEntity())) return;
        result.getEntity().hurt(damageSources().thrown(this, getOwner()), DAMAGE);
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level().isClientSide) return;
        BlockPos p = result.getBlockPos();
        BlockState s = level().getBlockState(p);
        if (s.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_PANES) && mayBreak(p)) {
            level().destroyBlock(p, false, this);
            // The pane comes out whole, to be put back.
            net.minecraft.world.level.block.Block.popResource(level(), p, new ItemStack(s.getBlock().asItem()));
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) splat();
    }

    private void splat() {
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 0.8F, 0.8F);
        level().broadcastEntityEvent(this, (byte) 3);
        discard();
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 3) {
            ItemParticleOption bits = new ItemParticleOption(ParticleTypes.ITEM, getItem());
            for (int i = 0; i < 8; i++) {
                level().addParticle(bits, getX(), getY(), getZ(),
                        (random.nextDouble() - 0.5) * 0.2, random.nextDouble() * 0.2, (random.nextDouble() - 0.5) * 0.2);
            }
        }
    }
}
