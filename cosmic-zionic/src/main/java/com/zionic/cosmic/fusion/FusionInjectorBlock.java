package com.zionic.cosmic.fusion;

import com.zionic.core.energy.ZioLongEnergyStorage;
import com.zionic.core.energy.ZioTier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 4-Tier ZioNic Fusion Injector pedestal block. Accepts FE cables on all sides and holds 1 reagent item.
 */
public class FusionInjectorBlock extends Block implements EntityBlock {
    private final ZioTier tier;

    public FusionInjectorBlock(ZioTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public ZioTier getTier() {
        return tier;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FusionInjectorBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(
        ItemStack stack,
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        InteractionHand hand,
        BlockHitResult hitResult
    ) {
        if (stack.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!(level.getBlockEntity(pos) instanceof FusionInjectorBlockEntity injector)) {
            return InteractionResult.PASS;
        }

        if (injector.getHeldStack().isEmpty()) {
            if (!level.isClientSide()) {
                ItemStack single = stack.copyWithCount(1);
                injector.setHeldStack(single);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 1.2f);
            }
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        BlockHitResult hitResult
    ) {
        if (!(level.getBlockEntity(pos) instanceof FusionInjectorBlockEntity injector)) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide()) {
            if (player.isShiftKeyDown() || injector.getHeldStack().isEmpty()) {
                long stored = injector.getEnergyStorage().getAmountAsLong();
                long cap = injector.getEnergyStorage().getCapacityAsLong();
                String itemText = injector.getHeldStack().isEmpty()
                    ? "Empty"
                    : injector.getHeldStack().getHoverName().getString();
                player.sendOverlayMessage(
                    Component.literal("[" + tier.getDisplayName() + " Injector] ")
                        .withStyle(tier.getChatColor())
                        .append(Component.literal(ZioLongEnergyStorage.formatCompactFe(stored) + " / " + ZioLongEnergyStorage.formatCompactFe(cap) + " | Item: " + itemText).withStyle(ChatFormatting.WHITE))
                );
            } else {
                ItemStack extracted = injector.extractHeldStack();
                if (!player.getInventory().add(extracted)) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, extracted);
                }
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 0.9f);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        if (level.getBlockEntity(pos) instanceof FusionInjectorBlockEntity injector && !injector.getHeldStack().isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, injector.extractHeldStack());
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
}
