package com.zionic.cosmic.energy;

import com.zionic.cosmic.registry.ZioBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class EnergyCoreBlock extends Block implements EntityBlock {
    private final int tier;
    public EnergyCoreBlock(int tier, Properties properties) { super(properties); this.tier = tier; }
    public int tier() { return tier; }
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new EnergyCoreBlockEntity(pos, state); }
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return !level.isClientSide() && type == ZioBlockEntities.ENERGY_CORE.get()
            ? (l, p, s, be) -> ((EnergyCoreBlockEntity) be).serverTick() : null;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EnergyCoreBlockEntity core)
            player.sendOverlayMessage(Component.translatable("message.cosmiczionic.energy_core",
                tier, core.formed() ? "ON" : "OFF", core.energy().getBigEnergyStored().toString(), core.energy().getBigMaxCapacity().toString()));
        return InteractionResult.SUCCESS;
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EnergyCoreBlockEntity core) {
            var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            try {
                var total = new java.math.BigInteger(tag.getStringOr("stored_energy", "0"));
                if (total.signum() < 0) return;
                core.restoreEnergy(total);
            } catch (NumberFormatException ignored) { }
        }
    }
}
