package com.zionic.cosmic.fusion;

import com.zionic.cosmic.registry.ZioBlockEntities;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Central ZioNic Fusion Core block. Coordinates nearby Fusion Injectors and renders 3D plasma convergence beams.
 */
public class FusionCoreBlock extends Block implements EntityBlock {
    public FusionCoreBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FusionCoreBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ZioBlockEntities.FUSION_CORE.get()) {
            return null;
        }
        return level.isClientSide()
            ? (lvl, pos, st, be) -> ((FusionCoreBlockEntity) be).clientTick()
            : (lvl, pos, st, be) -> ((FusionCoreBlockEntity) be).serverTick((ServerLevel) lvl);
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
        if (!(level.getBlockEntity(pos) instanceof FusionCoreBlockEntity core)) {
            return InteractionResult.PASS;
        }

        if (!core.isCrafting() && core.getCatalystStack().isEmpty()) {
            if (!level.isClientSide()) {
                core.setCatalystStack(stack.copyWithCount(1));
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.7f, 1.3f);
                core.tryStartFusion(player);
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
        if (!(level.getBlockEntity(pos) instanceof FusionCoreBlockEntity core)) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide()) {
            if (core.isCrafting()) {
                core.sendStatusMessage(player);
            } else if (!core.getCatalystStack().isEmpty()) {
                if (!player.isShiftKeyDown() && core.tryStartFusion(player)) {
                    return InteractionResult.SUCCESS;
                }
                ItemStack extracted = core.extractCatalystStack();
                if (!player.getInventory().add(extracted)) {
                    Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, extracted);
                }
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6f, 0.9f);
            } else {
                core.sendStatusMessage(player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        if (level.getBlockEntity(pos) instanceof FusionCoreBlockEntity core && !core.getCatalystStack().isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, core.extractCatalystStack());
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
}
