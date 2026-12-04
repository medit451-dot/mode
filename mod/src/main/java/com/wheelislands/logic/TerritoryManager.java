package com.wheelislands.logic;

import com.wheelislands.config.WIConfig;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Rel;
import com.wheelislands.data.Resource;
import com.wheelislands.data.Territory;
import com.wheelislands.data.UnitType;
import com.wheelislands.data.WIState;
import com.wheelislands.data.WheelEvent;
import com.wheelislands.entity.SoldierEntity;
import com.wheelislands.registry.ModBlocks;
import com.wheelislands.registry.ModSounds;
import com.wheelislands.world.IslandLayout;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Plot ownership, control points and capture simulation. All checks are server side. */
public final class TerritoryManager {
	private TerritoryManager() {
	}

	public static int plotSize() {
		return 16 * WIConfig.get().plotChunks;
	}

	public static int plotCoord(int block) {
		return Math.floorDiv(block, plotSize());
	}

	public static Territory at(WIState s, int x, int z) {
		return s.territories.get(Territory.key(plotCoord(x), plotCoord(z)));
	}

	public static int ownerAt(WIState s, BlockPos p) {
		Territory t = at(s, p.getX(), p.getZ());
		return t == null ? 0 : t.owner;
	}

	public static int centerX(Territory t) {
		return t.px * plotSize() + plotSize() / 2;
	}

	public static int centerZ(Territory t) {
		return t.pz * plotSize() + plotSize() / 2;
	}

	public static int controlX(Territory t) {
		return centerX(t) + (t.capital ? 5 : 0);
	}

	public static int controlZ(Territory t) {
		return centerZ(t) + (t.capital ? 5 : 0);
	}

	public static int topY(ServerWorld w, int x, int z) {
		w.getChunk(x >> 4, z >> 4);
		return w.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);
	}

	/** The plaza around the Wheel is neutral ground and can never be claimed. */
	public static boolean reserved(IslandLayout L, int px, int pz) {
		if (L == null) return false;
		int size = plotSize();
		double cx = px * size + size / 2.0, cz = pz * size + size / 2.0;
		return Math.hypot(cx - L.wheelX(), cz - L.wheelZ()) < IslandLayout.PLAZA_R + 24 + size / 2.0;
	}

	public static boolean isLand(IslandLayout L, int px, int pz) {
		if (L == null) return true;
		int size = plotSize();
		return L.sample(px * size + size / 2, pz * size + size / 2).land();
	}

	public static int count(WIState s, int kingdom) {
		int c = 0;
		for (Territory t : s.territories.values()) if (t.owner == kingdom) c++;
		return c;
	}

	public static boolean adjacentOwned(WIState s, int px, int pz, int kingdom, boolean diagonal) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) continue;
				if (!diagonal && dx != 0 && dz != 0) continue;
				Territory t = s.territories.get(Territory.key(px + dx, pz + dz));
				if (t != null && t.owner == kingdom) return true;
			}
		}
		return false;
	}

	public static Territory create(MinecraftServer server, ServerWorld w, WIState s, Kingdom k, int px, int pz, boolean capital) {
		Territory t = new Territory();
		t.id = s.nextTerritoryId++;
		t.px = px;
		t.pz = pz;
		t.owner = k.id;
		t.capital = capital;
		t.level = capital ? 2 : 1;
		t.population = capital ? 20 : 8;
		t.name = capital ? k.capitalName : "";
		s.territories.put(t.key(), t);
		if (capital) {
			k.hasCapital = true;
			k.capitalKey = t.key();
		}
		placeControlPoint(w, t);
		s.markDirty();
		return t;
	}

	public static void placeControlPoint(ServerWorld w, Territory t) {
		int x = controlX(t), z = controlZ(t);
		int y = topY(w, x, z);
		BlockPos pos = new BlockPos(x, y, z);
		w.setBlockState(pos, ModBlocks.CONTROL_POINT.getDefaultState());
	}

	// ----------------------------------------------------------------------------------- capture

	private static void accumulate(WIState s, ServerWorld w, Map<Long, Map<Integer, Double>> att, Map<Long, Double> def,
	                               Map<Long, List<UUID>> who, BlockPos pos, int kid, double weight, UUID uuid) {
		Territory t = at(s, pos.getX(), pos.getZ());
		if (t == null || t.owner == 0) return;
		double r = WIConfig.get().captureRadius;
		double dx = pos.getX() + 0.5 - controlX(t), dz = pos.getZ() + 0.5 - controlZ(t);
		if (dx * dx + dz * dz > r * r) return;
		if (kid == t.owner || s.friendly(kid, t.owner)) {
			def.merge(t.key(), weight, Double::sum);
		} else if (s.atWar(kid, t.owner)) {
			att.computeIfAbsent(t.key(), k -> new HashMap<>()).merge(kid, weight, Double::sum);
			if (uuid != null) who.computeIfAbsent(t.key(), k -> new ArrayList<>()).add(uuid);
		}
	}

	/** Called once per second. Only territories with actual presence are touched. */
	public static void tick(MinecraftServer server) {
		WIConfig cfg = WIConfig.get();
		WIState s = G.state(server);
		if (s.territories.isEmpty()) return;
		ServerWorld w = server.getOverworld();
		Map<Long, Map<Integer, Double>> att = new HashMap<>();
		Map<Long, Double> def = new HashMap<>();
		Map<Long, List<UUID>> who = new HashMap<>();
		if (cfg.enableWar && cfg.enableTerritories) {
			for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
				if (p.getWorld() != w || !p.isAlive() || p.isSpectator()) continue;
				int pk = s.kingdomId(p.getUuid());
				if (pk != 0) accumulate(s, w, att, def, who, p.getBlockPos(), pk, 1.0, p.getUuid());
			}
			for (SoldierEntity u : ArmyManager.LIVE) {
				if (u.getWorld() != w || !u.isAlive()) continue;
				accumulate(s, w, att, def, who, u.getBlockPos(), u.getKingdomId(),
						u.getUnitType() == UnitType.SIEGE ? 2.0 : 1.0, null);
			}
		}
		boolean recovery = WheelManager.active(s, WheelEvent.RECOVERY);
		for (Territory t : new ArrayList<>(s.territories.values())) {
			Map<Integer, Double> a = att.get(t.key());
			if (a == null || a.isEmpty()) {
				if (t.capture > 0) {
					t.capture = Math.max(0, t.capture - (recovery ? 8 : 4));
					if (t.capture == 0) t.captor = 0;
					s.markDirty();
				}
				continue;
			}
			int best = 0;
			double bw = -1;
			for (Map.Entry<Integer, Double> e : a.entrySet()) {
				if (e.getValue() > bw) {
					bw = e.getValue();
					best = e.getKey();
				}
			}
			if (t.capital && !canAttackCapital(s, t, best)) continue;
			if (t.captor != best && t.capture > 0) {
				t.capture = Math.max(0, t.capture - 5);
				if (t.capture == 0) t.captor = best;
				s.markDirty();
				continue;
			}
			double d = def.getOrDefault(t.key(), 0.0);
			double net = bw - d;
			double before = t.capture;
			if (net <= 0) {
				t.capture = Math.max(0, t.capture - 2);
			} else {
				t.captor = best;
				double base = 100.0 / 45.0 * cfg.captureSpeed;
				double gain = base * Math.min(3.0, net) / (t.capital ? cfg.capitalCaptureFactor : 1.0) / (1.0 + (t.fortress + t.repair) / 100.0);
				if (recovery) gain *= 0.5;
				t.capture = Math.min(100, t.capture + gain);
			}
			if (before <= 0 && t.capture > 0) {
				Kingdom owner = s.kingdoms.get(t.owner), attacker = s.kingdoms.get(best);
				Kingdom ko = owner;
				G.toKingdom(server, ko, G.tr("msg.wheelislands.under_attack", terrName(t), G.arg(attacker)));
				G.playKingdom(server, ko, ModSounds.ALARM, 1.0f, 1.0f);
			}
			if (t.capture >= 100) captured(server, s, t, best, who.get(t.key()));
			s.markDirty();
		}
	}

	public static String terrName(Territory t) {
		return t.name == null || t.name.isEmpty() ? "#" + t.id : t.name;
	}

	public static boolean canAttackCapital(WIState s, Territory cap, int attacker) {
		if (adjacentOwned(s, cap.px, cap.pz, attacker, true)) return true;
		int others = 0;
		for (Territory t : s.territories.values()) if (t.owner == cap.owner && t != cap) others++;
		return others <= 1;
	}

	private static void captured(MinecraftServer server, WIState s, Territory t, int attackerId, List<UUID> attackers) {
		int oldId = t.owner;
		Kingdom ko = s.kingdoms.get(oldId), ka = s.kingdoms.get(attackerId);
		if (ka == null) {
			t.capture = 0;
			return;
		}
		boolean wasCapital = t.capital;
		t.owner = attackerId;
		t.capture = 0;
		t.captor = 0;
		t.capital = false;
		t.population = Math.max(4, (int) (t.population * 0.7));
		t.repair = 0;
		long now = G.now(server);
		if (attackers != null) {
			for (UUID u : attackers) {
				Kingdom.Member m = ka.members.get(u);
				if (m != null) CombatEvents.addPoints(server, ka, m, wasCapital ? 60 : 20);
			}
		}
		G.playAll(server, ModSounds.CAPTURE, 1.0f, 1.0f);
		if (wasCapital && ko != null) {
			ko.hasCapital = false;
			Territory best = null;
			for (Territory o : s.territories.values()) if (o.owner == oldId && (best == null || o.population > best.population)) best = o;
			if (best != null) {
				best.capital = true;
				ko.capitalKey = best.key();
				ko.hasCapital = true;
			}
			long cap = EconomyManager.storageCap(s, ka);
			for (int i = 0; i < Resource.COUNT; i++) {
				// Tribute is capped by the conqueror's storage; anything above the cap stays with the loser.
				long take = Math.min(ko.res[i] / 4, Treasury.freeSpace(cap, ka.res[i]));
				ko.res[i] -= take;
				ka.res[i] += take;
			}
			ka.wins++;
			ko.defeats++;
			s.setRelation(oldId, attackerId, Rel.NON_AGGRESSION, now, now + 12000);
			s.addLog(now, "capital_captured", attackerId, oldId, ka.name, ko.name, terrName(t));
			G.toAll(server, G.tr("msg.wheelislands.capital_captured", ka.name, ko.name, terrName(t)));
		} else {
			s.addLog(now, "territory_captured", attackerId, oldId, ka.name, ko == null ? "?" : ko.name, terrName(t));
			G.toKingdom(server, ka, G.tr("msg.wheelislands.territory_captured", terrName(t)));
			G.toKingdom(server, ko, G.tr("msg.wheelislands.territory_lost", terrName(t), ka.name));
		}
		if (ko != null && count(s, oldId) == 0) {
			s.addLog(now, "kingdom_fallen", oldId, attackerId, ko.name);
			G.toAll(server, G.tr("msg.wheelislands.kingdom_fallen", ko.name));
		}
		s.markDirty();
	}
}
