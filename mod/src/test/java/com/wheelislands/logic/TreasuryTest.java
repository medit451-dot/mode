package com.wheelislands.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TreasuryTest {
	@Test
	void depositIntoEmptyTreasuryIsAcceptedInFull() {
		assertEquals(64, Treasury.accepted(1000, 0, 64));
	}

	@Test
	void depositIsClampedToFreeSpaceAndNeverGoesNegative() {
		assertEquals(40, Treasury.accepted(1000, 960, 64));
		assertEquals(0, Treasury.accepted(1000, 1000, 64));
		assertEquals(0, Treasury.accepted(1000, 1200, 64));
	}

	@Test
	void invalidAmountsAreRejected() {
		assertEquals(0, Treasury.accepted(100, 0, 0));
		assertEquals(0, Treasury.accepted(100, 0, -5));
		assertEquals(0, Treasury.accepted(0, 0, 10));
	}

	@Test
	void freeSpaceHandlesCorruptNegativeStoredValues() {
		assertEquals(100, Treasury.freeSpace(100, -50));
	}

	@Test
	void itemsForNeverConsumesMoreThanThePlayerHolds() {
		// 4 items x 9 units each = 36 units offered, but only 20 units fit -> 2 whole items are taken.
		assertEquals(2, Treasury.itemsFor(20, 9, 4));
		assertEquals(0, Treasury.itemsFor(8, 9, 4));
		assertEquals(4, Treasury.itemsFor(36, 9, 4));
	}

	@Test
	void itemsForTreatsZeroPerItemAsOne() {
		assertEquals(3, Treasury.itemsFor(3, 0, 3));
	}
}
