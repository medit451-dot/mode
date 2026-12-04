package com.wheelislands.logic;

import com.wheelislands.config.WIConfig;
import com.wheelislands.data.BuildingType;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Rel;
import com.wheelislands.data.Resource;
import com.wheelislands.data.Territory;
import com.wheelislands.data.UnitType;
import com.wheelislands.data.WIState;
import com.wheelislands.data.WheelEvent;
import com.wheelislands.world.IslandLayout;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Periodic economy simulation (population, jobs, production, taxes, upkeep, trade routes).
 * Runs once per economyIntervalSeconds - never per tick - and works on stored data only.
 */
public final class EconomyManager {
	private EconomyManager() {
	}

	private static final class Plot {
		final int[] counts = new int[BuildingType.values().length];
		final double[] eff = new double[BuildingType.values().length];
	}

	public static long storageCap(WIState s, Kingdom k) {
		long wh = 0;
		for (var e : s.buildings.entrySet()) {
			if (e.getValue() != BuildingType.WAREHOUSE.ordinal()) continue;
			if (TerritoryManager.ownerAt(s, BlockPos.fromLong(e.getKey())) == k.id) wh++;
		}
		return 4000 + 4000 * wh;
	}

	public static int countBuildings(WIState s, int kingdom, BuildingType type) {
		int c = 0;
		for (var e : s.buildings.entrySet()) {
			if (e.getValue() != type.ordinal()) continue;
			if (TerritoryManager.ownerAt(s, BlockPos.fromLong(e.getKey())) == kingdom) c++;
		}
		return c;
	}

	/** Deposits up to the storage cap and returns how much was actually accepted (the rest stays with the caller). */
	public static long deposit(MinecraftServer server, Kingdom k, Resource r, long amount) {
		WIState s = G.state(server);
		long before = k.res[r.ordinal()];
		long accepted = Treasury.accepted(storageCap(s, k), before, amount);
		k.res[r.ordinal()] = before + accepted;
		s.markDirty();
		return accepted;
	}

	public static String withdraw(ServerPlayerEntity p, int resIdx, int amount) {
		WIState s = G.state(p.getServer());
		Kingdom k = s.kingdomOf(p.getUuid());
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!G.hasRole(s, p, role -> role.economy())) return "err.wheelislands.no_rights";
		if (resIdx < 0 || resIdx >= Resource.COUNT || amount <= 0 || amount > 4096) return "err.wheelislands.bad_target";
		Resource r = Resource.of(resIdx);
		if (k.res[resIdx] < amount) return "err.wheelislands.no_resources";
		k.res[resIdx] -= amount;
		KingdomManager.giveItem(p, r.item, amount);
		s.markDirty();
		return null;
	}

	public static double resMult(WIState s, Resource r) {
		double m = WIConfig.get().productionMultiplier;
		if (WheelManager.active(s, WheelEvent.ABUNDANCE)) m *= 2.0;
		if (r == Resource.FOOD) {
			if (WheelManager.active(s, WheelEvent.RICH_HARVEST)) m *= 2.0;
			if (WheelManager.active(s, WheelEvent.DROUGHT)) m *= 0.5;
		}
		if ((r == Resource.IRON || r == Resource.COPPER) && WheelManager.active(s, WheelEvent.IRON_AGE)) m *= 2.0;
		if (r == Resource.GOLD && WheelManager.active(s, WheelEvent.GOLDEN_AGE)) m *= 2.0;
		return m;
	}

	public static double taxMult(WIState s) {
		double m = WIConfig.get().taxRate;
		if (WheelManager.active(s, WheelEvent.GREAT_TRADE)) m *= 1.25;
		if (WheelManager.active(s, WheelEvent.GOLDEN_AGE)) m *= 1.5;
		if (WheelManager.active(s, WheelEvent.ECONOMIC_CRISIS)) m *= 0.5;
		return m;
	}

	public static double upkeepMult(WIState s) {
		double m = WIConfig.get().armyUpkeepMultiplier;
		if (WheelManager.active(s, WheelEvent.ECONOMIC_CRISIS)) m *= 1.5;
		return m;
	}

	/** Base production of a plot by terrain type (zone). Order: GOLD, IRON, WOOD, STONE, FOOD, COAL, COPPER. */
	private static double[] zoneOutput(IslandLayout.Zone z) {
		return switch (z) {
			case CENTER_PLAINS -> new double[]{0, 0, 2, 0, 5, 0, 0};
			case CENTER_FOREST -> new double[]{0, 0, 8, 0, 2, 0, 0};
			case CENTER_MOUNTAIN -> new double[]{0, 4, 0, 6, 0, 3, 3};
			case SNOW -> new double[]{1.5, 2, 0, 3, 1, 0, 0};
			case JUNGLE -> new double[]{0, 0, 5, 0, 3, 0, 1};
			case DESERT -> new double[]{2, 0, 0, 3, 0, 0, 2};
			case MUSHROOM -> new double[]{0, 0, 0, 0, 5, 1, 0};
			case FOREST -> new double[]{0, 0, 9, 0, 3, 0, 0};
			case MOUNTAIN -> new double[]{0.5, 5, 0, 6, 0, 3, 4};
			case BEACH -> new double[]{0, 0, 1, 0, 2, 0, 0};
			default -> new double[]{0, 0, 1, 1, 2, 0, 0};
		};
	}

	public static void cycle(MinecraftServer server) {
		WIConfig cfg = WIConfig.get();
		if (!cfg.enableEconomy) return;
		WIState s = G.state(server);
		ServerWorld w = server.getOverworld();
		IslandLayout L = G.layout(server);
		long now = G.now(server);

		// 1) group buildings per plot (validate those in loaded chunks)
		Map<Long, Plot> plots = new HashMap<>();
		List<Long> stale = new ArrayList<>();
		for (Map.Entry<Long, Integer> e : s.buildings.entrySet()) {
			BlockPos pos = BlockPos.fromLong(e.getKey());
			BuildingType type = BuildingType.of(e.getValue());
			boolean loaded = w.getChunkManager().isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4);
			if (loaded && w.getBlockState(pos).isAir()) {
				stale.add(e.getKey());
				continue;
			}
			Territory t = TerritoryManager.at(s, pos.getX(), pos.getZ());
			if (t == null || t.owner == 0) continue;
			Plot pl = plots.computeIfAbsent(t.key(), k -> new Plot());
			pl.counts[type.ordinal()]++;
			if (type.industrial) pl.eff[type.ordinal()] += !loaded ? 1.0 : PowerNet.hasAdjacentSource(w, pos) ? 2.0 : 0.5;
		}
		for (Long k : stale) s.buildings.remove(k);

		// 2) per kingdom
		for (Kingdom k : s.kingdoms.values()) {
			double[] inc = new double[Resource.COUNT];
			int totalPop = 0;
			double growthMult = WheelManager.active(s, WheelEvent.FESTIVAL) ? 2.0 : 1.0;
			List<Territory> mine = new ArrayList<>();
			for (Territory t : s.territories.values()) if (t.owner == k.id) mine.add(t);
			if (mine.isEmpty()) continue;
			for (Territory t : mine) {
				Plot pl = plots.get(t.key());
				int[] c = pl != null ? pl.counts : new int[BuildingType.values().length];
				double[] ef = pl != null ? pl.eff : new double[BuildingType.values().length];
				int industrial = c[BuildingType.SAWMILL.ordinal()] + c[BuildingType.FOUNDRY.ordinal()] + c[BuildingType.FARM.ordinal()];
				t.housing = 10 + t.level * 6 + c[BuildingType.HOUSE.ordinal()] * 10 + c[BuildingType.TOWN_HALL.ordinal()] * 20 + (t.capital ? 30 : 0);
				t.jobs = 4 + t.level * 3 + industrial * 6 + c[BuildingType.BARRACKS.ordinal()] * 3 + c[BuildingType.PORT.ordinal()] * 4;
				double eff = Math.max(0.35, Math.min(1.25, t.population / (double) Math.max(8, t.jobs)));
				IslandLayout.Zone zone = IslandLayout.Zone.CENTER_PLAINS;
				if (L != null) zone = L.sample(TerritoryManager.centerX(t), TerritoryManager.centerZ(t)).zone();
				double[] base = zoneOutput(zone);
				for (int i = 0; i < Resource.COUNT; i++) inc[i] += base[i] * t.level * eff * resMult(s, Resource.of(i));
				inc[Resource.WOOD.ordinal()] += 14 * ef[BuildingType.SAWMILL.ordinal()] * eff * resMult(s, Resource.WOOD);
				inc[Resource.FOOD.ordinal()] += 18 * ef[BuildingType.FARM.ordinal()] * eff * resMult(s, Resource.FOOD);
				double foundries = ef[BuildingType.FOUNDRY.ordinal()];
				int fcount = c[BuildingType.FOUNDRY.ordinal()];
				if (fcount > 0) {
					double coalNeed = 2.0 * fcount;
					if (k.res[Resource.COAL.ordinal()] + inc[Resource.COAL.ordinal()] >= coalNeed) {
						inc[Resource.COAL.ordinal()] -= coalNeed;
						inc[Resource.IRON.ordinal()] += 6 * foundries * eff * resMult(s, Resource.IRON);
						inc[Resource.COPPER.ordinal()] += 4 * foundries * eff * resMult(s, Resource.COPPER);
						inc[Resource.GOLD.ordinal()] += 1 * foundries * eff * resMult(s, Resource.GOLD);
					}
				}
				inc[Resource.GOLD.ordinal()] += t.population * 0.12 * taxMult(s);
				t.fortress = Math.min(100, c[BuildingType.TOWER.ordinal()] * 10 + c[BuildingType.WALL.ordinal()] / 6 + c[BuildingType.GATE.ordinal()] * 4);
				totalPop += t.population;
			}
			// food consumption + army upkeep
			double foodUse = Math.ceil(totalPop / 8.0);
			double um = upkeepMult(s);
			double upFood = 0, upGold = 0;
			for (int i = 0; i < UnitType.COUNT; i++) {
				int n = k.garrison[i] + k.deployed[i];
				upFood += n * UnitType.of(i).upkeepFood() * um;
				upGold += n * UnitType.of(i).upkeepGold() * um;
			}
			inc[Resource.FOOD.ordinal()] -= foodUse + upFood;
			inc[Resource.GOLD.ordinal()] -= upGold;

			// trade routes
			for (Iterator<WIState.Route> it = s.routes.iterator(); it.hasNext(); ) {
				WIState.Route r = it.next();
				if (r.a != k.id) continue;
				BlockPos a = BlockPos.fromLong(r.posA), b = BlockPos.fromLong(r.posB);
				boolean portsOk = s.buildings.getOrDefault(r.posA, -1) == BuildingType.PORT.ordinal()
						&& s.buildings.getOrDefault(r.posB, -1) == BuildingType.PORT.ordinal()
						&& TerritoryManager.ownerAt(s, a) == r.a && TerritoryManager.ownerAt(s, b) == r.b;
				if (!portsOk || !s.kingdoms.containsKey(r.b)) {
					it.remove();
					continue;
				}
				Rel rel = s.relation(r.a, r.b);
				if (r.a != r.b && rel != Rel.TRADE && rel != Rel.ALLIANCE) continue;
				double gold = 6 + Math.min(34, Math.sqrt(a.getSquaredDistance(b)) / 60.0);
				if (WheelManager.active(s, WheelEvent.GREAT_TRADE)) gold *= 2;
				if (WheelManager.active(s, WheelEvent.ECONOMIC_CRISIS)) gold *= 0.5;
				inc[Resource.GOLD.ordinal()] += gold;
				if (r.b != r.a) {
					Kingdom other = s.kingdoms.get(r.b);
					other.res[Resource.GOLD.ordinal()] = Math.min(storageCap(s, other), other.res[Resource.GOLD.ordinal()] + Math.round(gold));
				}
			}

			// apply
			long cap = storageCap(s, k);
			boolean starving = false;
			for (int i = 0; i < Resource.COUNT; i++) {
				long d = Math.round(inc[i]);
				k.delta[i] = d;
				long v = k.res[i] + d;
				if (v < 0) {
					if (i == Resource.FOOD.ordinal() || i == Resource.GOLD.ordinal()) starving = true;
					v = 0;
				}
				k.res[i] = Math.min(cap, v);
			}
			if (starving) {
				ArmyManager.desertion(server, k);
				for (Territory t : mine) t.population = Math.max(2, t.population - Math.max(1, (int) (t.population * 0.08)));
				G.toKingdom(server, k, G.tr("msg.wheelislands.starving"));
			} else {
				for (Territory t : mine) {
					int grow = (int) Math.max(1, Math.round(t.population * 0.06 * growthMult));
					t.population = Math.min(t.housing, t.population + grow);
					if (t.population > t.housing) t.population = Math.max(t.housing, t.population - 2);
				}
			}
			for (Territory t : mine) if (t.repair > 0) t.repair = Math.max(0, t.repair - 1);
		}
		s.markDirty();
	}

	/** Total population of a kingdom. */
	public static int population(WIState s, int kingdom) {
		int p = 0;
		for (Territory t : s.territories.values()) if (t.owner == kingdom) p += t.population;
		return p;
	}
}
