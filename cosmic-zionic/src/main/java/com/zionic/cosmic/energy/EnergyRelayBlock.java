package com.zionic.cosmic.energy;

import com.zionic.cosmic.registry.ZioBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class EnergyRelayBlock extends Block implements EntityBlock {
    private final int range;
    public EnergyRelayBlock(int range, Properties properties) { super(properties); this.range = range; }
    public int range() { return range; }
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new EnergyRelayBlockEntity(pos, state); }
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return !level.isClientSide() && type == ZioBlockEntities.ENERGY_RELAY.get()
            ? (l, p, s, be) -> ((EnergyRelayBlockEntity) be).serverTick() : null;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof EnergyRelayBlockEntity relay) {
            if (player.isShiftKeyDown()) relay.toggleOutput();
            player.sendOverlayMessage(Component.translatable("message.cosmiczionic.relay",
                relay.isOutput() ? "OUT" : "IN", relay.handler().getAmountAsLong(), range));
        }
        return InteractionResult.SUCCESS;
    }
}
