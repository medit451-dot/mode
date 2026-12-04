package com.wheelislands.item;

import com.wheelislands.logic.ArmyManager;
import com.wheelislands.logic.CommandType;
import com.wheelislands.logic.G;
import com.wheelislands.net.Net;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Marshal's staff. Right-click a point: the selected units attack-move there.
 * Sneak + right-click: open the army interface (selection, orders, recruitment).
 */
public class CommandStaffItem extends Item {
	public CommandStaffItem(Settings settings) {
		super(settings);
	}

	@Override
	public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
		ItemStack st = user.getStackInHand(hand);
		if (world.isClient || !(user instanceof ServerPlayerEntity sp)) return TypedActionResult.success(st, world.isClient);
		if (sp.isSneaking()) {
			Net.openScreen(sp, 2);
			return TypedActionResult.success(st, false);
		}
		HitResult hit = sp.raycast(96.0, 0.0f, false);
		if (hit.getType() != HitResult.Type.BLOCK) {
			G.tell(sp, "msg.wheelislands.staff_no_target");
			return TypedActionResult.fail(st);
		}
		BlockPos pos = ((BlockHitResult) hit).getBlockPos().up();
		int n = ArmyManager.command(sp, ArmyManager.selection(sp.getUuid()), CommandType.ATTACK, pos);
		if (n < 0) G.tell(sp, "err.wheelislands.no_rights");
		else G.tell(sp, "msg.wheelislands.units_ordered", n);
		return TypedActionResult.success(st, false);
	}
}
