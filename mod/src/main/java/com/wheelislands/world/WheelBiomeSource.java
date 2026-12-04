package com.wheelislands.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryOps;
import net.minecraft.registry.RegistryEntryLookup;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.biome.source.util.MultiNoiseUtil;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

/** Biome source: every island has its own set of biomes, the sea around it is tinted accordingly. */
public class WheelBiomeSource extends BiomeSource {
	public static final Codec<WheelBiomeSource> CODEC = RecordCodecBuilder.create(i -> i.group(
			RegistryOps.getEntryLookupCodec(RegistryKeys.BIOME)
	).apply(i, WheelBiomeSource::new));

	private final ThreadLocal<long[]> LAST_KEY = ThreadLocal.withInitial(() -> new long[]{Long.MIN_VALUE});
	private final ThreadLocal<RegistryEntry<Biome>[]> LAST_VAL = new ThreadLocal<>();

	private final Map<RegistryKey<Biome>, RegistryEntry<Biome>> entries = new LinkedHashMap<>();
	private volatile LayoutHolder holder = new LayoutHolder(IslandLayout.Params.fromConfig());

	@SafeVarargs
	private static RegistryKey<Biome>[] keys(RegistryKey<Biome>... k) {
		return k;
	}

	public WheelBiomeSource(RegistryEntryLookup<Biome> lookup) {
		for (RegistryKey<Biome> k : keys(BiomeKeys.PLAINS, BiomeKeys.MEADOW, BiomeKeys.FOREST, BiomeKeys.BIRCH_FOREST, BiomeKeys.FLOWER_FOREST,
				BiomeKeys.DARK_FOREST, BiomeKeys.WINDSWEPT_HILLS, BiomeKeys.WINDSWEPT_FOREST, BiomeKeys.STONY_PEAKS, BiomeKeys.JAGGED_PEAKS,
				BiomeKeys.SNOWY_PLAINS, BiomeKeys.SNOWY_TAIGA, BiomeKeys.FROZEN_PEAKS, BiomeKeys.SNOWY_BEACH, BiomeKeys.JUNGLE,
				BiomeKeys.BAMBOO_JUNGLE, BiomeKeys.SPARSE_JUNGLE, BiomeKeys.DESERT, BiomeKeys.MUSHROOM_FIELDS, BiomeKeys.RIVER,
				BiomeKeys.BEACH, BiomeKeys.OCEAN, BiomeKeys.DEEP_OCEAN, BiomeKeys.COLD_OCEAN, BiomeKeys.DEEP_COLD_OCEAN,
				BiomeKeys.LUKEWARM_OCEAN, BiomeKeys.DEEP_LUKEWARM_OCEAN, BiomeKeys.WARM_OCEAN, BiomeKeys.TAIGA)) {
			entries.put(k, lookup.getOrThrow(k));
		}
	}

	public void setHolder(LayoutHolder holder) {
		this.holder = holder;
	}

	@Override
	protected Codec<? extends BiomeSource> getCodec() {
		return CODEC;
	}

	@Override
	protected Stream<RegistryEntry<Biome>> biomeStream() {
		return entries.values().stream();
	}

	@SuppressWarnings("unchecked")
	@Override
	public RegistryEntry<Biome> getBiome(int qx, int qy, int qz, MultiNoiseUtil.MultiNoiseSampler sampler) {
		int bx = (qx << 2) + 2, bz = (qz << 2) + 2;
		long key = ((long) bx << 32) ^ (bz & 0xFFFFFFFFL);
		long[] last = LAST_KEY.get();
		RegistryEntry<Biome>[] val = LAST_VAL.get();
		if (val == null) {
			val = (RegistryEntry<Biome>[]) new RegistryEntry[1];
			LAST_VAL.set(val);
		}
		if (last[0] == key && val[0] != null) return val[0];
		RegistryEntry<Biome> b = entries.get(biomeKey(holder.get(), bx, bz));
		last[0] = key;
		val[0] = b;
		return b;
	}

	public static RegistryKey<Biome> biomeKey(IslandLayout L, int x, int z) {
		IslandLayout.Col c = L.sample(x, z);
		int coarse = ((x >> 6) * 31 + (z >> 6) * 17) & 7;
		int isl = c.island();
		IslandLayout.Zone iz = isl >= 0 ? L.islands[isl].zone() : IslandLayout.Zone.OCEAN;
		if (!c.land()) {
			boolean deep = c.height() < IslandLayout.SEA - 26;
			switch (iz) {
				case SNOW:
					return deep ? BiomeKeys.DEEP_COLD_OCEAN : BiomeKeys.COLD_OCEAN;
				case JUNGLE:
				case MUSHROOM:
					return deep ? BiomeKeys.DEEP_LUKEWARM_OCEAN : BiomeKeys.LUKEWARM_OCEAN;
				case DESERT:
					return deep ? BiomeKeys.DEEP_LUKEWARM_OCEAN : BiomeKeys.WARM_OCEAN;
				default:
					return deep ? BiomeKeys.DEEP_OCEAN : BiomeKeys.OCEAN;
			}
		}
		if (c.river() && iz != IslandLayout.Zone.SNOW) return BiomeKeys.RIVER;
		if (c.beach()) {
			return switch (iz) {
				case SNOW -> BiomeKeys.SNOWY_BEACH;
				case DESERT -> BiomeKeys.DESERT;
				case MUSHROOM -> BiomeKeys.MUSHROOM_FIELDS;
				default -> BiomeKeys.BEACH;
			};
		}
		int h = c.height();
		switch (c.zone()) {
			case CENTER_PLAINS:
				return coarse == 0 ? BiomeKeys.MEADOW : BiomeKeys.PLAINS;
			case CENTER_FOREST:
				return coarse % 2 == 0 ? BiomeKeys.FOREST : BiomeKeys.BIRCH_FOREST;
			case CENTER_MOUNTAIN:
				return h > IslandLayout.SEA + 70 ? BiomeKeys.STONY_PEAKS : BiomeKeys.WINDSWEPT_HILLS;
			case SNOW:
				if (h > IslandLayout.SEA + 50) return BiomeKeys.FROZEN_PEAKS;
				return coarse % 2 == 0 ? BiomeKeys.SNOWY_PLAINS : BiomeKeys.SNOWY_TAIGA;
			case JUNGLE:
				return coarse < 3 ? BiomeKeys.BAMBOO_JUNGLE : coarse < 6 ? BiomeKeys.JUNGLE : BiomeKeys.SPARSE_JUNGLE;
			case DESERT:
				return BiomeKeys.DESERT;
			case MUSHROOM:
				return BiomeKeys.MUSHROOM_FIELDS;
			case FOREST:
				return coarse < 3 ? BiomeKeys.FOREST : coarse < 5 ? BiomeKeys.BIRCH_FOREST : coarse < 7 ? BiomeKeys.DARK_FOREST : BiomeKeys.FLOWER_FOREST;
			case MOUNTAIN:
				if (h > IslandLayout.SEA + 80) return BiomeKeys.JAGGED_PEAKS;
				return coarse % 2 == 0 ? BiomeKeys.WINDSWEPT_HILLS : BiomeKeys.WINDSWEPT_FOREST;
			default:
				return BiomeKeys.PLAINS;
		}
	}
}
