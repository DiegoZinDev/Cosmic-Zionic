package com.zionic.core.blockentity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Spring-inspired base BlockEntity for ZioNic machinery with automatic client-server delta sync
 * built on Minecraft 26.1.2's ValueInput / ValueOutput serialization pipeline.
 */
public abstract class ZioSyncBlockEntity extends BlockEntity {
    private boolean syncQueued = false;

    protected ZioSyncBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /**
     * Marks this BlockEntity as changed on disk and schedules a network state sync to tracking clients.
     */
    public void markDirtyAndSync() {
        setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.syncQueued = true;
        }
    }

    /**
     * Call at the end of serverTick to coalesce multiple changes within the same tick into 1 packet.
     */
    protected void flushPendingSync() {
        if (this.syncQueued && this.level != null && !this.level.isClientSide()) {
            this.syncQueued = false;
            BlockState state = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
