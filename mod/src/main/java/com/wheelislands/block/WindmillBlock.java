package com.wheelislands.block;

import com.wheelislands.logic.G;
import com.wheelislands.logic.PowerNet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Windmill Generator: the power source of the mod's own mechanical network (needs open sky). */
public class WindmillBlock extends BlockWithEntity {
	public WindmillBlock(Settings settings) {
		super(settings);
	}

	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
		return new RotorBlockEntity(pos, state);
	}

	@Override
	public BlockRenderType getRenderType(BlockState state) {
		return BlockRenderType.MODEL;
	}

	@Override
	public void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		notifyNeighbors(world, pos);
	}

	@Override
	public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		super.onStateReplaced(state, world, pos, newState, moved);
		notifyNeighbors(world, pos);
	}

	private static void notifyNeighbors(World world, BlockPos pos) {
		if (!world.isClient) world.updateNeighborsAlways(pos, world.getBlockState(pos).getBlock());
	}

	@Override
	public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (player instanceof ServerPlayerEntity sp) {
			G.tell(sp, PowerNet.isGenerating(world, pos) ? "msg.wheelislands.generator_ok" : "msg.wheelislands.generator_blocked");
		}
		return ActionResult.SUCCESS;
	}
}
