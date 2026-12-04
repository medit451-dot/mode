package com.wheelislands.data;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Single authoritative, persistent game state (stored in data/wheelislands_state.dat of the overworld).
 * Everything the players see is derived from this class on the server.
 */
public class WIState extends PersistentState {
	/** Bump when the NBT layout changes and add a migration step in {@link #migrate(NbtCompound, int)}. */
	public static final int DATA_VERSION = 1;
	public static final int MAX_LOG = 300;

	public int nextKingdomId = 1, nextTerritoryId = 1, nextProposalId = 1, nextRouteId = 1;
	public final Map<Integer, Kingdom> kingdoms = new LinkedHashMap<>();
	public final Map<Long, Territory> territories = new HashMap<>();
	public final Map<UUID, Integer> playerKingdom = new HashMap<>();
	public final Map<Long, RelRec> relations = new HashMap<>();
	public final List<Proposal> proposals = new ArrayList<>();
	/** BlockPos.asLong -> BuildingType ordinal */
	public final Map<Long, Integer> buildings = new HashMap<>();
	public final List<Route> routes = new ArrayList<>();
	public final ArrayDeque<LogEntry> log = new ArrayDeque<>();
	public final WheelData wheel = new WheelData();
	public boolean spawnPlaced;
	public String genInfo = "";

	// ---------------------------------------------------------------- nested records

	public static class RelRec {
		public Rel rel = Rel.NEUTRAL;
		public long since;
		public long expires;
	}

	public static class Proposal {
		public int id, from, to, type;
		public long expires;
	}

	public static class Route {
		public int id, a, b;
		public long posA, posB;
	}

	public static class LogEntry {
		public long tick, wall;
		public String key = "";
		public List<String> args = new ArrayList<>();
		public int ka, kb;
	}

	public static class ActiveEvent {
		public int event;
		public long end;
		public int by;
	}

	public static class HistoryEntry {
		public int event;
		public long tick;
		public int by;
	}

	public static class WheelData {
		public boolean spinning;
		public long spinStart, spinEnd, cooldownEnd;
		public int result = -1;
		public double angle, startAngle, total;
		public int by;
		public final List<ActiveEvent> active = new ArrayList<>();
		public final List<HistoryEntry> history = new ArrayList<>();
		public int spins;
	}

	// ---------------------------------------------------------------- access

	public static WIState get(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(WIState::fromNbt, WIState::new, "wheelislands_state");
	}

	public Kingdom kingdomOf(UUID player) {
		Integer id = playerKingdom.get(player);
		return id == null ? null : kingdoms.get(id);
	}

	public int kingdomId(UUID player) {
		Integer id = playerKingdom.get(player);
		return id == null ? 0 : id;
	}

	public static long pair(int a, int b) {
		int lo = Math.min(a, b), hi = Math.max(a, b);
		return ((long) lo << 32) | (hi & 0xFFFFFFFFL);
	}

	public Rel relation(int a, int b) {
		if (a == 0 || b == 0 || a == b) return Rel.NEUTRAL;
		RelRec r = relations.get(pair(a, b));
		return r == null ? Rel.NEUTRAL : r.rel;
	}

	public boolean atWar(int a, int b) {
		return a != 0 && b != 0 && a != b && relation(a, b) == Rel.WAR;
	}

	public boolean friendly(int a, int b) {
		if (a == 0 || b == 0) return false;
		if (a == b) return true;
		Rel r = relation(a, b);
		return r == Rel.ALLIANCE;
	}

	public void setRelation(int a, int b, Rel rel, long now, long expires) {
		long k = pair(a, b);
		if (rel == Rel.NEUTRAL) {
			relations.remove(k);
		} else {
			RelRec r = new RelRec();
			r.rel = rel;
			r.since = now;
			r.expires = expires;
			relations.put(k, r);
		}
		markDirty();
	}

	public void addLog(long tick, String key, int ka, int kb, String... args) {
		LogEntry e = new LogEntry();
		e.tick = tick;
		e.wall = System.currentTimeMillis();
		e.key = key;
		e.ka = ka;
		e.kb = kb;
		for (String a : args) e.args.add(a == null ? "" : a);
		log.addFirst(e);
		while (log.size() > MAX_LOG) log.removeLast();
		markDirty();
	}

	public Kingdom byName(String name) {
		for (Kingdom k : kingdoms.values()) if (k.name.equalsIgnoreCase(name)) return k;
		return null;
	}

	// ---------------------------------------------------------------- persistence

	public static WIState fromNbt(NbtCompound n) {
		WIState s = new WIState();
		int v = n.contains("dataVersion") ? n.getInt("dataVersion") : 0;
		n = migrate(n, v);
		s.nextKingdomId = Math.max(1, n.getInt("nextKingdomId"));
		s.nextTerritoryId = Math.max(1, n.getInt("nextTerritoryId"));
		s.nextProposalId = Math.max(1, n.getInt("nextProposalId"));
		s.nextRouteId = Math.max(1, n.getInt("nextRouteId"));
		s.spawnPlaced = n.getBoolean("spawnPlaced");
		s.genInfo = n.getString("genInfo");
		for (NbtElement e : n.getList("kingdoms", NbtElement.COMPOUND_TYPE)) {
			Kingdom k = Kingdom.fromNbt((NbtCompound) e);
			s.kingdoms.put(k.id, k);
			for (UUID u : k.members.keySet()) s.playerKingdom.put(u, k.id);
		}
		for (NbtElement e : n.getList("territories", NbtElement.COMPOUND_TYPE)) {
			Territory t = Territory.fromNbt((NbtCompound) e);
			s.territories.put(t.key(), t);
		}
		for (NbtElement e : n.getList("relations", NbtElement.COMPOUND_TYPE)) {
			NbtCompound c = (NbtCompound) e;
			RelRec r = new RelRec();
			r.rel = Rel.of(c.getInt("rel"));
			r.since = c.getLong("since");
			r.expires = c.getLong("expires");
			s.relations.put(c.getLong("key"), r);
		}
		for (NbtElement e : n.getList("proposals", NbtElement.COMPOUND_TYPE)) {
			NbtCompound c = (NbtCompound) e;
			Proposal p = new Proposal();
			p.id = c.getInt("id");
			p.from = c.getInt("from");
			p.to = c.getInt("to");
			p.type = c.getInt("type");
			p.expires = c.getLong("expires");
			s.proposals.add(p);
		}
		long[] bp = n.getLongArray("buildPos");
		byte[] bt = n.getByteArray("buildType");
		int typeCount = BuildingType.values().length;
		for (int i = 0; i < bp.length && i < bt.length; i++) {
			int type = bt[i] & 0xFF;
			// A corrupt ordinal must never turn a barracks into an unknown block type.
			if (type >= typeCount) {
				System.err.println("[WheelIslands] Skipping building at " + bp[i] + " with invalid type " + type);
				continue;
			}
			s.buildings.put(bp[i], type);
		}
		for (NbtElement e : n.getList("routes", NbtElement.COMPOUND_TYPE)) {
			NbtCompound c = (NbtCompound) e;
			Route r = new Route();
			r.id = c.getInt("id");
			r.a = c.getInt("a");
			r.b = c.getInt("b");
			r.posA = c.getLong("posA");
			r.posB = c.getLong("posB");
			s.routes.add(r);
		}
		for (NbtElement e : n.getList("log", NbtElement.COMPOUND_TYPE)) {
			NbtCompound c = (NbtCompound) e;
			LogEntry l = new LogEntry();
			l.tick = c.getLong("tick");
			l.wall = c.getLong("wall");
			l.key = c.getString("key");
			l.ka = c.getInt("ka");
			l.kb = c.getInt("kb");
			for (NbtElement a : c.getList("args", NbtElement.STRING_TYPE)) l.args.add(a.asString());
			s.log.addLast(l);
		}
		NbtCompound w = n.getCompound("wheel");
		s.wheel.spinning = w.getBoolean("spinning");
		s.wheel.spinStart = w.getLong("spinStart");
		s.wheel.spinEnd = w.getLong("spinEnd");
		s.wheel.cooldownEnd = w.getLong("cooldownEnd");
		s.wheel.result = w.contains("result") ? w.getInt("result") : -1;
		s.wheel.angle = w.getDouble("angle");
		s.wheel.startAngle = w.getDouble("startAngle");
		s.wheel.total = w.getDouble("total");
		s.wheel.by = w.getInt("by");
		s.wheel.spins = w.getInt("spins");
		for (NbtElement e : w.getList("active", NbtElement.COMPOUND_TYPE)) {
			NbtCompound c = (NbtCompound) e;
			ActiveEvent a = new ActiveEvent();
			a.event = c.getInt("event");
			a.end = c.getLong("end");
			a.by = c.getInt("by");
			s.wheel.active.add(a);
		}
		for (NbtElement e : w.getList("history", NbtElement.COMPOUND_TYPE)) {
			NbtCompound c = (NbtCompound) e;
			HistoryEntry h = new HistoryEntry();
			h.event = c.getInt("event");
			h.tick = c.getLong("tick");
			h.by = c.getInt("by");
			s.wheel.history.add(h);
		}
		return s;
	}

	/** Safe save-format migration hook: upgrade old layouts step by step. */
	private static NbtCompound migrate(NbtCompound n, int from) {
		// v0 -> v1: nothing to convert yet (first public format). Future versions add steps here.
		if (from > DATA_VERSION) {
			System.err.println("[WheelIslands] Save data version " + from + " is newer than this build supports (" + DATA_VERSION
					+ "). Unknown fields are ignored; downgrade at your own risk.");
		}
		return n;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound n) {
		n.putInt("dataVersion", DATA_VERSION);
		n.putInt("nextKingdomId", nextKingdomId);
		n.putInt("nextTerritoryId", nextTerritoryId);
		n.putInt("nextProposalId", nextProposalId);
		n.putInt("nextRouteId", nextRouteId);
		n.putBoolean("spawnPlaced", spawnPlaced);
		n.putString("genInfo", genInfo);
		NbtList kl = new NbtList();
		for (Kingdom k : kingdoms.values()) kl.add(k.toNbt());
		n.put("kingdoms", kl);
		NbtList tl = new NbtList();
		for (Territory t : territories.values()) tl.add(t.toNbt());
		n.put("territories", tl);
		NbtList rl = new NbtList();
		for (Map.Entry<Long, RelRec> e : relations.entrySet()) {
			NbtCompound c = new NbtCompound();
			c.putLong("key", e.getKey());
			c.putInt("rel", e.getValue().rel.ordinal());
			c.putLong("since", e.getValue().since);
			c.putLong("expires", e.getValue().expires);
			rl.add(c);
		}
		n.put("relations", rl);
		NbtList pl = new NbtList();
		for (Proposal p : proposals) {
			NbtCompound c = new NbtCompound();
			c.putInt("id", p.id);
			c.putInt("from", p.from);
			c.putInt("to", p.to);
			c.putInt("type", p.type);
			c.putLong("expires", p.expires);
			pl.add(c);
		}
		n.put("proposals", pl);
		long[] bp = new long[buildings.size()];
		byte[] bt = new byte[buildings.size()];
		int i = 0;
		for (Map.Entry<Long, Integer> e : buildings.entrySet()) {
			bp[i] = e.getKey();
			bt[i] = (byte) (int) e.getValue();
			i++;
		}
		n.putLongArray("buildPos", bp);
		n.putByteArray("buildType", bt);
		NbtList rtl = new NbtList();
		for (Route r : routes) {
			NbtCompound c = new NbtCompound();
			c.putInt("id", r.id);
			c.putInt("a", r.a);
			c.putInt("b", r.b);
			c.putLong("posA", r.posA);
			c.putLong("posB", r.posB);
			rtl.add(c);
		}
		n.put("routes", rtl);
		NbtList ll = new NbtList();
		for (LogEntry l : log) {
			NbtCompound c = new NbtCompound();
			c.putLong("tick", l.tick);
			c.putLong("wall", l.wall);
			c.putString("key", l.key);
			c.putInt("ka", l.ka);
			c.putInt("kb", l.kb);
			NbtList al = new NbtList();
			for (String a : l.args) al.add(NbtString.of(a));
			c.put("args", al);
			ll.add(c);
		}
		n.put("log", ll);
		NbtCompound w = new NbtCompound();
		w.putBoolean("spinning", wheel.spinning);
		w.putLong("spinStart", wheel.spinStart);
		w.putLong("spinEnd", wheel.spinEnd);
		w.putLong("cooldownEnd", wheel.cooldownEnd);
		w.putInt("result", wheel.result);
		w.putDouble("angle", wheel.angle);
		w.putDouble("startAngle", wheel.startAngle);
		w.putDouble("total", wheel.total);
		w.putInt("by", wheel.by);
		w.putInt("spins", wheel.spins);
		NbtList al = new NbtList();
		for (ActiveEvent a : wheel.active) {
			NbtCompound c = new NbtCompound();
			c.putInt("event", a.event);
			c.putLong("end", a.end);
			c.putInt("by", a.by);
			al.add(c);
		}
		w.put("active", al);
		NbtList hl = new NbtList();
		for (HistoryEntry h : wheel.history) {
			NbtCompound c = new NbtCompound();
			c.putInt("event", h.event);
			c.putLong("tick", h.tick);
			c.putInt("by", h.by);
			hl.add(c);
		}
		w.put("history", hl);
		n.put("wheel", w);
		return n;
	}
}
