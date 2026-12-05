package com.zionic.cosmic.item;

import com.zionic.core.energy.ZioTier;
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
 * Runic ZioNic Blade across the 4 official progression tiers (Proto-Zio, Solaris, Entropic, Sgardian ZioNic).
 * Features a right-click Zio-Arc Shockwave scaled by tier.
 */
public class TieredZioSwordItem extends Item {
    private final ZioTier tier;

    public TieredZioSwordItem(ZioTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public ZioTier getTier() {
        return tier;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(held)) {
            return InteractionResult.PASS;
        }

        double range = 4.0 + tier.getLevel() * 2.0;
        float arcDamage = switch (tier) {
            case PROTO_ZIO -> 14.0f;
            case SOLARIS -> 28.0f;
            case ENTROPIC -> 60.0f;
            case SGARDIAN -> 130.0f;
        };
        int cooldownTicks = Math.max(18, 50 - tier.getLevel() * 10);

        if (level.isClientSide()) {
            ZioCameraManager.addTrauma(0.15f + tier.getLevel() * 0.08f);
        } else if (level instanceof ServerLevel serverLevel) {
            Vec3 look = player.getLookAngle();
            Vec3 center = player.position().add(0.0, 1.0, 0.0).add(look.scale(range * 0.55));
            AABB box = new AABB(center, center).inflate(range * 0.65, 2.2, range * 0.65);

            List<LivingEntity> targets = serverLevel.getEntitiesOfClass(
                LivingEntity.class,
                box,
                e -> e != player && e.isAlive() && !player.isAlliedTo(e)
            );
            for (LivingEntity target : targets) {
                target.hurtServer(serverLevel, serverLevel.damageSources().playerAttack(player), arcDamage);
                Vec3 push = target.position().subtract(player.position()).normalize().scale(0.6 + tier.getLevel() * 0.25);
                target.push(push.x, 0.28, push.z);
            }

            serverLevel.sendParticles(
                tier.getLevel() >= 2 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.END_ROD,
                center.x, center.y, center.z,
                18 + tier.getLevel() * 12,
                1.2, 0.4, 1.2,
                0.08
            );
            serverLevel.playSound(
                null,
                player.blockPosition(),
                SoundEvents.TRIDENT_THUNDER.value(),
                SoundSource.PLAYERS,
                0.7f,
                1.35f - tier.getLevel() * 0.12f
            );
            player.getCooldowns().addCooldown(held, cooldownTicks);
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
            Component.translatable("tooltip.cosmiczionic.tier_label", tier.getDisplayName())
                .withStyle(tier.getChatColor())
        );
        tooltipAdder.accept(
            Component.translatable("tooltip.cosmiczionic.zio_sword.ability")
                .withStyle(ChatFormatting.GRAY)
        );
    }
}
