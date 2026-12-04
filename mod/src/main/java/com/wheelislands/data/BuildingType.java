package com.wheelislands.data;

/** State buildings. Industrial ones are boosted by the mod's own mechanical power network. */
public enum BuildingType {
	TOWN_HALL(false, 0),
	BARRACKS(false, 2),
	ARSENAL(false, 2),
	WAREHOUSE(false, 3),
	HOUSE(false, -1),
	SAWMILL(true, 3),
	FOUNDRY(true, 3),
	FARM(true, 3),
	PORT(false, 3),
	SIGNAL(false, -1),
	TOWER(false, -1),
	WALL(false, -1),
	GATE(false, -1);

	public final boolean industrial;
	/** Screen tab opened on use, -1 for none. */
	public final int tab;

	BuildingType(boolean industrial, int tab) {
		this.industrial = industrial;
		this.tab = tab;
	}

	public String key() {
		return "building.wheelislands." + name().toLowerCase();
	}

	public static BuildingType of(int i) {
		BuildingType[] v = values();
		return i >= 0 && i < v.length ? v[i] : TOWN_HALL;
	}
}
