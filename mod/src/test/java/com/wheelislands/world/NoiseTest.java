package com.wheelislands.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoiseTest {
	@Test
	void sameSeedProducesSameField() {
		Noise a = new Noise(1234L);
		Noise b = new Noise(1234L);
		for (int i = 0; i < 100; i++) {
			double x = i * 0.37, y = i * 0.11;
			assertEquals(a.noise2(x, y), b.noise2(x, y), 0.0);
			assertEquals(a.noise3(x, y, 0.5), b.noise3(x, y, 0.5), 0.0);
		}
	}

	@Test
	void differentSeedsProduceDifferentFields() {
		Noise a = new Noise(1L);
		Noise b = new Noise(2L);
		boolean differs = false;
		for (int i = 0; i < 32 && !differs; i++) {
			if (a.noise2(i * 0.5, i * 0.25) != b.noise2(i * 0.5, i * 0.25)) differs = true;
		}
		assertTrue(differs, "two seeds must not generate identical terrain noise");
	}

	@Test
	void noiseStaysInDocumentedRange() {
		Noise n = new Noise(42L);
		for (int x = -50; x <= 50; x++) {
			for (int z = -50; z <= 50; z++) {
				double v = n.noise2(x * 0.31, z * 0.31);
				assertTrue(v >= -1.5 && v <= 1.5, "noise2 out of range: " + v);
				double v3 = n.noise3(x * 0.31, z * 0.31, 0.7);
				assertTrue(v3 >= -1.5 && v3 <= 1.5, "noise3 out of range: " + v3);
			}
		}
	}

	@Test
	void integerLatticeIsZero() {
		Noise n = new Noise(7L);
		assertEquals(0.0, n.noise2(3.0, 9.0), 1e-9);
		assertNotEquals(0.0, n.noise2(3.5, 9.5), 1e-9);
	}

	@Test
	void valuesAreContinuousAcrossCellBorders() {
		Noise n = new Noise(99L);
		double left = n.noise2(1.9999, 2.5);
		double right = n.noise2(2.0001, 2.5);
		assertTrue(Math.abs(left - right) < 0.01, "noise must not jump at cell borders");
	}
}
