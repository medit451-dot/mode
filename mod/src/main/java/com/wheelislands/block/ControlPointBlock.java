package com.wheelislands.block;

import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Territory;
import com.wheelislands.data.WIState;
import com.wheelislands.logic.G;
import com.wheelislands.logic.TerritoryManager;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.block.ShapeContext;

/** Control point of a territory: stand next to it to capture / defend. Cannot be mined. */
public class ControlPointBlock extends Block {
	private static final VoxelShape SHAPE = Block.createCuboidShape(5, 0, 5, 11, 16, 11);

	public ControlPointBlock(Settings settings) {
		super(settings);
	}

	@Override
	public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return SHAPE;
	}

	@Override
	public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (player instanceof ServerPlayerEntity sp) {
			WIState s = G.state(sp.getServer());
			Territory t = TerritoryManager.at(s, pos.getX(), pos.getZ());
			if (t == null) {
				G.tell(sp, "msg.wheelislands.control_neutral");
			} else {
				Kingdom k = s.kingdoms.get(t.owner);
				G.tell(sp, "msg.wheelislands.control_info", TerritoryManager.terrName(t), k == null ? "-" : k.name, (int) t.capture);
			}
		}
		return ActionResult.SUCCESS;
	}
}
