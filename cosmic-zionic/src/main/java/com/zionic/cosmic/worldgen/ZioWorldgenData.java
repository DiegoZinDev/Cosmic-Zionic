package com.zionic.cosmic.worldgen;

import com.zionic.cosmic.CosmicZionicMod;
import com.zionic.cosmic.registry.ZioBlocks;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class ZioWorldgenData {

    // Configured Feature Keys
    public static final ResourceKey<ConfiguredFeature<?, ?>> CFG_ZIONITE_OVERWORLD = ResourceKey.create(
        Registries.CONFIGURED_FEATURE, Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "zionite_overworld")
    );
    public static final ResourceKey<ConfiguredFeature<?, ?>> CFG_ZIONITE_DEEPSLATE_BURIED = ResourceKey.create(
        Registries.CONFIGURED_FEATURE, Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "zionite_deepslate_buried")
    );
    public static final ResourceKey<ConfiguredFeature<?, ?>> CFG_ZIONITE_END = ResourceKey.create(
        Registries.CONFIGURED_FEATURE, Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "zionite_end")
    );
    public static final ResourceKey<ConfiguredFeature<?, ?>> CFG_ZIONITE_OVERSGARD = ResourceKey.create(
        Registries.CONFIGURED_FEATURE, Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "zionite_oversgard")
    );

    // Placed Feature Keys
    public static final ResourceKey<PlacedFeature> PLACED_ZIONITE_OVERWORLD = ResourceKey.create(
        Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "zionite_overworld")
    );
    public static final ResourceKey<PlacedFeature> PLACED_ZIONITE_DEEPSLATE_BURIED = ResourceKey.create(
        Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "zionite_deepslate_buried")
    );
    public static final ResourceKey<PlacedFeature> PLACED_ZIONITE_END = ResourceKey.create(
        Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "zionite_end")
    );
    public static final ResourceKey<PlacedFeature> PLACED_ZIONITE_OVERSGARD = ResourceKey.create(
        Registries.PLACED_FEATURE, Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "zionite_oversgard")
    );

    // Biome Modifier Keys
    public static final ResourceKey<net.neoforged.neoforge.common.world.BiomeModifier> MOD_ZIONITE_OVERWORLD = ResourceKey.create(
        NeoForgeRegistries.Keys.BIOME_MODIFIERS, Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "zionite_overworld")
    );
    public static final ResourceKey<net.neoforged.neoforge.common.world.BiomeModifier> MOD_ZIONITE_END = ResourceKey.create(
        NeoForgeRegistries.Keys.BIOME_MODIFIERS, Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "zionite_end")
    );

    public static RegistrySetBuilder createBuilder() {
        return new RegistrySetBuilder()
            .add(Registries.CONFIGURED_FEATURE, context -> {
                context.register(
                    CFG_ZIONITE_OVERWORLD,
                    new ConfiguredFeature<>(
                        Feature.ORE,
                        new OreConfiguration(
                            java.util.List.of(
                                OreConfiguration.target(new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES), ZioBlocks.ZIONITE_ORE.get().defaultBlockState()),
                                OreConfiguration.target(new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES), ZioBlocks.DEEPSLATE_ZIONITE_ORE.get().defaultBlockState())
                            ),
                            6,
                            0.2f
                        )
                    )
                );

                context.register(
                    CFG_ZIONITE_DEEPSLATE_BURIED,
                    new ConfiguredFeature<>(
                        Feature.ORE,
                        new OreConfiguration(
                            java.util.List.of(
                                OreConfiguration.target(new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES), ZioBlocks.DEEPSLATE_ZIONITE_ORE.get().defaultBlockState())
                            ),
                            9,
                            0.6f
                        )
                    )
                );

                context.register(
                    CFG_ZIONITE_END,
                    new ConfiguredFeature<>(
                        Feature.ORE,
                        new OreConfiguration(
                            new BlockMatchTest(Blocks.END_STONE),
                            ZioBlocks.END_ZIONITE_ORE.get().defaultBlockState(),
                            7,
                            0.2f
                        )
                    )
                );

                context.register(
                    CFG_ZIONITE_OVERSGARD,
                    new ConfiguredFeature<>(
                        Feature.ORE,
                        new OreConfiguration(
                            java.util.List.of(
                                OreConfiguration.target(new BlockMatchTest(Blocks.OBSIDIAN), ZioBlocks.OVERSGARD_ZIONITE_ORE.get().defaultBlockState()),
                                OreConfiguration.target(new BlockMatchTest(Blocks.CRYING_OBSIDIAN), ZioBlocks.OVERSGARD_ZIONITE_ORE.get().defaultBlockState())
                            ),
                            10,
                            0.15f
                        )
                    )
                );
            })
            .add(Registries.PLACED_FEATURE, context -> {
                var configured = context.lookup(Registries.CONFIGURED_FEATURE);

                context.register(
                    PLACED_ZIONITE_OVERWORLD,
                    new PlacedFeature(
                        configured.getOrThrow(CFG_ZIONITE_OVERWORLD),
                        java.util.List.of(
                            CountPlacement.of(4),
                            InSquarePlacement.spread(),
                            HeightRangePlacement.triangle(VerticalAnchor.absolute(-60), VerticalAnchor.absolute(24)),
                            BiomeFilter.biome()
                        )
                    )
                );

                context.register(
                    PLACED_ZIONITE_DEEPSLATE_BURIED,
                    new PlacedFeature(
                        configured.getOrThrow(CFG_ZIONITE_DEEPSLATE_BURIED),
                        java.util.List.of(
                            CountPlacement.of(3),
                            InSquarePlacement.spread(),
                            HeightRangePlacement.uniform(VerticalAnchor.bottom(), VerticalAnchor.absolute(-16)),
                            BiomeFilter.biome()
                        )
                    )
                );

                context.register(
                    PLACED_ZIONITE_END,
                    new PlacedFeature(
                        configured.getOrThrow(CFG_ZIONITE_END),
                        java.util.List.of(
                            CountPlacement.of(5),
                            InSquarePlacement.spread(),
                            HeightRangePlacement.uniform(VerticalAnchor.absolute(8), VerticalAnchor.absolute(76)),
                            BiomeFilter.biome()
                        )
                    )
                );

                context.register(
                    PLACED_ZIONITE_OVERSGARD,
                    new PlacedFeature(
                        configured.getOrThrow(CFG_ZIONITE_OVERSGARD),
                        java.util.List.of(
                            CountPlacement.of(8),
                            InSquarePlacement.spread(),
                            HeightRangePlacement.uniform(VerticalAnchor.absolute(16), VerticalAnchor.absolute(120)),
                            BiomeFilter.biome()
                        )
                    )
                );
            })
            .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, context -> {
                var biomes = context.lookup(Registries.BIOME);
                var placed = context.lookup(Registries.PLACED_FEATURE);

                context.register(
                    MOD_ZIONITE_OVERWORLD,
                    new BiomeModifiers.AddFeaturesBiomeModifier(
                        biomes.getOrThrow(BiomeTags.IS_OVERWORLD),
                        HolderSet.direct(placed.getOrThrow(PLACED_ZIONITE_OVERWORLD), placed.getOrThrow(PLACED_ZIONITE_DEEPSLATE_BURIED)),
                        GenerationStep.Decoration.UNDERGROUND_ORES
                    )
                );

                context.register(
                    MOD_ZIONITE_END,
                    new BiomeModifiers.AddFeaturesBiomeModifier(
                        biomes.getOrThrow(BiomeTags.IS_END),
                        HolderSet.direct(placed.getOrThrow(PLACED_ZIONITE_END)),
                        GenerationStep.Decoration.UNDERGROUND_ORES
                    )
                );
            });
    }
}
