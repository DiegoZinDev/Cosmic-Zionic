package com.zionic.fx.client.render;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

final class EntropicRenderTypes {
    static final Identifier ATLAS = SwordRenderTypes.texture("entropic_vortex");
    private static final RenderType CLOUD = SwordRenderTypes.cloud(ATLAS);
    static final RenderType NEON = SwordRenderTypes.additive(ATLAS);

    private EntropicRenderTypes() {}

    static RenderType vortex() {
        return SwordRenderTypes.shaderPackActive() ? NEON : CLOUD;
    }
}
