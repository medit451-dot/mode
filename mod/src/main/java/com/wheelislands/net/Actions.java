package com.wheelislands.net;

import com.wheelislands.config.WIConfig;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Resource;
import com.wheelislands.data.WIState;
import com.wheelislands.logic.ArmyManager;
import com.wheelislands.logic.CommandType;
import com.wheelislands.logic.DiplomacyManager;
import com.wheelislands.logic.EconomyManager;
import com.wheelislands.logic.G;
import com.wheelislands.logic.KingdomManager;
import com.wheelislands.logic.TerritoryManager;
import com.wheelislands.logic.Treasury;
import com.wheelislands.logic.WheelManager;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.UUID;

/** Every client request goes through here: validated on the server, then a fresh snapshot is returned. */
public final class Actions {
	private Actions() {
	}

	private static UUID uuid(NbtCompound n) {
		return n.containsUuid("uuid") ? n.getUuid("uuid") : new UUID(0, 0);
	}

	public static void handle(ServerPlayerEntity p, NbtCompound n) {
		String a = n.getString("a");
		String err = null;
		switch (a) {
			case "request" -> {
			}
			case "map" -> {
				Net.sendMap(p, n.getBoolean("mask"));
				return;
			}
			case "open" -> {
				Net.sendSnapshot(p, n.getInt("tab"));
				return;
			}
			case "create" -> err = KingdomManager.create(p, n.getString("name"), n.getString("capital"), n.getInt("color"), n.getInt("emblem"), n.getInt("flag"), n.getInt("size"));
			case "invite" -> err = KingdomManager.invite(p, n.getString("name"));
			case "accept" -> err = KingdomManager.acceptInvite(p, n.getInt("id"));
			case "leave" -> err = KingdomManager.leave(p);
			case "kick" -> err = KingdomManager.kick(p, uuid(n));
			case "role" -> err = KingdomManager.setRole(p, uuid(n), n.getInt("role"));
			case "build" -> err = KingdomManager.setBuild(p, uuid(n), n.getBoolean("value"));
			case "transfer" -> err = KingdomManager.transfer(p, uuid(n));
			case "disband" -> err = KingdomManager.disband(p);
			case "claim" -> err = KingdomManager.claim(p);
			case "unclaim" -> err = KingdomManager.unclaim(p, n.getInt("id"));
			case "upgrade" -> err = KingdomManager.upgrade(p, n.getInt("id"));
			case "rename" -> err = KingdomManager.renameTerritory(p, n.getInt("id"), n.getString("name"));
			case "propose" -> err = DiplomacyManager.propose(p, n.getInt("target"), n.getInt("type"));
			case "respond" -> err = DiplomacyManager.respond(p, n.getInt("id"), n.getBoolean("accept"));
			case "war" -> err = DiplomacyManager.declareWar(p, n.getInt("target"));
			case "break" -> err = DiplomacyManager.breakRel(p, n.getInt("target"));
			case "gift" -> err = DiplomacyManager.gift(p, n.getInt("id"), n.getInt("target"));
			case "deposit" -> err = deposit(p);
			case "withdraw" -> err = EconomyManager.withdraw(p, n.getInt("res"), n.getInt("amount"));
			case "hire" -> err = ArmyManager.hire(p, n.getInt("type"), n.getInt("count"));
			case "deploy" -> err = ArmyManager.deploy(p, n.getInt("type"), n.getInt("count"));
			case "select" -> ArmyManager.SELECTION.put(p.getUuid(), n.getInt("mask") & 0xFF);
			case "command" -> err = command(p, n);
			case "route_add" -> err = KingdomManager.createRoute(p, n.getInt("target"));
			case "route_del" -> err = KingdomManager.deleteRoute(p, n.getInt("id"));
			case "spin" -> WheelManager.tryActivate(p);
			case "cfg" -> {
				if (p.hasPermissionLevel(2)) {
					if (WIConfig.get().apply(n.getString("key"), n.getString("value"))) WIConfig.save();
				} else {
					err = "err.wheelislands.no_rights";
				}
			}
			default -> {
			}
		}
		if (err != null) G.tell(p, err);
		Net.sendSnapshot(p, -1);
	}

	private static String deposit(ServerPlayerEntity p) {
		WIState s = G.state(p.getServer());
		Kingdom k = s.kingdomOf(p.getUuid());
		if (k == null) return "err.wheelislands.no_kingdom";
		if (TerritoryManager.ownerAt(s, p.getBlockPos()) != k.id) return "err.wheelislands.deposit_here";
		ItemStack held = p.getMainHandStack();
		Resource.Deposit d = Resource.depositOf(held);
		if (d == null) return "err.wheelislands.not_accepted";
		int cnt = held.getCount();
		long accepted = EconomyManager.deposit(p.getServer(), k, d.resource(), (long) cnt * d.perItem());
		int taken = Treasury.itemsFor(accepted, d.perItem(), cnt);
		if (taken <= 0) return "err.wheelislands.storage_full";
		held.decrement(taken);
		G.tell(p, "msg.wheelislands.deposited", taken, G.tr(d.resource().key()));
		return null;
	}

	private static String command(ServerPlayerEntity p, NbtCompound n) {
		CommandType c = CommandType.of(n.getInt("cmd"));
		int mask = n.contains("mask") ? n.getInt("mask") & 0xFF : ArmyManager.selection(p.getUuid());
		BlockPos target = null;
		if (n.getBoolean("hasPos")) {
			int x = n.getInt("x"), z = n.getInt("z");
			ServerWorld w = p.getServerWorld();
			int y = w.getChunkManager().isChunkLoaded(x >> 4, z >> 4) ? TerritoryManager.topY(w, x, z) : p.getBlockY();
			target = new BlockPos(x, y, z);
		}
		int cnt = ArmyManager.command(p, mask, c, target);
		if (cnt < 0) return "err.wheelislands.no_rights";
		G.tell(p, "msg.wheelislands.units_ordered", cnt);
		return null;
	}
}
