package com.zionic.cosmic.armor;

import com.zionic.core.energy.ZioLongEnergyStorage;
import com.zionic.core.energy.ZioTier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.function.Consumer;

/**
 * 4-Tier Modular ZioNic Armor piece with 64-bit CustomData FE buffer and installable modules.
 */
public class ZioModularArmorItem extends Item {
    public static final String ENERGY_TAG = "zio_fe";
    public static final String MOD_SHIELD = ZioUpgradeModuleItem.ModuleType.SHIELD.tagKey();
    public static final String MOD_FLIGHT = ZioUpgradeModuleItem.ModuleType.FLIGHT.tagKey();
    public static final String MOD_LIGHTSPEED = ZioUpgradeModuleItem.ModuleType.LIGHTSPEED.tagKey();

    private final ZioTier tier;
    private final ArmorType armorType;

    public ZioModularArmorItem(ZioTier tier, ArmorType armorType, Properties properties) {
        super(properties);
        this.tier = tier;
        this.armorType = armorType;
    }

    public ZioTier getTier() {
        return tier;
    }

    public ArmorType getArmorType() {
        return armorType;
    }

    public long getMaxEnergy() {
        return Math.max(1L, tier.getBaseBufferCapacity() / 4L);
    }

    public static long getMaxEnergy(ItemStack stack) {
        return stack.getItem() instanceof ZioModularArmorItem armor ? armor.getMaxEnergy() : 0L;
    }

    public static long getEnergy(ItemStack stack) {
        if (!(stack.getItem() instanceof ZioModularArmorItem armor)) {
            return 0L;
        }
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        long max = armor.getMaxEnergy();
        return Math.clamp(tag.getLong(ENERGY_TAG).orElse(max / 2L), 0L, max);
    }

    public static void setEnergy(ItemStack stack, long fe) {
        if (!(stack.getItem() instanceof ZioModularArmorItem armor)) {
            return;
        }
        long clamped = Math.clamp(fe, 0L, armor.getMaxEnergy());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(ENERGY_TAG, clamped));
    }

    public static long insertEnergy(ItemStack stack, long amount, boolean simulate) {
        if (amount <= 0L || !(stack.getItem() instanceof ZioModularArmorItem armor)) {
            return 0L;
        }
        long current = getEnergy(stack);
        long max = armor.getMaxEnergy();
        long accepted = Math.min(amount, Math.max(0L, max - current));
        if (accepted > 0L && !simulate) {
            setEnergy(stack, current + accepted);
        }
        return accepted;
    }

    public static boolean consumeEnergy(ItemStack stack, long amount) {
        if (amount <= 0L) {
            return true;
        }
        long current = getEnergy(stack);
        if (current < amount) {
            return false;
        }
        setEnergy(stack, current - amount);
        return true;
    }

    public static boolean hasModule(ItemStack stack, String moduleKey) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBooleanOr(moduleKey, false);
    }

    public static EnergyHandler createItemEnergyHandler(ItemAccess itemAccess) {
        return new ArmorEnergyHandler(itemAccess);
    }

    @Override
    public void appendHoverText(
        ItemStack stack,
        TooltipContext context,
        TooltipDisplay tooltipDisplay,
        Consumer<Component> tooltipAdder,
        TooltipFlag flag
    ) {
        long fe = getEnergy(stack);
        long maxFe = getMaxEnergy();
        tooltipAdder.accept(
            Component.translatable("tooltip.cosmiczionic.tier_label", tier.getDisplayName())
                .withStyle(tier.getChatColor())
        );
        tooltipAdder.accept(
            Component.translatable("tooltip.cosmiczionic.armor.energy")
                .withStyle(ChatFormatting.AQUA)
                .append(Component.literal(" (" + ZioLongEnergyStorage.formatCompactFe(fe)
                    + " / " + ZioLongEnergyStorage.formatCompactFe(maxFe) + ")").withStyle(ChatFormatting.GRAY))
        );
        if (hasModule(stack, MOD_SHIELD)) {
            tooltipAdder.accept(Component.literal("+ Zio Shield Module").withStyle(ChatFormatting.GREEN));
        }
        if (hasModule(stack, MOD_FLIGHT)) {
            tooltipAdder.accept(Component.literal("+ Zio Flight Module").withStyle(ChatFormatting.GOLD));
        }
        if (tier.isAtLeast(ZioTier.ENTROPIC) || hasModule(stack, MOD_LIGHTSPEED)) {
            tooltipAdder.accept(
                Component.translatable("tooltip.cosmiczionic.armor.lightspeed")
                    .withStyle(ChatFormatting.LIGHT_PURPLE)
            );
        }
    }

    private static final class ArmorEnergyHandler implements EnergyHandler {
        private final ItemAccess itemAccess;
        private final Item validItem;
        private final long maxPerItem;
        private final long maxTransfer;

        private ArmorEnergyHandler(ItemAccess itemAccess) {
            this.itemAccess = itemAccess;
            Item item = itemAccess.getResource().getItem();
            this.validItem = item;
            if (item instanceof ZioModularArmorItem armor) {
                this.maxPerItem = armor.getMaxEnergy();
                this.maxTransfer = armor.getTier().getMaxTransferPerTick();
            } else {
                this.maxPerItem = 0L;
                this.maxTransfer = 0L;
            }
        }

        private long readEnergy(ItemResource resource) {
            if (!resource.is(validItem) || maxPerItem <= 0L) {
                return 0L;
            }
            CompoundTag tag = resource.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            return Math.clamp(tag.getLong(ENERGY_TAG).orElse(maxPerItem / 2L), 0L, maxPerItem);
        }

        private ItemResource withEnergy(ItemResource resource, long newEnergy) {
            CompoundTag tag = resource.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            tag.putLong(ENERGY_TAG, Math.clamp(newEnergy, 0L, maxPerItem));
            return resource.with(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }

        @Override
        public long getAmountAsLong() {
            return (long) itemAccess.getAmount() * readEnergy(itemAccess.getResource());
        }

        @Override
        public long getCapacityAsLong() {
            if (!itemAccess.getResource().is(validItem)) {
                return 0L;
            }
            return (long) itemAccess.getAmount() * maxPerItem;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            int accessAmount = itemAccess.getAmount();
            if (accessAmount <= 0 || maxPerItem <= 0L) {
                return 0;
            }
            ItemResource resource = itemAccess.getResource();
            if (!resource.is(validItem)) {
                return 0;
            }
            long current = readEnergy(resource);
            long perItemLimit = Math.min(maxTransfer, amount / accessAmount);
            int insertedPerItem = (int) Math.min(perItemLimit, Math.max(0L, maxPerItem - current));
            if (insertedPerItem <= 0) {
                return 0;
            }
            ItemResource updated = withEnergy(resource, current + insertedPerItem);
            return insertedPerItem * itemAccess.exchange(updated, accessAmount, transaction);
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            int accessAmount = itemAccess.getAmount();
            if (accessAmount <= 0 || maxPerItem <= 0L) {
                return 0;
            }
            ItemResource resource = itemAccess.getResource();
            if (!resource.is(validItem)) {
                return 0;
            }
            long current = readEnergy(resource);
            long perItemLimit = Math.min(maxTransfer, amount / accessAmount);
            int extractedPerItem = (int) Math.min(perItemLimit, current);
            if (extractedPerItem <= 0) {
                return 0;
            }
            ItemResource updated = withEnergy(resource, current - extractedPerItem);
            return extractedPerItem * itemAccess.exchange(updated, accessAmount, transaction);
        }
    }
}
