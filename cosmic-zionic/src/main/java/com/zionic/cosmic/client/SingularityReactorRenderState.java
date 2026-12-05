package com.zionic.cosmic.client;

import com.zionic.core.energy.ZioTier;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;

/**
 * Snapshot RenderState for SingularityReactorCoreBlockEntity.
 */
public class SingularityReactorRenderState extends BlockEntityRenderState {
    public boolean formed = false;
    public boolean active = false;
    public ZioTier tier = ZioTier.PROTO_ZIO;
    public float temperatureRatio = 0.0f;
    public float renderTime = 0.0f;
}
