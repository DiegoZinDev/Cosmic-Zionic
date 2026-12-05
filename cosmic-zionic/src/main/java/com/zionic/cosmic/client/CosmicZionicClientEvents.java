package com.zionic.cosmic.client;

import com.zionic.cosmic.CosmicZionicMod;
import com.zionic.cosmic.client.boss.EntropicDragonRenderer;
import com.zionic.cosmic.client.boss.SgardiosSingularityRenderer;
import com.zionic.cosmic.client.boss.SgardiosRenderer;
import com.zionic.cosmic.client.boss.SingularityProjectileRenderer;
import com.zionic.cosmic.armor.ZioModularArmorItem;
import com.zionic.cosmic.registry.ZioBlockEntities;
import com.zionic.cosmic.registry.ZioEntities;
import com.zionic.cosmic.registry.ZioItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.Model;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterCustomEnvironmentEffectRendererEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Registers client-side 3D BlockEntityRenderers and EntityRenderers for Cosmic Zionic.
 */
@EventBusSubscriber(modid = CosmicZionicMod.MOD_ID, value = Dist.CLIENT)
public final class CosmicZionicClientEvents {
    private static final ModelLayerLocation CHEST_LAYER = new ModelLayerLocation(
        Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "chestplate"), "main");
    private static ZioChestplateModel chestModel;

    private CosmicZionicClientEvents() {}

    @SubscribeEvent
    public static void onRegisterSkybox(RegisterCustomEnvironmentEffectRendererEvent event) {
        event.registerSkyboxRenderer(Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "oversgard"), new OversgardSkybox());
    }

    @SubscribeEvent
    public static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(CHEST_LAYER, ZioChestplateModel::createLayer);
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        IClientItemExtensions extension = new IClientItemExtensions() {
            @Override
            public Model getHumanoidArmorModel(ItemStack stack, EquipmentClientInfo.LayerType type, Model original) {
                if (chestModel == null) {
                    chestModel = new ZioChestplateModel(Minecraft.getInstance().getEntityModels().bakeLayer(CHEST_LAYER));
                }
                return chestModel;
            }

            @Override
            public Identifier getArmorTexture(ItemStack stack, EquipmentClientInfo.LayerType type,
                                              EquipmentClientInfo.Layer layer, Identifier original) {
                String tier = ((ZioModularArmorItem) stack.getItem()).getTier().serializedName();
                return Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID,
                    "textures/entity/equipment/chestplate/" + tier + ".png");
            }
        };
        event.registerItem(extension, ZioItems.PROTO_ZIO_CHESTPLATE.get(), ZioItems.SOLARIS_CHESTPLATE.get(),
            ZioItems.ENTROPIC_CHESTPLATE.get(), ZioItems.SGARDIAN_CHESTPLATE.get());
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ZioBlockEntities.ENERGY_CORE.get(), EnergyCoreRenderer::new);
        event.registerBlockEntityRenderer(ZioBlockEntities.FUSION_CORE.get(), FusionCoreRenderer::new);
        event.registerBlockEntityRenderer(ZioBlockEntities.SINGULARITY_REACTOR_CORE.get(), SingularityReactorRenderer::new);
        event.registerBlockEntityRenderer(ZioBlockEntities.SGARDIOS_PEDESTAL.get(), OversgardHorizonRenderer::new);

        event.registerEntityRenderer(ZioEntities.ENTROPIC_DRAGON.get(), EntropicDragonRenderer::new);
        event.registerEntityRenderer(ZioEntities.SINGULARITY_PROJECTILE.get(), SingularityProjectileRenderer::new);
        event.registerEntityRenderer(ZioEntities.SGARDIOS.get(), SgardiosRenderer::new);
        event.registerEntityRenderer(ZioEntities.SGARDIOS_SINGULARITY.get(), SgardiosSingularityRenderer::new);
    }
}
