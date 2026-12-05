package com.zionic.cosmic.item;

import com.geckolib.animatable.GeoItem;
import com.geckolib.animatable.client.GeoRenderProvider;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.renderer.GeoItemRenderer;
import com.geckolib.util.GeckoLibUtil;
import com.zionic.core.energy.ZioTier;
import com.zionic.core.color.ZioPalette;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.zionic.cosmic.client.item.HybridZioSwordRenderer;

import java.util.List;
import java.util.function.Consumer;

/**
 * Tiered blade drawn by the hybrid GeckoLib + OBJ pipeline (docs/architecture/HYBRID_RENDERING.md).
 * {@code assetName} selects geckolib/models/item/, zionic_mesh/item/ and textures/item/ files and the
 * {@code animation.<assetName>.idle} loop; {@code meshBones} are the bones replaced by OBJ groups.
 */
public class HybridZioSwordItem extends TieredZioSwordItem implements GeoItem {
    private final String assetName;
    private final List<String> meshBones;
    private final RawAnimation idle;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public HybridZioSwordItem(ZioTier tier, String assetName, List<String> meshBones, Properties properties) {
        super(tier, properties);
        this.assetName = assetName;
        this.meshBones = List.copyOf(meshBones);
        this.idle = RawAnimation.begin().thenLoop("animation." + assetName + ".idle");
    }

    @Override
    public Component getName(ItemStack stack) {
        Component name = super.getName(stack);
        return assetName.equals("entropic_sword") ? name.copy().withColor(ZioPalette.ENTROPIC_PRIMARY & 0xffffff) : name;
    }

    public String getAssetName() {
        return assetName;
    }

    public List<String> getMeshBones() {
        return meshBones;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        // Client-only classes are touched only when this provider is invoked on the client.
        consumer.accept(new GeoRenderProvider() {
            private HybridZioSwordRenderer renderer;

            @Override
            public GeoItemRenderer<?> getGeoItemRenderer() {
                if (renderer == null) renderer = new HybridZioSwordRenderer(assetName, meshBones);
                return renderer;
            }
        });
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<HybridZioSwordItem>("idle", 0, state -> state.setAndContinue(idle)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
