package com.wheelislands.logic;

import com.wheelislands.config.WIConfig;
import com.wheelislands.data.BuildingType;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Rel;
import com.wheelislands.data.Resource;
import com.wheelislands.data.Role;
import com.wheelislands.data.Territory;
import com.wheelislands.data.WIState;
import com.wheelislands.data.WheelEvent;
import com.wheelislands.registry.ModBlocks;
import com.wheelislands.registry.ModSounds;
import com.wheelislands.world.IslandLayout;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Kingdom lifecycle, membership, roles and territory claims. Every method validates on the server and
 * returns an error translation key (or null on success).
 */
public final class KingdomManager {
	public static final int[] START = {40, 40, 120, 120, 150, 20, 20};
	public static final String[] FLAG_PATTERNS = {"", "bs", "ts", "cr", "ms", "mc", "gra", "flo", "sc", "bo"};
	public static final int EMBLEMS = 12;

	private KingdomManager() {
	}

	private static String clean(String s, int max) {
		if (s == null) return "";
		s = s.replaceAll("[\\p{Cntrl}§]", "").trim();
		return s.length() > max ? s.substring(0, max) : s;
	}

	private static Kingdom mine(ServerPlayerEntity p) {
		return G.state(p.getServer()).kingdomOf(p.getUuid());
	}

	// ------------------------------------------------------------------------ founding

	public static String create(ServerPlayerEntity p, String name, String capName, int color, int emblem, int flag, int size) {
		MinecraftServer server = p.getServer();
		WIConfig cfg = WIConfig.get();
		WIState s = G.state(server);
		if (!cfg.enableKingdoms) return "err.wheelislands.disabled";
		if (s.kingdomOf(p.getUuid()) != null) return "err.wheelislands.already_member";
		if (s.kingdoms.size() >= cfg.maxKingdoms) return "err.wheelislands.max_kingdoms";
		if (s.playerKingdom.size() >= cfg.maxPlayers) return "err.wheelislands.max_players";
		name = clean(name, 24);
		capName = clean(capName, 24);
		if (name.length() < 3) return "err.wheelislands.name_short";
		if (s.byName(name) != null) return "err.wheelislands.name_taken";
		if (capName.length() < 2) capName = name;
		ServerWorld w = p.getServerWorld();
		if (w != server.getOverworld()) return "err.wheelislands.overworld";
		BlockPos bp = p.getBlockPos();
		int px = TerritoryManager.plotCoord(bp.getX()), pz = TerritoryManager.plotCoord(bp.getZ());
		IslandLayout L = G.layout(server);
		if (s.territories.containsKey(Territory.key(px, pz))) return "err.wheelislands.plot_taken";
		if (TerritoryManager.reserved(L, px, pz)) return "err.wheelislands.reserved";
		if (!TerritoryManager.isLand(L, px, pz)) return "err.wheelislands.ocean";
		size = Math.max(0, Math.min(2, size));
		long now = G.now(server);

		Kingdom k = new Kingdom();
		k.id = s.nextKingdomId++;
		k.name = name;
		k.capitalName = capName;
		k.color = color & 0xFFFFFF;
		k.emblem = Math.max(0, Math.min(EMBLEMS - 1, emblem));
		k.flag = Math.max(0, Math.min(FLAG_PATTERNS.length - 1, flag));
		k.created = now;
		double f = size == 0 ? 1.0 : size == 1 ? 0.75 : 0.5;
		for (int i = 0; i < Resource.COUNT; i++) k.res[i] = Math.round(START[i] * f);
		k.members.put(p.getUuid(), new Kingdom.Member(p.getUuid(), p.getName().getString(), Role.KING));
		s.kingdoms.put(k.id, k);
		s.playerKingdom.put(p.getUuid(), k.id);

		Territory cap = TerritoryManager.create(server, w, s, k, px, pz, true);
		List<int[]> offs = new ArrayList<>();
		if (size >= 1) offs.addAll(List.of(new int[]{1, 0}, new int[]{-1, 0}, new int[]{0, 1}, new int[]{0, -1}));
		if (size >= 2) offs.addAll(List.of(new int[]{1, 1}, new int[]{-1, 1}, new int[]{1, -1}, new int[]{-1, -1}));
		for (int[] o : offs) {
			int qx = px + o[0], qz = pz + o[1];
			if (s.territories.containsKey(Territory.key(qx, qz)) || TerritoryManager.reserved(L, qx, qz) || !TerritoryManager.isLand(L, qx, qz)) continue;
			TerritoryManager.create(server, w, s, k, qx, qz, false);
		}
		if (cfg.enableCastleBuilder && !CastleBuilder.build(w, s, cap, k)) {
			G.tell(p, "err.wheelislands.castle_blocked");
		}

		p.giveItemStack(createBanner(k));
		s.addLog(now, "kingdom_founded", k.id, 0, k.name, p.getName().getString(), k.capitalName);
		G.toAll(server, G.tr("msg.wheelislands.kingdom_founded", k.name, p.getName().getString()));
		G.playAll(server, ModSounds.EVENT_GOOD, 0.7f, 1.2f);
		s.markDirty();
		return null;
	}

	public static ItemStack createBanner(Kingdom k) {
		DyeColor dye = CastleBuilder.nearestDye(k.color);
		Identifier id = new Identifier("minecraft", dye.getName() + "_banner");
		ItemStack st = new ItemStack(Registries.ITEM.get(id));
		if (k.flag > 0) {
			NbtCompound tag = st.getOrCreateSubNbt("BlockEntityTag");
			NbtList pats = new NbtList();
			NbtCompound pat = new NbtCompound();
			pat.putString("Pattern", FLAG_PATTERNS[k.flag]);
			pat.putInt("Color", dye == DyeColor.WHITE ? DyeColor.BLACK.getId() : DyeColor.WHITE.getId());
			pats.add(pat);
			tag.put("Patterns", pats);
		}
		st.setCustomName(Text.literal(k.name).setStyle(Style.EMPTY.withItalic(false).withColor(k.color)));
		return st;
	}

	// ------------------------------------------------------------------------ membership

	public static String invite(ServerPlayerEntity p, String targetName) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!G.hasRole(s, p, role -> role.diplomacy())) return "err.wheelislands.no_rights";
		ServerPlayerEntity t = server.getPlayerManager().getPlayer(clean(targetName, 32));
		if (t == null) return "err.wheelislands.player_offline";
		if (s.kingdomOf(t.getUuid()) != null) return "err.wheelislands.target_in_kingdom";
		k.invites.put(t.getUuid(), G.now(server) + 6000);
		Text accept = G.tr("msg.wheelislands.invite_click").setStyle(Style.EMPTY.withColor(Formatting.GREEN).withUnderline(true)
				.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/wi accept " + k.id)));
		t.sendMessage(G.tr("msg.wheelislands.invited", k.name, p.getName().getString()).append(Text.literal(" ")).append(accept), false);
		G.tell(p, "msg.wheelislands.invite_sent", t.getName().getString());
		return null;
	}

	public static List<Kingdom> invitesFor(WIState s, UUID player, long now) {
		List<Kingdom> out = new ArrayList<>();
		for (Kingdom k : s.kingdoms.values()) {
			Long exp = k.invites.get(player);
			if (exp != null && exp > now) out.add(k);
		}
		return out;
	}

	public static String acceptInvite(ServerPlayerEntity p, int kid) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		if (s.kingdomOf(p.getUuid()) != null) return "err.wheelislands.already_member";
		Kingdom k = s.kingdoms.get(kid);
		if (k == null) return "err.wheelislands.no_kingdom";
		Long exp = k.invites.get(p.getUuid());
		if (exp == null || exp < G.now(server)) return "err.wheelislands.invite_expired";
		if (s.playerKingdom.size() >= WIConfig.get().maxPlayers) return "err.wheelislands.max_players";
		k.invites.remove(p.getUuid());
		k.members.put(p.getUuid(), new Kingdom.Member(p.getUuid(), p.getName().getString(), Role.CITIZEN));
		s.playerKingdom.put(p.getUuid(), k.id);
		s.addLog(G.now(server), "member_joined", k.id, 0, p.getName().getString(), k.name);
		G.toKingdom(server, k, G.tr("msg.wheelislands.member_joined", p.getName().getString()));
		s.markDirty();
		return null;
	}

	public static String leave(ServerPlayerEntity p) {
		WIState s = G.state(p.getServer());
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		if (G.hasRole(s, p, role -> role == Role.KING)) {
			if (k.members.size() > 1) return "err.wheelislands.king_transfer_first";
			return disband(p);
		}
		k.members.remove(p.getUuid());
		s.playerKingdom.remove(p.getUuid());
		s.addLog(G.now(p.getServer()), "member_left", k.id, 0, p.getName().getString(), k.name);
		G.toKingdom(p.getServer(), k, G.tr("msg.wheelislands.member_left", p.getName().getString()));
		s.markDirty();
		return null;
	}

	public static String kick(ServerPlayerEntity p, UUID target) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!G.hasRole(s, p, role -> role.diplomacy())) return "err.wheelislands.no_rights";
		Kingdom.Member m = k.members.get(target);
		if (m == null || target.equals(p.getUuid())) return "err.wheelislands.bad_target";
		k.members.remove(target);
		s.playerKingdom.remove(target);
		s.addLog(G.now(server), "member_kicked", k.id, 0, m.name, k.name);
		G.toKingdom(server, k, G.tr("msg.wheelislands.member_kicked", m.name));
		ServerPlayerEntity tp = G.player(server, target);
		if (tp != null) G.chat(tp, "msg.wheelislands.you_were_kicked", k.name);
		s.markDirty();
		return null;
	}

	public static String setRole(ServerPlayerEntity p, UUID target, int roleIdx) {
		WIState s = G.state(p.getServer());
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!G.hasRole(s, p, role -> role.diplomacy())) return "err.wheelislands.no_rights";
		Kingdom.Member m = k.members.get(target);
		Role r = Role.of(roleIdx);
		if (m == null || r == Role.KING || m.role == Role.KING) return "err.wheelislands.bad_target";
		m.role = r;
		s.addLog(G.now(p.getServer()), "role_changed", k.id, 0, m.name, "$" + r.key());
		G.toKingdom(p.getServer(), k, G.tr("msg.wheelislands.role_changed", m.name, G.tr(r.key())));
		s.markDirty();
		return null;
	}

	public static String setBuild(ServerPlayerEntity p, UUID target, boolean v) {
		WIState s = G.state(p.getServer());
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!G.hasRole(s, p, role -> role.building())) return "err.wheelislands.no_rights";
		Kingdom.Member m = k.members.get(target);
		if (m == null) return "err.wheelislands.bad_target";
		m.canBuild = v;
		s.markDirty();
		return null;
	}

	public static String transfer(ServerPlayerEntity p, UUID target) {
		WIState s = G.state(p.getServer());
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		Kingdom.Member me = k.members.get(p.getUuid());
		Kingdom.Member m = k.members.get(target);
		if (me == null || me.role != Role.KING) return "err.wheelislands.no_rights";
		if (m == null || m == me) return "err.wheelislands.bad_target";
		me.role = Role.GENERAL;
		m.role = Role.KING;
		s.addLog(G.now(p.getServer()), "crown_transferred", k.id, 0, me.name, m.name);
		G.toKingdom(p.getServer(), k, G.tr("msg.wheelislands.crown_transferred", m.name));
		s.markDirty();
		return null;
	}

	public static String disband(ServerPlayerEntity p) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!G.hasRole(s, p, role -> role == Role.KING)) return "err.wheelislands.no_rights";
		ServerWorld w = server.getOverworld();
		for (Territory t : new ArrayList<>(s.territories.values())) {
			if (t.owner != k.id) continue;
			BlockPos cp = new BlockPos(TerritoryManager.controlX(t), TerritoryManager.topY(w, TerritoryManager.controlX(t), TerritoryManager.controlZ(t)) - 1, TerritoryManager.controlZ(t));
			for (int dy = -1; dy <= 1; dy++) {
				BlockPos q = cp.up(dy);
				if (w.getBlockState(q).isOf(ModBlocks.CONTROL_POINT)) w.setBlockState(q, Blocks.AIR.getDefaultState());
			}
			removeBuildingsIn(s, t);
			s.territories.remove(t.key());
		}
		ArmyManager.disbandKingdom(server, k.id);
		for (UUID u : k.members.keySet()) s.playerKingdom.remove(u);
		s.relations.keySet().removeIf(key -> (int) (key >> 32) == k.id || (int) (long) key == k.id);
		s.proposals.removeIf(pr -> pr.from == k.id || pr.to == k.id);
		s.routes.removeIf(r -> r.a == k.id || r.b == k.id);
		s.kingdoms.remove(k.id);
		s.addLog(G.now(server), "kingdom_disbanded", k.id, 0, k.name);
		G.toAll(server, G.tr("msg.wheelislands.kingdom_disbanded", k.name));
		s.markDirty();
		return null;
	}

	// ------------------------------------------------------------------------ territories

	private static double buildDiscount(WIState s) {
		return WheelManager.active(s, WheelEvent.GREAT_CONSTRUCTION) ? 0.5 : 1.0;
	}

	public static int[] claimCost(WIState s) {
		WIConfig c = WIConfig.get();
		int[] cost = new int[Resource.COUNT];
		double d = buildDiscount(s);
		cost[Resource.GOLD.ordinal()] = (int) Math.ceil(c.claimCostGold * d);
		cost[Resource.WOOD.ordinal()] = (int) Math.ceil(c.claimCostWood * d);
		cost[Resource.STONE.ordinal()] = (int) Math.ceil(c.claimCostStone * d);
		return cost;
	}

	public static String claim(ServerPlayerEntity p) {
		MinecraftServer server = p.getServer();
		WIConfig cfg = WIConfig.get();
		WIState s = G.state(server);
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		Kingdom.Member member = k.members.get(p.getUuid());
		if (member == null) return "err.wheelislands.no_rights";
		Role role = member.role;
		if (!(role.building() || role.economy())) return "err.wheelislands.no_rights";
		if (!cfg.enableTerritories) return "err.wheelislands.disabled";
		ServerWorld w = p.getServerWorld();
		if (w != server.getOverworld()) return "err.wheelislands.overworld";
		BlockPos bp = p.getBlockPos();
		int px = TerritoryManager.plotCoord(bp.getX()), pz = TerritoryManager.plotCoord(bp.getZ());
		Territory ex = s.territories.get(Territory.key(px, pz));
		if (ex != null) return ex.owner == k.id ? "err.wheelislands.already_yours" : "err.wheelislands.plot_taken";
		IslandLayout L = G.layout(server);
		if (TerritoryManager.reserved(L, px, pz)) return "err.wheelislands.reserved";
		if (!TerritoryManager.isLand(L, px, pz)) return "err.wheelislands.ocean";
		int owned = TerritoryManager.count(s, k.id);
		if (owned >= cfg.kingdomMaxTerritories) return "err.wheelislands.max_territories";
		if (owned > 0 && !TerritoryManager.adjacentOwned(s, px, pz, k.id, false)) return "err.wheelislands.not_adjacent";
		int[] cost = claimCost(s);
		if (!k.canAfford(cost, 1.0)) return "err.wheelislands.no_resources";
		k.pay(cost, 1.0);
		Territory t = TerritoryManager.create(server, w, s, k, px, pz, owned == 0 && !k.hasCapital);
		s.addLog(G.now(server), "territory_claimed", k.id, 0, k.name, TerritoryManager.terrName(t));
		G.toKingdom(server, k, G.tr("msg.wheelislands.territory_claimed", TerritoryManager.terrName(t), p.getName().getString()));
		s.markDirty();
		return null;
	}

	public static String unclaim(ServerPlayerEntity p, int tid) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!G.hasRole(s, p, role -> role.diplomacy())) return "err.wheelislands.no_rights";
		Territory t = byId(s, tid);
		if (t == null || t.owner != k.id) return "err.wheelislands.bad_target";
		if (t.capital) return "err.wheelislands.is_capital";
		ServerWorld w = server.getOverworld();
		int x = TerritoryManager.controlX(t), z = TerritoryManager.controlZ(t);
		BlockPos cp = new BlockPos(x, TerritoryManager.topY(w, x, z) - 1, z);
		for (int dy = -1; dy <= 1; dy++) if (w.getBlockState(cp.up(dy)).isOf(ModBlocks.CONTROL_POINT)) w.setBlockState(cp.up(dy), Blocks.AIR.getDefaultState());
		removeBuildingsIn(s, t);
		s.territories.remove(t.key());
		s.markDirty();
		return null;
	}

	/** Drops all registered buildings of a territory so they do not leak or resurrect for a future owner. */
	private static void removeBuildingsIn(WIState s, Territory t) {
		s.buildings.keySet().removeIf(key -> {
			BlockPos pos = BlockPos.fromLong(key);
			return TerritoryManager.at(s, pos.getX(), pos.getZ()) == t;
		});
	}

	public static Territory byId(WIState s, int id) {
		for (Territory t : s.territories.values()) if (t.id == id) return t;
		return null;
	}

	public static String upgrade(ServerPlayerEntity p, int tid) {
		WIState s = G.state(p.getServer());
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!G.hasRole(s, p, role -> role.economy())) return "err.wheelislands.no_rights";
		Territory t = byId(s, tid);
		if (t == null || t.owner != k.id) return "err.wheelislands.bad_target";
		if (t.level >= 5) return "err.wheelislands.max_level";
		int[] cost = upgradeCost(s, t);
		if (!k.canAfford(cost, 1.0)) return "err.wheelislands.no_resources";
		k.pay(cost, 1.0);
		t.level++;
		s.addLog(G.now(p.getServer()), "territory_upgraded", k.id, 0, TerritoryManager.terrName(t), String.valueOf(t.level));
		s.markDirty();
		return null;
	}

	public static int[] upgradeCost(WIState s, Territory t) {
		double d = buildDiscount(s);
		int[] c = new int[Resource.COUNT];
		c[Resource.GOLD.ordinal()] = (int) Math.ceil(12 * t.level * d);
		c[Resource.WOOD.ordinal()] = (int) Math.ceil(40 * t.level * d);
		c[Resource.STONE.ordinal()] = (int) Math.ceil(50 * t.level * d);
		c[Resource.IRON.ordinal()] = (int) Math.ceil(8 * t.level * d);
		return c;
	}

	public static String renameTerritory(ServerPlayerEntity p, int tid, String name) {
		WIState s = G.state(p.getServer());
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!G.hasRole(s, p, role -> role.building())) return "err.wheelislands.no_rights";
		Territory t = byId(s, tid);
		if (t == null || t.owner != k.id) return "err.wheelislands.bad_target";
		t.name = clean(name, 24);
		if (t.capital && !t.name.isEmpty()) k.capitalName = t.name;
		s.markDirty();
		return null;
	}

	// ------------------------------------------------------------------------ trade routes

	public static BlockPos portOf(WIState s, int kid) {
		for (var e : s.buildings.entrySet()) {
			if (e.getValue() != BuildingType.PORT.ordinal()) continue;
			BlockPos pos = BlockPos.fromLong(e.getKey());
			if (TerritoryManager.ownerAt(s, pos) == kid) return pos;
		}
		return null;
	}

	public static String createRoute(ServerPlayerEntity p, int target) {
		WIState s = G.state(p.getServer());
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!G.hasRole(s, p, role -> role.economy())) return "err.wheelislands.no_rights";
		if (target != k.id) {
			if (!s.kingdoms.containsKey(target)) return "err.wheelislands.bad_target";
			Rel r = s.relation(k.id, target);
			if (r != Rel.TRADE && r != Rel.ALLIANCE) return "err.wheelislands.need_trade_pact";
		}
		int mineCount = 0;
		for (WIState.Route r : s.routes) if (r.a == k.id) mineCount++;
		if (mineCount >= 6) return "err.wheelislands.too_many_routes";
		BlockPos a = portOf(s, k.id), b = target == k.id ? null : portOf(s, target);
		if (target == k.id) {
			// need two distinct own ports
			for (var e : s.buildings.entrySet()) {
				if (e.getValue() != BuildingType.PORT.ordinal()) continue;
				BlockPos pos = BlockPos.fromLong(e.getKey());
				if (TerritoryManager.ownerAt(s, pos) == k.id && !pos.equals(a)) {
					b = pos;
					break;
				}
			}
		}
		if (a == null || b == null) return "err.wheelislands.no_port";
		WIState.Route r = new WIState.Route();
		r.id = s.nextRouteId++;
		r.a = k.id;
		r.b = target;
		r.posA = a.asLong();
		r.posB = b.asLong();
		s.routes.add(r);
		s.addLog(G.now(p.getServer()), "route_created", k.id, target, k.name, G.arg(s.kingdoms.get(target)));
		s.markDirty();
		return null;
	}

	public static String deleteRoute(ServerPlayerEntity p, int id) {
		WIState s = G.state(p.getServer());
		Kingdom k = mine(p);
		if (k == null) return "err.wheelislands.no_kingdom";
		if (!G.hasRole(s, p, role -> role.economy())) return "err.wheelislands.no_rights";
		boolean removed = s.routes.removeIf(r -> r.id == id && (r.a == k.id || r.b == k.id));
		if (removed) s.markDirty();
		return removed ? null : "err.wheelislands.bad_target";
	}

	public static void giveItem(ServerPlayerEntity p, net.minecraft.item.Item item, int amount) {
		int left = amount;
		while (left > 0) {
			int n = Math.min(left, item.getMaxCount());
			p.giveItemStack(new ItemStack(item, n));
			left -= n;
		}
	}

	public static NbtList names(List<String> l) {
		NbtList out = new NbtList();
		for (String x : l) out.add(NbtString.of(x));
		return out;
	}

}
