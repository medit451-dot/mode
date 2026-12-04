package com.wheelislands.net;

import com.wheelislands.WheelIslands;
import com.wheelislands.config.WIConfig;
import com.wheelislands.data.BuildingType;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Territory;
import com.wheelislands.data.UnitType;
import com.wheelislands.data.WIState;
import com.wheelislands.entity.SoldierEntity;
import com.wheelislands.logic.ArmyManager;
import com.wheelislands.logic.CombatEvents;
import com.wheelislands.logic.EconomyManager;
import com.wheelislands.logic.G;
import com.wheelislands.logic.KingdomManager;
import com.wheelislands.logic.TerritoryManager;
import com.wheelislands.world.IslandLayout;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * Networking. The server is authoritative: clients send small action requests (validated in Actions),
 * and receive full state snapshots they only render.
 */
public final class Net {
	public static final Identifier ACTION = new Identifier(WheelIslands.MOD_ID, "action");
	public static final Identifier SNAPSHOT = new Identifier(WheelIslands.MOD_ID, "snapshot");
	public static final Identifier MAP = new Identifier(WheelIslands.MOD_ID, "map");

	private static byte[] maskCache;
	private static long maskKey;

	private Net() {
	}

	public static void registerServer() {
		ServerPlayNetworking.registerGlobalReceiver(ACTION, (server, player, handler, buf, sender) -> {
			NbtCompound n = buf.readNbt();
			server.execute(() -> {
				if (n != null) Actions.handle(player, n);
			});
		});
	}

	public static void openScreen(ServerPlayerEntity p, int tab) {
		sendSnapshot(p, tab);
	}

	public static void sendSnapshot(ServerPlayerEntity p, int open) {
		PacketByteBuf b = PacketByteBufs.create();
		b.writeNbt(snapshot(p, open));
		ServerPlayNetworking.send(p, SNAPSHOT, b);
	}

	public static void sendMap(ServerPlayerEntity p, boolean withMask) {
		PacketByteBuf b = PacketByteBufs.create();
		b.writeNbt(mapData(p, withMask));
		ServerPlayNetworking.send(p, MAP, b);
	}

	// ------------------------------------------------------------------------------ snapshot

	private static NbtCompound snapshot(ServerPlayerEntity p, int open) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		long now = G.now(server);
		WIConfig cfg = WIConfig.get();
		NbtCompound n = new NbtCompound();
		n.putInt("open", open);
		n.putLong("now", now);
		n.putBoolean("op", p.hasPermissionLevel(2));
		n.put("cfg", cfg.toNbt());
		Kingdom k = s.kingdomOf(p.getUuid());
		n.putBoolean("has", k != null);

		NbtList all = new NbtList();
		for (Kingdom o : s.kingdoms.values()) {
			NbtCompound c = new NbtCompound();
			c.putInt("id", o.id);
			c.putString("name", o.name);
			c.putInt("color", o.color);
			c.putInt("emblem", o.emblem);
			c.putString("king", o.kingName());
			c.putInt("terr", TerritoryManager.count(s, o.id));
			c.putInt("pop", EconomyManager.population(s, o.id));
			c.putInt("army", o.armyTotal());
			c.putInt("rel", k == null ? 0 : (o == k ? -1 : s.relation(k.id, o.id).ordinal()));
			all.add(c);
		}
		n.put("kingdoms", all);

		NbtList inv = new NbtList();
		for (Kingdom o : KingdomManager.invitesFor(s, p.getUuid(), now)) {
			NbtCompound c = new NbtCompound();
			c.putInt("id", o.id);
			c.putString("name", o.name);
			inv.add(c);
		}
		n.put("invites", inv);

		IslandLayout L = G.layout(server);
		NbtCompound wh = new NbtCompound();
		WIState.WheelData w = s.wheel;
		wh.putBoolean("present", L != null);
		wh.putBoolean("spinning", w.spinning);
		wh.putLong("spinStart", w.spinStart);
		wh.putLong("spinEnd", w.spinEnd);
		wh.putLong("cooldownEnd", w.cooldownEnd);
		wh.putInt("result", w.result);
		wh.putDouble("angle", w.angle);
		wh.putDouble("startAngle", w.startAngle);
		wh.putDouble("total", w.total);
		wh.putInt("cost", cfg.wheelCostGold);
		wh.putInt("by", w.by);
		wh.putString("byName", G.arg(s.kingdoms.get(w.by)));
		NbtList act = new NbtList();
		for (WIState.ActiveEvent a : w.active) {
			NbtCompound c = new NbtCompound();
			c.putInt("event", a.event);
			c.putLong("end", a.end);
			c.putString("by", G.arg(s.kingdoms.get(a.by)));
			act.add(c);
		}
		wh.put("active", act);
		NbtList his = new NbtList();
		for (WIState.HistoryEntry h : w.history) {
			NbtCompound c = new NbtCompound();
			c.putInt("event", h.event);
			c.putLong("tick", h.tick);
			c.putString("by", G.arg(s.kingdoms.get(h.by)));
			his.add(c);
		}
		wh.put("history", his);
		n.put("wheel", wh);

		// Payload cap: only the newest 80 log entries are sent; the full history stays in the save file.
		NbtList log = new NbtList();
		int cnt = 0;
		for (WIState.LogEntry e : s.log) {
			if (cnt++ >= 80) break;
			NbtCompound c = new NbtCompound();
			c.putLong("tick", e.tick);
			c.putLong("wall", e.wall);
			c.putString("key", e.key);
			NbtList args = new NbtList();
			for (String a : e.args) args.add(NbtString.of(a));
			c.put("args", args);
			log.add(c);
		}
		n.put("log", log);

		if (k != null) n.put("k", kingdomPart(p, s, k, now, L));
		return n;
	}

	private static NbtCompound kingdomPart(ServerPlayerEntity p, WIState s, Kingdom k, long now, IslandLayout L) {
		WIConfig cfg = WIConfig.get();
		NbtCompound kn = new NbtCompound();
		kn.putInt("id", k.id);
		kn.putString("name", k.name);
		kn.putString("capital", k.capitalName);
		kn.putInt("color", k.color);
		kn.putInt("emblem", k.emblem);
		kn.putInt("flag", k.flag);
		kn.putString("king", k.kingName());
		kn.putLong("created", k.created);
		kn.putInt("wins", k.wins);
		kn.putInt("defeats", k.defeats);
		Kingdom.Member me = k.members.get(p.getUuid());
		if (me == null) return kn;
		kn.putInt("role", me.role.ordinal());
		kn.putBoolean("mayBuild", me.mayBuild());
		kn.putInt("points", me.points);
		kn.putInt("rank", CombatEvents.rankOf(me.points));
		NbtList ml = new NbtList();
		for (Kingdom.Member m : k.members.values()) {
			NbtCompound c = new NbtCompound();
			c.putUuid("uuid", m.uuid);
			c.putString("name", m.name);
			c.putInt("role", m.role.ordinal());
			c.putBoolean("build", m.canBuild);
			c.putInt("points", m.points);
			c.putInt("rank", CombatEvents.rankOf(m.points));
			c.putBoolean("online", G.player(p.getServer(), m.uuid) != null);
			ml.add(c);
		}
		kn.put("members", ml);
		kn.putLongArray("res", k.res);
		kn.putLongArray("delta", k.delta);
		kn.putLong("cap", EconomyManager.storageCap(s, k));
		kn.putIntArray("garrison", k.garrison);
		kn.putIntArray("deployed", k.deployed);
		kn.putInt("armyCap", ArmyManager.armyCap(s, k));
		kn.putDouble("costMult", ArmyManager.costMult(s));
		kn.putDouble("speedMult", ArmyManager.speedMult(s, k));
		kn.putInt("pop", EconomyManager.population(s, k.id));
		kn.putInt("selection", ArmyManager.selection(p.getUuid()));
		NbtList ql = new NbtList();
		for (Kingdom.QueueItem q : k.queue) {
			NbtCompound c = new NbtCompound();
			c.putInt("type", q.type);
			c.putInt("count", q.count);
			c.putDouble("progress", q.progress);
			c.putInt("total", q.total);
			ql.add(c);
		}
		kn.put("queue", ql);

		NbtList rl = new NbtList();
		for (Kingdom o : s.kingdoms.values()) {
			if (o == k) continue;
			WIState.RelRec r = s.relations.get(WIState.pair(k.id, o.id));
			NbtCompound c = new NbtCompound();
			c.putInt("id", o.id);
			c.putString("name", o.name);
			c.putInt("color", o.color);
			c.putInt("rel", r == null ? 0 : r.rel.ordinal());
			c.putLong("expires", r == null ? 0 : r.expires);
			rl.add(c);
		}
		kn.put("relations", rl);

		NbtList pl = new NbtList();
		for (WIState.Proposal pr : s.proposals) {
			if (pr.from != k.id && pr.to != k.id) continue;
			NbtCompound c = new NbtCompound();
			c.putInt("id", pr.id);
			c.putInt("from", pr.from);
			c.putInt("to", pr.to);
			c.putString("fromName", G.arg(s.kingdoms.get(pr.from)));
			c.putString("toName", G.arg(s.kingdoms.get(pr.to)));
			c.putInt("type", pr.type);
			c.putLong("expires", pr.expires);
			pl.add(c);
		}
		kn.put("proposals", pl);

		NbtList tl = new NbtList();
		for (Territory t : s.territories.values()) {
			if (t.owner != k.id) continue;
			NbtCompound c = new NbtCompound();
			c.putInt("id", t.id);
			c.putString("name", t.name);
			c.putInt("px", t.px);
			c.putInt("pz", t.pz);
			c.putInt("level", t.level);
			c.putInt("pop", t.population);
			c.putInt("housing", t.housing);
			c.putInt("jobs", t.jobs);
			c.putBoolean("capital", t.capital);
			c.putInt("fortress", t.fortress + t.repair);
			c.putDouble("capture", t.capture);
			c.putInt("captor", t.captor);
			c.putIntArray("upCost", KingdomManager.upgradeCost(s, t));
			tl.add(c);
		}
		kn.put("territories", tl);

		NbtList rt = new NbtList();
		for (WIState.Route r : s.routes) {
			if (r.a != k.id && r.b != k.id) continue;
			NbtCompound c = new NbtCompound();
			c.putInt("id", r.id);
			c.putString("a", G.arg(s.kingdoms.get(r.a)));
			c.putString("b", G.arg(s.kingdoms.get(r.b)));
			c.putInt("dist", (int) Math.sqrt(BlockPos.fromLong(r.posA).getSquaredDistance(BlockPos.fromLong(r.posB))));
			rt.add(c);
		}
		kn.put("routes", rt);

		int[] bc = new int[BuildingType.values().length];
		for (var e : s.buildings.entrySet()) {
			if (TerritoryManager.ownerAt(s, BlockPos.fromLong(e.getKey())) == k.id) bc[e.getValue()]++;
		}
		kn.putIntArray("buildings", bc);
		kn.putIntArray("claimCost", KingdomManager.claimCost(s));

		// Payload cap: at most 40 deployed units are listed; totals come from the army header.
		NbtList ul = new NbtList();
		int cnt = 0;
		for (SoldierEntity u : ArmyManager.unitsOf(k.id)) {
			if (cnt++ >= 40) break;
			NbtCompound c = new NbtCompound();
			c.putInt("type", u.getUnitType().ordinal());
			c.putInt("hp", (int) u.getHealth());
			c.putInt("x", u.getBlockX());
			c.putInt("y", u.getBlockY());
			c.putInt("z", u.getBlockZ());
			c.putInt("cmd", u.getCommand().ordinal());
			ul.add(c);
		}
		kn.put("units", ul);
		return kn;
	}

	// ------------------------------------------------------------------------------ map

	private static byte[] mask(IslandLayout L, int n, int cell, int origin) {
		long key = L.seed * 31 + L.params.central * 7 + L.params.ring + n;
		if (maskCache != null && maskKey == key && maskCache.length == n * n) return maskCache;
		byte[] m = new byte[n * n];
		for (int iz = 0; iz < n; iz++) {
			for (int ix = 0; ix < n; ix++) {
				int x = origin + ix * cell + cell / 2, z = origin + iz * cell + cell / 2;
				IslandLayout.Col c = L.sample(x, z);
				m[iz * n + ix] = (byte) (c.land() ? 2 + c.zone().ordinal() : (c.height() >= IslandLayout.SEA - 12 ? 1 : 0));
			}
		}
		maskCache = m;
		maskKey = key;
		return m;
	}

	private static NbtCompound mapData(ServerPlayerEntity p, boolean withMask) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		IslandLayout L = G.layout(server);
		NbtCompound m = new NbtCompound();
		m.putBoolean("layout", L != null);
		m.putInt("plot", TerritoryManager.plotSize());
		Kingdom me = s.kingdomOf(p.getUuid());
		if (L != null) {
			int maxOuter = 0;
			for (int sz : L.params.sizes) maxOuter = Math.max(maxOuter, sz / 2);
			int lim = L.params.ring + maxOuter + 220;
			int cell = 16;
			int n = (2 * lim) / cell + 1;
			int origin = -lim;
			m.putInt("n", n);
			m.putInt("cell", cell);
			m.putInt("origin", origin);
			if (withMask) m.putByteArray("mask", mask(L, n, cell, origin));
			NbtList isl = new NbtList();
			for (IslandLayout.Island i : L.islands) {
				NbtCompound c = new NbtCompound();
				c.putInt("i", i.index());
				c.putInt("x", i.cx());
				c.putInt("z", i.cz());
				c.putInt("r", i.radius());
				isl.add(c);
			}
			m.put("islands", isl);
			m.putInt("wx", L.wheelX());
			m.putInt("wz", L.wheelZ());
		}
		int tn = s.territories.size();
		int[] px = new int[tn], pz = new int[tn], ow = new int[tn], fl = new int[tn], cp = new int[tn], id = new int[tn];
		int i = 0;
		for (Territory t : s.territories.values()) {
			px[i] = t.px;
			pz[i] = t.pz;
			ow[i] = t.owner;
			fl[i] = (t.capital ? 1 : 0) | (t.capture > 0 ? 2 : 0);
			cp[i] = (int) t.capture;
			id[i] = t.id;
			i++;
		}
		m.putIntArray("px", px);
		m.putIntArray("pz", pz);
		m.putIntArray("owner", ow);
		m.putIntArray("flags", fl);
		m.putIntArray("capture", cp);
		m.putIntArray("tid", id);
		NbtList kl = new NbtList();
		for (Kingdom k : s.kingdoms.values()) {
			NbtCompound c = new NbtCompound();
			c.putInt("id", k.id);
			c.putString("name", k.name);
			c.putInt("color", k.color);
			c.putInt("rel", me == null ? 0 : (k == me ? -1 : s.relation(me.id, k.id).ordinal()));
			kl.add(c);
		}
		m.put("kingdoms", kl);
		m.putInt("me", me == null ? 0 : me.id);

		// markers: ports and fortifications
		List<Integer> portX = new ArrayList<>(), portZ = new ArrayList<>(), towX = new ArrayList<>(), towZ = new ArrayList<>();
		for (var e : s.buildings.entrySet()) {
			BlockPos pos = BlockPos.fromLong(e.getKey());
			if (e.getValue() == BuildingType.PORT.ordinal()) {
				portX.add(pos.getX());
				portZ.add(pos.getZ());
			} else if (e.getValue() == BuildingType.TOWER.ordinal() || e.getValue() == BuildingType.SIGNAL.ordinal()) {
				towX.add(pos.getX());
				towZ.add(pos.getZ());
			}
		}
		m.putIntArray("portX", portX);
		m.putIntArray("portZ", portZ);
		m.putIntArray("towX", towX);
		m.putIntArray("towZ", towZ);

		// armies: own units + enemy units spotted by own scouts / soldiers
		List<Integer> ux = new ArrayList<>(), uz = new ArrayList<>(), uk = new ArrayList<>();
		if (me != null) {
			List<SoldierEntity> mine = ArmyManager.unitsOf(me.id);
			for (SoldierEntity u : ArmyManager.LIVE) {
				if (!u.isAlive() || ux.size() >= 160) continue;
				boolean own = u.getKingdomId() == me.id;
				boolean visible = own || s.friendly(me.id, u.getKingdomId());
				if (!visible) {
					double r = 40;
					for (SoldierEntity f : mine) {
						double rr = f.getUnitType() == UnitType.SCOUT ? 120 : r;
						if (f.squaredDistanceTo(u) < rr * rr) {
							visible = true;
							break;
						}
					}
				}
				if (!visible) continue;
				ux.add(u.getBlockX());
				uz.add(u.getBlockZ());
				uk.add(u.getKingdomId());
			}
		}
		m.putIntArray("ux", ux);
		m.putIntArray("uz", uz);
		m.putIntArray("uk", uk);

		NbtList routes = new NbtList();
		for (WIState.Route r : s.routes) {
			NbtCompound c = new NbtCompound();
			BlockPos a = BlockPos.fromLong(r.posA), b = BlockPos.fromLong(r.posB);
			c.putInt("ax", a.getX());
			c.putInt("az", a.getZ());
			c.putInt("bx", b.getX());
			c.putInt("bz", b.getZ());
			routes.add(c);
		}
		m.put("routes", routes);
		return m;
	}

}
