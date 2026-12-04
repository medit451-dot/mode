package com.wheelislands.block;

import com.wheelislands.data.BuildingType;
import com.wheelislands.logic.BuildingManager;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/** A state building: registered with the kingdom when placed inside its territory. */
public class BuildingBlock extends Block {
	public final BuildingType type;

	public BuildingBlock(Settings settings, BuildingType type) {
		super(settings);
		this.type = type;
	}

	@Override
	public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.onPlaced(world, pos, state, placer, stack);
		if (world instanceof ServerWorld sw) BuildingManager.placed(sw, pos, type, placer);
	}

	@Override
	public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		// Ignore piston moves: the block is relocated, not destroyed, and onPlaced is not called for it.
		if (!moved && !state.isOf(newState.getBlock()) && world instanceof ServerWorld sw) BuildingManager.removed(sw, pos);
		super.onStateReplaced(state, world, pos, newState, moved);
	}

	@Override
	public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (world instanceof ServerWorld sw && player instanceof ServerPlayerEntity sp) {
			BuildingManager.use(sw, pos, type, sp);
		}
		return ActionResult.SUCCESS;
	}
}
