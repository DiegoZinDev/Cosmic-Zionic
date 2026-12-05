package com.zionic.cosmic.client;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.CustomSkyboxRenderer;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Dimension-only deep-space cubemap, drawn before the animated celestial layer. */
public final class OversgardSkybox implements CustomSkyboxRenderer {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
        "cosmiczionic", "textures/environment/oversgard_sky.png");
    private GpuBuffer cube;

    @Override
    public boolean renderSky(LevelRenderState level, SkyRenderState sky, Matrix4fc modelView, Runnable setupFog) {
        if (cube == null) cube = buildCube();
        GpuTextureView color = Minecraft.getInstance().getMainRenderTarget().getColorTextureView();
        GpuTextureView depth = Minecraft.getInstance().getMainRenderTarget().getDepthTextureView();
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(TEXTURE);
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBufferSlice transforms = RenderSystem.getDynamicUniforms().writeTransform(
            RenderSystem.getModelViewMatrix(), new Vector4f(1, 1, 1, 1), new Vector3f(), new Matrix4f());
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
            () -> "Oversgard cosmos", color, OptionalInt.empty(), depth, OptionalDouble.empty())) {
            pass.setPipeline(RenderPipelines.END_SKY);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", transforms);
            pass.bindTexture("Sampler0", texture.getTextureView(), texture.getSampler());
            pass.setVertexBuffer(0, cube);
            pass.setIndexBuffer(indices.getBuffer(36), indices.type());
            pass.drawIndexed(0, 0, 36, 1);
        }
        return true;
    }

    private static GpuBuffer buildCube() {
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(24 * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder vertices = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (int face = 0; face < 6; face++) {
                Matrix4f pose = new Matrix4f();
                switch (face) {
                    case 1 -> pose.rotationX((float) Math.PI / 2);
                    case 2 -> pose.rotationX((float) -Math.PI / 2);
                    case 3 -> pose.rotationX((float) Math.PI);
                    case 4 -> pose.rotationZ((float) Math.PI / 2);
                    case 5 -> pose.rotationZ((float) -Math.PI / 2);
                    default -> { }
                }
                vertices.addVertex(pose, -100, -100, -100).setUv(0, 0).setColor(-1);
                vertices.addVertex(pose, -100, -100, 100).setUv(0, 1).setColor(-1);
                vertices.addVertex(pose, 100, -100, 100).setUv(1, 1).setColor(-1);
                vertices.addVertex(pose, 100, -100, -100).setUv(1, 0).setColor(-1);
            }
            try (MeshData mesh = vertices.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> "Oversgard sky cube", 40, mesh.vertexBuffer());
            }
        }
    }
}
