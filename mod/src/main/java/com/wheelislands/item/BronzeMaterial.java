package com.wheelislands.item;

import net.minecraft.item.Items;
import net.minecraft.item.ToolMaterial;
import net.minecraft.recipe.Ingredient;

public enum BronzeMaterial implements ToolMaterial {
	INSTANCE;

	@Override
	public int getDurability() {
		return 380;
	}

	@Override
	public float getMiningSpeedMultiplier() {
		return 6.0f;
	}

	@Override
	public float getAttackDamage() {
		return 2.0f;
	}

	@Override
	public int getMiningLevel() {
		return 2;
	}

	@Override
	public int getEnchantability() {
		return 12;
	}

	@Override
	public Ingredient getRepairIngredient() {
		return Ingredient.ofItems(Items.COPPER_INGOT);
	}
}
