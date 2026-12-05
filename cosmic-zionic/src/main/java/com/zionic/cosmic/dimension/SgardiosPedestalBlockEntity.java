package com.zionic.cosmic.dimension;

import com.zionic.core.blockentity.ZioSyncBlockEntity;
import com.zionic.cosmic.registry.ZioBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BlockEntity anchoring the central Sgardios Pedestal in THE OVERSGARD and driving
 * the long-range cosmic black-hole / pre-supernova horizon renderer.
 */
public class SgardiosPedestalBlockEntity extends ZioSyncBlockEntity {
    public SgardiosPedestalBlockEntity(BlockPos pos, BlockState state) {
        super(ZioBlockEntities.SGARDIOS_PEDESTAL.get(), pos, state);
    }
}
