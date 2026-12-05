package com.zionic.cosmic.dimension;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Dimensional relic dropped by the Entropic Dragon that toggles transit between
 * the Overworld and THE OVERSGARD with a 40-tick cooldown.
 */
public class OversgardKeyItem extends Item {
    public static final int COOLDOWN_TICKS = 40;

    public OversgardKeyItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(held)) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            player.getCooldowns().addCooldown(held, COOLDOWN_TICKS);
            ZioDimensions.teleportToggleOversgard(serverPlayer);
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
            Component.literal("Right-click to warp between the Overworld and The Oversgard.")
                .withStyle(ChatFormatting.LIGHT_PURPLE)
        );
    }
}
