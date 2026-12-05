package com.zionic.cosmic.boss;

import com.zionic.core.combat.CosmicKillHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * Unstable Singularity Black Hole charged and roared forward by the colossal Entropic Dragon.
 * On impact, bypasses armor and absorption to leave victims at exactly 1.0F HP (half a heart).
 */
public class SingularityProjectileEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_RADIUS =
        SynchedEntityData.defineId(SingularityProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_LAUNCHED =
        SynchedEntityData.defineId(SingularityProjectileEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID ownerUuid = null;
    private UUID homingTargetUuid = null;
    private int lifeTicks = 0;
    private int maxLifeTicks = 180;

    public SingularityProjectileEntity(EntityType<? extends SingularityProjectileEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RADIUS, 0.45f);
        builder.define(DATA_LAUNCHED, false);
    }

    public void setOwner(Entity owner) {
        this.ownerUuid = owner != null ? owner.getUUID() : null;
    }

    public void setHomingTarget(LivingEntity target) {
        this.homingTargetUuid = target != null ? target.getUUID() : null;
    }

    public float getRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public void setRadius(float radius) {
        this.entityData.set(DATA_RADIUS, Math.clamp(radius, 0.25f, 3.0f));
    }

    public boolean isLaunched() {
        return this.entityData.get(DATA_LAUNCHED);
    }

    public void launch(Vec3 velocity) {
        this.entityData.set(DATA_LAUNCHED, true);
        this.setDeltaMovement(velocity);
        this.lifeTicks = 0;
        this.maxLifeTicks = 140;
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;

        if (level().isClientSide()) {
            return;
        }

        ServerLevel serverLevel = (ServerLevel) level();
        if (lifeTicks > maxLifeTicks) {
            discard();
            return;
        }

        if (!isLaunched()) {
            serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(), getZ(), 8, 0.6, 0.6, 0.6, 0.08);
            return;
        }

        // Subtle relativistic steering toward target after roar launch
        if (homingTargetUuid != null && serverLevel.getEntity(homingTargetUuid) instanceof LivingEntity target && target.isAlive()) {
            Vec3 desired = target.getEyePosition().subtract(position()).normalize().scale(2.25);
            setDeltaMovement(getDeltaMovement().scale(0.84).add(desired.scale(0.16)));
        }

        Vec3 vel = getDeltaMovement();
        setPos(getX() + vel.x, getY() + vel.y, getZ() + vel.z);
        serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 6, 0.35, 0.35, 0.35, 0.03);

        double hitRadius = Math.max(2.4, getRadius() * 1.65);
        AABB hitBox = getBoundingBox().inflate(hitRadius);
        List<LivingEntity> victims = serverLevel.getEntitiesOfClass(
            LivingEntity.class,
            hitBox,
            e -> e.isAlive() && !(e instanceof EntropicDragonEntity) && (ownerUuid == null || !ownerUuid.equals(e.getUUID()))
        );

        if (!victims.isEmpty()) {
            detonateOneHealthCollapse(serverLevel, victims);
            discard();
        }
    }

    public void detonateOneHealthCollapse(ServerLevel serverLevel, List<LivingEntity> victims) {
        for (LivingEntity victim : victims) {
            CosmicKillHelper.reduceToOneHealthBypassingArmor(victim);
        }
        serverLevel.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 45, 1.5, 1.5, 1.5, 0.22);
        serverLevel.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.8f, 0.65f);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        setRadius(in.getFloatOr("radius", 0.45f));
        this.entityData.set(DATA_LAUNCHED, in.getBooleanOr("launched", false));
        this.lifeTicks = in.getIntOr("life_ticks", 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        out.putFloat("radius", getRadius());
        out.putBoolean("launched", isLaunched());
        out.putInt("life_ticks", lifeTicks);
    }
}
