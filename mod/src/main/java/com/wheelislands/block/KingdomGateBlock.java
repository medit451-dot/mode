package com.wheelislands.block;

import com.wheelislands.data.BuildingType;
import com.wheelislands.data.WIState;
import com.wheelislands.logic.BuildingManager;
import com.wheelislands.logic.G;
import com.wheelislands.logic.Protection;
import com.wheelislands.logic.TerritoryManager;
import net.minecraft.block.BlockState;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.WoodType;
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

/** Fortress gate: only the owner kingdom and its allies may operate it. */
public class KingdomGateBlock extends FenceGateBlock {
	public KingdomGateBlock(Settings settings) {
		super(settings, WoodType.OAK);
	}

	@Override
	public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (world instanceof ServerWorld sw && player instanceof ServerPlayerEntity sp) {
			WIState s = G.state(sw.getServer());
			int owner = TerritoryManager.ownerAt(s, pos);
			int pk = s.kingdomId(sp.getUuid());
			if (owner != 0 && pk != owner && !s.friendly(pk, owner) && !Protection.bypass(sp)) {
				G.tell(sp, "err.wheelislands.gate_locked");
				return ActionResult.FAIL;
			}
		}
		return super.onUse(state, world, pos, player, hand, hit);
	}

	@Override
	public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.onPlaced(world, pos, state, placer, stack);
		if (world instanceof ServerWorld sw) BuildingManager.placed(sw, pos, BuildingType.GATE, placer);
	}

	@Override
	public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		// Ignore piston moves: the block is relocated, not destroyed, and onPlaced is not called for it.
		if (!moved && !state.isOf(newState.getBlock()) && world instanceof ServerWorld sw) BuildingManager.removed(sw, pos);
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
