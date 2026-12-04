package com.wheelislands.data;

/** Ship classes. Ships are real boat-physics entities (BoatEntity based) with seats and cargo. */
public enum ShipType {
	SCOUT(2, 0, 1.0f, 1.9, 30),
	TRANSPORT(6, 0, 1.4f, 1.0, 60),
	TRADE(3, 27, 1.7f, 0.9, 80),
	WAR(4, 9, 1.7f, 1.2, 120);

	public final int seats;
	public final int cargoSlots;
	public final float scale;
	public final double thrust;
	public final int maxHealth;

	ShipType(int seats, int cargoSlots, float scale, double thrust, int maxHealth) {
		this.seats = seats;
		this.cargoSlots = cargoSlots;
		this.scale = scale;
		this.thrust = thrust;
		this.maxHealth = maxHealth;
	}

	public String key() {
		return "ship.wheelislands." + name().toLowerCase();
	}

	public static ShipType of(int i) {
		ShipType[] v = values();
		return i >= 0 && i < v.length ? v[i] : SCOUT;
	}
}
