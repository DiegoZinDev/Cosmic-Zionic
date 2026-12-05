package com.zionic.fx.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zionic.fx.ZionicFXMod;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.api.v0.IrisProgram;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.util.function.Function;

@EventBusSubscriber(modid = ZionicFXMod.MOD_ID, value = Dist.CLIENT)
final class SwordRenderTypes {
    private static final RenderPipeline TRANSLUCENT = pipeline("sword_translucent", BlendFunction.TRANSLUCENT);
    private static final RenderPipeline EMISSIVE = pipeline("sword_emissive_surface", BlendFunction.TRANSLUCENT);
    private static final RenderPipeline ADDITIVE = pipeline("sword_additive", BlendFunction.ADDITIVE);

    private static final Function<Identifier, RenderType> SURFACES =
        Util.memoize(texture -> material("sword_translucent", TRANSLUCENT, texture, FilterMode.NEAREST));
    private static final Function<Identifier, RenderType> CLOUDS =
        Util.memoize(texture -> material("sword_cloud", TRANSLUCENT, texture, FilterMode.LINEAR));
    private static final Function<Identifier, RenderType> EMISSIVE_SURFACES =
        Util.memoize(texture -> material("sword_emissive_surface", EMISSIVE, texture, FilterMode.LINEAR));
    private static final Function<Identifier, RenderType> FLOWING =
        Util.memoize(texture -> material("sword_flowing", TRANSLUCENT, texture, FilterMode.LINEAR, true));
    private static final Function<Identifier, RenderType> EMISSIVE_FLOWING =
        Util.memoize(texture -> material("sword_emissive_flowing", EMISSIVE, texture, FilterMode.LINEAR, true));
    private static final Function<Identifier, RenderType> LIGHTS =
        Util.memoize(texture -> material("sword_additive", ADDITIVE, texture, FilterMode.LINEAR));

    static final Identifier LIGHT_ATLAS = texture("sword_light");
    private SwordRenderTypes() {}

    static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(ZionicFXMod.MOD_ID, "textures/effect/" + name + ".png");
    }

    static RenderType surface(Identifier texture) { return SURFACES.apply(texture); }
    static RenderType cloud(Identifier texture) { return CLOUDS.apply(texture); }
    static RenderType glow(Identifier texture) {
        return shaderPackActive() ? EMISSIVE_SURFACES.apply(texture) : surface(texture);
    }

    static RenderType emissiveCloud(Identifier texture) {
        return shaderPackActive() ? EMISSIVE_SURFACES.apply(texture) : cloud(texture);
    }

    static RenderType flowing(Identifier texture) {
        return shaderPackActive() ? EMISSIVE_FLOWING.apply(texture) : FLOWING.apply(texture);
    }

    static RenderType additive(Identifier texture) { return LIGHTS.apply(texture); }

    private static RenderPipeline pipeline(String name, BlendFunction blend) {
        return RenderPipeline.builder(RenderPipelines.ENTITY_EMISSIVE_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(ZionicFXMod.MOD_ID, "pipeline/" + name))
            .withShaderDefine("NO_OVERLAY")
            .withShaderDefine("NO_CARDINAL_LIGHTING")
            .withShaderDefine("ALPHA_CUTOUT", .001f)
            .withColorTargetState(new ColorTargetState(blend))
            .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
            .withCull(true)
            .build();
    }

    private static RenderType material(String name, RenderPipeline pipeline, Identifier texture, FilterMode filter) {
        return material(name, pipeline, texture, filter, false);
    }

    private static RenderType material(String name, RenderPipeline pipeline, Identifier texture, FilterMode filter, boolean repeat) {
        // Iris can add these samplers when it substitutes an entity shader.
        return RenderType.create(name, RenderSetup.builder(pipeline)
            .withTexture("Sampler0", texture, () -> repeat ? RenderSystem.getSamplerCache().getRepeat(filter) : RenderSystem.getSamplerCache().getClampToEdge(filter))
            .useOverlay().useLightmap().createRenderSetup());
    }

    static int premultiply(int argb) {
        int alpha = ARGB.alpha(argb);
        return ARGB.color(alpha, ARGB.red(argb) * alpha / 255, ARGB.green(argb) * alpha / 255, ARGB.blue(argb) * alpha / 255);
    }

    static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v, int color) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(u, v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(15728880).setNormal(pose, 0, 0, 1);
    }

    static boolean shaderPackActive() {
        return IrisSupport.PRESENT && IrisSupport.shaderPackActive();
    }

    static boolean shadowPass() {
        return IrisSupport.PRESENT && IrisSupport.shadowPass();
    }

    @SubscribeEvent
    public static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(TRANSLUCENT);
        event.registerPipeline(ADDITIVE);
        event.registerPipeline(EMISSIVE);
        if (IrisSupport.PRESENT) IrisSupport.register();
    }

    @SubscribeEvent
    public static void beginFrame(RenderFrameEvent.Pre event) {
        EntropicCrackArcs.beginFrame();
    }

    private static final class IrisSupport {
        static final boolean PRESENT = ModList.get().isLoaded("iris");

        static void register() {
            IrisApi api = IrisApi.getInstance();
            api.assignPipeline(TRANSLUCENT, IrisProgram.ENTITIES_TRANSLUCENT);
            // The eyes program carries color through without the entity/hand lighting path.
            api.assignPipeline(EMISSIVE, IrisProgram.EMISSIVE_ENTITIES);
            api.assignPipeline(ADDITIVE, IrisProgram.EMISSIVE_ENTITIES);
        }

        static boolean shaderPackActive() {
            return IrisApi.getInstance().isShaderPackInUse();
        }

        static boolean shadowPass() {
            return IrisApi.getInstance().isRenderingShadowPass();
        }
    }
}
