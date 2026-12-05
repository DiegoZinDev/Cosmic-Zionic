package com.zionic.cosmic.dimension;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.zionic.cosmic.registry.ZioBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Custom Single-Big-Isle ChunkGenerator for THE OVERSGARD (`cosmiczionic:the_oversgard`).
 *
 * Sculpted Geometry centered at (0, 0) over endless cosmic purple void:
 *  - Sacred Flat Obsidian-Purple Arena (r <= 58) at Y = 72 with radial Zionite/Solaris runic ley-lines
 *    and 8 towering Obsidian-Amber Runic Obelisks at r = 46.
 *  - Outer Craggy Cosmic Rim (58 < r <= 148) rising up to Y = 88.
 *  - Tapered Inverted Stalactite Underside (Y = 18 .. 72) rich in `oversgard_zionite_ore`.
 *  - Pure abyssal void everywhere outside r > 150!
 */
public class OversgardChunkGenerator extends ChunkGenerator {
    public static final MapCodec<OversgardChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource)
        ).apply(instance, OversgardChunkGenerator::new)
    );

    public static final int ISLAND_RADIUS = 148;
    public static final int ARENA_RADIUS = 58;
    public static final int SURFACE_Y = 72;

    /** Injected by ZioBlocks / ZioDimensions for the central (0, 73, 0) Sgardios Shrine + Sky Beacon. */
    public static Supplier<BlockState> SHRINE_BLOCK_SUPPLIER = null;

    public OversgardChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public void applyCarvers(
        WorldGenRegion level,
        long seed,
        RandomState random,
        BiomeManager biomeManager,
        StructureManager structureManager,
        ChunkAccess chunk
    ) {}

    @Override
    public void buildSurface(
        WorldGenRegion level,
        StructureManager structureManager,
        RandomState random,
        ChunkAccess chunk
    ) {}

    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {}

    @Override
    public int getGenDepth() {
        return 256;
    }

    @Override
    public int getSeaLevel() {
        return 0;
    }

    @Override
    public int getMinY() {
        return 0;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(
        Blender blender,
        RandomState randomState,
        StructureManager structureManager,
        ChunkAccess chunk
    ) {
        int chunkMinX = chunk.getPos().getMinBlockX();
        int chunkMinZ = chunk.getPos().getMinBlockZ();

        // Fast reject for distant void chunks outside the Single Big Isle bounding circle
        double closestX = Math.clamp(0.0, chunkMinX, chunkMinX + 15);
        double closestZ = Math.clamp(0.0, chunkMinZ, chunkMinZ + 15);
        if (closestX * closestX + closestZ * closestZ > (ISLAND_RADIUS + 6.0) * (ISLAND_RADIUS + 6.0)) {
            return CompletableFuture.completedFuture(chunk);
        }

        BlockState obsidian = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        BlockState blackstone = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        BlockState oversgardOre = ZioBlocks.OVERSGARD_ZIONITE_ORE.get().defaultBlockState();
        BlockState zioniteTrim = ZioBlocks.ZIONITE_BLOCK.get().defaultBlockState();
        BlockState solarisRune = ZioBlocks.SOLARIS_BLOCK.get().defaultBlockState();
        BlockState sgardianCrown = ZioBlocks.SGARDIAN_BLOCK.get().defaultBlockState();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int lx = 0; lx < 16; lx++) {
            int wx = chunkMinX + lx;
            for (int lz = 0; lz < 16; lz++) {
                int wz = chunkMinZ + lz;
                double dist = Math.hypot(wx, wz);
                double rimWarp = pseudoNoise2D(wx * 0.045, wz * 0.045) * 8.5 + pseudoNoise2D(wx * 0.11, wz * 0.11) * 3.5;
                double effectiveRadius = ISLAND_RADIUS + rimWarp;
                if (dist > effectiveRadius) {
                    continue;
                }

                int topY = computeSurfaceHeight(wx, wz, dist, effectiveRadius);
                int bottomY = computeUndersideBottom(wx, wz, dist, effectiveRadius);

                for (int y = bottomY; y <= topY; y++) {
                    pos.set(wx, y, wz);
                    BlockState state;
                    if (y == topY) {
                        state = selectSurfaceBlock(wx, wz, dist, obsidian, blackstone, zioniteTrim, solarisRune);
                    } else if (y < topY - 3 && isOreVein(wx, y, wz)) {
                        state = oversgardOre;
                    } else {
                        state = obsidian;
                    }
                    chunk.setBlockState(pos, state, 0);
                }

                // 8 Towering Cosmic Runic Obelisks around the arena perimeter (radius 46)
                int obeliskHeight = computeObeliskExtraHeight(wx, wz);
                if (obeliskHeight > 0) {
                    for (int oy = 1; oy <= obeliskHeight; oy++) {
                        pos.set(wx, topY + oy, wz);
                        BlockState pillar = (oy == obeliskHeight)
                            ? sgardianCrown
                            : (oy % 4 == 0 ? solarisRune : obsidian);
                        chunk.setBlockState(pos, pillar, 0);
                    }
                }

                // Central Sgardios Awakening Pedestal & Sky Beacon at (0, SURFACE_Y + 1, 0)
                if (wx == 0 && wz == 0 && SHRINE_BLOCK_SUPPLIER != null) {
                    pos.set(0, SURFACE_Y, 0);
                    chunk.setBlockState(pos, sgardianCrown, 0);
                    pos.set(0, SURFACE_Y + 1, 0);
                    chunk.setBlockState(pos, SHRINE_BLOCK_SUPPLIER.get(), 0);
                }
            }
        }

        return CompletableFuture.completedFuture(chunk);
    }

    private static int computeSurfaceHeight(int wx, int wz, double dist, double effectiveRadius) {
        if (dist <= ARENA_RADIUS) {
            return SURFACE_Y;
        }
        double t = Mth.clamp((dist - ARENA_RADIUS) / Math.max(1.0, effectiveRadius - ARENA_RADIUS), 0.0, 1.0);
        double ridge = Math.sin(t * Math.PI) * 14.0 + pseudoNoise2D(wx * 0.08, wz * 0.08) * 4.5 * t;
        return SURFACE_Y + Math.max(0, (int) Math.round(ridge));
    }

    private static int computeUndersideBottom(int wx, int wz, double dist, double effectiveRadius) {
        double norm = Mth.clamp(dist / effectiveRadius, 0.0, 1.0);
        double depth = 52.0 * Math.pow(1.0 - norm, 1.55);
        double stalactite = Math.abs(pseudoNoise2D(wx * 0.14, wz * 0.14)) * 11.0 * (1.0 - norm * 0.65);
        return Math.max(8, (int) Math.round(SURFACE_Y - depth - stalactite));
    }

    private static BlockState selectSurfaceBlock(
        int wx, int wz, double dist,
        BlockState obsidian, BlockState blackstone,
        BlockState zioniteTrim, BlockState solarisRune
    ) {
        if (dist <= ARENA_RADIUS) {
            double ring = Math.abs(dist - 24.0);
            double outerRing = Math.abs(dist - 46.0);
            if (ring < 0.85 || outerRing < 0.85) {
                return solarisRune;
            }
            if ((Math.abs(wx) <= 1 || Math.abs(wz) <= 1) && dist > 3.0 && dist < 46.0 && ((Math.abs(wx) + Math.abs(wz)) % 3 == 0)) {
                return zioniteTrim;
            }
            return ((wx + wz) & 3) == 0 ? blackstone : obsidian;
        }
        return obsidian;
    }

    private static int computeObeliskExtraHeight(int wx, int wz) {
        for (int i = 0; i < 8; i++) {
            double angle = i * (Math.PI / 4.0);
            int cx = (int) Math.round(Math.cos(angle) * 46.0);
            int cz = (int) Math.round(Math.sin(angle) * 46.0);
            int dx = Math.abs(wx - cx);
            int dz = Math.abs(wz - cz);
            if (dx <= 1 && dz <= 1) {
                return (dx == 0 && dz == 0) ? 18 : 14;
            }
        }
        return 0;
    }

    private static boolean isOreVein(int x, int y, int z) {
        int cellHash = hash3D(x >> 2, y >> 2, z >> 2);
        if ((cellHash & 31) != 7) return false;
        return (hash3D(x, y, z) & 3) != 0;
    }

    private static double pseudoNoise2D(double x, double z) {
        int xi = Mth.floor(x);
        int zi = Mth.floor(z);
        double xf = x - xi;
        double zf = z - zi;
        double u = xf * xf * (3.0 - 2.0 * xf);
        double v = zf * zf * (3.0 - 2.0 * zf);

        double n00 = gradHash(xi, zi);
        double n10 = gradHash(xi + 1, zi);
        double n01 = gradHash(xi, zi + 1);
        double n11 = gradHash(xi + 1, zi + 1);
        return Mth.lerp(v, Mth.lerp(u, n00, n10), Mth.lerp(u, n01, n11));
    }

    private static double gradHash(int x, int z) {
        int h = hash3D(x, 137, z);
        return ((h & 0xFFFF) / 32767.5) - 1.0;
    }

    private static int hash3D(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 2147483647;
        h = (h ^ (h >> 13)) * 1274126177;
        return h ^ (h >> 16);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types heightmap, LevelHeightAccessor level, RandomState random) {
        double dist = Math.hypot(x, z);
        double eff = ISLAND_RADIUS + pseudoNoise2D(x * 0.045, z * 0.045) * 8.5;
        if (dist > eff) return 0;
        return computeSurfaceHeight(x, z, dist, eff) + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor height, RandomState random) {
        double dist = Math.hypot(x, z);
        double eff = ISLAND_RADIUS + pseudoNoise2D(x * 0.045, z * 0.045) * 8.5;
        if (dist > eff) {
            return new NoiseColumn(0, new BlockState[0]);
        }
        int top = computeSurfaceHeight(x, z, dist, eff);
        int bot = computeUndersideBottom(x, z, dist, eff);
        BlockState[] states = new BlockState[top + 1];
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState obs = Blocks.CRYING_OBSIDIAN.defaultBlockState();
        for (int y = 0; y <= top; y++) {
            states[y] = y >= bot ? obs : air;
        }
        return new NoiseColumn(0, states);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("ZioNic Oversgard Single Isle | r=" + String.format("%.1f", Math.hypot(pos.getX(), pos.getZ())));
    }
}
