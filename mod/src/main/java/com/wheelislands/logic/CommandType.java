package com.wheelislands.logic;

/** Orders that can be given to deployed units. */
public enum CommandType {
	FOLLOW, GUARD, PATROL, ESCORT, MOVE, ATTACK, RETREAT, RETURN;

	public String key() {
		return "cmd.wheelislands." + name().toLowerCase();
	}

	public static CommandType of(int i) {
		CommandType[] v = values();
		return i >= 0 && i < v.length ? v[i] : GUARD;
	}
}
