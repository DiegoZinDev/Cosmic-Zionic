package com.zionic.cosmic.registry;

import com.zionic.cosmic.CosmicZionicMod;
import com.zionic.cosmic.fusion.FusionCoreBlockEntity;
import com.zionic.cosmic.fusion.FusionInjectorBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * BlockEntityType registry for Cosmic Zionic.
 */
public final class ZioBlockEntities {
    private ZioBlockEntities() {}

    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CosmicZionicMod.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FusionCoreBlockEntity>> FUSION_CORE =
        BLOCK_ENTITIES.register("fusion_core", () -> new BlockEntityType<>(
            FusionCoreBlockEntity::new,
            ZioBlocks.FUSION_CORE.get()
        ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FusionInjectorBlockEntity>> FUSION_INJECTOR =
        BLOCK_ENTITIES.register("fusion_injector", () -> new BlockEntityType<>(
            FusionInjectorBlockEntity::new,
            ZioBlocks.PROTO_ZIO_FUSION_INJECTOR.get(),
            ZioBlocks.SOLARIS_FUSION_INJECTOR.get(),
            ZioBlocks.ENTROPIC_FUSION_INJECTOR.get(),
            ZioBlocks.SGARDIAN_FUSION_INJECTOR.get()
        ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.zionic.cosmic.energy.EnergyCoreBlockEntity>> ENERGY_CORE =
        BLOCK_ENTITIES.register("energy_core", () -> new BlockEntityType<>(com.zionic.cosmic.energy.EnergyCoreBlockEntity::new,
            ZioBlocks.ENERGY_CORES.stream().map(java.util.function.Supplier::get).toArray(net.minecraft.world.level.block.Block[]::new)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.zionic.cosmic.energy.EnergyRelayBlockEntity>> ENERGY_RELAY =
        BLOCK_ENTITIES.register("energy_relay", () -> new BlockEntityType<>(com.zionic.cosmic.energy.EnergyRelayBlockEntity::new,
            ZioBlocks.ENERGY_PYLON.get(), ZioBlocks.WIRELESS_ENERGY_CRYSTAL.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.zionic.cosmic.reactor.SingularityReactorCoreBlockEntity>> SINGULARITY_REACTOR_CORE =
        BLOCK_ENTITIES.register("singularity_reactor_core", () -> new BlockEntityType<>(
            com.zionic.cosmic.reactor.SingularityReactorCoreBlockEntity::new,
            ZioBlocks.SINGULARITY_REACTOR_CORE.get()
        ));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.zionic.cosmic.dimension.SgardiosPedestalBlockEntity>> SGARDIOS_PEDESTAL =
        BLOCK_ENTITIES.register("sgardios_pedestal", () -> new BlockEntityType<>(
            com.zionic.cosmic.dimension.SgardiosPedestalBlockEntity::new,
            ZioBlocks.SGARDIOS_PEDESTAL.get()
        ));
}
