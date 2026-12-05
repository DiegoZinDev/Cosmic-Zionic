package com.zionic.cosmic.energy;

import com.zionic.core.blockentity.ZioSyncBlockEntity;
import com.zionic.core.energy.ZioLongEnergyStorage;
import com.zionic.cosmic.registry.ZioBlockEntities;
import com.zionic.cosmic.registry.ZioBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class EnergyCoreBlockEntity extends ZioSyncBlockEntity {
    private static final long[] CAPACITIES = {64_000_000L, 256_000_000L, 1_024_000_000L,
        16_000_000_000L, 256_000_000_000L, 4_096_000_000_000L,
        65_536_000_000_000L, 1_048_576_000_000_000L, Long.MAX_VALUE};
    private final int tier;
    private final ZioLongEnergyStorage energy;

    public EnergyCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ZioBlockEntities.ENERGY_CORE.get(), pos, state);
        tier = ((EnergyCoreBlock) state.getBlock()).tier();
        energy = new ZioLongEnergyStorage(CAPACITIES[tier - 1], Integer.MAX_VALUE, Integer.MAX_VALUE,
            tier == 9, this::markDirtyAndSync);
    }
    public void restoreEnergy(java.math.BigInteger total) { energy.restoreEnergy(total); }
    public int tier() { return tier; }
    public ZioLongEnergyStorage energy() { return energy; }
    public boolean formed() {
        if (level == null) return false;
        Block support = tier <= 3 ? ZioBlocks.ZIONITE_BLOCK.get() : tier <= 6 ? ZioBlocks.SOLARIS_BLOCK.get()
            : tier <= 8 ? ZioBlocks.ENTROPIC_BLOCK.get() : ZioBlocks.SGARDIAN_BLOCK.get();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos pos = worldPosition.relative(direction, 3);
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(support)) return false;
        }
        return true;
    }
    public void serverTick() { if (level.getGameTime() % 10 == 0) flushPendingSync(); }
    @Override protected void saveAdditional(ValueOutput out) { super.saveAdditional(out); energy.serialize(out); out.putString("stored_energy", energy.getBigEnergyStored().toString()); }
    @Override protected void loadAdditional(ValueInput in) { super.loadAdditional(in); energy.deserialize(in); }
}
