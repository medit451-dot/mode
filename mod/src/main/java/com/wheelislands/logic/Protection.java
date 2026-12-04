package com.wheelislands.logic;

import com.wheelislands.config.WIConfig;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.WIState;
import com.wheelislands.registry.ModBlocks;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BucketItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;

/** Server-side territory protection: the client never decides who may build or open containers. */
public final class Protection {
	private Protection() {
	}

	public static void register() {
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, be) -> {
			if (world.isClient || !(player instanceof ServerPlayerEntity sp)) return true;
			if (state.isOf(ModBlocks.CONTROL_POINT) || state.isOf(ModBlocks.KINGDOM_CORE)) return bypass(sp);
			String err = check(sp, pos, false);
			if (err != null) {
				G.tell(sp, err);
				return false;
			}
			return true;
		});
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world.isClient || !(player instanceof ServerPlayerEntity sp)) return ActionResult.PASS;
			if (!WIConfig.get().enableTerritories) return ActionResult.PASS;
			BlockPos pos = hit.getBlockPos();
			BlockEntity be = world.getBlockEntity(pos);
			if (be instanceof Inventory) {
				String err = access(sp, pos);
				if (err != null) {
					G.tell(sp, err);
					return ActionResult.FAIL;
				}
			}
			ItemStack st = player.getStackInHand(hand);
			if (st.getItem() instanceof BlockItem || st.getItem() instanceof BucketItem || st.isOf(Items.FLINT_AND_STEEL) || st.isOf(Items.FIRE_CHARGE)) {
				String err = check(sp, pos.offset(hit.getSide()), true);
				if (err != null) {
					G.tell(sp, err);
					return ActionResult.FAIL;
				}
			}
			return ActionResult.PASS;
		});
	}

	public static boolean bypass(ServerPlayerEntity p) {
		return p.isCreative() && p.hasPermissionLevel(2);
	}

	/** Returns null if the player may break/place at pos, otherwise an error translation key. */
	public static String check(ServerPlayerEntity p, BlockPos pos, boolean place) {
		WIConfig cfg = WIConfig.get();
		if (!cfg.enableTerritories || bypass(p)) return null;
		WIState s = G.state(p.getServer());
		int owner = TerritoryManager.ownerAt(s, pos);
		if (owner == 0) return null;
		int pk = s.kingdomId(p.getUuid());
		if (pk == owner) {
			Kingdom k = s.kingdoms.get(pk);
			Kingdom.Member m = k == null ? null : k.members.get(p.getUuid());
			return m != null && m.mayBuild() ? null : "err.wheelislands.no_build_permission";
		}
		if (!place && cfg.enableWar && cfg.warBlockBreaking && s.atWar(pk, owner)) return null;
		return "err.wheelislands.protected";
	}

	/** Container access: own kingdom, allies and enemies at war (raiding) only. */
	public static String access(ServerPlayerEntity p, BlockPos pos) {
		if (bypass(p)) return null;
		WIState s = G.state(p.getServer());
		int owner = TerritoryManager.ownerAt(s, pos);
		if (owner == 0) return null;
		int pk = s.kingdomId(p.getUuid());
		if (pk == owner || s.friendly(pk, owner) || s.atWar(pk, owner)) return null;
		return "err.wheelislands.protected";
	}
}
