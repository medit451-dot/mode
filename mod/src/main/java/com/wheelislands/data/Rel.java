package com.wheelislands.data;

/** Diplomatic relation between two kingdoms. */
public enum Rel {
	NEUTRAL, ALLIANCE, TRADE, NON_AGGRESSION, WAR;

	public String key() {
		return "rel.wheelislands." + name().toLowerCase();
	}

	public static Rel of(int i) {
		Rel[] v = values();
		return i >= 0 && i < v.length ? v[i] : NEUTRAL;
	}
}
