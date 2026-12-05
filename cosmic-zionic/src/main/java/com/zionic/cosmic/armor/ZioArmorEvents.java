package com.zionic.cosmic.armor;

import com.zionic.core.energy.ZioReactorMath;
import com.zionic.core.energy.ZioTier;
import com.zionic.cosmic.CosmicZionicMod;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Event handlers for ZioNic modular armor:
 *  - Solaris+ flight + safe flight-flag cleanup
 *  - Entropic/Sgardian relativistic Light-Speed Flight
 *  - Solaris+ passive solar charging
 *  - 90%/99% FE-backed damage shield
 */
@EventBusSubscriber(modid = CosmicZionicMod.MOD_ID)
public final class ZioArmorEvents {
    private static final String FLIGHT_TAG = "zionic_flight_active";
    private static final EquipmentSlot[] ARMOR_SLOTS = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final long FLIGHT_MIN_FE = 1_000L;
    private static final long FLIGHT_TICK_COST = 200L;
    private static final long LIGHTSPEED_TICK_COST = 10_000L;
    private static final long SOLAR_TRICKLE_FE_PER_TICK = 100_000L;
    private static final long SHIELD_FE_PER_HP = 400L;

    private ZioArmorEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        Level level = player.level();
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);

        if (!level.isClientSide()) {
            // Passive solar trickle on Solaris+ armor pieces under bright sky
            if (level.isBrightOutside() && level.canSeeSky(player.blockPosition())) {
                for (EquipmentSlot slot : ARMOR_SLOTS) {
                    ItemStack piece = player.getItemBySlot(slot);
                    if (piece.getItem() instanceof ZioModularArmorItem armor && armor.getTier().isAtLeast(ZioTier.SOLARIS)) {
                        ZioModularArmorItem.insertEnergy(piece, SOLAR_TRICKLE_FE_PER_TICK, false);
                    }
                }
            }

            // Manage flight capability safely via persistent flag
            boolean canFly = chest.getItem() instanceof ZioModularArmorItem chestArmor
                && ZioModularArmorItem.getEnergy(chest) >= FLIGHT_MIN_FE
                && (chestArmor.getTier().isAtLeast(ZioTier.SOLARIS)
                    || ZioModularArmorItem.hasModule(chest, ZioModularArmorItem.MOD_FLIGHT));

            if (!player.isCreative() && !player.isSpectator()) {
                if (canFly) {
                    if (!player.getAbilities().mayfly) {
                        player.getAbilities().mayfly = true;
                        player.onUpdateAbilities();
                    }
                    player.getPersistentData().putBoolean(FLIGHT_TAG, true);
                    if (player.getAbilities().flying) {
                        ZioModularArmorItem.consumeEnergy(chest, FLIGHT_TICK_COST);
                        player.fallDistance = 0.0f;
                    }
                } else if (player.getPersistentData().getBooleanOr(FLIGHT_TAG, false)) {
                    player.getPersistentData().remove(FLIGHT_TAG);
                    if (player.getAbilities().mayfly || player.getAbilities().flying) {
                        player.getAbilities().mayfly = false;
                        player.getAbilities().flying = false;
                        player.onUpdateAbilities();
                    }
                }
            } else {
                player.getPersistentData().remove(FLIGHT_TAG);
            }
        }

        // Relativistic Light-Speed Flight (runs vector math on both sides; drains FE on server)
        if (player.getAbilities().flying && player.isSprinting()
            && chest.getItem() instanceof ZioModularArmorItem chestArmor
            && (chestArmor.getTier().isAtLeast(ZioTier.ENTROPIC)
                || ZioModularArmorItem.hasModule(chest, ZioModularArmorItem.MOD_LIGHTSPEED))
            && ZioModularArmorItem.getEnergy(chest) >= LIGHTSPEED_TICK_COST) {
            if (!level.isClientSide()) {
                ZioModularArmorItem.consumeEnergy(chest, LIGHTSPEED_TICK_COST);
            }
            player.setDeltaMovement(
                ZioReactorMath.computeLightSpeedVelocity(
                    player.getDeltaMovement(),
                    player.getLookAngle(),
                    chestArmor.getTier()
                )
            );
            player.fallDistance = 0.0f;
        }
    }

    @SubscribeEvent
    public static void onLivingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide()) {
            return;
        }
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }

        float damage = event.getAmount();
        if (damage <= 0.0f) {
            return;
        }

        ZioTier highestTier = null;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (piece.getItem() instanceof ZioModularArmorItem armor && ZioModularArmorItem.getEnergy(piece) > 0L) {
                if (highestTier == null || armor.getTier().getLevel() > highestTier.getLevel()) {
                    highestTier = armor.getTier();
                }
            }
        }
        if (highestTier == null) {
            return;
        }

        float absorbRatio = highestTier.isAtLeast(ZioTier.ENTROPIC) ? 0.99f : 0.90f;
        float targetAbsorb = damage * absorbRatio;
        long totalCost = (long) Math.ceil(targetAbsorb * SHIELD_FE_PER_HP);
        long drained = 0L;

        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (drained >= totalCost) {
                break;
            }
            ItemStack piece = player.getItemBySlot(slot);
            if (!(piece.getItem() instanceof ZioModularArmorItem)) {
                continue;
            }
            long available = ZioModularArmorItem.getEnergy(piece);
            if (available <= 0L) {
                continue;
            }
            long pull = Math.min(available, totalCost - drained);
            if (ZioModularArmorItem.consumeEnergy(piece, pull)) {
                drained += pull;
            }
        }

        if (drained > 0L) {
            float absorbed = Math.min(targetAbsorb, (float) drained / (float) SHIELD_FE_PER_HP);
            event.setAmount(Math.max(0.0f, damage - absorbed));
        }
    }
}
