package com.zionic.cosmic.armor;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Installable upgrade module for ZioModularArmorItem pieces.
 * Right-click while holding modular armor in the other hand or wearing a modular chestplate to install.
 */
public class ZioUpgradeModuleItem extends Item {
    public enum ModuleType {
        SHIELD("mod_shield", "Zio Shield"),
        FLIGHT("mod_flight", "Zio Flight"),
        LIGHTSPEED("mod_lightspeed", "Entropic Lightspeed");

        private final String tagKey;
        private final String displayName;

        ModuleType(String tagKey, String displayName) {
            this.tagKey = tagKey;
            this.displayName = displayName;
        }

        public String tagKey() {
            return tagKey;
        }

        public String displayName() {
            return displayName;
        }
    }

    private final ModuleType moduleType;

    public ZioUpgradeModuleItem(ModuleType moduleType, Properties properties) {
        super(properties);
        this.moduleType = moduleType;
    }

    public ModuleType getModuleType() {
        return moduleType;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack targetArmor = resolveTargetArmor(player, hand);
        if (targetArmor.isEmpty()) {
            return InteractionResult.PASS;
        }

        if (ZioModularArmorItem.hasModule(targetArmor, moduleType.tagKey())) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(
                    Component.literal("[ZioNic Module] " + moduleType.displayName() + " is already installed.")
                        .withStyle(ChatFormatting.YELLOW)
                );
            }
            return InteractionResult.PASS;
        }

        if (!level.isClientSide()) {
            CustomData.update(DataComponents.CUSTOM_DATA, targetArmor, tag -> tag.putBoolean(moduleType.tagKey(), true));
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.55f, 1.45f);
            player.sendOverlayMessage(
                Component.literal("[ZioNic Module] Installed " + moduleType.displayName() + " onto ")
                    .withStyle(ChatFormatting.AQUA)
                    .append(targetArmor.getHoverName().copy().withStyle(ChatFormatting.WHITE))
            );
        }

        return InteractionResult.SUCCESS;
    }

    private static ItemStack resolveTargetArmor(Player player, InteractionHand hand) {
        ItemStack otherHand = hand == InteractionHand.MAIN_HAND ? player.getOffhandItem() : player.getMainHandItem();
        if (otherHand.getItem() instanceof ZioModularArmorItem) {
            return otherHand;
        }
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof ZioModularArmorItem) {
            return chest;
        }
        return ItemStack.EMPTY;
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
            Component.literal("Right-click while wearing ZioNic Chestplate or holding armor in offhand")
                .withStyle(ChatFormatting.GRAY)
        );
    }
}
