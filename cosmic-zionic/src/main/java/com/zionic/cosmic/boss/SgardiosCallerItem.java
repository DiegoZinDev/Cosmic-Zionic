package com.zionic.cosmic.boss;

import com.zionic.cosmic.registry.ZioEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * Crest of Sgardios — epic summoning relic that calls Sgardios, The Cosmos Killer
 * 10 blocks ahead for testing and boss rematches.
 */
public class SgardiosCallerItem extends Item {
    public SgardiosCallerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(held)) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            Vec3 look = player.getLookAngle();
            Vec3 horiz = new Vec3(look.x, 0.0, look.z);
            if (horiz.lengthSqr() < 1.0e-4) {
                horiz = new Vec3(0.0, 0.0, 1.0);
            } else {
                horiz = horiz.normalize();
            }

            Vec3 spawnPos = player.position().add(horiz.scale(10.0));
            SgardiosEntity boss = new SgardiosEntity(ZioEntities.SGARDIOS.get(), serverLevel);
            float faceYaw = (float) (Mth.atan2(player.getZ() - spawnPos.z, player.getX() - spawnPos.x) * (180.0 / Math.PI)) - 90.0f;
            boss.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
            boss.setYRot(faceYaw);
            boss.yBodyRot = faceYaw;
            boss.yHeadRot = faceYaw;
            serverLevel.addFreshEntity(boss);

            serverLevel.playSound(null, player.blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 2.5f, 0.55f);
            serverLevel.sendParticles(ParticleTypes.END_ROD, spawnPos.x, spawnPos.y + 5.0, spawnPos.z, 90, 2.2, 4.0, 2.2, 0.2);
            player.sendOverlayMessage(
                Component.translatable("message.cosmiczionic.sgardios.summon")
                    .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
            );
            player.getCooldowns().addCooldown(held, 40);
        }

        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
        ItemStack stack,
        TooltipContext context,
        TooltipDisplay display,
        Consumer<Component> tooltipAdder,
        TooltipFlag flag
    ) {
        tooltipAdder.accept(
            Component.literal("Right-click to summon Sgardios, The Cosmos Killer 10 blocks ahead.")
                .withStyle(ChatFormatting.LIGHT_PURPLE)
        );
    }
}
