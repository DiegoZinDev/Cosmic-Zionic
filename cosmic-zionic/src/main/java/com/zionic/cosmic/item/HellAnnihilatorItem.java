package com.zionic.cosmic.item;

import com.zionic.fx.camera.ZioCameraManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;

/**
 * HELL ANNIHILATOR — The Cosmic Greatsword of Sgardios, The Cosmos Killer.
 *
 * Visual & Lore Canon:
 *  - Pitch-black blade core inscribed with incandescent white runes
 *  - Wreathed in living white flames along its silhouette
 *  - Sharp cutting edge forged from the literal Universe (stars, white holes & black holes)
 *  - Straight twin-pointed crossguard housing an emerald eye with a blinding white pupil
 *  - Cosmic hilt wrapped in white-flaming chains ending in a White-Hole pommel
 */
public class HellAnnihilatorItem extends Item {
    public HellAnnihilatorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(held)) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide()) {
            ZioCameraManager.addTrauma(0.60f);
        } else if (level instanceof ServerLevel serverLevel) {
            Vec3 look = player.getLookAngle();
            Vec3 origin = player.getEyePosition();

            // 12-block Cosmic Annihilation Cleave along player sightline
            for (int step = 2; step <= 12; step += 2) {
                Vec3 point = origin.add(look.scale(step));
                serverLevel.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 16, 0.8, 0.5, 0.8, 0.06);
                serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL, point.x, point.y, point.z, 20, 1.0, 0.6, 1.0, 0.12);
                serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, point.x, point.y, point.z, 8, 0.4, 0.3, 0.4, 0.04);
            }

            AABB cleaveBox = player.getBoundingBox().expandTowards(look.scale(12.0)).inflate(3.5, 2.5, 3.5);
            List<LivingEntity> victims = serverLevel.getEntitiesOfClass(
                LivingEntity.class,
                cleaveBox,
                e -> e != player && e.isAlive() && !player.isAlliedTo(e)
            );

            for (LivingEntity victim : victims) {
                victim.hurtServer(serverLevel, serverLevel.damageSources().fellOutOfWorld(), 320.0f);
                victim.igniteForSeconds(8.0f);
                Vec3 pull = origin.add(look.scale(5.0)).subtract(victim.position()).scale(0.35);
                victim.push(pull.x, 0.35, pull.z);
            }

            serverLevel.playSound(
                null,
                player.blockPosition(),
                SoundEvents.WARDEN_SONIC_BOOM,
                SoundSource.PLAYERS,
                1.0f,
                0.75f
            );
            player.getCooldowns().addCooldown(held, 30);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
        ItemStack stack,
        TooltipContext context,
        TooltipDisplay tooltipDisplay,
        Consumer<Component> tooltipAdder,
        TooltipFlag flag
    ) {
        tooltipAdder.accept(
            Component.translatable("tooltip.cosmiczionic.hell_annihilator.subtitle")
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
        );
        tooltipAdder.accept(
            Component.translatable("tooltip.cosmiczionic.hell_annihilator.lore1")
                .withStyle(ChatFormatting.GRAY)
        );
        tooltipAdder.accept(
            Component.translatable("tooltip.cosmiczionic.hell_annihilator.lore2")
                .withStyle(ChatFormatting.AQUA)
        );
        tooltipAdder.accept(
            Component.translatable("tooltip.cosmiczionic.hell_annihilator.ability")
                .withStyle(ChatFormatting.GOLD)
        );
    }
}
