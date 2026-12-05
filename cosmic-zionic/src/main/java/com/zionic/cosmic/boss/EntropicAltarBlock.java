package com.zionic.cosmic.boss;

import com.zionic.cosmic.registry.ZioEntities;
import com.zionic.cosmic.registry.ZioItems;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Summoning Altar for the Entropic Dragon.
 * Offering a Solaris Core or Entropic Core awakens the colossal boss above the altar.
 */
public class EntropicAltarBlock extends Block {
    public EntropicAltarBlock(Properties properties) {
        super(properties);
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
        if (!stack.is(ZioItems.SOLARIS_CORE.get()) && !stack.is(ZioItems.ENTROPIC_CORE.get())) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }

            BlockPos spawnPos = pos.above(10);
            EntropicDragonEntity dragon = new EntropicDragonEntity(ZioEntities.ENTROPIC_DRAGON.get(), serverLevel);
            dragon.setPos(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);
            dragon.setArenaAnchor(pos);
            serverLevel.addFreshEntity(dragon);

            serverLevel.playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 2.0f, 0.7f);
            serverLevel.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 1.5, pos.getZ() + 0.5, 80, 1.5, 4.0, 1.5, 0.25);
            player.sendOverlayMessage(
                Component.literal("The Entropic Dragon awakens above the Entropic Altar!")
                    .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD)
            );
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
                Component.literal("Offer a Solaris Core or Entropic Core to summon the Entropic Dragon.")
                    .withStyle(ChatFormatting.LIGHT_PURPLE)
            );
        }
        return InteractionResult.SUCCESS;
    }
}
