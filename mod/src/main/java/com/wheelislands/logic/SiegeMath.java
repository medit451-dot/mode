package com.wheelislands.logic;

/**
 * Pure siege arithmetic (no Minecraft dependency, so it is unit-tested):
 * damage falloff of a cannon shot, ammo bookkeeping and the arc check used to pick targets.
 */
public final class SiegeMath {
	private SiegeMath() {
	}

	/** Damage of a cannonball that travelled {@code distance} blocks: full damage up close, 40 % at the edge of the range. */
	public static float damageAt(double distance, float baseDamage, int range) {
		if (baseDamage <= 0) return 0;
		if (range <= 0) return baseDamage;
		double t = Math.max(0, Math.min(1, distance / range));
		double falloff = 1.0 - 0.6 * t * t;
		return (float) Math.max(0.5, baseDamage * falloff);
	}

	/** True if a target at {@code distance} is inside the cannon's reach. */
	public static boolean inRange(double distance, int range) {
		return range > 0 && distance >= 0 && distance <= range;
	}

	/** How many cannonballs fit into a cannon that already holds {@code current}. */
	public static int roomFor(int current, int max) {
		if (max <= 0) return 0;
		return Math.max(0, max - Math.max(0, current));
	}

	/** Ammo left after a shot, never below zero. */
	public static int consume(int current, int shots) {
		return Math.max(0, current - Math.max(0, shots));
	}

	/** Horizontal spread (in degrees) of shot {@code index} of a {@code count}-shot broadside, centred on the target. */
	public static double broadsideOffset(int index, int count, double spreadDegrees) {
		if (count <= 1 || spreadDegrees <= 0) return 0;
		double centred = index - (count - 1) / 2.0;
		return centred * (spreadDegrees / (count - 1));
	}
}
