package com.wheelislands.data;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;

/**
 * The seven state resources. Treasury values map 1:1 to real items so nothing can be duplicated:
 * deposit value of an item is always >= the amount of items you get back when withdrawing.
 */
public enum Resource {
	GOLD(Items.GOLD_INGOT, 0xFFD83C),
	IRON(Items.IRON_INGOT, 0xD8D8D8),
	WOOD(Items.OAK_PLANKS, 0xA0763A),
	STONE(Items.COBBLESTONE, 0x8A8A8A),
	FOOD(Items.BREAD, 0xD9A441),
	COAL(Items.COAL, 0x3A3A3A),
	COPPER(Items.COPPER_INGOT, 0xE0805A);

	public static final int COUNT = values().length;

	public final Item item;
	public final int color;

	Resource(Item item, int color) {
		this.item = item;
		this.color = color;
	}

	public String key() {
		return "res.wheelislands." + name().toLowerCase();
	}

	public static Resource of(int i) {
		Resource[] v = values();
		return i >= 0 && i < v.length ? v[i] : GOLD;
	}

	public record Deposit(Resource resource, int perItem) {
	}

	/** Returns how an item converts into treasury value, or null if it is not accepted. */
	public static Deposit depositOf(ItemStack stack) {
		if (stack.isEmpty()) return null;
		Item i = stack.getItem();
		if (i == Items.GOLD_INGOT || i == Items.RAW_GOLD) return new Deposit(GOLD, 1);
		if (i == Items.GOLD_BLOCK) return new Deposit(GOLD, 9);
		if (i == Items.IRON_INGOT || i == Items.RAW_IRON) return new Deposit(IRON, 1);
		if (i == Items.IRON_BLOCK) return new Deposit(IRON, 9);
		if (i == Items.COPPER_INGOT || i == Items.RAW_COPPER) return new Deposit(COPPER, 1);
		if (i == Items.COPPER_BLOCK) return new Deposit(COPPER, 9);
		if (i == Items.COAL || i == Items.CHARCOAL) return new Deposit(COAL, 1);
		if (i == Items.COAL_BLOCK) return new Deposit(COAL, 9);
		if (stack.isIn(ItemTags.LOGS) || stack.isIn(ItemTags.PLANKS)) return new Deposit(WOOD, 1);
		if (i == Items.COBBLESTONE || i == Items.STONE || i == Items.COBBLED_DEEPSLATE || i == Items.STONE_BRICKS
				|| i == Items.ANDESITE || i == Items.DIORITE || i == Items.GRANITE || i == Items.DEEPSLATE) return new Deposit(STONE, 1);
		if (i == Items.BREAD || i == Items.WHEAT || i == Items.CARROT || i == Items.POTATO || i == Items.BAKED_POTATO
				|| i == Items.BEETROOT || i == Items.APPLE || i == Items.MELON_SLICE || i == Items.SWEET_BERRIES
				|| i == Items.BEEF || i == Items.COOKED_BEEF || i == Items.PORKCHOP || i == Items.COOKED_PORKCHOP
				|| i == Items.MUTTON || i == Items.COOKED_MUTTON || i == Items.CHICKEN || i == Items.COOKED_CHICKEN
				|| i == Items.COD || i == Items.COOKED_COD || i == Items.SALMON || i == Items.COOKED_SALMON
				|| i == Items.PUMPKIN_PIE || i == Items.COOKIE || i == Items.RABBIT || i == Items.COOKED_RABBIT) return new Deposit(FOOD, 1);
		return null;
	}
}
