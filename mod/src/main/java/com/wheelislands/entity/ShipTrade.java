package com.wheelislands.entity;

import com.wheelislands.data.BuildingType;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Rel;
import com.wheelislands.data.Resource;
import com.wheelislands.data.WIState;
import com.wheelislands.logic.EconomyManager;
import com.wheelislands.logic.CannonManager;
import com.wheelislands.logic.G;
import com.wheelislands.logic.TerritoryManager;
import com.wheelislands.logic.Treasury;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

import java.util.Map;

/**
 * Physical sea trade: a trade ship that reaches a PORT building (closer than 12 blocks) unloads its cargo.
 * Own port: goods go into the kingdom treasury. Foreign port of a trade partner: the partner receives the goods
 * and pays gold (60 % of the value) from its treasury to the shipping kingdom. Nothing is created from thin air.
 */
public final class ShipTrade {
	private ShipTrade() {
	}

	public static void tryDeliver(ShipEntity ship) {
		if (ship.getServer() == null || ship.getKingdomId() == 0) return;
		WIState s = G.state(ship.getServer());
		Kingdom owner = s.kingdoms.get(ship.getKingdomId());
		if (owner == null) return;
		BlockPos port = null;
		for (Map.Entry<Long, Integer> e : s.buildings.entrySet()) {
			if (e.getValue() != BuildingType.PORT.ordinal()) continue;
			BlockPos p = BlockPos.fromLong(e.getKey());
			if (p.getSquaredDistance(ship.getPos()) <= 144) {
				port = p;
				break;
			}
		}
		if (port == null) return;
		int destId = TerritoryManager.ownerAt(s, port);
		Kingdom dest = s.kingdoms.get(destId);
		if (dest == null) return;
		// Naval blockade: enemy warships sitting on the harbour stop every delivery.
		if (CannonManager.blockaded(ship.getServer().getOverworld(), s, port, destId)) {
			if (ship.age % 200 == 0) G.toKingdom(ship.getServer(), owner, G.tr("msg.wheelislands.port_blockaded", dest.name));
			return;
		}
		if (dest != owner) {
			Rel r = s.relation(owner.id, dest.id);
			if (r != Rel.TRADE && r != Rel.ALLIANCE) return;
		}
		long[] value = new long[Resource.COUNT];
		boolean any = false;
		for (int i = 0; i < ship.cargo.size(); i++) {
			ItemStack st = ship.cargo.getStack(i);
			Resource.Deposit d = Resource.depositOf(st);
			if (d == null || st.isEmpty()) continue;
			int count = st.getCount();
			long offered = (long) d.perItem() * count;
			// Only unload what the destination treasury can actually take; the rest stays on board.
			long accepted = EconomyManager.deposit(ship.getServer(), dest, d.resource(), offered);
			int taken = Treasury.itemsFor(accepted, d.perItem(), count);
			if (taken <= 0) continue;
			value[d.resource().ordinal()] += (long) d.perItem() * taken;
			if (taken >= count) ship.cargo.setStack(i, ItemStack.EMPTY);
			else st.decrement(taken);
			any = true;
		}
		if (!any) return;
		long total = 0;
		for (int i = 0; i < Resource.COUNT; i++) total += value[i];
		long pay = 0;
		if (dest != owner) {
			// Never pay more than the buyer has or the seller can store: otherwise the gold would vanish.
			long room = Treasury.freeSpace(EconomyManager.storageCap(s, owner), owner.res[Resource.GOLD.ordinal()]);
			pay = Math.max(0, Math.min(Math.min(dest.res[Resource.GOLD.ordinal()], Math.round(total * 0.6)), room));
			if (pay > 0) {
				dest.res[Resource.GOLD.ordinal()] -= pay;
				owner.res[Resource.GOLD.ordinal()] += pay;
			}
		}
		s.addLog(G.now(ship.getServer()), "trade_delivery", owner.id, dest.id, owner.name, dest.name, String.valueOf(total), String.valueOf(pay));
		G.toKingdom(ship.getServer(), owner, G.tr("msg.wheelislands.trade_delivered", dest.name, total, pay));
		if (dest != owner) G.toKingdom(ship.getServer(), dest, G.tr("msg.wheelislands.trade_received", owner.name, total));
		s.markDirty();
	}
}
