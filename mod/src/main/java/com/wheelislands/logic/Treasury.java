package com.wheelislands.logic;

/**
 * Pure treasury arithmetic (no Minecraft dependency) so the storage-cap rules can be unit-tested.
 *
 * <p>The cap is a hard limit: a deposit must never silently destroy items. Callers ask how much was
 * accepted and only consume that amount from the player's hand or a ship's cargo hold.
 */
public final class Treasury {
	private Treasury() {
	}

	/** How many units of a resource a kingdom can still store. */
	public static long freeSpace(long cap, long current) {
		if (cap <= 0) return 0;
		if (current < 0) current = 0;
		return Math.max(0, cap - current);
	}

	/** How much of {@code amount} fits into the treasury; the remainder stays with the caller. */
	public static long accepted(long cap, long current, long amount) {
		if (amount <= 0) return 0;
		return Math.min(amount, freeSpace(cap, current));
	}

	/** Converts accepted resource units back into whole item stacks. */
	public static int itemsFor(long acceptedUnits, int unitsPerItem, int availableItems) {
		if (availableItems <= 0 || acceptedUnits <= 0) return 0;
		int perItem = Math.max(1, unitsPerItem);
		return (int) Math.min(availableItems, acceptedUnits / perItem);
	}
}
