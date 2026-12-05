package com.zionic.cosmic.boss;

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
 * Detached Singularity Black Hole hurled by Sgardios, The Cosmos Killer (or fused at a convergence point).
 */
public class SgardiosSingularityEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_RADIUS =
        SynchedEntityData.defineId(SgardiosSingularityEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_WHITE_HOLE =
        SynchedEntityData.defineId(SgardiosSingularityEntity.class, EntityDataSerializers.BOOLEAN);

    private UUID ownerUuid = null;
    private boolean stationaryWell = false;
    private int lifeTicks = 0;
    private int maxLifeTicks = 100;

    public SgardiosSingularityEntity(EntityType<? extends SgardiosSingularityEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RADIUS, 0.75f);
        builder.define(DATA_WHITE_HOLE, false);
    }

    public void configureProjectile(Entity owner, float radius, int maxTicks) {
        configureProjectile(owner, radius, maxTicks, false);
    }

    public void configureProjectile(Entity owner, float radius, int maxTicks, boolean whiteHole) {
        this.ownerUuid = owner != null ? owner.getUUID() : null;
        this.stationaryWell = false;
        this.lifeTicks = 0;
        this.maxLifeTicks = maxTicks;
        this.entityData.set(DATA_WHITE_HOLE, whiteHole);
        setRadius(radius);
    }

    public void configureConvergenceWell(Entity owner, float radius, boolean whiteHole, int maxTicks) {
        this.ownerUuid = owner != null ? owner.getUUID() : null;
        this.stationaryWell = true;
        this.maxLifeTicks = maxTicks;
        this.entityData.set(DATA_WHITE_HOLE, whiteHole);
        setRadius(radius);
    }

    public float getRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public void setRadius(float r) {
        this.entityData.set(DATA_RADIUS, Math.clamp(r, 0.25f, 8.0f));
    }

    public boolean isWhiteHole() {
        return this.entityData.get(DATA_WHITE_HOLE);
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;
        if (level().isClientSide()) return;

        ServerLevel serverLevel = (ServerLevel) level();
        if (lifeTicks > maxLifeTicks) {
            discard();
            return;
        }

        if (stationaryWell) {
            serverLevel.sendParticles(
                isWhiteHole() ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL,
                getX(), getY(), getZ(),
                14, 1.4, 1.4, 1.4, 0.14
            );
            return;
        }

        Vec3 v = getDeltaMovement();
        setPos(getX() + v.x, getY() + v.y, getZ() + v.z);
        serverLevel.sendParticles(isWhiteHole() ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL,
            getX(), getY(), getZ(), 6, 0.3, 0.3, 0.3, 0.05);

        AABB hit = getBoundingBox().inflate(Math.max(1.8, getRadius() * 1.4));
        List<LivingEntity> victims = serverLevel.getEntitiesOfClass(
            LivingEntity.class,
            hit,
            e -> e.isAlive() && !(e instanceof SgardiosEntity) && (ownerUuid == null || !ownerUuid.equals(e.getUUID()))
        );
        if (!victims.isEmpty()) {
            for (LivingEntity victim : victims) {
                victim.hurtServer(serverLevel, serverLevel.damageSources().fellOutOfWorld(), 75.0f);
                Vec3 pull = position().subtract(victim.position()).normalize().scale(1.1);
                victim.push(pull.x, 0.35, pull.z);
            }
            serverLevel.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 30, 1.1, 1.1, 1.1, 0.18);
            serverLevel.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 1.6f, 0.8f);
            discard();
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        setRadius(in.getFloatOr("radius", 0.75f));
        this.entityData.set(DATA_WHITE_HOLE, in.getBooleanOr("white_hole", false));
        this.stationaryWell = in.getBooleanOr("stationary", false);
        this.lifeTicks = in.getIntOr("life", 0);
        this.maxLifeTicks = in.getIntOr("max_life", 100);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        out.putFloat("radius", getRadius());
        out.putBoolean("white_hole", isWhiteHole());
        out.putBoolean("stationary", stationaryWell);
        out.putInt("life", lifeTicks);
        out.putInt("max_life", maxLifeTicks);
    }
}
