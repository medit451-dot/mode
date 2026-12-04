package com.wheelislands.item;

import com.wheelislands.net.Net;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/** Royal Charter: opens the kingdom interface (found a kingdom / manage it). */
public class CharterItem extends Item {
	public CharterItem(Settings settings) {
		super(settings);
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		if (user instanceof ServerPlayerEntity sp) Net.openScreen(sp, 0);
		return TypedActionResult.success(user.getStackInHand(hand), world.isClient);
	}
}
