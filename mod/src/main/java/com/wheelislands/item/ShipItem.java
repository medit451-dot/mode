package com.wheelislands.item;

import com.wheelislands.config.WIConfig;
import com.wheelislands.data.ShipType;
import com.wheelislands.data.WIState;
import com.wheelislands.entity.ShipEntity;
import com.wheelislands.logic.G;
import com.wheelislands.registry.ModEntities;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/** Places a ship on water. Ships take the kingdom of the player who launches them. */
public class ShipItem extends Item {
	private final ShipType type;

	public ShipItem(Settings settings, ShipType type) {
		super(settings);
		this.type = type;
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		BlockHitResult hit = Item.raycast(world, user, RaycastContext.FluidHandling.ANY);
		if (hit.getType() != HitResult.Type.BLOCK) return TypedActionResult.pass(stack);
		if (!world.getFluidState(hit.getBlockPos()).isIn(FluidTags.WATER)) return TypedActionResult.pass(stack);
		if (world.isClient) return TypedActionResult.success(stack, true);
		if (!WIConfig.get().enableShips) {
			if (user instanceof ServerPlayerEntity sp) G.tell(sp, "err.wheelislands.disabled");
			return TypedActionResult.fail(stack);
		}
		ShipEntity ship = new ShipEntity(ModEntities.SHIP, world);
		ship.setShipType(type);
		ship.setPosition(hit.getPos().x, hit.getPos().y, hit.getPos().z);
		ship.setYaw(user.getYaw());
		if (user instanceof ServerPlayerEntity sp) ship.setKingdomId(G.state(sp.getServer()).kingdomId(sp.getUuid()));
		if (!world.isSpaceEmpty(ship, ship.getBoundingBox())) return TypedActionResult.fail(stack);
		world.spawnEntity(ship);
		if (!user.getAbilities().creativeMode) stack.decrement(1);
		return TypedActionResult.success(stack, false);
	}
}
