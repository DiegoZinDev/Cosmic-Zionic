package com.zionic.core.combat;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Combat lethality engine for ZioNic's apex bosses:
 *  1. Entropic Dragon's Singularity Roar -> reduces victim to exactly 1.0F HP regardless of max health/armor.
 *  2. Sgardios, The Cosmos Killer's 3 Hit-Kill Attacks -> pierces invulnerability AND Creative Mode,
 *     defensible ONLY via a registered SpectrumShieldProvider (reserved for the future 8-stack
 *     Spectrum Shield module of the Godian MekaSuit).
 */
public final class CosmicKillHelper {
    @FunctionalInterface
    public interface ISpectrumShieldProvider {
        /**
         * @return true if the entity has an active Spectrum Shield (capacity >= 8) capable of absorbing Sgardios's Hit-Kill.
         */
        boolean tryAbsorbCosmosHitKill(LivingEntity victim, String attackId);
    }

    private static final List<ISpectrumShieldProvider> SHIELD_PROVIDERS = new CopyOnWriteArrayList<>();

    private CosmicKillHelper() {}

    public static void registerSpectrumShieldProvider(ISpectrumShieldProvider provider) {
        if (provider != null) {
            SHIELD_PROVIDERS.add(provider);
        }
    }

    /**
     * Entropic Dragon signature projectile effect: strips absorption and leaves target at 1.0F HP (half a heart).
     */
    public static void reduceToOneHealthBypassingArmor(LivingEntity victim) {
        if (victim == null || !victim.isAlive()) return;
        victim.setAbsorptionAmount(0.0f);
        if (victim.getHealth() > 1.0f) {
            victim.setHealth(1.0f);
            victim.hurtMarked = true;
        }
    }

    /**
     * Sgardios, The Cosmos Killer's 3 absolute Hit-Kill attacks (pierces Creative Mode unless Spectrum Shield absorbs it).
     */
    public static boolean executeCosmosHitKill(ServerLevel level, LivingEntity victim, Entity attacker, String attackId) {
        if (victim == null || !victim.isAlive()) return false;

        for (ISpectrumShieldProvider provider : SHIELD_PROVIDERS) {
            if (provider.tryAbsorbCosmosHitKill(victim, attackId)) {
                return false; // Defended by Godian MekaSuit Spectrum Shield (8x)!
            }
        }

        victim.setAbsorptionAmount(0.0f);
        victim.invulnerableTime = 0;
        victim.setHealth(0.0f);
        if (victim instanceof ServerPlayer sp) {
            // Pierces even Creative Mode by invoking die() + kill(ServerLevel) directly
            sp.die(level.damageSources().fellOutOfWorld());
            if (sp.isAlive()) {
                sp.kill(level);
            }
        } else {
            victim.die(level.damageSources().fellOutOfWorld());
            if (victim.isAlive()) {
                victim.kill(level);
            }
        }
        return true;
    }
}
