package com.wheelislands.logic;

import com.wheelislands.config.WIConfig;
import com.wheelislands.data.BuildingType;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Territory;
import com.wheelislands.data.UnitType;
import com.wheelislands.data.WIState;
import com.wheelislands.data.WheelEvent;
import com.wheelislands.entity.SoldierEntity;
import com.wheelislands.registry.ModEntities;
import com.wheelislands.registry.ModSounds;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Recruitment queue, deployment, command network and army-wide rules. */
public final class ArmyManager {
	/** All loaded soldiers (server thread only). Maintained through entity load/unload events. */
	public static final Set<SoldierEntity> LIVE = new HashSet<>();
	/** Per-player unit selection (type bitmask); cleared when the player leaves. */
	public static final Map<UUID, Integer> SELECTION = new HashMap<>();

	private ArmyManager() {
	}

	public static void register() {
		ServerEntityEvents.ENTITY_LOAD.register((e, w) -> {
			if (e instanceof SoldierEntity u) LIVE.add(u);
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((e, w) -> {
			if (e instanceof SoldierEntity u) LIVE.remove(u);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> SELECTION.remove(h.getPlayer().getUuid()));
	}

	public static int selection(UUID p) {
		return SELECTION.getOrDefault(p, 0xFF);
	}

	public static int armyCap(WIState s, Kingdom k) {
		int barracks = EconomyManager.countBuildings(s, k.id, BuildingType.BARRACKS);
		int pop = EconomyManager.population(s, k.id);
		return Math.min(WIConfig.get().maxArmySize, 6 + pop / 8 + barracks * 10);
	}

	public static double costMult(WIState s) {
		double m = WIConfig.get().hireCostMultiplier;
		if (WheelManager.active(s, WheelEvent.IRON_AGE)) m *= 0.8;
		return m;
	}

	public static double speedMult(WIState s, Kingdom k) {
		int barracks = EconomyManager.countBuildings(s, k.id, BuildingType.BARRACKS);
		double m = WIConfig.get().trainingSpeed * (1.0 + 0.5 * Math.max(0, barracks - 1));
		m = Math.min(m, WIConfig.get().trainingSpeed * 3.0);
		if (WheelManager.active(s, WheelEvent.IRON_AGE)) m *= 1.33;
		return m;
	}

	public static String hire(ServerPlayerEntity p, int typeIdx, int count) {
		WIState s = G.state(p.getServer());
		WIConfig cfg = WIConfig.get();
		Kingdom k = s.kingdomOf(p.getUuid());
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!cfg.enableArmies) return "err.wheelislands.disabled";
		if (!G.hasRole(s, p, role -> role.army())) return "err.wheelislands.no_rights";
		if (typeIdx < 0 || typeIdx >= UnitType.COUNT || count < 1 || count > 50) return "err.wheelislands.bad_target";
		UnitType t = UnitType.of(typeIdx);
		if (EconomyManager.countBuildings(s, k.id, BuildingType.BARRACKS) < 1) return "err.wheelislands.need_barracks";
		if (t.needsArsenal && EconomyManager.countBuildings(s, k.id, BuildingType.ARSENAL) < 1) return "err.wheelislands.need_arsenal";
		if (k.armyTotal() + k.queuedTotal() + count > armyCap(s, k)) return "err.wheelislands.army_cap";
		double m = costMult(s) * count;
		if (!k.canAfford(t.cost, m)) return "err.wheelislands.no_resources";
		k.pay(t.cost, m);
		int total = (int) Math.max(20, t.trainSeconds * 20);
		// Batch into the last queued item of the same type (including the head) so hires are predictable.
		for (int i = k.queue.size() - 1; i >= 0; i--) {
			Kingdom.QueueItem q = k.queue.get(i);
			if (q.type == typeIdx) {
				q.count += count;
				s.markDirty();
				return null;
			}
		}
		k.queue.add(new Kingdom.QueueItem(typeIdx, count, total));
		s.markDirty();
		return null;
	}

	/** Called once per second. Only the head of each queue progresses (parallel barracks speed it up). */
	public static void tickQueues(MinecraftServer server) {
		WIState s = G.state(server);
		for (Kingdom k : s.kingdoms.values()) {
			if (k.queue.isEmpty()) continue;
			Kingdom.QueueItem q = k.queue.get(0);
			q.progress += 20.0 * speedMult(s, k);
			boolean finished = false;
			while (q.progress >= q.total && q.count > 0) {
				q.progress -= q.total;
				q.count--;
				k.garrison[q.type]++;
				finished = true;
				G.playKingdom(server, k, ModSounds.RECRUIT, 0.7f, 1.0f);
			}
			if (q.count <= 0) {
				k.queue.remove(0);
				finished = true;
			}
			// Only persist on completion; losing <1s of progress on a crash is acceptable and avoids a save every second.
			if (finished) s.markDirty();
		}
	}

	public static BlockPos homeFor(WIState s, Kingdom k, BlockPos near) {
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (var e : s.buildings.entrySet()) {
			if (e.getValue() != BuildingType.BARRACKS.ordinal()) continue;
			BlockPos pos = BlockPos.fromLong(e.getKey());
			if (TerritoryManager.ownerAt(s, pos) != k.id) continue;
			double d = pos.getSquaredDistance(near);
			if (d < bd) {
				bd = d;
				best = pos;
			}
		}
		if (best != null) return best.up();
		if (k.hasCapital) {
			Territory cap = s.territories.get(k.capitalKey);
			if (cap != null) return new BlockPos(TerritoryManager.centerX(cap), near.getY(), TerritoryManager.centerZ(cap) + 8);
		}
		return near;
	}

	public static String deploy(ServerPlayerEntity p, int typeIdx, int count) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		Kingdom k = s.kingdomOf(p.getUuid());
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!G.hasRole(s, p, role -> role.army())) return "err.wheelislands.no_rights";
		if (typeIdx < 0 || typeIdx >= UnitType.COUNT || count < 1) return "err.wheelislands.bad_target";
		if (k.garrison[typeIdx] < count) return "err.wheelislands.no_garrison";
		if (LIVE.size() + count > WIConfig.get().maxLiveUnits) return "err.wheelislands.live_cap";
		ServerWorld w = p.getServerWorld();
		UnitType t = UnitType.of(typeIdx);
		BlockPos home = homeFor(s, k, p.getBlockPos());
		int spawned = 0;
		for (int i = 0; i < count; i++) {
			SoldierEntity e = ModEntities.SOLDIER.create(w);
			if (e == null) break;
			double ang = p.getRandom().nextDouble() * Math.PI * 2;
			double r = 1.5 + p.getRandom().nextDouble() * 2.0;
			e.refreshPositionAndAngles(p.getX() + Math.cos(ang) * r, p.getY(), p.getZ() + Math.sin(ang) * r, p.getYaw(), 0);
			e.setup(t, k, p.getUuid(), home);
			w.spawnEntity(e);
			spawned++;
		}
		k.garrison[typeIdx] -= spawned;
		k.deployed[typeIdx] += spawned;
		s.markDirty();
		return null;
	}

	public static boolean inNet(WIState s, Kingdom k, BlockPos pos) {
		double r = WIConfig.get().signalTowerRange;
		for (var e : s.buildings.entrySet()) {
			if (e.getValue() != BuildingType.SIGNAL.ordinal()) continue;
			BlockPos t = BlockPos.fromLong(e.getKey());
			if (TerritoryManager.ownerAt(s, t) != k.id) continue;
			if (t.getSquaredDistance(pos) <= r * r) return true;
		}
		return false;
	}

	public static boolean canCommand(WIState s, Kingdom k, ServerPlayerEntity p, SoldierEntity u) {
		double r = WIConfig.get().commandRange;
		if (p.squaredDistanceTo(u) <= r * r) return true;
		return inNet(s, k, u.getBlockPos()) && inNet(s, k, p.getBlockPos());
	}

	/** Gives an order to all selected units that the player may reach. Returns the number of units commanded. */
	public static int command(ServerPlayerEntity p, int mask, CommandType cmd, BlockPos target) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		Kingdom k = s.kingdomOf(p.getUuid());
		if (k == null || !G.hasRole(s, p, role -> role.army())) return -1;
		int n = 0;
		LivingEntity enemy = null;
		if (cmd == CommandType.ATTACK && target != null) {
			double bd = 9;
			for (LivingEntity le : p.getServerWorld().getEntitiesByClass(LivingEntity.class,
					new net.minecraft.util.math.Box(target).expand(3), e -> e.isAlive() && isEnemyOf(s, k.id, e))) {
				double d = le.squaredDistanceTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
				if (d < bd) {
					bd = d;
					enemy = le;
				}
			}
		}
		for (SoldierEntity u : new ArrayList<>(LIVE)) {
			if (u.getKingdomId() != k.id || !u.isAlive() || u.getWorld() != p.getWorld()) continue;
			if ((mask & (1 << u.getUnitType().ordinal())) == 0) continue;
			if (!canCommand(s, k, p, u)) continue;
			u.giveCommand(cmd, p.getUuid(), target != null ? target : p.getBlockPos(), enemy == null ? null : enemy.getUuid());
			n++;
			if (n >= 120) break;
		}
		return n;
	}

	public static boolean isEnemyOf(WIState s, int kid, Entity e) {
		if (e instanceof ServerPlayerEntity sp) return s.atWar(kid, s.kingdomId(sp.getUuid()));
		if (e instanceof SoldierEntity su) return s.atWar(kid, su.getKingdomId());
		return e instanceof HostileEntity;
	}

	public static void store(SoldierEntity u) {
		if (u.getWorld().isClient) return;
		WIState s = G.state(u.getServer());
		Kingdom k = s.kingdoms.get(u.getKingdomId());
		if (k != null) {
			k.garrison[u.getUnitType().ordinal()]++;
			s.markDirty();
		}
		u.markAccounted();
		if (k != null) k.deployed[u.getUnitType().ordinal()] = Math.max(0, k.deployed[u.getUnitType().ordinal()] - 1);
		u.discard();
	}

	/** Called from SoldierEntity.remove() when a unit dies or is discarded (not when its chunk unloads). */
	public static void unitRemoved(SoldierEntity u) {
		if (u.getServer() == null) return;
		WIState s = G.state(u.getServer());
		Kingdom k = s.kingdoms.get(u.getKingdomId());
		if (k == null) return;
		int i = u.getUnitType().ordinal();
		k.deployed[i] = Math.max(0, k.deployed[i] - 1);
		s.markDirty();
	}

	public static void disbandKingdom(MinecraftServer server, int kid) {
		for (SoldierEntity u : new ArrayList<>(LIVE)) {
			if (u.getKingdomId() == kid) {
				u.markAccounted();
				u.discard();
			}
		}
	}

	/** Unpaid armies shrink: 10 % of the garrison (at least one unit) leaves. */
	public static void desertion(MinecraftServer server, Kingdom k) {
		WIState s = G.state(server);
		int lost = 0;
		for (int i = UnitType.COUNT - 1; i >= 0 && lost == 0; i--) {
			if (k.garrison[i] > 0) {
				int l = Math.max(1, k.garrison[i] / 10);
				k.garrison[i] -= l;
				lost += l;
			}
		}
		if (lost > 0) {
			s.addLog(G.now(server), "desertion", k.id, 0, k.name, String.valueOf(lost));
			G.toKingdom(server, k, G.tr("msg.wheelislands.desertion", lost));
		}
	}

	/** Heals units and lets engineers repair fortifications; once per second. */
	public static void tickEngineers(MinecraftServer server) {
		WIState s = G.state(server);
		for (SoldierEntity u : LIVE) {
			if (u.getUnitType() != UnitType.ENGINEER || !u.isAlive() || u.getWorld().isClient) continue;
			Territory t = TerritoryManager.at(s, u.getBlockX(), u.getBlockZ());
			if (t != null && t.owner == u.getKingdomId() && t.repair < 30 && u.age % 100 == 0) {
				t.repair++;
				s.markDirty();
			}
		}
	}

	public static List<SoldierEntity> unitsOf(int kid) {
		List<SoldierEntity> out = new ArrayList<>();
		for (SoldierEntity u : LIVE) if (u.getKingdomId() == kid && u.isAlive()) out.add(u);
		return out;
	}
}
