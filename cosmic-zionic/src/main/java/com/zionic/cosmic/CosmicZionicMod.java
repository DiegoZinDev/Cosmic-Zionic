package com.zionic.cosmic;

import com.mojang.logging.LogUtils;
import com.zionic.cosmic.datagen.ZionicDataGenerators;
import com.zionic.cosmic.dimension.OversgardChunkGenerator;
import com.zionic.cosmic.dimension.ZioDimensions;
import com.zionic.cosmic.fusion.FusionRecipeRegistry;
import com.zionic.cosmic.registry.ZioBlockEntities;
import com.zionic.cosmic.registry.ZioBlocks;
import com.zionic.cosmic.registry.ZioCapabilities;
import com.zionic.cosmic.registry.ZioCreativeTabs;
import com.zionic.cosmic.registry.ZioEntities;
import com.zionic.cosmic.registry.ZioItems;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(CosmicZionicMod.MOD_ID)
public final class CosmicZionicMod {
    public static final String MOD_ID = "cosmiczionic";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CosmicZionicMod(IEventBus modBus) {
        ZioBlocks.BLOCKS.register(modBus);
        ZioBlockEntities.BLOCK_ENTITIES.register(modBus);
        ZioEntities.ENTITIES.register(modBus);
        ZioItems.ITEMS.register(modBus);
        ZioCreativeTabs.CREATIVE_MODE_TABS.register(modBus);
        ZioDimensions.CHUNK_GENERATORS.register(modBus);

        modBus.addListener(ZioEntities::registerAttributes);
        modBus.addListener(ZioCapabilities::registerCapabilities);
        modBus.addListener(ZionicDataGenerators::gatherServerData);
        modBus.addListener(ZionicDataGenerators::gatherClientData);
        modBus.addListener(this::onCommonSetup);
        NeoForge.EVENT_BUS.addListener(ZioDimensions::onServerStarting);

        LOGGER.info("[Cosmic Zionic] Initialized cosmic tiers, fusion automation and Singularity Energy Core tiers 1-9.");
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            FusionRecipeRegistry.bootstrap();
            ZioEntities.bootstrapHooks();
            OversgardChunkGenerator.SHRINE_BLOCK_SUPPLIER = () -> ZioBlocks.SGARDIOS_PEDESTAL.get().defaultBlockState();
        });
    }
}
