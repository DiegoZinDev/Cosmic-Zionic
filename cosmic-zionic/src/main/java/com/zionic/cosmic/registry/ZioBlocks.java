package com.zionic.cosmic.registry;

import com.zionic.core.energy.ZioTier;
import com.zionic.cosmic.CosmicZionicMod;
import com.zionic.cosmic.fusion.FusionCoreBlock;
import com.zionic.cosmic.fusion.FusionInjectorBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Block registry for Cosmic Zionic (Obsidian-Purple Ores, Tier Blocks, Fusion Core & 4-Tier Injectors).
 */
public final class ZioBlocks {
    private ZioBlocks() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CosmicZionicMod.MOD_ID);

    // Ores
    public static final DeferredBlock<Block> ZIONITE_ORE = BLOCKS.registerSimpleBlock(
        "zionite_ore",
        props -> props.mapColor(MapColor.COLOR_PURPLE).strength(4.5f, 12.0f).requiresCorrectToolForDrops().sound(SoundType.STONE).lightLevel(s -> 5)
    );

    public static final DeferredBlock<Block> DEEPSLATE_ZIONITE_ORE = BLOCKS.registerSimpleBlock(
        "deepslate_zionite_ore",
        props -> props.mapColor(MapColor.COLOR_PURPLE).strength(6.0f, 15.0f).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE).lightLevel(s -> 6)
    );

    public static final DeferredBlock<Block> END_ZIONITE_ORE = BLOCKS.registerSimpleBlock(
        "end_zionite_ore",
        props -> props.mapColor(MapColor.COLOR_PURPLE).strength(8.0f, 25.0f).requiresCorrectToolForDrops().sound(SoundType.STONE).lightLevel(s -> 7)
    );

    public static final DeferredBlock<Block> OVERSGARD_ZIONITE_ORE = BLOCKS.registerSimpleBlock(
        "oversgard_zionite_ore",
        props -> props.mapColor(MapColor.COLOR_BLACK).strength(14.0f, 1200.0f).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(s -> 10)
    );

    // Storage & Structural Blocks (Obsidian Purple + Tier Glow)
    public static final DeferredBlock<Block> ZIONITE_BLOCK = BLOCKS.registerSimpleBlock(
        "zionite_block",
        props -> props.mapColor(MapColor.COLOR_CYAN).strength(8.0f, 50.0f).requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(s -> 8)
    );

    public static final DeferredBlock<Block> SOLARIS_BLOCK = BLOCKS.registerSimpleBlock(
        "solaris_block",
        props -> props.mapColor(MapColor.GOLD).strength(15.0f, 200.0f).requiresCorrectToolForDrops().sound(SoundType.METAL).lightLevel(s -> 11)
    );

    public static final DeferredBlock<Block> ENTROPIC_BLOCK = BLOCKS.registerSimpleBlock(
        "entropic_block",
        props -> props.mapColor(MapColor.CRIMSON_NYLIUM).strength(30.0f, 1200.0f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 13)
    );

    public static final DeferredBlock<Block> SGARDIAN_BLOCK = BLOCKS.registerSimpleBlock(
        "sgardian_block",
        props -> props.mapColor(MapColor.COLOR_MAGENTA).strength(50.0f, 3600000.0f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 15)
    );

    // ZioNic Fusion Crafting System
    public static final DeferredBlock<FusionCoreBlock> FUSION_CORE = BLOCKS.registerBlock(
        "fusion_core",
        FusionCoreBlock::new,
        props -> props.mapColor(MapColor.COLOR_PURPLE).strength(12.0f, 1200.0f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 12)
    );

    public static final DeferredBlock<FusionInjectorBlock> PROTO_ZIO_FUSION_INJECTOR = BLOCKS.registerBlock(
        "proto_zio_fusion_injector",
        props -> new FusionInjectorBlock(ZioTier.PROTO_ZIO, props),
        props -> props.mapColor(MapColor.COLOR_CYAN).strength(8.0f, 200.0f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 8)
    );

    public static final DeferredBlock<FusionInjectorBlock> SOLARIS_FUSION_INJECTOR = BLOCKS.registerBlock(
        "solaris_fusion_injector",
        props -> new FusionInjectorBlock(ZioTier.SOLARIS, props),
        props -> props.mapColor(MapColor.GOLD).strength(14.0f, 600.0f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 10)
    );

    public static final DeferredBlock<FusionInjectorBlock> ENTROPIC_FUSION_INJECTOR = BLOCKS.registerBlock(
        "entropic_fusion_injector",
        props -> new FusionInjectorBlock(ZioTier.ENTROPIC, props),
        props -> props.mapColor(MapColor.CRIMSON_NYLIUM).strength(25.0f, 1200.0f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 12)
    );

    public static final DeferredBlock<FusionInjectorBlock> SGARDIAN_FUSION_INJECTOR = BLOCKS.registerBlock(
        "sgardian_fusion_injector",
        props -> new FusionInjectorBlock(ZioTier.SGARDIAN, props),
        props -> props.mapColor(MapColor.COLOR_MAGENTA).strength(45.0f, 3600000.0f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 15)
    );

    public static final java.util.List<DeferredBlock<com.zionic.cosmic.energy.EnergyCoreBlock>> ENERGY_CORES =
        java.util.stream.IntStream.rangeClosed(1, 9).mapToObj(tier -> BLOCKS.registerBlock(
            "energy_core_" + tier, props -> new com.zionic.cosmic.energy.EnergyCoreBlock(tier, props),
            props -> props.strength(12f, 1200f).requiresCorrectToolForDrops().noOcclusion().lightLevel(st -> 12)
        )).toList();
    public static final DeferredBlock<com.zionic.cosmic.energy.EnergyRelayBlock> ENERGY_PYLON = BLOCKS.registerBlock(
        "energy_pylon", props -> new com.zionic.cosmic.energy.EnergyRelayBlock(16, props),
        props -> props.strength(8f, 200f).requiresCorrectToolForDrops().noOcclusion().lightLevel(st -> 8));
    public static final DeferredBlock<com.zionic.cosmic.energy.EnergyRelayBlock> WIRELESS_ENERGY_CRYSTAL = BLOCKS.registerBlock(
        "wireless_energy_crystal", props -> new com.zionic.cosmic.energy.EnergyRelayBlock(64, props),
        props -> props.strength(8f, 200f).requiresCorrectToolForDrops().noOcclusion().lightLevel(st -> 10));

    // ZioNic Singularity Reactor
    public static final DeferredBlock<com.zionic.cosmic.reactor.SingularityReactorCoreBlock> SINGULARITY_REACTOR_CORE = BLOCKS.registerBlock(
        "singularity_reactor_core",
        com.zionic.cosmic.reactor.SingularityReactorCoreBlock::new,
        props -> props.mapColor(MapColor.COLOR_PURPLE).strength(20.0f, 3600000.0f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().lightLevel(s -> 15)
    );
    public static final DeferredBlock<com.zionic.cosmic.reactor.ReactorStabilizerBlock> REACTOR_STABILIZER = BLOCKS.registerBlock(
        "reactor_stabilizer",
        com.zionic.cosmic.reactor.ReactorStabilizerBlock::new,
        props -> props.mapColor(MapColor.COLOR_CYAN).strength(15.0f, 1200.0f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 10)
    );

    // Sprint 4: Entropic Altar (Boss Summoning)
    public static final DeferredBlock<com.zionic.cosmic.boss.EntropicAltarBlock> ENTROPIC_ALTAR = BLOCKS.registerBlock(
        "entropic_altar",
        com.zionic.cosmic.boss.EntropicAltarBlock::new,
        props -> props.mapColor(MapColor.COLOR_PURPLE).strength(25.0f, 1200.0f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 12)
    );

    // Sprint 5: The Oversgard Portal & Sgardios Pedestal
    public static final DeferredBlock<com.zionic.cosmic.dimension.OversgardPortalBlock> OVERSGARD_PORTAL = BLOCKS.registerBlock(
        "oversgard_portal",
        com.zionic.cosmic.dimension.OversgardPortalBlock::new,
        props -> props.mapColor(MapColor.COLOR_PURPLE).strength(25.0f, 1200.0f).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(s -> 15)
    );
    public static final DeferredBlock<com.zionic.cosmic.dimension.SgardiosPedestalBlock> SGARDIOS_PEDESTAL = BLOCKS.registerBlock(
        "sgardios_pedestal",
        com.zionic.cosmic.dimension.SgardiosPedestalBlock::new,
        props -> props.mapColor(MapColor.COLOR_MAGENTA).strength(50.0f, 3600000.0f).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 15)
    );
}
