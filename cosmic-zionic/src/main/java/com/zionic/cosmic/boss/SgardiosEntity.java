package com.zionic.cosmic.boss;

import com.zionic.core.boss.BossPhaseStateMachine;
import com.zionic.core.combat.CosmicKillHelper;
import com.zionic.core.energy.ZioReactorMath;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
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
 * SGARDIOS, THE COSMOS KILLER — 10-Meter Final Boss of Cosmic Zionic (The Oversgard).
 *
 * Canonical Design:
 *  - 10m Cosmic Knight in Highlight-Purple (#7B2CBF) armor etched with glowing Golden-Amber (#FFB300) runes
 *  - Horned knight helm with faceless pitch-black T-cross visor shadow
 *  - Flowing Universe Cape (living cosmos of stars & galaxies)
 *  - Wields HELL ANNIHILATOR (white flames, black runic core, Universe sharp edge, emerald eye crossguard)
 *  - 4 Orbiting Singularity Black Holes behind his shoulders
 *
 * 3 Creative-Piercing Hit-Kill Attacks (defensible ONLY by future 8-stack Godian MekaSuit Spectrum Shield):
 *  1. QUAD_SINGULARITY_CONVERGENCE: Fuses all 4 Black Holes into a singularity pulling players at 1.65 b/t
 *     (escapable via Entropic Light-Speed Flight at 2.45+ b/t!). Lethal event horizon = Creative Hit-Kill!
 *  2. HELL_ANNIHILATOR_CHARGE: White-flaming cosmic dash cleave across the arena = Creative Hit-Kill!
 *  3. WHITE_HOLE_CATACLYSM: 22m dimensional White-Hole arena collapse = Creative Hit-Kill!
 */
public class SgardiosEntity extends Mob implements Enemy {
    public static final int ANIM_IDLE_STANCE = 0;
    public static final int ANIM_SINGULARITY_THROW = 1;
    public static final int ANIM_SWORD_COMBO = 2;
    public static final int ANIM_HITKILL_CONVERGENCE = 3;
    public static final int ANIM_HITKILL_ANNIHILATOR_CHARGE = 4;
    public static final int ANIM_HITKILL_WHITE_HOLE = 5;

    private static final EntityDataAccessor<Integer> DATA_ANIM_STATE =
        SynchedEntityData.defineId(SgardiosEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_MOVE_PROGRESS =
        SynchedEntityData.defineId(SgardiosEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_ORBITING_ORBS =
        SynchedEntityData.defineId(SgardiosEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_CONVERGENCE_X =
        SynchedEntityData.defineId(SgardiosEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CONVERGENCE_Y =
        SynchedEntityData.defineId(SgardiosEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_CONVERGENCE_Z =
        SynchedEntityData.defineId(SgardiosEntity.class, EntityDataSerializers.FLOAT);

    private static final BossPhaseStateMachine.MoveSpec MOVE_SINGULARITY_THROW =
        new BossPhaseStateMachine.MoveSpec("singularity_throw", 18, 16, 16, false);
    private static final BossPhaseStateMachine.MoveSpec MOVE_SWORD_COMBO =
        new BossPhaseStateMachine.MoveSpec("annihilator_combo", 16, 30, 18, false);
    private static final BossPhaseStateMachine.MoveSpec MOVE_QUAD_CONVERGENCE =
        new BossPhaseStateMachine.MoveSpec("quad_singularity_convergence", 30, 60, 25, true);
    private static final BossPhaseStateMachine.MoveSpec MOVE_ANNIHILATOR_CHARGE =
        new BossPhaseStateMachine.MoveSpec("hell_annihilator_charge", 36, 18, 24, true);
    private static final BossPhaseStateMachine.MoveSpec MOVE_WHITE_HOLE_CATACLYSM =
        new BossPhaseStateMachine.MoveSpec("white_hole_cataclysm", 55, 16, 30, true);

    public static BiFunction<ServerLevel, Vec3, SgardiosSingularityEntity> SINGULARITY_FACTORY = null;
    public static TriConsumerSgardiosLoot DEATH_LOOT_CALLBACK = null;

    @FunctionalInterface
    public interface TriConsumerSgardiosLoot {
        void onDefeated(SgardiosEntity sgardios, ServerLevel level, DamageSource source);
    }

    private final BossPhaseStateMachine fsm = new BossPhaseStateMachine();
    private final ServerBossEvent bossBar;

    private Vec3 convergencePoint = Vec3.ZERO;
    private Vec3 chargeDirection = new Vec3(0, 0, 1);
    private UUID activeWellUuid = null;
    private int attackRotation = 0;

    public SgardiosEntity(EntityType<? extends SgardiosEntity> type, Level level) {
        super(type, level);
        this.xpReward = 25000;
        this.bossBar = new ServerBossEvent(
            Mth.createInsecureUUID(this.random),
            Component.translatable("entity.cosmiczionic.sgardios"),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.NOTCHED_20
        );
        this.bossBar.setDarkenScreen(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 10000.0)
            .add(Attributes.ARMOR, 30.0)
            .add(Attributes.ARMOR_TOUGHNESS, 20.0)
            .add(Attributes.ATTACK_DAMAGE, 95.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
            .add(Attributes.FOLLOW_RANGE, 128.0)
            .add(Attributes.MOVEMENT_SPEED, 0.38)
            .add(Attributes.STEP_HEIGHT, 2.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ANIM_STATE, ANIM_IDLE_STANCE);
        builder.define(DATA_MOVE_PROGRESS, 0.0f);
        builder.define(DATA_ORBITING_ORBS, 4);
        builder.define(DATA_CONVERGENCE_X, 0.0f);
        builder.define(DATA_CONVERGENCE_Y, 0.0f);
        builder.define(DATA_CONVERGENCE_Z, 0.0f);
    }

    public int getAnimState() { return this.entityData.get(DATA_ANIM_STATE); }
    public float getMoveProgress() { return this.entityData.get(DATA_MOVE_PROGRESS); }
    public int getOrbitingOrbCount() { return this.entityData.get(DATA_ORBITING_ORBS); }
    public Vec3 getConvergencePoint() {
        return new Vec3(this.entityData.get(DATA_CONVERGENCE_X), this.entityData.get(DATA_CONVERGENCE_Y), this.entityData.get(DATA_CONVERGENCE_Z));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        this.bossBar.setProgress(this.getHealth() / this.getMaxHealth());

        // Find any nearby player INCLUDING Creative Mode challengers within 96m if already engaged or within 48m!
        Player nearest = findNearestChallenger(level, 80.0);
        if (nearest != null) {
            this.setTarget(nearest);
        }
        LivingEntity target = this.getTarget();

        if (this.getHealth() < this.getMaxHealth() * 0.55f && fsm.getPhase() == 1) {
            fsm.beginPhaseTransition(2, 35);
            level.playSound(null, blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 3.0f, 0.5f);
            broadcastArenaWarning(level, Component.translatable("message.cosmiczionic.sgardios.phase2").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        }

        fsm.tick();

        if (fsm.getStage() == BossPhaseStateMachine.CombatStage.IDLE_STALKING) {
            this.entityData.set(DATA_ANIM_STATE, ANIM_IDLE_STANCE);
            this.entityData.set(DATA_MOVE_PROGRESS, 0.0f);
            this.entityData.set(DATA_ORBITING_ORBS, 4);

            if (target != null && target.isAlive()) {
                faceTarget(target.position());
                double dist = distanceTo(target);
                if (dist > 7.5) {
                    Vec3 step = target.position().subtract(position()).normalize().scale(0.36);
                    setDeltaMovement(step.x, getDeltaMovement().y, step.z);
                }

                BossPhaseStateMachine.MoveSpec nextMove = selectNextMove();
                if (fsm.startMove(nextMove)) {
                    attackRotation++;
                }
            }
            return;
        }

        BossPhaseStateMachine.MoveSpec move = fsm.getCurrentMove();
        if (move == null) return;
        this.entityData.set(DATA_MOVE_PROGRESS, (float) fsm.getMoveTick() / (float) Math.max(1, move.totalTicks()));

        switch (move.id()) {
            case "singularity_throw" -> executeSingularityThrow(level, target, fsm.getMoveTick());
            case "annihilator_combo" -> executeAnnihilatorCombo(level, target, fsm.getMoveTick());
            case "quad_singularity_convergence" -> executeQuadConvergenceHitKill(level, target, fsm.getMoveTick());
            case "hell_annihilator_charge" -> executeAnnihilatorChargeHitKill(level, target, fsm.getMoveTick());
            case "white_hole_cataclysm" -> executeWhiteHoleCataclysmHitKill(level, target, fsm.getMoveTick());
            default -> this.entityData.set(DATA_ANIM_STATE, ANIM_IDLE_STANCE);
        }
    }

    private BossPhaseStateMachine.MoveSpec selectNextMove() {
        int slot = attackRotation % (fsm.getPhase() >= 2 ? 5 : 4);
        return switch (slot) {
            case 0 -> MOVE_SWORD_COMBO;
            case 1 -> MOVE_SINGULARITY_THROW;
            case 2 -> MOVE_QUAD_CONVERGENCE;
            case 3 -> MOVE_ANNIHILATOR_CHARGE;
            default -> MOVE_WHITE_HOLE_CATACLYSM;
        };
    }

    /** Regular Move 1: Launches 1 of the 4 orbiting Singularity Black Holes. */
    private void executeSingularityThrow(ServerLevel level, LivingEntity target, int tick) {
        this.entityData.set(DATA_ANIM_STATE, ANIM_SINGULARITY_THROW);
        if (target != null) faceTarget(target.position());

        if (tick == 18 && SINGULARITY_FACTORY != null) {
            this.entityData.set(DATA_ORBITING_ORBS, 3);
            Vec3 spawn = position().add(0.0, 7.5, 0.0);
            SgardiosSingularityEntity orb = SINGULARITY_FACTORY.apply(level, spawn);
            if (orb != null) {
                orb.configureProjectile(this, 0.95f, 100);
                Vec3 aim = (target != null ? target.getEyePosition() : spawn.add(getLookAngle().scale(20.0)))
                    .subtract(spawn).normalize().scale(2.15);
                orb.setDeltaMovement(aim);
                level.addFreshEntity(orb);
                level.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.0f, 0.85f);
            }
        } else if (tick >= 42) {
            this.entityData.set(DATA_ORBITING_ORBS, 4);
        }
    }

    /** Regular Move 2: 3-hit sweeping Hell Annihilator combo with white cosmic flames. */
    private void executeAnnihilatorCombo(ServerLevel level, LivingEntity target, int tick) {
        this.entityData.set(DATA_ANIM_STATE, ANIM_SWORD_COMBO);
        if (target != null && tick < 40) {
            faceTarget(target.position());
            Vec3 lunge = target.position().subtract(position()).normalize().scale(0.45);
            setDeltaMovement(lunge.x, getDeltaMovement().y, lunge.z);
        }
        if (tick == 18 || tick == 28 || tick == 38) {
            level.playSound(null, blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 1.8f, 0.7f);
            Vec3 sweepCenter = position().add(getLookAngle().scale(4.5)).add(0.0, 3.0, 0.0);
            level.sendParticles(ParticleTypes.END_ROD, sweepCenter.x, sweepCenter.y, sweepCenter.z, 35, 2.5, 1.2, 2.5, 0.12);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sweepCenter.x, sweepCenter.y, sweepCenter.z, 30, 2.5, 1.2, 2.5, 0.08);
            AABB hit = new AABB(sweepCenter, sweepCenter).inflate(5.5, 4.5, 5.5);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, hit, v -> v != this && v.isAlive())) {
                e.hurtServer(level, level.damageSources().mobAttack(this), 85.0f);
            }
        }
    }

    /**
     * HIT-KILL #1: QUAD-SINGULARITY SINGULARITY CONVERGENCE.
     * Throws all 4 Black Holes to 1 point, fuses them, and sucks players in at 1.65 b/t
     * (escapable via Entropic Light-Speed Flight!). Touching the 3.6m core kills even in Creative Mode!
     */
    public void executeQuadConvergenceHitKill(ServerLevel level, LivingEntity target, int tick) {
        this.entityData.set(DATA_ANIM_STATE, ANIM_HITKILL_CONVERGENCE);
        this.entityData.set(DATA_ORBITING_ORBS, 0);

        if (tick == 1) {
            this.convergencePoint = (target != null ? target.position() : position().add(getLookAngle().scale(12.0))).add(0.0, 2.2, 0.0);
            this.entityData.set(DATA_CONVERGENCE_X, (float) convergencePoint.x);
            this.entityData.set(DATA_CONVERGENCE_Y, (float) convergencePoint.y);
            this.entityData.set(DATA_CONVERGENCE_Z, (float) convergencePoint.z);
            broadcastArenaWarning(level, Component.translatable("message.cosmiczionic.sgardios.hitkill_convergence").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            level.playSound(null, BlockPos.containing(convergencePoint), SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 2.5f, 0.55f);
        }
        if (tick == 20) {
            if (SINGULARITY_FACTORY != null) {
                SgardiosSingularityEntity well = SINGULARITY_FACTORY.apply(level, convergencePoint);
                if (well != null) {
                    well.configureConvergenceWell(this, 3.4f, false, 88);
                    level.addFreshEntity(well);
                    this.activeWellUuid = well.getUUID();
                }
            }
        }

        if (tick >= 20 && tick <= 88) {
            AABB pullZone = new AABB(convergencePoint, convergencePoint).inflate(32.0);
            List<LivingEntity> pulled = level.getEntitiesOfClass(LivingEntity.class, pullZone, v -> v != this && v.isAlive());
            for (LivingEntity victim : pulled) {
                Vec3 pull = ZioReactorMath.computeSingularityPull(
                    victim.position(),
                    convergencePoint,
                    32.0,
                    ZioReactorMath.SGARDIOS_SINGULARITY_PULL_BPT
                );
                victim.setDeltaMovement(victim.getDeltaMovement().add(pull.scale(0.55)));
                victim.hurtMarked = true;
                if (victim instanceof ServerPlayer sp) {
                    sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
                }

                // Lethal Fused Event Horizon (after 30-tick windup) -> Creative-Piercing Hit-Kill!
                if (tick >= 30 && victim.position().distanceTo(convergencePoint) <= 3.6) {
                    CosmicKillHelper.executeCosmosHitKill(level, victim, this, "quad_singularity_convergence");
                }
            }
        }

        if (tick >= 90) {
            this.entityData.set(DATA_ORBITING_ORBS, 4);
        }
    }

    /**
     * HIT-KILL #2: HELL ANNIHILATOR COSMIC CHARGE.
     * Charges Hell Annihilator in white flames for 36 ticks, then dashes 28m cleaving the cosmos (Creative Hit-Kill).
     */
    public void executeAnnihilatorChargeHitKill(ServerLevel level, LivingEntity target, int tick) {
        this.entityData.set(DATA_ANIM_STATE, ANIM_HITKILL_ANNIHILATOR_CHARGE);

        if (tick == 1) {
            broadcastArenaWarning(level, Component.translatable("message.cosmiczionic.sgardios.hitkill_charge").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            level.playSound(null, blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 2.5f, 0.5f);
        }

        if (tick <= 34) {
            setDeltaMovement(0.0, getDeltaMovement().y, 0.0);
            if (target != null) {
                faceTarget(target.position());
                Vec3 flat = target.position().subtract(position());
                flat = new Vec3(flat.x, 0.0, flat.z);
                if (flat.lengthSqr() > 1.0e-4) {
                    this.chargeDirection = flat.normalize();
                }
            }
            level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 5.0, getZ(), 18, 1.5, 2.5, 1.5, 0.15);
        } else if (tick >= 36 && tick < 54) {
            // Blazing 28m dash across 18 ticks (~1.65 b/t)
            Vec3 dashVel = this.chargeDirection.scale(1.65);
            setPos(getX() + dashVel.x, getY(), getZ() + dashVel.z);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 4.0, getZ(), 28, 2.2, 3.0, 2.2, 0.12);
            if (tick == 36) {
                level.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 3.0f, 0.6f);
            }

            AABB cleaveBox = getBoundingBox().inflate(3.2, 1.5, 3.2);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, cleaveBox, v -> v != this && v.isAlive())) {
                CosmicKillHelper.executeCosmosHitKill(level, victim, this, "hell_annihilator_charge");
            }
        }
    }

    /**
     * HIT-KILL #3: WHITE-HOLE CATACLYSM COLLAPSE (Phase 2 Ultimate).
     * 55-tick telegraphed White-Hole expansion, followed by a 22m Creative-Piercing dimensional collapse!
     */
    public void executeWhiteHoleCataclysmHitKill(ServerLevel level, LivingEntity target, int tick) {
        this.entityData.set(DATA_ANIM_STATE, ANIM_HITKILL_WHITE_HOLE);
        setDeltaMovement(0.0, getDeltaMovement().y, 0.0);

        if (tick == 1) {
            broadcastArenaWarning(level, Component.translatable("message.cosmiczionic.sgardios.hitkill_whitehole").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
            level.playSound(null, blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 3.0f, 1.4f);
            if (SINGULARITY_FACTORY != null) {
                SgardiosSingularityEntity whiteWell = SINGULARITY_FACTORY.apply(level, position().add(0.0, 4.5, 0.0));
                if (whiteWell != null) {
                    whiteWell.configureConvergenceWell(this, 4.8f, true, 70);
                    level.addFreshEntity(whiteWell);
                    this.activeWellUuid = whiteWell.getUUID();
                }
            }
        } else if (tick < 55) {
            level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 4.5, getZ(), 25, 8.0, 4.0, 8.0, 0.25);
        } else if (tick == 55) {
            level.playSound(null, blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 4.0f, 0.5f);
            level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 3.0, getZ(), 180, 14.0, 6.0, 14.0, 0.55);
            if (target != null && target.isAlive() && SINGULARITY_FACTORY != null) {
                Vec3 origin = position().add(0.0, 6.5, 0.0);
                SgardiosSingularityEntity sun = SINGULARITY_FACTORY.apply(level, origin);
                if (sun != null) {
                    sun.configureProjectile(this, 2.1f, 90, true);
                    sun.setDeltaMovement(target.getEyePosition().subtract(origin).normalize().scale(1.6));
                    level.addFreshEntity(sun);
                }
            }

            AABB blast = new AABB(position(), position()).inflate(22.0, 14.0, 22.0);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, blast, v -> v != this && v.isAlive() && v.distanceTo(this) <= 22.0f)) {
                CosmicKillHelper.executeCosmosHitKill(level, victim, this, "white_hole_cataclysm");
            }
        }
    }

    private Player findNearestChallenger(ServerLevel level, double maxDist) {
        Player best = null;
        double bestDistSq = maxDist * maxDist;
        for (ServerPlayer sp : level.players()) {
            if (!sp.isAlive() || sp.isSpectator()) continue;
            double d = sp.distanceToSqr(this);
            if (d < bestDistSq) {
                bestDistSq = d;
                best = sp;
            }
        }
        return best;
    }

    private void broadcastArenaWarning(ServerLevel level, Component msg) {
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(this) <= 128.0 * 128.0) {
                sp.sendOverlayMessage(msg);
            }
        }
    }

    private void faceTarget(Vec3 targetPos) {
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
            DEATH_LOOT_CALLBACK.onDefeated(this, level, damageSource);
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
        out.putInt("attack_rot", this.attackRotation);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        this.attackRotation = in.getIntOr("attack_rot", 0);
        if (this.hasCustomName()) {
            this.bossBar.setName(this.getDisplayName());
        }
    }
}
