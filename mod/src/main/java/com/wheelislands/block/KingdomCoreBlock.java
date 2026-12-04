package com.wheelislands.block;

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

/** Heart of a royal castle - opens the kingdom interface. Indestructible in survival. */
public class KingdomCoreBlock extends Block {
	public KingdomCoreBlock(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (player instanceof ServerPlayerEntity sp) Net.openScreen(sp, 0);
		return ActionResult.SUCCESS;
	}
}
