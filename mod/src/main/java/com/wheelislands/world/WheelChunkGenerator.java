package com.wheelislands.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.structure.StructureSet;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.util.math.random.RandomSeed;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.Heightmap;
import net.minecraft.world.SpawnHelper;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeAccess;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.Blender;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.VerticalBlockSample;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Chunk generator of the "Create: Wheel Islands" world type.
 * Terrain is computed per column from {@link IslandLayout}; nothing is pre-generated.
 */
public class WheelChunkGenerator extends ChunkGenerator {
	public static final Codec<WheelChunkGenerator> CODEC = RecordCodecBuilder.create(inst -> inst.group(
			BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.getBiomeSource()),
			IslandLayout.Params.CODEC.optionalFieldOf("layout").forGetter(g -> Optional.of(g.holder.params))
	).apply(inst, WheelChunkGenerator::new));

	private static final int SEA = IslandLayout.SEA;

	public final LayoutHolder holder;

	public WheelChunkGenerator(BiomeSource biomeSource, Optional<IslandLayout.Params> params) {
		super(biomeSource);
		this.holder = new LayoutHolder(params.orElseGet(IslandLayout.Params::fromConfig));
		if (biomeSource instanceof WheelBiomeSource w) w.setHolder(holder);
	}

	public IslandLayout layout() {
		return holder.get();
	}

	@Override
	protected Codec<? extends ChunkGenerator> getCodec() {
		return CODEC;
	}

	@Override
	public StructurePlacementCalculator createStructurePlacementCalculator(RegistryWrapper<StructureSet> structureSetRegistry, NoiseConfig noiseConfig, long seed) {
		holder.init(seed);
		return super.createStructurePlacementCalculator(structureSetRegistry, noiseConfig, seed);
	}

	@Override
	public void carve(ChunkRegion chunkRegion, long seed, NoiseConfig noiseConfig, BiomeAccess biomeAccess, StructureAccessor structureAccessor, Chunk chunk, GenerationStep.Carver carverStep) {
	}

	@Override
	public void buildSurface(ChunkRegion region, StructureAccessor structures, NoiseConfig noiseConfig, Chunk chunk) {
	}

	@Override
	public void populateEntities(ChunkRegion region) {
		ChunkPos cp = region.getCenterPos();
		RegistryEntry<Biome> biome = region.getBiome(cp.getStartPos().withY(region.getTopY() - 1));
		ChunkRandom random = new ChunkRandom(new CheckedRandom(RandomSeed.getSeed()));
		random.setPopulationSeed(region.getSeed(), cp.getStartX(), cp.getStartZ());
		SpawnHelper.populateEntities(region, biome, cp, random);
	}

	@Override
	public void generateFeatures(StructureWorldAccess world, Chunk chunk, StructureAccessor structureAccessor) {
		super.generateFeatures(world, chunk, structureAccessor);
		Structures.generate(world, chunk.getPos(), layout());
	}

	@Override
	public int getWorldHeight() {
		return 384;
	}

	@Override
	public int getSeaLevel() {
		return SEA;
	}

	@Override
	public int getMinimumY() {
		return -64;
	}

	@Override
	public int getSpawnHeight(HeightLimitView world) {
		return IslandLayout.PLAZA_Y + 1;
	}

	@Override
	public int getHeight(int x, int z, Heightmap.Type heightmap, HeightLimitView world, NoiseConfig noiseConfig) {
		int top = layout().sample(x, z).height() + 1;
		boolean wet = heightmap.getBlockPredicate().test(Blocks.WATER.getDefaultState());
		return wet ? Math.max(top, SEA) : top;
	}

	@Override
	public VerticalBlockSample getColumnSample(int x, int z, HeightLimitView world, NoiseConfig noiseConfig) {
		IslandLayout.Col c = layout().sample(x, z);
		int minY = world.getBottomY();
		BlockState[] states = new BlockState[world.getHeight()];
		for (int i = 0; i < states.length; i++) {
			int y = minY + i;
			if (y <= c.height()) states[i] = Blocks.STONE.getDefaultState();
			else if (y < SEA) states[i] = Blocks.WATER.getDefaultState();
			else states[i] = Blocks.AIR.getDefaultState();
		}
		return new VerticalBlockSample(minY, states);
	}

	@Override
	public void getDebugHudText(List<String> text, NoiseConfig noiseConfig, BlockPos pos) {
		IslandLayout.Col c = layout().sample(pos.getX(), pos.getZ());
		text.add("WheelIslands: island=" + c.island() + " zone=" + c.zone() + " h=" + c.height());
	}

	@Override
	public CompletableFuture<Chunk> populateNoise(Executor executor, Blender blender, NoiseConfig noiseConfig, StructureAccessor structureAccessor, Chunk chunk) {
		return CompletableFuture.supplyAsync(() -> {
			fill(chunk);
			return chunk;
		}, Util.getMainWorkerExecutor());
	}

	// ------------------------------------------------------------------ terrain

	private static final BlockState STONE = Blocks.STONE.getDefaultState();
	private static final BlockState DEEPSLATE = Blocks.DEEPSLATE.getDefaultState();
	private static final BlockState WATER = Blocks.WATER.getDefaultState();
	private static final BlockState AIR = Blocks.AIR.getDefaultState();
	private static final BlockState LAVA = Blocks.LAVA.getDefaultState();
	private static final BlockState BEDROCK = Blocks.BEDROCK.getDefaultState();
	private static final BlockState SAND = Blocks.SAND.getDefaultState();
	private static final BlockState GRAVEL = Blocks.GRAVEL.getDefaultState();
	private static final BlockState DIRT = Blocks.DIRT.getDefaultState();
	private static final BlockState GRASS = Blocks.GRASS_BLOCK.getDefaultState();
	private static final BlockState SANDSTONE = Blocks.SANDSTONE.getDefaultState();
	private static final BlockState SNOW = Blocks.SNOW_BLOCK.getDefaultState();
	private static final BlockState MYCELIUM = Blocks.MYCELIUM.getDefaultState();
	private static final BlockState CLAY = Blocks.CLAY.getDefaultState();
	private static final BlockState PACKED_ICE = Blocks.PACKED_ICE.getDefaultState();

	private static int hash(int x, int y, int z) {
		int h = x * 374761393 + y * 668265263 + z * 1274126177;
		h = (h ^ (h >>> 13)) * 1103515245;
		return h ^ (h >>> 16);
	}

	private void fill(Chunk chunk) {
		IslandLayout L = layout();
		ChunkPos cp = chunk.getPos();
		int minY = chunk.getBottomY();
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				int x = cp.getStartX() + lx, z = cp.getStartZ() + lz;
				fillColumn(chunk, L, L.sample(x, z), x, z, lx, lz, minY);
			}
		}
		Heightmap.populateHeightmaps(chunk, EnumSet.of(Heightmap.Type.OCEAN_FLOOR_WG, Heightmap.Type.WORLD_SURFACE_WG));
	}

	private static void put(Chunk chunk, int lx, int y, int lz, BlockState s) {
		ChunkSection sec = chunk.getSection(chunk.getSectionIndex(y));
		sec.setBlockState(lx, y & 15, lz, s, false);
	}

	private void fillColumn(Chunk chunk, IslandLayout L, IslandLayout.Col c, int x, int z, int lx, int lz, int minY) {
		int h = c.height();
		int top = Math.max(h, SEA - 1);
		boolean caves = c.f() > -0.10 && h > SEA - 30;
		BlockState[] surf = surface(L, c, x, z);
		IslandLayout.Zone zone = c.zone();
		for (int y = minY; y <= top; y++) {
			BlockState s;
			if (y == minY || (y < minY + 5 && (hash(x, y, z) & 3) > (y - minY) - 1)) s = BEDROCK;
			else if (y > h) s = WATER;
			else if (y == h) s = surf[0];
			else if (y >= h - 3) s = surf[1];
			else s = underground(L, c, zone, x, y, z, h);
			if (caves && y < h - 2 && y > minY + 6 && carved(L, x, y, z, h)) {
				if (y <= SEA - 1 && c.f() < 0.15) s = WATER;
				else if (y <= minY + 12) s = LAVA;
				else s = AIR;
			}
			put(chunk, lx, y, lz, s);
		}
	}

	private boolean carved(IslandLayout L, int x, int y, int z, int h) {
		double c1 = L.nCave1.noise3(x * 0.022, y * 0.034, z * 0.022);
		if (Math.abs(c1) < 0.06) {
			double c2 = L.nCave2.noise3(x * 0.022 + 100, y * 0.034, z * 0.022 + 100);
			if (Math.abs(c2) < 0.06) return true;
		}
		if (y < h - 12 && y > -50) {
			return L.nCave3.noise3(x * 0.011, y * 0.021, z * 0.011) > 0.55;
		}
		return false;
	}

	private BlockState underground(IslandLayout L, IslandLayout.Col c, IslandLayout.Zone zone, int x, int y, int z, int h) {
		boolean deep = y < 0 || (y < 8 && (hash(x, y, z) & 7) < (8 - y));
		int hs = hash(x, y, z);
		if (y < h - 6) {
			switch (zone) {
				case SNOW:
					if ((hs & 1023) == 7) return deep ? Blocks.DEEPSLATE_DIAMOND_ORE.getDefaultState() : Blocks.DIAMOND_ORE.getDefaultState();
					if ((hs & 255) == 3) return deep ? Blocks.DEEPSLATE_LAPIS_ORE.getDefaultState() : Blocks.LAPIS_ORE.getDefaultState();
					if (y > 40 && L.nIce.noise3(x * 0.05, y * 0.05, z * 0.05) > 0.15) return PACKED_ICE;
					break;
				case MOUNTAIN:
					if ((hs & 511) == 11) return deep ? Blocks.DEEPSLATE_EMERALD_ORE.getDefaultState() : Blocks.EMERALD_ORE.getDefaultState();
					if ((hs & 1023) == 5) return deep ? Blocks.DEEPSLATE_DIAMOND_ORE.getDefaultState() : Blocks.DIAMOND_ORE.getDefaultState();
					break;
				case DESERT:
					if ((hs & 255) == 9) return deep ? Blocks.DEEPSLATE_GOLD_ORE.getDefaultState() : Blocks.GOLD_ORE.getDefaultState();
					if (y > h - 14 && y > 20) return SANDSTONE;
					break;
				case JUNGLE:
					if ((hs & 255) == 13) return deep ? Blocks.DEEPSLATE_COPPER_ORE.getDefaultState() : Blocks.COPPER_ORE.getDefaultState();
					break;
				default:
					break;
			}
		}
		return deep ? DEEPSLATE : STONE;
	}

	private BlockState[] surface(IslandLayout L, IslandLayout.Col c, int x, int z) {
		int h = c.height();
		int hs = hash(x, 0, z);
		if (!c.land()) {
			if (h >= SEA - 12) return new BlockState[]{(hs & 7) == 0 ? CLAY : SAND, SAND};
			return new BlockState[]{GRAVEL, GRAVEL};
		}
		if (c.river() || h < SEA) return new BlockState[]{(hs & 3) == 0 ? GRAVEL : SAND, DIRT};
		if (c.beach()) return new BlockState[]{SAND, SAND};
		if (c.island() == 0) {
			IslandLayout.Island is = L.islands[0];
			double d = Math.hypot(x - is.cx(), z - is.cz());
			if (d <= IslandLayout.PLAZA_R) {
				BlockState top;
				if (d <= 12.5) top = (((x >> 1) + (z >> 1)) & 1) == 0 ? Blocks.POLISHED_ANDESITE.getDefaultState() : Blocks.SMOOTH_STONE.getDefaultState();
				else if (d <= 14.0) top = Blocks.CUT_COPPER.getDefaultState();
				else {
					int m = hs & 15;
					top = m == 0 ? Blocks.CRACKED_STONE_BRICKS.getDefaultState() : m == 1 ? Blocks.MOSSY_STONE_BRICKS.getDefaultState() : Blocks.STONE_BRICKS.getDefaultState();
				}
				return new BlockState[]{top, Blocks.STONE_BRICKS.getDefaultState()};
			}
		}
		switch (c.zone()) {
			case SNOW:
				if (h > SEA + 50) return new BlockState[]{SNOW, STONE};
				return new BlockState[]{GRASS, DIRT};
			case DESERT:
				return new BlockState[]{SAND, h - 0 > 0 ? SAND : SANDSTONE};
			case MUSHROOM:
				return new BlockState[]{MYCELIUM, DIRT};
			case MOUNTAIN:
				if (h > SEA + 88) return new BlockState[]{SNOW, STONE};
				if (h > SEA + 34) return new BlockState[]{(hs & 7) == 0 ? GRAVEL : STONE, STONE};
				return new BlockState[]{GRASS, DIRT};
			case CENTER_MOUNTAIN:
				if (h > SEA + 80) return new BlockState[]{SNOW, STONE};
				if (h > SEA + 38) return new BlockState[]{(hs & 7) == 0 ? GRAVEL : STONE, STONE};
				return new BlockState[]{GRASS, DIRT};
			default:
				return new BlockState[]{GRASS, DIRT};
		}
	}
}
