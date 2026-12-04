package com.wheelislands.data;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

/**
 * The 16 sectors of the Wheel. The order of constants == sector index on the wheel.
 * Effects are implemented in WheelManager / EconomyManager / ArmyManager / ShipEntity using WheelManager.active(...).
 */
public enum WheelEvent {
	GREAT_TRADE(Items.EMERALD, 600, 10, 0xE8C32E, false, "good"),
	RICH_HARVEST(Items.WHEAT, 600, 10, 0x7BC043, false, "good"),
	STRONG_STORM(Items.LIGHTNING_ROD, 420, 8, 0x4F6D8F, true, "bad"),
	DROUGHT(Items.DEAD_BUSH, 480, 7, 0xD9A25B, true, "bad"),
	IRON_AGE(Items.IRON_INGOT, 600, 9, 0xB0B7BD, false, "good"),
	SEA_EXPEDITION(Items.COMPASS, 600, 8, 0x2E86C1, false, "sea"),
	FESTIVAL(Items.FIREWORK_ROCKET, 420, 9, 0xE74C8C, false, "good"),
	RECOVERY(Items.GOLDEN_APPLE, 540, 6, 0x58D68D, false, "good"),
	GOLDEN_AGE(Items.GOLD_BLOCK, 600, 4, 0xFFD700, false, "good"),
	GREAT_CONSTRUCTION(Items.BRICKS, 600, 8, 0xC0583A, false, "good"),
	ECONOMIC_CRISIS(Items.COAL, 480, 6, 0x5D4037, true, "bad"),
	UNUSUAL_WEATHER(Items.FEATHER, 360, 7, 0x9B7FD1, false, "good"),
	EXPLORATION(Items.SPYGLASS, 600, 8, 0x1ABC9C, false, "good"),
	ABUNDANCE(Items.DIAMOND, 480, 6, 0x5DADE2, false, "good"),
	SEA_EVENT(Items.NAUTILUS_SHELL, 300, 7, 0x16A085, false, "sea"),
	SPECIAL(Items.NETHER_STAR, 300, 3, 0xF39C12, false, "special");

	public static final int COUNT = values().length;

	public final Item icon;
	public final int baseSeconds;
	public final int weight;
	public final int color;
	public final boolean negative;
	/** Sound family: good / bad / sea / special (resolved to wheelislands:event.<family>). */
	public final String sound;

	WheelEvent(Item icon, int baseSeconds, int weight, int color, boolean negative, String sound) {
		this.icon = icon;
		this.baseSeconds = baseSeconds;
		this.weight = weight;
		this.color = color;
		this.negative = negative;
		this.sound = sound;
	}

	public String key() {
		return "event.wheelislands." + name().toLowerCase();
	}

	public static WheelEvent of(int i) {
		WheelEvent[] v = values();
		return i >= 0 && i < v.length ? v[i] : GREAT_TRADE;
	}
}
