package com.wheelislands.logic;

import com.wheelislands.data.BuildingType;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Resource;
import com.wheelislands.data.WIState;
import com.wheelislands.net.Net;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** Registration and use of state buildings (barracks, sawmill, ...). */
public final class BuildingManager {
	private BuildingManager() {
	}

	public static void placed(ServerWorld w, BlockPos pos, BuildingType type, LivingEntity placer) {
		WIState s = G.state(w.getServer());
		if (!com.wheelislands.config.WIConfig.get().enableKingdoms) {
			s.buildings.put(pos.asLong(), type.ordinal());
			s.markDirty();
			return;
		}
		if (!(placer instanceof ServerPlayerEntity p)) {
			w.breakBlock(pos, true);
			return;
		}
		Kingdom k = s.kingdomOf(p.getUuid());
		int owner = TerritoryManager.ownerAt(s, pos);
		Kingdom.Member member = k == null ? null : k.members.get(p.getUuid());
		if (k == null || member == null || owner != k.id || !member.mayBuild()) {
			G.tell(p, "err.wheelislands.build_outside");
			w.breakBlock(pos, true);
			return;
		}
		s.buildings.put(pos.asLong(), type.ordinal());
		s.markDirty();
		G.tell(p, "msg.wheelislands.building_registered", G.tr(type.key()));
	}

	public static void removed(ServerWorld w, BlockPos pos) {
		WIState s = G.state(w.getServer());
		if (s.buildings.remove(pos.asLong()) != null) s.markDirty();
	}

	public static void use(ServerWorld w, BlockPos pos, BuildingType type, ServerPlayerEntity p) {
		WIState s = G.state(w.getServer());
		Kingdom k = s.kingdomOf(p.getUuid());
		if (type == BuildingType.WAREHOUSE && k != null && TerritoryManager.ownerAt(s, pos) == k.id) {
			ItemStack held = p.getMainHandStack();
			Resource.Deposit d = Resource.depositOf(held);
			if (d != null && !p.isSneaking()) {
				int n = held.getCount();
				long accepted = EconomyManager.deposit(w.getServer(), k, d.resource(), (long) n * d.perItem());
				int taken = Treasury.itemsFor(accepted, d.perItem(), n);
				if (taken <= 0) {
					G.tell(p, "err.wheelislands.storage_full");
					return;
				}
				held.decrement(taken);
				G.tell(p, "msg.wheelislands.deposited", taken, G.tr(d.resource().key()));
				return;
			}
		}
		if (type.tab >= 0) {
			Net.openScreen(p, type.tab);
			return;
		}
		if (type.industrial) {
			boolean powered = PowerNet.hasAdjacentSource(w, pos);
			G.tell(p, powered ? "msg.wheelislands.powered" : "msg.wheelislands.unpowered");
		} else {
			G.tell(p, "msg.wheelislands.building_info", G.tr(type.key()));
		}
	}
}
