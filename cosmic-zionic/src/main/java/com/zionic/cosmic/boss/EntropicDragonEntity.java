package com.zionic.cosmic.boss;

import com.zionic.core.boss.BossPhaseStateMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * ENTROPIC DRAGON — Colossal (~42m wingspan) Outer End Apex Boss.
 *
 * Visual Canon:
 *  - Obsidian-Purple & Highlight-Violet colossal dragon body
 *  - Incandescent Starlight-White colossal wings, horns & dorsal spines
 *  - Live spinning Singularity Black Hole embedded directly in its chest
 *
 * Signature Attack (Furious Singularity Roar):
 *  1. Positions at arena center (+8m altitude) and spins ferociously in a vortex charging a Black Hole
 *  2. Moves directly BEHIND the charged Black Hole facing the target player
 *  3. Roars to fire the Black Hole, leaving struck victims at exact 1.0F HP (0.5 heart) bypassing armor!
 */
public class EntropicDragonEntity extends Mob implements Enemy {
    public static final int ANIM_IDLE_FLIGHT = 0;
    public static final int ANIM_WING_TEMPEST = 1;
    public static final int ANIM_ABYSSAL_DIVE = 2;
    public static final int ANIM_SINGULARITY_SPIN = 3;
    public static final int ANIM_SINGULARITY_ROAR = 4;

    private static final EntityDataAccessor<Integer> DATA_ANIM_STATE =
        SynchedEntityData.defineId(EntropicDragonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_MOVE_PROGRESS =
        SynchedEntityData.defineId(EntropicDragonEntity.class, EntityDataSerializers.FLOAT);

    private static final BossPhaseStateMachine.MoveSpec MOVE_WING_TEMPEST =
        new BossPhaseStateMachine.MoveSpec("wing_tempest", 24, 24, 18, false);
    private static final BossPhaseStateMachine.MoveSpec MOVE_ABYSSAL_DIVE =
        new BossPhaseStateMachine.MoveSpec("abyssal_dive", 20, 26, 20, false);
    private static final BossPhaseStateMachine.MoveSpec MOVE_SINGULARITY_ROAR =
        new BossPhaseStateMachine.MoveSpec("furious_singularity_roar", 56, 18, 28, false);

    /** Injected by ZioEntities so EntropicDragonEntity remains cleanly decoupled from circular static init. */
    public static BiFunction<ServerLevel, Vec3, SingularityProjectileEntity> SINGULARITY_FACTORY = null;
    public static TriConsumerLoot DEATH_LOOT_CALLBACK = null;

    @FunctionalInterface
    public interface TriConsumerLoot {
        void onBossDefeated(EntropicDragonEntity dragon, ServerLevel level, DamageSource source);
    }

    private final BossPhaseStateMachine fsm = new BossPhaseStateMachine();
    private final ServerBossEvent bossBar = new ServerBossEvent(
        Mth.createInsecureUUID(this.random),
        Component.translatable("entity.cosmiczionic.entropic_dragon"),
        BossEvent.BossBarColor.PURPLE,
        BossEvent.BossBarOverlay.NOTCHED_10
    );

    private BlockPos arenaAnchor = null;
    private UUID activeSingularityId = null;
    private int moveCycleCounter = 0;

    public EntropicDragonEntity(EntityType<? extends EntropicDragonEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.noPhysics = false;
        this.xpReward = 4000;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 2500.0)
            .add(Attributes.ARMOR, 24.0)
            .add(Attributes.ARMOR_TOUGHNESS, 14.0)
            .add(Attributes.ATTACK_DAMAGE, 42.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
            .add(Attributes.FOLLOW_RANGE, 128.0)
            .add(Attributes.MOVEMENT_SPEED, 0.48);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ANIM_STATE, ANIM_IDLE_FLIGHT);
        builder.define(DATA_MOVE_PROGRESS, 0.0f);
    }

    public int getAnimState() {
        return this.entityData.get(DATA_ANIM_STATE);
    }

    public float getMoveProgress() {
        return this.entityData.get(DATA_MOVE_PROGRESS);
    }

    public void setArenaAnchor(BlockPos anchor) {
        this.arenaAnchor = anchor;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());

        if (this.arenaAnchor == null) {
            this.arenaAnchor = this.blockPosition();
        }

        Player nearestPlayer = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), 128.0, true);
        if (nearestPlayer != null) {
            this.setTarget(nearestPlayer);
        }
        LivingEntity target = this.getTarget();

        if (this.getHealth() < this.getMaxHealth() * 0.5f && fsm.getPhase() == 1) {
            fsm.beginPhaseTransition(2, 30);
            level.playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.5f, 0.6f);
        }

        fsm.tick();

        if (fsm.getStage() == BossPhaseStateMachine.CombatStage.IDLE_STALKING) {
            this.entityData.set(DATA_ANIM_STATE, ANIM_IDLE_FLIGHT);
            this.entityData.set(DATA_MOVE_PROGRESS, 0.0f);

            // Majestic orbital flight above arena anchor
            double orbitAngle = (this.tickCount * 0.035);
            Vec3 center = Vec3.atCenterOf(this.arenaAnchor).add(0.0, 12.0, 0.0);
            Vec3 orbitTarget = center.add(Math.cos(orbitAngle) * 18.0, Math.sin(orbitAngle * 2.0) * 2.5, Math.sin(orbitAngle) * 18.0);
            steerSmoothly(orbitTarget, 0.45);

            if (target != null && target.isAlive()) {
                facePosition(target.position());
                BossPhaseStateMachine.MoveSpec chosen = switch (moveCycleCounter % 3) {
                    case 0 -> MOVE_WING_TEMPEST;
                    case 1 -> MOVE_SINGULARITY_ROAR;
                    default -> MOVE_ABYSSAL_DIVE;
                };
                if (fsm.startMove(chosen)) {
                    moveCycleCounter++;
                }
            }
            return;
        }

        BossPhaseStateMachine.MoveSpec move = fsm.getCurrentMove();
        if (move == null) return;
        float progress = (float) fsm.getMoveTick() / (float) Math.max(1, move.totalTicks());
        this.entityData.set(DATA_MOVE_PROGRESS, progress);

        switch (move.id()) {
            case "wing_tempest" -> tickWingTempest(level, target, fsm.getMoveTick());
            case "abyssal_dive" -> tickAbyssalDive(level, target, fsm.getMoveTick());
            case "furious_singularity_roar" -> tickFuriousSingularityRoar(level, target, fsm.getMoveTick());
            default -> this.entityData.set(DATA_ANIM_STATE, ANIM_IDLE_FLIGHT);
        }
    }

    private void tickWingTempest(ServerLevel level, LivingEntity target, int tick) {
        this.entityData.set(DATA_ANIM_STATE, ANIM_WING_TEMPEST);
        setDeltaMovement(getDeltaMovement().scale(0.65));
        if (target != null) facePosition(target.position());

        if (tick == 24 || tick == 36) {
            level.playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.HOSTILE, 2.2f, 0.55f);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 2.0, getZ(), 60, 6.0, 1.5, 6.0, 0.25);
            AABB tempestBox = getBoundingBox().inflate(18.0, 8.0, 18.0);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, tempestBox, v -> v != this && v.isAlive())) {
                e.hurtServer(level, level.damageSources().mobAttack(this), 36.0f);
                Vec3 knock = e.position().subtract(position()).normalize().scale(1.85);
                e.push(knock.x, 0.55, knock.z);
            }
        }
    }

    private void tickAbyssalDive(ServerLevel level, LivingEntity target, int tick) {
        this.entityData.set(DATA_ANIM_STATE, ANIM_ABYSSAL_DIVE);
        if (target != null) {
            if (tick < 20) {
                facePosition(target.position());
                steerSmoothly(target.position().add(0.0, 9.0, 0.0), 0.55);
            } else if (tick == 20) {
                Vec3 diveVec = target.position().subtract(position()).normalize().scale(1.95);
                setDeltaMovement(diveVec);
                level.playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 2.0f, 0.8f);
            } else if (tick < 46) {
                AABB cleave = getBoundingBox().inflate(5.5, 4.0, 5.5);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, cleave, v -> v != this && v.isAlive())) {
                    e.hurtServer(level, level.damageSources().mobAttack(this), 48.0f);
                }
            }
        }
    }

    /**
     * Canonical Signature Attack:
     *  - Ticks 1..40: Positions at arena center, spins ferociously charging a central Black Hole!
     *  - Ticks 41..55: Snaps BEHIND the Black Hole facing the target player!
     *  - Tick 56: Roars and fires the Singularity -> leaves hit players at 1.0F HP!
     */
    private void tickFuriousSingularityRoar(ServerLevel level, LivingEntity target, int tick) {
        Vec3 center = Vec3.atCenterOf(this.arenaAnchor != null ? this.arenaAnchor : blockPosition()).add(0.0, 8.0, 0.0);

        if (tick <= 40) {
            this.entityData.set(DATA_ANIM_STATE, ANIM_SINGULARITY_SPIN);
            steerSmoothly(center, 0.72);
            // Ferocious high-speed spin around center!
            this.setYRot(this.getYRot() + 42.0f);
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();

            if (tick == 2 && SINGULARITY_FACTORY != null) {
                SingularityProjectileEntity orb = SINGULARITY_FACTORY.apply(level, center.add(0.0, -1.5, 0.0));
                if (orb != null) {
                    orb.setOwner(this);
                    if (target != null) orb.setHomingTarget(target);
                    level.addFreshEntity(orb);
                    this.activeSingularityId = orb.getUUID();
                }
            }

            SingularityProjectileEntity orb = getActiveSingularity(level);
            if (orb != null) {
                orb.setPos(center.x, center.y - 1.2, center.z);
                orb.setRadius(0.45f + (tick / 40.0f) * 1.55f);
            }
        } else if (tick < 56) {
            // Move BEHIND the Black Hole aiming straight through the Black Hole toward the target!
            this.entityData.set(DATA_ANIM_STATE, ANIM_SINGULARITY_ROAR);
            Vec3 aimDir = (target != null)
                ? target.getEyePosition().subtract(center).normalize()
                : getLookAngle().normalize();
            if (aimDir.lengthSqr() < 1.0e-4) aimDir = new Vec3(0, 0, 1);

            Vec3 behindPos = center.subtract(aimDir.scale(7.5)).add(0.0, 1.0, 0.0);
            steerSmoothly(behindPos, 0.95);
            facePosition(center.add(aimDir.scale(10.0)));
        } else if (tick == 56) {
            this.entityData.set(DATA_ANIM_STATE, ANIM_SINGULARITY_ROAR);
            level.playSound(null, blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 3.0f, 0.5f);
            level.playSound(null, blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 2.5f, 0.6f);

            SingularityProjectileEntity orb = getActiveSingularity(level);
            if (orb != null) {
                Vec3 targetPos = target != null ? target.getEyePosition() : orb.position().add(getLookAngle().scale(20.0));
                Vec3 launchVel = targetPos.subtract(orb.position()).normalize().scale(2.35);
                if (target != null) orb.setHomingTarget(target);
                orb.launch(launchVel);
                this.activeSingularityId = null;
            }
        }
    }

    private SingularityProjectileEntity getActiveSingularity(ServerLevel level) {
        if (activeSingularityId == null) return null;
        if (level.getEntity(activeSingularityId) instanceof SingularityProjectileEntity sp && sp.isAlive()) {
            return sp;
        }
        return null;
    }

    private void steerSmoothly(Vec3 destination, double maxSpeed) {
        Vec3 delta = destination.subtract(position());
        double dist = delta.length();
        if (dist < 0.25) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        Vec3 desired = delta.scale(Math.min(maxSpeed, dist * 0.25) / dist);
        setDeltaMovement(getDeltaMovement().scale(0.60).add(desired.scale(0.40)));
    }

    private void facePosition(Vec3 targetPos) {
        double dx = targetPos.x - getX();
        double dz = targetPos.z - getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource damageSource, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, damageSource, recentlyHit);
        if (DEATH_LOOT_CALLBACK != null) {
            DEATH_LOOT_CALLBACK.onBossDefeated(this, level, damageSource);
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossBar.removePlayer(player);
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        if (arenaAnchor != null) {
            out.putInt("anchor_x", arenaAnchor.getX());
            out.putInt("anchor_y", arenaAnchor.getY());
            out.putInt("anchor_z", arenaAnchor.getZ());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        if (in.getInt("anchor_x").isPresent()) {
            this.arenaAnchor = new BlockPos(
                in.getIntOr("anchor_x", 0),
                in.getIntOr("anchor_y", 80),
                in.getIntOr("anchor_z", 0)
            );
        }
        if (this.hasCustomName()) {
            this.bossBar.setName(this.getDisplayName());
        }
    }
}
