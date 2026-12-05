package com.wheelislands.block;

import com.wheelislands.config.WIConfig;
import com.wheelislands.logic.CannonManager;
import com.wheelislands.logic.G;
import com.wheelislands.logic.SiegeMath;
import com.wheelislands.logic.TerritoryManager;
import com.wheelislands.registry.ModItems;
import com.wheelislands.registry.ModSounds;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/**
 * A turning coastal battery. It belongs to whoever owns the plot, needs an Arsenal in the kingdom,
 * loads cannonballs by hand and fires at enemy troops and enemy warships inside its range.
 * Ammo is stored in the block state, so it survives save/load without a block entity.
 */
public class CannonBlock extends Block {
	public static final int MAX_AMMO = 8;
	public static final IntProperty AMMO = IntProperty.of("ammo", 0, MAX_AMMO);

	public CannonBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(AMMO, 0));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(AMMO);
	}

	@Override
	public void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		if (!world.isClient) world.scheduleBlockTick(pos, this, 20);
	}

	@Override
	public void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		WIConfig cfg = WIConfig.get();
		// Always keep ticking: the gun must react as soon as an enemy sails or walks into range.
		world.scheduleBlockTick(pos, this, Math.max(10, cfg.cannonCooldownTicks));
		if (!cfg.enableCannons || !cfg.enableWar || state.get(AMMO) <= 0) return;
		if (CannonManager.fire(world, pos, cfg)) {
			world.setBlockState(pos, state.with(AMMO, SiegeMath.consume(state.get(AMMO), 1)), Block.NOTIFY_ALL);
		}
	}

	@Override
	public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (!(player instanceof ServerPlayerEntity sp)) return ActionResult.SUCCESS;
		ItemStack held = sp.getStackInHand(hand);
		int ammo = state.get(AMMO);
		WIConfig cfg = WIConfig.get();

		if (held.isOf(ModItems.CANNONBALL)) {
			int room = SiegeMath.roomFor(ammo, MAX_AMMO);
			if (room <= 0) {
				G.tell(sp, "msg.wheelislands.cannon_full", MAX_AMMO);
				return ActionResult.SUCCESS;
			}
			int loaded = Math.min(room, held.getCount());
			held.decrement(loaded);
			world.setBlockState(pos, state.with(AMMO, ammo + loaded), Block.NOTIFY_ALL);
			world.playSound(null, pos, ModSounds.CANNON_LOAD, SoundCategory.BLOCKS, 1.0f, 1.2f);
			world.scheduleBlockTick(pos, this, 10);
			G.tell(sp, "msg.wheelislands.cannon_loaded", ammo + loaded, MAX_AMMO);
			return ActionResult.SUCCESS;
		}

		if (sp.isSneaking()) {
			int owner = TerritoryManager.ownerAt(G.state(world.getServer()), pos);
			G.tell(sp, owner == 0 ? "msg.wheelislands.cannon_unclaimed" : "msg.wheelislands.cannon_info",
					ammo, MAX_AMMO, cfg.cannonRange, (int) cfg.cannonDamage);
			return ActionResult.SUCCESS;
		}
		return ActionResult.PASS;
	}
}
