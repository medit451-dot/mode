package com.wheelislands.data;

/** Military unit types. Cost order: GOLD, IRON, WOOD, STONE, FOOD, COAL, COPPER. */
public enum UnitType {
	SWORDSMAN(30, 5, 4, 0.30, new int[]{4, 6, 0, 0, 4, 0, 0}, 20, Behavior.MELEE, false),
	ARCHER(22, 4, 1, 0.30, new int[]{3, 0, 6, 0, 4, 0, 0}, 20, Behavior.RANGED, false),
	SPEARMAN(32, 6, 5, 0.28, new int[]{0, 5, 4, 0, 4, 0, 0}, 24, Behavior.MELEE, false),
	HEAVY(50, 7, 12, 0.24, new int[]{6, 16, 0, 0, 6, 0, 0}, 40, Behavior.MELEE, false),
	KNIGHT(60, 9, 14, 0.36, new int[]{12, 20, 0, 0, 10, 0, 0}, 60, Behavior.MELEE, true),
	SCOUT(18, 3, 0, 0.42, new int[]{4, 0, 3, 0, 3, 0, 0}, 15, Behavior.MELEE, false),
	ENGINEER(24, 3, 2, 0.28, new int[]{3, 6, 8, 0, 4, 0, 4}, 30, Behavior.ENGINEER, false),
	SIEGE(45, 12, 6, 0.18, new int[]{10, 20, 30, 0, 6, 10, 8}, 90, Behavior.SIEGE, true);

	public enum Behavior {MELEE, RANGED, ENGINEER, SIEGE}

	public static final int COUNT = values().length;

	public final double health, damage, armor, speed;
	public final int[] cost;
	public final int trainSeconds;
	public final Behavior behavior;
	public final boolean needsArsenal;

	UnitType(double health, double damage, double armor, double speed, int[] cost, int trainSeconds, Behavior behavior, boolean needsArsenal) {
		this.health = health;
		this.damage = damage;
		this.armor = armor;
		this.speed = speed;
		this.cost = cost;
		this.trainSeconds = trainSeconds;
		this.behavior = behavior;
		this.needsArsenal = needsArsenal;
	}

	public String key() {
		return "unit.wheelislands." + name().toLowerCase();
	}

	/** Food upkeep per economy cycle. */
	public int upkeepFood() {
		return Math.max(1, cost[Resource.FOOD.ordinal()] / 3);
	}

	/** Gold upkeep per economy cycle (heavier units are more expensive to keep). */
	public int upkeepGold() {
		return (int) Math.round((cost[Resource.GOLD.ordinal()] + cost[Resource.IRON.ordinal()] * 0.25) / 6.0);
	}

	public static UnitType of(int i) {
		UnitType[] v = values();
		return i >= 0 && i < v.length ? v[i] : SWORDSMAN;
	}
}
