package com.zionic.cosmic.client;

import com.zionic.core.energy.ZioTier;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.BlockPos;

import java.util.Collections;
import java.util.List;

/**
 * Snapshot RenderState extracted each frame from FusionCoreBlockEntity for Minecraft 26.1.2's SubmitNodeCollector pipeline.
 */
public class FusionCoreRenderState extends BlockEntityRenderState {
    public boolean hasCatalyst = false;
    public boolean crafting = false;
    public ZioTier tier = ZioTier.PROTO_ZIO;
    public float progress = 0.0f;
    public float renderTime = 0.0f;
    public List<BlockPos> injectorOffsets = Collections.emptyList();
}
