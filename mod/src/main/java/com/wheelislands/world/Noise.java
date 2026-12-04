package com.wheelislands.world;

import java.util.Random;

/** Small, thread-safe, seeded gradient noise (no Minecraft dependency, so it can be unit-tested). */
public final class Noise {
	private final int[] p = new int[512];

	public Noise(long seed) {
		Random r = new Random(seed);
		int[] perm = new int[256];
		for (int i = 0; i < 256; i++) perm[i] = i;
		for (int i = 255; i > 0; i--) {
			int j = r.nextInt(i + 1);
			int t = perm[i];
			perm[i] = perm[j];
			perm[j] = t;
		}
		for (int i = 0; i < 512; i++) p[i] = perm[i & 255];
	}

	private static double fade(double t) {
		return t * t * t * (t * (t * 6 - 15) + 10);
	}

	private static double lerp(double t, double a, double b) {
		return a + t * (b - a);
	}

	private static double grad2(int h, double x, double y) {
		switch (h & 7) {
			case 0: return x + y;
			case 1: return -x + y;
			case 2: return x - y;
			case 3: return -x - y;
			case 4: return x;
			case 5: return -x;
			case 6: return y;
			default: return -y;
		}
	}

	private static double grad3(int hash, double x, double y, double z) {
		int h = hash & 15;
		double u = h < 8 ? x : y;
		double v = h < 4 ? y : (h == 12 || h == 14 ? x : z);
		return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
	}

	/** Roughly in [-1, 1]. */
	public double noise2(double x, double y) {
		int xi = (int) Math.floor(x);
		int yi = (int) Math.floor(y);
		int X = xi & 255, Y = yi & 255;
		x -= xi;
		y -= yi;
		double u = fade(x), v = fade(y);
		int a = p[X] + Y, b = p[X + 1] + Y;
		return lerp(v,
				lerp(u, grad2(p[a], x, y), grad2(p[b], x - 1, y)),
				lerp(u, grad2(p[a + 1], x, y - 1), grad2(p[b + 1], x - 1, y - 1)));
	}

	/** Roughly in [-1, 1]. */
	public double noise3(double x, double y, double z) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y), zi = (int) Math.floor(z);
		int X = xi & 255, Y = yi & 255, Z = zi & 255;
		x -= xi;
		y -= yi;
		z -= zi;
		double u = fade(x), v = fade(y), w = fade(z);
		int A = p[X] + Y, AA = p[A] + Z, AB = p[A + 1] + Z;
		int B = p[X + 1] + Y, BA = p[B] + Z, BB = p[B + 1] + Z;
		return lerp(w,
				lerp(v, lerp(u, grad3(p[AA], x, y, z), grad3(p[BA], x - 1, y, z)),
						lerp(u, grad3(p[AB], x, y - 1, z), grad3(p[BB], x - 1, y - 1, z))),
				lerp(v, lerp(u, grad3(p[AA + 1], x, y, z - 1), grad3(p[BA + 1], x - 1, y, z - 1)),
						lerp(u, grad3(p[AB + 1], x, y - 1, z - 1), grad3(p[BB + 1], x - 1, y - 1, z - 1))));
	}

	/** Fractal sum, normalised to roughly [-1, 1]. */
	public double fbm2(double x, double y, int octaves) {
		double sum = 0, amp = 1, freq = 1, norm = 0;
		for (int i = 0; i < octaves; i++) {
			sum += amp * noise2(x * freq, y * freq);
			norm += amp;
			amp *= 0.5;
			freq *= 2.0;
		}
		return sum / norm;
	}
}
