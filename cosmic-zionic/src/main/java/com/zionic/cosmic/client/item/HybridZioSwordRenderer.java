package com.zionic.cosmic.client.item;

import com.geckolib.model.DefaultedItemGeoModel;
import com.geckolib.renderer.GeoItemRenderer;
import com.zionic.core.model.HybridGeoConfig;
import com.zionic.cosmic.CosmicZionicMod;
import com.zionic.cosmic.item.HybridZioSwordItem;
import com.zionic.fx.client.render.BoneWorldTracker;
import com.zionic.fx.client.render.BladeAura;
import com.zionic.fx.client.render.BladeAuraLayer;
import com.zionic.fx.client.render.SolarBladeLayer;
import com.zionic.fx.client.render.EntropicBladeLayer;
import com.zionic.fx.client.render.SgardianBladeLayer;
import com.zionic.fx.client.render.ZionicHybridGeoLayer;
import net.minecraft.resources.Identifier;

import java.util.List;

/** Renders a {@link HybridZioSwordItem}: GeckoLib skeleton, OBJ mesh on {@code meshBones}, tip tracked at {@code tip_vfx}. */
public class HybridZioSwordRenderer extends GeoItemRenderer<HybridZioSwordItem> {
    public HybridZioSwordRenderer(String assetName, List<String> meshBones) {
        this(Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, assetName), meshBones);
    }

    private HybridZioSwordRenderer(Identifier id, List<String> meshBones) {
        super(new DefaultedItemGeoModel<>(id));
        BladeAura aura = switch (id.getPath()) {
            case "proto_zio_sword" -> BladeAura.PROTO;
            default -> null;
        };
        HybridGeoConfig config = HybridGeoConfig.item(id, meshBones.toArray(String[]::new));
        withRenderLayer(switch (id.getPath()) {
            case "solaris_sword" -> new SolarBladeLayer<>(this, config);
            case "entropic_sword" -> new EntropicBladeLayer<>(this, config);
            case "sgardian_sword" -> new SgardianBladeLayer<>(this, config);
            default -> new ZionicHybridGeoLayer<>(this, config);
        });
        if (aura != null) withRenderLayer(new BladeAuraLayer<>(this, aura));
        if (!id.getPath().equals("sgardian_sword"))
            withRenderLayer(new BoneWorldTracker<>(this, id, "tip_vfx"));
    }
}
