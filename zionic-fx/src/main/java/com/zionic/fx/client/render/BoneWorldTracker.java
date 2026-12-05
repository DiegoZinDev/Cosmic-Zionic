package com.zionic.fx.client.render;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.GeoRenderer;
import com.geckolib.renderer.base.PerBoneRender;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.GeoRenderLayer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Layer that records the world position of an empty VFX bone (such as {@code tip_vfx}) while a held item renders.
 * Samples are keyed by asset, bone and hand context, not by holder: two players holding the same item share a slot.
 * First-person positions are approximate because the hand pass uses its own field of view.
 */
public class BoneWorldTracker<T extends GeoAnimatable, O, R extends GeoRenderState> extends GeoRenderLayer<T, O, R> {
    private static final long MAX_AGE_NANOS = 100_000_000L;
    private static final Map<Key, Sample> SAMPLES = new ConcurrentHashMap<>();

    private final Identifier assetId;
    private final String boneName;

    public BoneWorldTracker(GeoRenderer<T, O, R> renderer, Identifier assetId, String boneName) {
        super(renderer);
        this.assetId = assetId;
        this.boneName = boneName;
    }

    /** Position seen in the last 100 ms, or empty if the item is not being held on screen. */
    public static Optional<Vec3> get(Identifier assetId, String bone, ItemDisplayContext context) {
        Sample sample = SAMPLES.get(new Key(assetId, bone, context));
        if (sample == null || System.nanoTime() - sample.nanos > MAX_AGE_NANOS) return Optional.empty();
        return Optional.of(sample.position);
    }

    @Override
    public void addPerBoneRender(RenderPassInfo<R> info, BiConsumer<GeoBone, PerBoneRender<R>> consumer) {
        if (!info.willRender()) return;
        ItemDisplayContext context = info.getGeckolibData(DataTickets.ITEM_RENDER_PERSPECTIVE);
        if (context == null || !isHeld(context)) return;
        info.model().getBone(boneName).ifPresent(bone -> consumer.accept(bone, (pass, posed, collector) -> {
            Vector3f offset = pass.poseStack().last().pose().getTranslation(new Vector3f());
            Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            // Hand pass is in view space; the level pass is camera-relative with world axes.
            if (context.firstPerson()) camera.rotation().transform(offset);
            SAMPLES.put(new Key(assetId, boneName, context),
                new Sample(camera.position().add(offset.x, offset.y, offset.z), System.nanoTime()));
        }));
    }

    private static boolean isHeld(ItemDisplayContext context) {
        return context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
            || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    private record Key(Identifier assetId, String bone, ItemDisplayContext context) {}

    private record Sample(Vec3 position, long nanos) {}
}
