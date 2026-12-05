package com.wheelislands.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SiegeMathTest {
	@Test
	void damageIsFullAtPointBlankAndFallsOffAtTheEdge() {
		assertEquals(10f, SiegeMath.damageAt(0, 10f, 32), 0.001);
		// Quadratic falloff, 40 % of the damage left at max range.
		assertEquals(4f, SiegeMath.damageAt(32, 10f, 32), 0.001);
		assertEquals(0.5f, SiegeMath.damageAt(1000, 0.1f, 32), 0.001, "damage never drops below half a heart of chip damage");
	}

	@Test
	void zeroRangeKeepsFullDamageAndZeroDamageStaysZero() {
		assertEquals(7f, SiegeMath.damageAt(50, 7f, 0), 0.001);
		assertEquals(0f, SiegeMath.damageAt(10, 0f, 32), 0.001);
	}

	@Test
	void rangeCheckRejectsTargetsBeyondReach() {
		assertTrue(SiegeMath.inRange(0, 32));
		assertTrue(SiegeMath.inRange(32, 32));
		assertFalse(SiegeMath.inRange(32.5, 32));
		assertFalse(SiegeMath.inRange(10, 0));
		assertFalse(SiegeMath.inRange(-1, 32));
	}

	@Test
	void ammoBookkeepingNeverGoesNegativeOrOverfills() {
		assertEquals(3, SiegeMath.roomFor(5, 8));
		assertEquals(0, SiegeMath.roomFor(8, 8));
		assertEquals(8, SiegeMath.roomFor(0, 8));
		assertEquals(0, SiegeMath.roomFor(8, 0));
		assertEquals(4, SiegeMath.consume(5, 1));
		assertEquals(0, SiegeMath.consume(0, 3));
	}

	@Test
	void broadsideIsCentredOnTheTarget() {
		assertEquals(0.0, SiegeMath.broadsideOffset(0, 1, 12), 0.001);
		// 3 shots over 12 degrees: -6, 0, +6
		assertEquals(-6.0, SiegeMath.broadsideOffset(0, 3, 12), 0.001);
		assertEquals(0.0, SiegeMath.broadsideOffset(1, 3, 12), 0.001);
		assertEquals(6.0, SiegeMath.broadsideOffset(2, 3, 12), 0.001);
	}
}
