package com.zionic.cosmic.reactor;

import com.zionic.core.energy.ZioTier;
import com.zionic.cosmic.registry.ZioBlockEntities;
import com.zionic.cosmic.registry.ZioItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * Central block of the ZioNic Singularity Reactor.
 * Accepts tier blocks as condensed fuel and reports thermodynamic status via overlay message.
 */
public class SingularityReactorCoreBlock extends Block implements EntityBlock {
    public SingularityReactorCoreBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SingularityReactorCoreBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return !level.isClientSide() && type == ZioBlockEntities.SINGULARITY_REACTOR_CORE.get()
            ? (lvl, pos, st, be) -> ((SingularityReactorCoreBlockEntity) be).serverTick((ServerLevel) lvl)
            : null;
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
        if (!(level.getBlockEntity(pos) instanceof SingularityReactorCoreBlockEntity reactor)) {
            return InteractionResult.PASS;
        }

        int fuelAmount = 0;
        ZioTier fuelTier = ZioTier.PROTO_ZIO;
        if (stack.is(ZioItems.ZIONITE_BLOCK.get())) {
            fuelAmount = 2_000;
            fuelTier = ZioTier.PROTO_ZIO;
        } else if (stack.is(ZioItems.SOLARIS_BLOCK.get())) {
            fuelAmount = 8_000;
            fuelTier = ZioTier.SOLARIS;
        } else if (stack.is(ZioItems.ENTROPIC_BLOCK.get())) {
            fuelAmount = 32_000;
            fuelTier = ZioTier.ENTROPIC;
        } else if (stack.is(ZioItems.SGARDIAN_BLOCK.get())) {
            fuelAmount = 128_000;
            fuelTier = ZioTier.SGARDIAN;
        }

        if (fuelAmount <= 0) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }

        if (!level.isClientSide()) {
            reactor.insertFuel(fuelAmount, fuelTier);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, 0.8f, 1.25f);
            reactor.sendStatusMessage(player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        BlockHitResult hitResult
    ) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SingularityReactorCoreBlockEntity reactor) {
            reactor.sendStatusMessage(player);
        }
        return InteractionResult.SUCCESS;
    }
}
