package com.zionic.cosmic.client.boss;

import net.minecraft.client.renderer.entity.state.EntityRenderState;

/**
 * Render state snapshot for Sgardios, The Cosmos Killer (10m Cosmic Knight boss).
 * Inherits {@code ageInTicks} from {@link EntityRenderState}.
 */
public class SgardiosRenderState extends EntityRenderState {
    public float yRot;
    public int animState;
    public float moveProgress;
    public int orbitingOrbs = 4;
}
