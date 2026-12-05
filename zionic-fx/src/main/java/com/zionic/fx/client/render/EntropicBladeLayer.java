package com.zionic.fx.client.render;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.GeoItemRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zionic.core.model.HybridGeoConfig;
import com.zionic.core.model.ObjSubMesh;
import com.zionic.fx.ZionicFXMod;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;

import java.util.HashMap;
import java.util.Map;

/** Entropic-only geometry. All draws inherit GeckoLib's posed bone matrix from the hybrid layer. */
public final class EntropicBladeLayer<T extends Item & GeoAnimatable>
        extends ZionicHybridGeoLayer<T, GeoItemRenderer.RenderData, GeoRenderState> {
    private static final DataTicket<Integer> SWING = DataTicket.create("zionicfx:entropic_swing", Integer.class);
    private static final Vortex VORTEX_DRAW = new Vortex();
    private static final WingVortex WING_VORTEX = new WingVortex();
    private static final PlasmaVolume PLASMA_VOLUME = new PlasmaVolume();
    private static final PlasmaLightning PLASMA = new PlasmaLightning();
    private static final Geometry CHAIN = new Geometry(1), SPIRAL = new Geometry(3);
    private static final Identifier WING_FLOW = SwordRenderTypes.texture("entropic_wing_flow");
    private static final Identifier RUNES = SwordRenderTypes.texture("entropic_runes");
    private static final Identifier PLASMA_GLOW = SwordRenderTypes.texture("entropic_plasma_glow");
    private static final float RUNE_GLOW_ALPHA = .30f;
    private static final Contour GUARD = new Contour(EntropicGeometryData.WING, 0, false);
    private static final Contour SPINE = new Contour(EntropicGeometryData.SPINE, 0, false);
    private static final Contour[] CONTOURS = new Contour[EntropicGeometryData.PIECES.length];
    private static final Geometry[] WAVES = new Geometry[CONTOURS.length];
    private static final Rune[] RUNE_DRAWS = new Rune[CONTOURS.length];
    private final Map<String, Echo[]> echoes = new HashMap<>();
    private final Identifier baseTexture;

    static {
        for (int i = 0; i < CONTOURS.length; i++) {
            if (EntropicMotion.hasContour(EntropicGeometryData.PIECES[i]))
                CONTOURS[i] = new Contour(EntropicGeometryData.OUTLINES[i], EntropicGeometryData.PIECE_Z[i],
                    EntropicMotion.chip(EntropicGeometryData.PIECES[i]));
            RUNE_DRAWS[i] = new Rune(i);
            WAVES[i] = new Geometry(i + 13);
        }
    }

    public EntropicBladeLayer(GeoItemRenderer<T> renderer, HybridGeoConfig config) {
        super(renderer, config);
        baseTexture = config.baseTexture();
    }

    @Override
    public void addRenderData(T item, GeoItemRenderer.RenderData data, GeoRenderState state, float partialTick) {
        float swing = data.itemOwner() instanceof LivingEntity holder ? holder.getAttackAnim(partialTick) : 0;
        state.addGeckolibData(SWING, swing > 0 && swing < 1 ? Math.min(15, (int)(swing * 16) + 1) : 0);
    }

    @Override
    protected void submit(RenderPassInfo<GeoRenderState> info, GeoBone bone, SubmitNodeCollector collector, ObjSubMesh mesh) {
        super.submit(info, bone, collector, mesh);
        ItemDisplayContext view = info.getGeckolibData(DataTickets.ITEM_RENDER_PERSPECTIVE);
        if (view == null || SwordRenderTypes.shadowPass() || ZionicFXMod.AURA_INTENSITY.get() <= 0) return;
        boolean held = view.firstPerson() || view == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
            || view == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if (!held && view != ItemDisplayContext.GUI) return;
        PoseStack pose = info.poseStack();
        pose.pushPose();
        bone.translateAwayFromPivotPoint(pose);
        String name = mesh.name();
        if (name.equals("blade_core")) {
            collector.order(2).submitCustomGeometry(pose, EntropicRenderTypes.vortex(), VORTEX_DRAW);
            if (held) {
                collector.order(3).submitCustomGeometry(pose, SwordRenderTypes.additive(SwordRenderTypes.LIGHT_ATLAS), SPINE);
                EntropicCrackArcs.submit(bone, pose, collector);
            }
        } else if (name.equals("pommel_plasma")) {
            // Shader packs may blend emissive geometry ONE ONE, so they get the halo with premultiplied alpha.
            collector.order(2).submitCustomGeometry(pose, SwordRenderTypes.shaderPackActive()
                ? SwordRenderTypes.additive(PLASMA_GLOW) : SwordRenderTypes.cloud(EntropicRenderTypes.ATLAS), PLASMA_VOLUME);
            collector.order(2).submitCustomGeometry(pose, EntropicRenderTypes.NEON, PLASMA);
        } else if (name.equals("hilt_group") && held) {
            collector.order(2).submitCustomGeometry(pose, SwordRenderTypes.flowing(WING_FLOW), WING_VORTEX);
            collector.order(2).submitCustomGeometry(pose, EntropicRenderTypes.NEON, CHAIN);
            collector.order(3).submitCustomGeometry(pose, SwordRenderTypes.additive(SwordRenderTypes.LIGHT_ATLAS), GUARD);
        } else if (name.equals("eye_iris") && held) {
            float irisScale = bone.frameSnapshot == null ? 1 : bone.frameSnapshot.getScaleX();
            if (EntropicMotion.collapse(irisScale))
                collector.order(3).submitCustomGeometry(pose, EntropicRenderTypes.NEON, SPIRAL);
        } else if (held) {
            int index = EntropicMotion.shardIndex(name);
            if (index >= 0) {
                if (CONTOURS[index] != null) {
                    collector.order(3).submitCustomGeometry(pose, SwordRenderTypes.additive(SwordRenderTypes.LIGHT_ATLAS), CONTOURS[index]);
                    if (!EntropicMotion.chip(name) && bone.frameSnapshot != null && EntropicMotion.returnWave(bone.frameSnapshot.getScaleX()))
                        collector.order(4).submitCustomGeometry(pose, EntropicRenderTypes.NEON, WAVES[index]);
                }
                collector.order(3).submitCustomGeometry(pose, SwordRenderTypes.additive(RUNES), RUNE_DRAWS[index]);
            }
        }
        int swing = info.renderState().getOrDefaultGeckolibData(SWING, 0);
        if (held && swing > 0 && (name.equals("blade_core") || name.startsWith("shard_")))
            collector.order(2).submitCustomGeometry(pose, SwordRenderTypes.cloud(baseTexture), echo(mesh, swing));
        pose.popPose();
    }

    private Echo echo(ObjSubMesh mesh, int phase) {
        Echo[] frames = echoes.get(mesh.name());
        if (frames == null || frames[0].mesh != mesh) {
            frames = new Echo[16];
            for (int i = 0; i < frames.length; i++) frames[i] = new Echo(mesh, i);
            echoes.put(mesh.name(), frames);
        }
        return frames[phase];
    }

    static int color(int rgb, float alpha) {
        return Math.min(255, Math.max(0, (int)(alpha * ZionicFXMod.AURA_INTENSITY.get() * 255))) << 24 | rgb;
    }

    static void stroke(PoseStack.Pose pose, VertexConsumer out, float x0, float y0, float z0,
                       float x1, float y1, float z1, float width, int tint, int face) {
        float dx = x1 - x0, dy = y1 - y0;
        float length = (float)Math.hypot(dx, dy);
        if (length < .0001f) return;
        ribbonFace(pose, out, x0, y0, z0, x1, y1, z1, -dy / length, dx / length, 0, width, tint, face > 0);
    }

    private static void ribbon(PoseStack.Pose pose, VertexConsumer out, float x0, float y0, float z0,
                               float x1, float y1, float z1, float width, int tint) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float horizontal = (float)Math.hypot(dx, dy);
        float length = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < .0001f) return;
        float px = horizontal < .0001f ? 1 : -dy / horizontal;
        float py = horizontal < .0001f ? 0 : dx / horizontal;
        float qx = -dz * py / length, qy = dz * px / length;
        float qz = (dx * py - dy * px) / length;
        for (int face = -1; face <= 1; face += 2) {
            ribbonFace(pose, out, x0, y0, z0, x1, y1, z1, px, py, 0, width, tint, face > 0);
            ribbonFace(pose, out, x0, y0, z0, x1, y1, z1, qx, qy, qz, width, tint, face > 0);
        }
    }

    private static void ribbonFace(PoseStack.Pose pose, VertexConsumer out, float x0, float y0, float z0,
                                   float x1, float y1, float z1, float px, float py, float pz, float width,
                                   int tint, boolean reverse) {
        float ox = px * width * .5f, oy = py * width * .5f, oz = pz * width * .5f;
        float[] uv = EntropicGeometryData.GRADIENT_UV;
        quad(pose, out, SwordRenderTypes.premultiply(tint), reverse, uv[0], uv[2], uv[1], uv[2], uv[0], uv[1],
            x0 - ox, y0 - oy, z0 - oz, x0 + ox, y0 + oy, z0 + oz,
            x1 + ox, y1 + oy, z1 + oz, x1 - ox, y1 - oy, z1 - oz);
    }

    // UVs on the two opposite edges may differ when a strip tapers.
    private static void quad(PoseStack.Pose pose, VertexConsumer out, int tint, boolean reverse,
                             float u0, float v0, float u1, float v1, float u3, float u2,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        for (int i = 0; i < 4; i++) {
            switch (EntropicMotion.quadIndex(i, reverse)) {
                case 0 -> vertex(pose, out, ax, ay, az, u0, v0, tint);
                case 1 -> vertex(pose, out, bx, by, bz, u1, v0, tint);
                case 2 -> vertex(pose, out, cx, cy, cz, u2, v1, tint);
                case 3 -> vertex(pose, out, dx, dy, dz, u3, v1, tint);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z,
                               float u, float v, int tint) {
        SwordRenderTypes.vertex(pose, out, x / 16, y / 16, z / 16, u, v, tint);
    }

    private static int cloudTint(float opacity, boolean emissive) {
        int alpha = Math.round(opacity * 255);
        return emissive ? 0xff000000 | alpha * 0x010101 : alpha << 24 | 0xffffff;
    }

    private static final class Vortex implements SubmitNodeCollector.CustomGeometryRenderer {
        @Override public void render(PoseStack.Pose pose, VertexConsumer out) {
            double frame = EntropicMotion.vortexFrame(SolarBladeLayer.time());
            int index = (int)frame;
            float opacity = (color(0xffffff, .96f) >>> 24) / 255f;
            float next = opacity * (float)(frame - index);
            // Source-over compositing keeps the combined opacity stable throughout the dissolve.
            boolean emissive = SwordRenderTypes.shaderPackActive();
            float base = emissive ? opacity - next : EntropicMotion.vortexBaseOpacity(opacity, next);
            draw(pose, out, index, base, emissive);
            draw(pose, out, (index + 1) % EntropicGeometryData.VORTEX_FRAMES, next, emissive);
        }

        private static void draw(PoseStack.Pose pose, VertexConsumer out, int index, float opacity, boolean emissive) {
            int alpha = Math.round(opacity * 255);
            if (alpha == 0) return;
            int tint = cloudTint(opacity, emissive);
            float u = (index % EntropicGeometryData.VORTEX_COLUMNS) * EntropicGeometryData.TILE_WIDTH
                + EntropicGeometryData.GUTTER;
            float v = (index / EntropicGeometryData.VORTEX_COLUMNS) * EntropicGeometryData.TILE_HEIGHT
                + EntropicGeometryData.GUTTER;
            float width = EntropicGeometryData.VORTEX_WIDTH, height = EntropicGeometryData.VORTEX_HEIGHT;
            float[][] rows = EntropicGeometryData.VORTEX;
            for (int face = -1; face <= 1; face += 2) {
                float z = face * .131f;
                for (int i = 1; i < rows.length; i++) {
                    float[] a = rows[i - 1], b = rows[i];
                    quad(pose, out, tint, face < 0,
                        u + width * (1 - a[2]), v + height * a[3], u + width * a[2], v + height * b[3],
                        u + width * (1 - b[2]), u + width * b[2],
                        -a[0], a[1], z, a[0], a[1], z, b[0], b[1], z, -b[0], b[1], z);
                }
            }
        }
    }

    private static final class WingVortex implements SubmitNodeCollector.CustomGeometryRenderer {
        @Override public void render(PoseStack.Pose pose, VertexConsumer out) {
            float phase = EntropicMotion.wingScroll(SolarBladeLayer.time());
            float opacity = (color(0xffffff, .96f) >>> 24) / 255f;
            float[] d = EntropicGeometryData.WING_VORTEX;
            float depth = EntropicGeometryData.WING_FACE_Z + .017f;
            for (int mirror = -1; mirror <= 1; mirror += 2) {
                for (int face = -1; face <= 1; face += 2) {
                    boolean reverse = mirror * face > 0;
                    for (int t = 0; t < d.length; t += 15) {
                        for (int i = 0; i < 4; i++) {
                            int k = EntropicMotion.quadIndex(i, reverse);
                            int vtx = t + 5 * Math.min(k, 2);
                            vertex(pose, out, -mirror * d[vtx], d[vtx + 1], face * depth,
                                .035f + .93f * d[vtx + 2], d[vtx + 3] * 1.7f - phase,
                                cloudTint(opacity * d[vtx + 4], false));
                        }
                    }
                }
            }
        }
    }

    private static final class Contour implements SubmitNodeCollector.CustomGeometryRenderer {
        private final float[] points, joins;
        private final float z;
        private final boolean chip;

        Contour(float[] points, float z, boolean chip) {
            this.points = points;
            this.z = z;
            this.chip = chip;
            joins = new float[points.length];
            for (int i = 0; i < points.length; i += 2) EntropicMotion.join(points, i, joins);
        }

        @Override public void render(PoseStack.Pose pose, VertexConsumer out) {
            float pulse = (float)(.89 + .11 * Math.sin(SolarBladeLayer.time() * .16));
            if (points == EntropicGeometryData.WING) {
                draw(pose, out, -1, 0, .396f, pulse, 1);
                draw(pose, out, 1, 0, .396f, pulse, 1);
            } else if (points == EntropicGeometryData.SPINE) {
                draw(pose, out, 1, 0, .164f, pulse, .86f);
            } else {
                draw(pose, out, 1, z, EntropicMotion.SHARD_CONTOUR_Z,
                    chip ? pulse * .57f : pulse, chip ? .69f : 1);
            }
        }

        private void draw(PoseStack.Pose pose, VertexConsumer out, int mirror, float centerZ,
                          float depth, float pulse, float scale) {
            for (int face = -1; face <= 1; face += 2) {
                float z = centerZ + face * depth;
                boolean reverse = face * mirror > 0;
                strip(pose, out, mirror, z, .91f * scale, color(0xff124a, .77f * pulse), reverse);
                strip(pose, out, mirror, z, .33f * scale, color(0xff1744, .94f * pulse), reverse);
                strip(pose, out, mirror, z, .139f * scale, color(0xffe5ed, .97f * pulse), reverse);
            }
        }

        private void strip(PoseStack.Pose pose, VertexConsumer out, int mirror, float z, float width, int color, boolean reverse) {
            float w = width * .5f;
            int tint = SwordRenderTypes.premultiply(color);
            for (int i = 0; i < points.length; i += 2) {
                int next = (i + 2) % points.length;
                float ax = points[i], ay = points[i + 1], bx = points[next], by = points[next + 1];
                float nx = joins[i] * w, ny = joins[i + 1] * w;
                float tx = joins[next] * w, ty = joins[next + 1] * w;
                quad(pose, out, tint, reverse, 0, .5f, 1, .5f, 0, 1,
                    mirror * (ax - nx), ay - ny, z, mirror * (ax + nx), ay + ny, z,
                    mirror * (bx + tx), by + ty, z, mirror * (bx - tx), by - ty, z);
            }
        }
    }

    private record Rune(int index) implements SubmitNodeCollector.CustomGeometryRenderer {
        @Override public void render(PoseStack.Pose pose, VertexConsumer out) {
            float[] uv = EntropicGeometryData.RUNES[index];
            int tint = SwordRenderTypes.premultiply(color(0xffffff, RUNE_GLOW_ALPHA));
            for (int face = -1; face <= 1; face += 2) {
                float z = EntropicGeometryData.PIECE_Z[index] + face * EntropicMotion.RUNE_GLOW_Z;
                quad(pose, out, tint, face < 0, uv[6], uv[7], uv[4], uv[5], uv[6], uv[4],
                    uv[0], uv[1], z, uv[2], uv[1], z, uv[2], uv[3], z, uv[0], uv[3], z);
            }
        }
    }

    private static final class PlasmaVolume implements SubmitNodeCollector.CustomGeometryRenderer {
        @Override public void render(PoseStack.Pose pose, VertexConsumer out) {
            double time = SolarBladeLayer.time();
            int tint = color(0xffffff, (float)(.58 + .14 * Math.sin(time * .10)));
            boolean glow = SwordRenderTypes.shaderPackActive();
            if (glow) tint = SwordRenderTypes.premultiply(tint);
            float[] uv = glow ? new float[]{0, 0, 1, 1} : EntropicGeometryData.PLASMA_UV;
            for (int plane = 0; plane < 3; plane++) {
                double angle = plane * Math.PI / 3 + time * .012;
                float x = 1.22f * (float)Math.cos(angle), z = 1.22f * (float)Math.sin(angle);
                for (int face = -1; face <= 1; face += 2) {
                    quad(pose, out, tint, face < 0, uv[0], uv[3], uv[2], uv[1], uv[0], uv[2],
                        -x, -8.22f, -z, x, -8.22f, z, x, -5.78f, z, -x, -5.78f, -z);
                }
            }
        }
    }

    private static final class PlasmaLightning implements SubmitNodeCollector.CustomGeometryRenderer {
        @Override public void render(PoseStack.Pose pose, VertexConsumer out) {
            double time = SolarBladeLayer.time();
            for (int i = 0; i < 14; i++) {
                float height = -1 + (i + .5f) * 2 / 14;
                float radial = (float)Math.sqrt(1 - height * height);
                double angle = i * 2.39996323 + time * .042;
                float ex = (float)Math.cos(angle) * radial, ey = height, ez = (float)Math.sin(angle) * radial;
                float px = 0, py = -7, pz = 0;
                int hue = i % 3 == 0 ? 0xff1744 : 0xc130ff;
                for (int step = 1; step <= 4; step++) {
                    float t = step / 4f;
                    float bend = step == 4 ? 0 : (float)Math.sin(time * .49 + i * 3.4 + step * 4.1) * .18f;
                    float x = ex * t * 1.07f + bend * ez;
                    float y = -7 + ey * t * 1.07f + bend * .25f;
                    float z = ez * t * 1.07f - bend * ex;
                    ribbon(pose, out, px, py, pz, x, y, z, .17f, color(hue, .45f));
                    ribbon(pose, out, px, py, pz, x, y, z, .045f, color(0xffdbfa, .95f));
                    if (step == 2) {
                        float bx = x + ez * .26f, by = y + .18f, bz = z - ex * .26f;
                        ribbon(pose, out, x, y, z, bx, by, bz, .10f, color(hue, .4f));
                        ribbon(pose, out, x, y, z, bx, by, bz, .035f, color(0xffc4ef, .85f));
                    }
                    px = x; py = y; pz = z;
                }
            }
            for (int ring = 0; ring < 2; ring++) {
                for (int i = 0; i < 20; i++) {
                    double a = i * Math.PI / 10 + time * (ring == 0 ? .028 : -.033);
                    double b = (i + 1) * Math.PI / 10 + time * (ring == 0 ? .028 : -.033);
                    float radius = ring == 0 ? 1.10f : .86f;
                    float y = -7 + (ring == 0 ? .13f : -.18f);
                    ribbon(pose, out, (float)Math.cos(a) * radius, y, (float)Math.sin(a) * radius,
                        (float)Math.cos(b) * radius, y, (float)Math.sin(b) * radius,
                        .075f, color(0xa830ff, .65f));
                }
            }
        }
    }

    private static final class Geometry implements SubmitNodeCollector.CustomGeometryRenderer {
        private final int kind;
        Geometry(int kind) { this.kind = kind; }
        @Override public void render(PoseStack.Pose pose, VertexConsumer out) {
            double time = SolarBladeLayer.time();
            for (int face = -1; face <= 1; face += 2) {
                if (kind == 1) {
                    for (int i = 0; i < 4; i++) {
                        float y = -4.8f + i * 1.35f + (float)(time % 60) / 60 * .7f;
                        line(pose, out, -.35f, y, .35f, y + .23f, face * .27f, .09f, color(0xc83cff, .35f), face);
                    }
                } else if (kind == 3) {
                    for (int i = 0; i < 5; i++) {
                        float y = 3.2f + i * .42f, next = y + .42f;
                        float x = (float)Math.sin(time * .16 + i * 1.3) * (1.3f - i * .18f);
                        float x1 = (float)Math.sin(time * .16 + (i + 1) * 1.3) * (1.3f - (i + 1) * .18f);
                        line(pose, out, x, y, x1, next, face * .74f, .09f, color(0xff1744, .45f), face);
                    }
                } else {
                    float[] poly = EntropicGeometryData.OUTLINES[kind - 13];
                    int tint = color(0xff859c, .65f);
                    for (int k = 0; k < poly.length; k += 2) {
                        int next = (k + 2) % poly.length;
                        line(pose, out, poly[k], poly[k + 1], poly[next], poly[next + 1], face * .38f, .12f, tint, face);
                    }
                }
            }
        }

        private static void line(PoseStack.Pose pose, VertexConsumer out, float x0, float y0, float x1, float y1,
                                 float z, float width, int tint, int face) {
            stroke(pose, out, x0, y0, z, x1, y1, z, width, tint, face);
        }
    }

    private static final class Echo implements SubmitNodeCollector.CustomGeometryRenderer {
        private final ObjSubMesh mesh;
        private final int phase;
        Echo(ObjSubMesh mesh, int phase) { this.mesh = mesh; this.phase = phase; }
        @Override public void render(PoseStack.Pose pose, VertexConsumer out) {
            float life = EntropicMotion.echoLife(phase);
            for (int copy = 1; copy <= 2; copy++) {
                int tint = color(copy == 1 ? 0xff556e : 0xc83cff, life * .21f / copy);
                float[] d = mesh.data();
                float shift = (phase + copy * 2) * .012f / 16;
                for (int i = 0; i < d.length; i += ObjSubMesh.STRIDE)
                    out.addVertex(pose, d[i] + shift, d[i+1] - shift * .35f, d[i+2] + copy * .015f / 16)
                        .setColor(tint).setUv(d[i+3], d[i+4]).setOverlay(0).setLight(15728880)
                        .setNormal(pose, d[i+5], d[i+6], d[i+7]);
            }
        }
    }
}
