package com.zionic.cosmic.dimension;

import com.zionic.cosmic.registry.ZioItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.BiConsumer;

/**
 * Central shrine of THE OVERSGARD. Accepts an Entropic Core or Sgardian Core to
 * invoke Sgardios via {@link #SUMMON_SGARDIOS_HOOK} (wired in Sprint 6).
 */
public class SgardiosPedestalBlock extends Block implements EntityBlock {
    /** Hook populated when the Sgardios boss entity is registered. */
    public static BiConsumer<ServerLevel, BlockPos> SUMMON_SGARDIOS_HOOK = null;

    public SgardiosPedestalBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SgardiosPedestalBlockEntity(pos, state);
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
        if (!stack.is(ZioItems.ENTROPIC_CORE.get()) && !stack.is(ZioItems.SGARDIAN_CORE.get())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            if (SUMMON_SGARDIOS_HOOK != null) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                SUMMON_SGARDIOS_HOOK.accept(serverLevel, pos);
            } else {
                serverLevel.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_AMBIENT, SoundSource.BLOCKS, 1.0f, 0.55f);
                player.sendOverlayMessage(
                    Component.literal("The Sgardios Pedestal trembles with cosmic entropy... yet Sgardios sleeps beyond the event horizon.")
                        .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)
                );
            }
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
        if (!level.isClientSide()) {
            player.sendOverlayMessage(
                Component.literal("Offer an Entropic Core or Sgardian Core to awaken Sgardios.")
                    .withStyle(ChatFormatting.LIGHT_PURPLE)
            );
        }
        return InteractionResult.SUCCESS;
    }
}
