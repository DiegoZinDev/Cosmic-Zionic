package com.zionic.cosmic.boss;

import com.zionic.cosmic.registry.ZioEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * Epic summoning relic that calls an Entropic Dragon 12 blocks ahead/above for testing and boss rematches.
 */
public class EntropicDragonCallerItem extends Item {
    public EntropicDragonCallerItem(Properties properties) {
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

            Vec3 spawnPos = player.position().add(horiz.scale(12.0)).add(0.0, 12.0, 0.0);
            BlockPos anchor = BlockPos.containing(spawnPos.x, player.getY(), spawnPos.z);

            EntropicDragonEntity dragon = new EntropicDragonEntity(ZioEntities.ENTROPIC_DRAGON.get(), serverLevel);
            dragon.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
            dragon.setArenaAnchor(anchor);
            serverLevel.addFreshEntity(dragon);

            serverLevel.playSound(null, player.blockPosition(), SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 1.8f, 0.75f);
            serverLevel.sendParticles(ParticleTypes.END_ROD, spawnPos.x, spawnPos.y, spawnPos.z, 50, 2.0, 2.0, 2.0, 0.15);
            player.sendOverlayMessage(
                Component.literal("Entropic Dragon summoned!")
                    .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)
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
            Component.literal("Right-click to summon the Entropic Dragon 12 blocks ahead.")
                .withStyle(ChatFormatting.LIGHT_PURPLE)
        );
    }
}
