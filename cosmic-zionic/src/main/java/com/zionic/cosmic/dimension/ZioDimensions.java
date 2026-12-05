package com.zionic.cosmic.dimension;

import com.mojang.serialization.MapCodec;
import com.zionic.cosmic.CosmicZionicMod;
import com.zionic.cosmic.registry.ZioBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Dimension keys, custom ChunkGenerator registry, and safe portal teleportation
 * helpers for THE OVERSGARD (`cosmiczionic:the_oversgard`).
 */
public final class ZioDimensions {
    private ZioDimensions() {}

    public static final ResourceKey<Level> THE_OVERSGARD = ResourceKey.create(
        Registries.DIMENSION,
        Identifier.fromNamespaceAndPath(CosmicZionicMod.MOD_ID, "the_oversgard")
    );

    public static final DeferredRegister<MapCodec<? extends ChunkGenerator>> CHUNK_GENERATORS =
        DeferredRegister.create(Registries.CHUNK_GENERATOR, CosmicZionicMod.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends ChunkGenerator>, MapCodec<OversgardChunkGenerator>> OVERSGARD_ISLE =
        CHUNK_GENERATORS.register("oversgard_isle", () -> OversgardChunkGenerator.CODEC);

    /**
     * Ensures THE OVERSGARD is initialized on servers where it was not baked into
     * initial world settings (e.g., pre-existing saves or GameTestServer).
     */
    public static void onServerStarting(ServerStartingEvent event) {
        MinecraftServer server = event.getServer();
        if (server.getLevel(THE_OVERSGARD) != null) {
            return;
        }
        var dimTypes = server.registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE);
        var dimTypeKey = ResourceKey.create(Registries.DIMENSION_TYPE, THE_OVERSGARD.identifier());
        var dimTypeOpt = dimTypes.get(dimTypeKey);
        if (dimTypeOpt.isEmpty()) {
            return;
        }
        Holder<Biome> endBiome = server.registryAccess()
            .lookupOrThrow(Registries.BIOME)
            .getOrThrow(Biomes.THE_END);
        LevelStem stem = new LevelStem(dimTypeOpt.get(), new OversgardChunkGenerator(new FixedBiomeSource(endBiome)));
        DerivedLevelData derivedData = new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData());
        long seed = server.overworld().getSeed();
        ServerLevel oversgard = new ServerLevel(
            server,
            server.executor,
            server.storageSource,
            derivedData,
            THE_OVERSGARD,
            stem,
            server.getWorldData().isDebugWorld(),
            BiomeManager.obfuscateSeed(seed),
            List.of(),
            false
        );
        oversgard.getWorldBorder().setAbsoluteMaxSize(server.getAbsoluteMaxWorldSize());
        server.getPlayerList().addWorldborderListener(oversgard);
        server.levels.put(THE_OVERSGARD, oversgard);
        server.markWorldsDirty();
        NeoForge.EVENT_BUS.post(new LevelEvent.Load(oversgard));
    }

    /**
     * Teleports a player between the Overworld and The Oversgard safely.
     * Inside The Oversgard, ensures the central Sgardios Shrine and a 3x3x3 safe landing
     * pocket at (0, 73, 14) over solid obsidian exist before transferring the player.
     */
    public static void teleportToggleOversgard(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }

        if (player.level().dimension().equals(THE_OVERSGARD)) {
            ServerLevel overworld = server.overworld();
            BlockPos spawnPos = overworld.getRespawnData().pos();
            Vec3 dest = new Vec3(spawnPos.getX() + 0.5, spawnPos.getY() + 1.0, spawnPos.getZ() + 0.5);
            player.teleport(new TeleportTransition(
                overworld,
                dest,
                Vec3.ZERO,
                player.getYRot(),
                player.getXRot(),
                TeleportTransition.PLAY_PORTAL_SOUND
            ));
            return;
        }

        ServerLevel oversgard = server.getLevel(THE_OVERSGARD);
        if (oversgard == null) {
            player.sendOverlayMessage(
                Component.literal("The Oversgard dimension is unavailable!")
                    .withStyle(ChatFormatting.RED)
            );
            return;
        }

        BlockPos crownPos = new BlockPos(0, OversgardChunkGenerator.SURFACE_Y, 0);
        BlockPos pedestalPos = new BlockPos(0, OversgardChunkGenerator.SURFACE_Y + 1, 0);
        if (!oversgard.getBlockState(crownPos).is(ZioBlocks.SGARDIAN_BLOCK.get())) {
            oversgard.setBlockAndUpdate(crownPos, ZioBlocks.SGARDIAN_BLOCK.get().defaultBlockState());
        }
        if (!oversgard.getBlockState(pedestalPos).is(ZioBlocks.SGARDIOS_PEDESTAL.get())) {
            oversgard.setBlockAndUpdate(pedestalPos, ZioBlocks.SGARDIOS_PEDESTAL.get().defaultBlockState());
        }

        // Guarantee solid obsidian pad at y=72 and 3x3x3 air pocket at (0, 73..75, 14)
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = 13; dz <= 15; dz++) {
                BlockPos floorPos = new BlockPos(dx, OversgardChunkGenerator.SURFACE_Y, dz);
                if (!oversgard.getBlockState(floorPos).is(Blocks.OBSIDIAN)) {
                    oversgard.setBlockAndUpdate(floorPos, Blocks.OBSIDIAN.defaultBlockState());
                }
                for (int dy = 1; dy <= 3; dy++) {
                    BlockPos airPos = new BlockPos(dx, OversgardChunkGenerator.SURFACE_Y + dy, dz);
                    if (!oversgard.getBlockState(airPos).isAir()) {
                        oversgard.setBlockAndUpdate(airPos, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }

        player.teleport(new TeleportTransition(
            oversgard,
            new Vec3(0.5, 73.1, 14.5),
            Vec3.ZERO,
            180.0f,
            0.0f,
            TeleportTransition.PLAY_PORTAL_SOUND
        ));
        player.sendOverlayMessage(
            Component.translatable("message.cosmiczionic.oversgard.enter")
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
        );
    }
}
