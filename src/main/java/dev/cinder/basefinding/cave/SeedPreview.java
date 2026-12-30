package dev.cinder.basefinding.cave;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.chunk.PalettesFactory;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.block.Blocks;
import net.minecraft.world.chunk.ProtoChunk;
import net.minecraft.world.chunk.UpgradeData;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.world.gen.carver.ConfiguredCarver;
import net.minecraft.world.gen.chunk.NoiseChunkGenerator;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.biome.source.MultiNoiseBiomeSource;
import net.minecraft.world.gen.chunk.ChunkGeneratorSettings;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.world.biome.GenerationSettings;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.StructureWeightSampler;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.world.gen.carver.CarverContext;
import net.minecraft.world.gen.chunk.AquiferSampler;
import net.minecraft.world.gen.chunk.ChunkNoiseSampler;
import net.minecraft.world.gen.carver.CarvingMask;
import net.minecraft.world.gen.chunk.Blender;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.BuiltinRegistries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.biome.source.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.biome.source.MultiNoiseBiomeSourceParameterLists;

/**
 * Recreates the original seed source: vanilla overworld noise generation into a private
 * proto-chunk, followed by the configured cave carvers from the surrounding 17 x 17 chunks.
 * Only the requested vertical slice is converted to the wall scanner's voxel grid.
 *
 * <p>This mirrors the recovered generator's flow. It does not run surface building,
 * structures, or feature decoration; the original class did not run those stages either.
 */
public final class SeedPreview {
    private static volatile RegistryWrapper.WrapperLookup builtInRegistries;

    private final long seed;
    private final DynamicRegistryManager registryManager;
    private final HeightLimitView heightLimit;
    private final RegistryEntry<ChunkGeneratorSettings> settings;
    private final NoiseChunkGenerator generator;
    private final NoiseConfig noiseConfig;
    private final MultiNoiseBiomeSource biomeSource;
    private final BiomeAccess biomeAccess;
    private final AquiferSampler.FluidLevelSampler fluidLevelSampler;
    private final PalettesFactory palettesFactory;
    private final ConcurrentHashMap<Long, GenerationSettings> generationSettings = new ConcurrentHashMap<>();

    public SeedPreview(long seed, DynamicRegistryManager registryManager, int bottomY, int height) {
        this.seed = seed;
        this.registryManager = registryManager;
        this.heightLimit = HeightLimitView.create(bottomY, height);
        RegistryWrapper.WrapperLookup registries = builtInRegistries();

        this.settings = registries.getOrThrow(RegistryKeys.CHUNK_GENERATOR_SETTINGS)
                .getOrThrow(ChunkGeneratorSettings.OVERWORLD);
        RegistryEntry<MultiNoiseBiomeSourceParameterList> biomeParameters = registries
                .getOrThrow(RegistryKeys.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
        this.biomeSource = MultiNoiseBiomeSource.create(biomeParameters);
        this.generator = new NoiseChunkGenerator(biomeSource, settings);
        this.noiseConfig = NoiseConfig.create(settings.value(),
                registries.getOrThrow(RegistryKeys.NOISE_PARAMETERS), seed);
        this.biomeAccess = new BiomeAccess(
                (x, y, z) -> biomeSource.getBiome(x, y, z, noiseConfig.getMultiNoiseSampler()),
                BiomeAccess.hashSeed(seed));
        var lava = new AquiferSampler.FluidLevel(-54, Blocks.LAVA.getDefaultState());
        var sea = new AquiferSampler.FluidLevel(settings.value().seaLevel(), settings.value().defaultFluid());
        int lavaLimit = Math.min(-54, settings.value().generationShapeConfig().minimumY());
        this.fluidLevelSampler = (x, y, z) -> y < lavaLimit ? lava : sea;
        this.palettesFactory = PalettesFactory.fromRegistryManager(registryManager);
    }

    public long seed() {
        return seed;
    }

    public byte[] grid(int chunkX, int chunkZ, int lo, int hi) {
        ChunkPos targetPos = new ChunkPos(chunkX, chunkZ);
        ProtoChunk chunk = new ProtoChunk(targetPos, UpgradeData.NO_UPGRADE_DATA, heightLimit,
                palettesFactory, null);
        ChunkNoiseSampler noiseSampler = chunk.getOrCreateChunkNoiseSampler(candidate -> ChunkNoiseSampler.create(
                candidate, noiseConfig, StructureWeightSampler.field_61464, settings.value(),
                fluidLevelSampler, Blender.getNoBlending()));

        generator.populateNoise(Blender.getNoBlending(), noiseConfig, null, chunk).join();
        if (Thread.currentThread().isInterrupted()) return null;
        carveCaves(chunk, targetPos, noiseSampler);
        if (Thread.currentThread().isInterrupted()) return null;
        return ChunkVoxelGrid.fromContainers(chunk, targetPos.toLong(), 0, lo, hi).build();
    }

    private void carveCaves(ProtoChunk chunk, ChunkPos targetPos, ChunkNoiseSampler noiseSampler) {
        CarverContext context = new CarverContext(generator, registryManager, heightLimit,
                noiseSampler, noiseConfig, settings.value().surfaceRule());
        CarvingMask carvingMask = chunk.getOrCreateCarvingMask();
        ChunkRandom random = new ChunkRandom(new CheckedRandom(0L));

        for (int offsetX = -8; offsetX <= 8; offsetX++) {
            if (Thread.currentThread().isInterrupted()) return;
            for (int offsetZ = -8; offsetZ <= 8; offsetZ++) {
                ChunkPos sourcePos = new ChunkPos(targetPos.x + offsetX, targetPos.z + offsetZ);
                int carverIndex = 0;
                for (RegistryEntry<ConfiguredCarver<?>> entry : settingsFor(sourcePos).getCarversForStep()) {
                    ConfiguredCarver<?> carver = entry.value();
                    random.setCarverSeed(seed + carverIndex, sourcePos.x, sourcePos.z);
                    if (carver.shouldCarve(random)) {
                        carver.carve(context, chunk, biomeAccess::getBiome, random,
                                noiseSampler.getAquiferSampler(), sourcePos, carvingMask);
                    }
                    carverIndex++;
                }
            }
        }
    }

    private GenerationSettings settingsFor(ChunkPos chunkPos) {
        long key = chunkPos.toLong();
        GenerationSettings cached = generationSettings.get(key);
        if (cached != null) return cached;

        var biome = biomeSource.getBiome(
                BiomeCoords.fromBlock(chunkPos.getStartX()), 0,
                BiomeCoords.fromBlock(chunkPos.getStartZ()), noiseConfig.getMultiNoiseSampler());
        GenerationSettings result = generator.getGenerationSettings(biome);
        if (generationSettings.size() > 50_000) generationSettings.clear();
        GenerationSettings previous = generationSettings.putIfAbsent(key, result);
        return previous == null ? result : previous;
    }

    private static RegistryWrapper.WrapperLookup builtInRegistries() {
        RegistryWrapper.WrapperLookup lookup = builtInRegistries;
        if (lookup != null) return lookup;
        synchronized (SeedPreview.class) {
            lookup = builtInRegistries;
            if (lookup == null) builtInRegistries = lookup = BuiltinRegistries.createWrapperLookup();
        }
        return lookup;
    }
}
