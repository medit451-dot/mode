package com.wheelislands.data;

public enum Role {
	KING, GENERAL, TREASURER, BUILDER, CITIZEN;

	public String key() {
		return "role.wheelislands." + name().toLowerCase();
	}

	public static Role of(int i) {
		Role[] v = values();
		return i >= 0 && i < v.length ? v[i] : CITIZEN;
	}

	public boolean army() {
		return this == KING || this == GENERAL;
	}

	public boolean economy() {
		return this == KING || this == TREASURER;
	}

	public boolean building() {
		return this == KING || this == BUILDER;
	}

	public boolean diplomacy() {
		return this == KING;
	}
}
