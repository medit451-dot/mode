package com.wheelislands.block;

import com.wheelislands.logic.WheelManager;
import com.wheelislands.net.Net;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Control console: right-click to start the Wheel (server validates rights, range, cooldown and cost). */
public class WheelConsoleBlock extends Block {
	public WheelConsoleBlock(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (player instanceof ServerPlayerEntity sp) {
			if (sp.isSneaking()) Net.openScreen(sp, 7);
			else WheelManager.tryActivate(sp);
		}
		return ActionResult.SUCCESS;
	}
}
