package com.zionic.core.boss;

/**
 * Tick-accurate Cataclysm-grade combat state machine used by both the Entropic Dragon and
 * Sgardios, The Cosmos Killer. Eliminates robotic contact-damage AI in favor of telegraphed
 * windups, active hitbox frame windows, and fair counter-attack recovery windows.
 */
public final class BossPhaseStateMachine {
    public enum CombatStage {
        IDLE_STALKING,
        WINDUP_TELEGRAPH,
        ACTIVE_HITBOX,
        RECOVERY_WINDOW,
        PHASE_TRANSITION
    }

    public record MoveSpec(
        String id,
        int windupTicks,
        int activeTicks,
        int recoveryTicks,
        boolean hitKillAttack
    ) {
        public int totalTicks() {
            return windupTicks + activeTicks + recoveryTicks;
        }
    }

    private int phase = 1;
    private CombatStage stage = CombatStage.IDLE_STALKING;
    private MoveSpec currentMove = null;
    private int moveTick = 0;
    private int idleCooldownTicks = 20;

    public int getPhase() { return phase; }
    public CombatStage getStage() { return stage; }
    public MoveSpec getCurrentMove() { return currentMove; }
    public int getMoveTick() { return moveTick; }

    public void beginPhaseTransition(int nextPhase, int cinematicTicks) {
        this.phase = nextPhase;
        this.stage = CombatStage.PHASE_TRANSITION;
        this.currentMove = new MoveSpec("phase_transition_" + nextPhase, cinematicTicks, 0, 10, false);
        this.moveTick = 0;
    }

    public boolean startMove(MoveSpec move) {
        if (stage != CombatStage.IDLE_STALKING || idleCooldownTicks > 0) return false;
        this.currentMove = move;
        this.moveTick = 0;
        this.stage = move.windupTicks() > 0 ? CombatStage.WINDUP_TELEGRAPH : CombatStage.ACTIVE_HITBOX;
        return true;
    }

    public void tick() {
        if (stage == CombatStage.IDLE_STALKING) {
            if (idleCooldownTicks > 0) idleCooldownTicks--;
            return;
        }
        if (currentMove == null) {
            stage = CombatStage.IDLE_STALKING;
            return;
        }

        moveTick++;
        if (stage == CombatStage.PHASE_TRANSITION) {
            if (moveTick >= currentMove.totalTicks()) {
                finishMove(15);
            }
            return;
        }

        if (moveTick < currentMove.windupTicks()) {
            stage = CombatStage.WINDUP_TELEGRAPH;
        } else if (moveTick < currentMove.windupTicks() + currentMove.activeTicks()) {
            stage = CombatStage.ACTIVE_HITBOX;
        } else if (moveTick < currentMove.totalTicks()) {
            stage = CombatStage.RECOVERY_WINDOW;
        } else {
            finishMove(20);
        }
    }

    private void finishMove(int nextIdleCooldown) {
        this.currentMove = null;
        this.moveTick = 0;
        this.stage = CombatStage.IDLE_STALKING;
        this.idleCooldownTicks = nextIdleCooldown;
    }
}
