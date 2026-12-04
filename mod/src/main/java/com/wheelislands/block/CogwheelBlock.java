package com.wheelislands.block;

import com.wheelislands.config.WIConfig;
import com.wheelislands.logic.PowerNet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/** Transmits mechanical power from a Windmill Generator. Spins when powered. */
public class CogwheelBlock extends BlockWithEntity {
	public static final BooleanProperty POWERED = Properties.POWERED;

	public CogwheelBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(POWERED, false));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(POWERED);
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
		if (!world.isClient) world.scheduleBlockTick(pos, this, 2);
	}

	@Override
	public void neighborUpdate(BlockState state, World world, BlockPos pos, Block sourceBlock, BlockPos sourcePos, boolean notify) {
		if (!world.isClient) world.scheduleBlockTick(pos, this, 2);
	}

	@Override
	public void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		boolean p = WIConfig.get().enableMechanics && PowerNet.hasSource(world, pos);
		if (p != state.get(POWERED)) world.setBlockState(pos, state.with(POWERED, p), Block.NOTIFY_ALL);
		// periodic re-check keeps the network honest when a generator loses sky access
		world.scheduleBlockTick(pos, this, 60);
	}
}
