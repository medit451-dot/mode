package com.wheelislands.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wheelislands.config.WIConfig;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Pre-computed archipelago description. The layout (positions + sizes) is a pure function of
 * {@link Params} (stored in level.dat) and the world seed, so exactly seven islands are guaranteed:
 * one central island and six ring islands. Terrain is evaluated per column on demand (chunk by chunk).
 */
public final class IslandLayout {
	public static final int SEA = 63;
	public static final int PLAZA_Y = SEA + 14;
	public static final int PLAZA_R = 32;
	public static final int WHEEL_HUB_Y = PLAZA_Y + 22;

	public enum Zone {
		OCEAN, BEACH, CENTER_PLAINS, CENTER_FOREST, CENTER_MOUNTAIN, SNOW, JUNGLE, DESERT, MUSHROOM, FOREST, MOUNTAIN
	}

	public static final String[] KEYS = {"center", "snow", "jungle", "desert", "mushroom", "forest", "mountain"};
	public static final Zone[] ISLAND_ZONES = {Zone.CENTER_PLAINS, Zone.SNOW, Zone.JUNGLE, Zone.DESERT, Zone.MUSHROOM, Zone.FOREST, Zone.MOUNTAIN};
	/** N, NE, SE, S, SW, NW (north is -Z). */
	public static final double[] ANGLES_DEG = {-90, -30, 30, 90, 150, 210};

	public static final class Params {
		public static final Codec<Params> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("central_size").forGetter(p -> p.central),
				Codec.INT.listOf().fieldOf("island_sizes").forGetter(p -> {
					List<Integer> l = new ArrayList<>();
					for (int s : p.sizes) l.add(s);
					return l;
				}),
				Codec.INT.fieldOf("ring_radius").forGetter(p -> p.ring)
		).apply(i, (c, l, r) -> {
			int[] s = new int[6];
			for (int k = 0; k < 6; k++) s[k] = k < l.size() ? l.get(k) : 200;
			return new Params(c, s, r);
		}));

		public final int central;
		public final int[] sizes;
		public final int ring;

		public Params(int central, int[] sizes, int ring) {
			this.central = Math.max(200, Math.min(1400, central));
			this.sizes = new int[6];
			for (int k = 0; k < 6; k++) this.sizes[k] = Math.max(64, Math.min(700, sizes[k]));
			int maxOuter = 0;
			for (int s : this.sizes) maxOuter = Math.max(maxOuter, s);
			this.ring = Math.max(ring, this.central / 2 + maxOuter / 2 + 150);
		}

		public static Params fromConfig() {
			WIConfig c = WIConfig.get();
			return new Params(c.centralIslandSize, c.islandSizes(), c.islandRingRadius);
		}
	}

	public record Island(int index, int cx, int cz, int radius, Zone zone, String key) {
	}

	public record Landmark(int x, int z, int kind, int island, boolean rare) {
	}

	public record Col(int height, Zone zone, boolean land, boolean beach, boolean river, int island, double f) {
	}

	public final Params params;
	public final long seed;
	public final Island[] islands = new Island[7];
	public final List<Landmark> landmarks = new ArrayList<>();
	private final Map<Long, Landmark> landmarkByChunk = new HashMap<>();

	private final Noise nCoast, nHill, nDetail, nRiver, nZone, nRidge, nLake, nDune;
	public final Noise nCave1, nCave2, nCave3, nIce;

	public IslandLayout(Params params, long seed) {
		this.params = params;
		this.seed = seed;
		nCoast = new Noise(seed ^ 0x1A2B3C4DL);
		nHill = new Noise(seed ^ 0x5E6F7A8BL);
		nDetail = new Noise(seed ^ 0x9C0D1E2FL);
		nRiver = new Noise(seed ^ 0x31415926L);
		nZone = new Noise(seed ^ 0x27182818L);
		nRidge = new Noise(seed ^ 0x16180339L);
		nLake = new Noise(seed ^ 0x14142135L);
		nDune = new Noise(seed ^ 0x17320508L);
		nCave1 = new Noise(seed ^ 0xC0FFEE01L);
		nCave2 = new Noise(seed ^ 0xC0FFEE02L);
		nCave3 = new Noise(seed ^ 0xC0FFEE03L);
		nIce = new Noise(seed ^ 0xC0FFEE04L);

		islands[0] = new Island(0, 0, 0, params.central / 2, ISLAND_ZONES[0], KEYS[0]);
		for (int k = 0; k < 6; k++) {
			double a = Math.toRadians(ANGLES_DEG[k]);
			int cx = (int) Math.round(Math.cos(a) * params.ring);
			int cz = (int) Math.round(Math.sin(a) * params.ring);
			islands[k + 1] = new Island(k + 1, cx, cz, params.sizes[k] / 2, ISLAND_ZONES[k + 1], KEYS[k + 1]);
		}
		generateLandmarks();
	}

	public int wheelX() {
		return islands[0].cx();
	}

	public int wheelZ() {
		return islands[0].cz();
	}

	/** Position of the i-th (0..15) sector lamp on the plaza. */
	public int[] lampOffset(int i) {
		double a = Math.PI * 2.0 * i / 16.0 - Math.PI / 2.0;
		return new int[]{(int) Math.round(Math.cos(a) * 15), (int) Math.round(Math.sin(a) * 15)};
	}

	private static double smooth(double t) {
		t = Math.max(0.0, Math.min(1.0, t));
		return t * t * (3 - 2 * t);
	}

	private double shapeRadius(int i, double ang) {
		double n = nCoast.fbm2(Math.cos(ang) * 1.5 + i * 37.1, Math.sin(ang) * 1.5 + i * 11.3, 3);
		return islands[i].radius() * (0.90 + 0.17 * n);
	}

	/** Returns the island whose (normalised) distance is smallest, or -1. */
	public int nearestIsland(int x, int z) {
		int best = -1;
		double bestD = Double.MAX_VALUE;
		for (int i = 0; i < 7; i++) {
			double dx = x - islands[i].cx(), dz = z - islands[i].cz();
			double d = Math.sqrt(dx * dx + dz * dz) / islands[i].radius();
			if (d < bestD) {
				bestD = d;
				best = i;
			}
		}
		return best;
	}

	public Col sample(int x, int z) {
		int best = -1;
		double bestE = Double.MAX_VALUE, bestR = 1;
		for (int i = 0; i < 7; i++) {
			Island is = islands[i];
			double dx = x - is.cx(), dz = z - is.cz();
			double lim = is.radius() * 1.45 + 520;
			if (Math.abs(dx) > lim || Math.abs(dz) > lim) continue;
			double d = Math.sqrt(dx * dx + dz * dz);
			double r = shapeRadius(i, Math.atan2(dz, dx));
			double e = d / r;
			if (e < bestE) {
				bestE = e;
				best = i;
				bestR = r;
			}
		}
		if (best < 0) return new Col(SEA - 50, Zone.OCEAN, false, false, false, -1, -1.0);

		double e = bestE + 0.055 * nDetail.noise2(x * 0.011, z * 0.011) + 0.02 * nDetail.noise2(x * 0.05 + 40, z * 0.05);
		double f = 1.0 - e;
		if (f <= 0) {
			double outside = -f * bestR;
			int h = (int) Math.floor(SEA - 4 - Math.min(44.0, outside / 5.5) + 2.0 * nDetail.noise2(x * 0.06 + 7, z * 0.06 + 3));
			return new Col(h, Zone.OCEAN, false, false, false, best, f);
		}

		Island is = islands[best];
		Zone zone = is.zone();
		double cdx = x - is.cx(), cdz = z - is.cz();
		double dc = Math.sqrt(cdx * cdx + cdz * cdz);
		double mtnMask;
		if (best == 0) {
			if (dc < 160) {
				zone = Zone.CENTER_PLAINS;
				mtnMask = 0;
			} else {
				double zn = nZone.fbm2(x * 0.0032 + 9.1, z * 0.0032 + 4.7, 2);
				zone = zn > 0.2 ? Zone.CENTER_MOUNTAIN : zn < -0.2 ? Zone.CENTER_FOREST : Zone.CENTER_PLAINS;
				mtnMask = smooth((zn - 0.2) / 0.22);
			}
		} else {
			mtnMask = smooth(f / 0.45);
		}

		double inland = smooth(f / 0.28);
		double hills = nHill.fbm2(x * 0.0065, z * 0.0065, 4);
		double det = nDetail.fbm2(x * 0.045 + 11, z * 0.045 + 3, 2);
		double h = SEA + 1 + 7 * inland + det * 1.5;
		double amp;
		double ridgeAmp = 0;
		switch (zone) {
			case CENTER_PLAINS -> amp = 6;
			case CENTER_FOREST -> amp = 11;
			case CENTER_MOUNTAIN -> {
				amp = 14;
				ridgeAmp = 62;
			}
			case SNOW -> {
				amp = 16;
				ridgeAmp = 58;
			}
			case JUNGLE -> amp = 18;
			case DESERT -> amp = 8;
			case MUSHROOM -> amp = 13;
			case FOREST -> amp = 14;
			case MOUNTAIN -> {
				amp = 20;
				ridgeAmp = 88;
			}
			default -> amp = 8;
		}
		h += hills * amp * inland;
		if (ridgeAmp > 0) {
			double rg = 1.0 - Math.abs(nRidge.noise2(x * 0.0048 + 3, z * 0.0048 + 8));
			rg = rg * rg;
			h += rg * ridgeAmp * mtnMask * inland;
		}
		if (zone == Zone.DESERT) {
			double dn = nDune.noise2(x * 0.028, z * 0.014) * 0.5 + 0.5;
			h += dn * dn * 11 * inland;
		}
		// coastal ramp: guarantees beaches and cliffs next to the sea
		h = Math.min(h, SEA + 0.5 + f * 160);

		boolean river = false;
		boolean riverZone = zone == Zone.CENTER_PLAINS || zone == Zone.CENTER_FOREST || zone == Zone.FOREST
				|| zone == Zone.JUNGLE || zone == Zone.MUSHROOM;
		boolean plazaNear = best == 0 && dc < 80;
		if (riverZone && f > 0.06 && !plazaNear) {
			double rv = Math.abs(nRiver.noise2(x * 0.0045 + 5.5, z * 0.0045 + 1.5));
			double w = 0.022;
			if (rv < w * 1.8) {
				double t = smooth(1.0 - rv / (w * 1.8));
				double bed = SEA - 3;
				h = h + (bed - h) * t;
				if (h < SEA - 0.5) river = true;
			}
		}
		boolean lakeZone = best == 0 ? dc > 120 : (zone == Zone.FOREST || zone == Zone.JUNGLE);
		if (lakeZone && f > 0.2 && !river) {
			double ln = nLake.fbm2(x * 0.011 + 3, z * 0.011 + 8, 2);
			if (ln > 0.5) {
				double t = smooth((ln - 0.5) / 0.12);
				h = h + ((SEA - 4) - h) * t;
			}
		}
		if (best == 0 && dc < 70) {
			double w = 1.0 - smooth((dc - 32.0) / 34.0);
			h = h + (PLAZA_Y - h) * w;
		}
		boolean beach = f < 0.035 && h < SEA + 6;
		int hi = (int) Math.floor(h);
		return new Col(hi, beach ? Zone.BEACH : zone, true, beach, river, best, f);
	}

	// ---------------- landmarks ----------------

	private void generateLandmarks() {
		Random rng = new Random(seed * 31 + 7);
		for (int i = 0; i < 7; i++) {
			Island is = islands[i];
			int want = i == 0 ? 10 : 6;
			int tries = 0;
			boolean first = true;
			int placed = 0;
			while (placed < want && tries++ < 80) {
				double a = rng.nextDouble() * Math.PI * 2;
				double rr = is.radius() * (0.2 + rng.nextDouble() * 0.55);
				int x = (int) Math.round(is.cx() + Math.cos(a) * rr);
				int z = (int) Math.round(is.cz() + Math.sin(a) * rr);
				x = Math.floorDiv(x, 16) * 16 + 8;
				z = Math.floorDiv(z, 16) * 16 + 8;
				if (i == 0 && Math.hypot(x - is.cx(), z - is.cz()) < PLAZA_R + 12) continue;
				Col c = sample(x, z);
				if (!c.land() || c.river() || c.beach() || c.height() < SEA + 3 || c.island() != i) continue;
				long key = chunkKey(x >> 4, z >> 4);
				if (landmarkByChunk.containsKey(key)) continue;
				Landmark lm = new Landmark(x, z, rng.nextInt(3), i, first);
				first = false;
				landmarks.add(lm);
				landmarkByChunk.put(key, lm);
				placed++;
			}
		}
	}

	public static long chunkKey(int cx, int cz) {
		return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
	}

	public Landmark landmarkAt(int chunkX, int chunkZ) {
		return landmarkByChunk.get(chunkKey(chunkX, chunkZ));
	}

	/** Island index at a block position (0..6) or -1 when over open ocean. */
	public int islandAt(int x, int z) {
		Col c = sample(x, z);
		return c.land() ? c.island() : -1;
	}
}
