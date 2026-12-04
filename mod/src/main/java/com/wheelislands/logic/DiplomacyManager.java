package com.wheelislands.logic;

import com.wheelislands.config.WIConfig;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Rel;
import com.wheelislands.data.Territory;
import com.wheelislands.data.WIState;
import com.wheelislands.registry.ModSounds;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Map;

/** Alliances, trade pacts, non-aggression, war and peace. Every action ends up in the event log. */
public final class DiplomacyManager {
	public static final int ALLIANCE = 0, TRADE = 1, NON_AGGRESSION = 2, PEACE = 3;
	public static final String[] TYPE_KEYS = {"alliance", "trade", "non_aggression", "peace"};

	private DiplomacyManager() {
	}

	public static void titleAll(MinecraftServer server, Text title, Text sub) {
		for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
			p.networkHandler.sendPacket(new TitleFadeS2CPacket(10, 70, 20));
			p.networkHandler.sendPacket(new SubtitleS2CPacket(sub));
			p.networkHandler.sendPacket(new TitleS2CPacket(title));
		}
	}

	private static Kingdom king(ServerPlayerEntity p, WIState s) {
		Kingdom k = s.kingdomOf(p.getUuid());
		if (k == null) return null;
		Kingdom.Member m = k.members.get(p.getUuid());
		return m != null && m.role.diplomacy() ? k : null;
	}

	public static String propose(ServerPlayerEntity p, int target, int type) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		Kingdom a = s.kingdomOf(p.getUuid());
		if (a == null) return "err.wheelislands.no_kingdom";
		if (king(p, s) == null) return "err.wheelislands.no_rights";
		Kingdom b = s.kingdoms.get(target);
		if (b == null || b == a) return "err.wheelislands.bad_target";
		Rel rel = s.relation(a.id, b.id);
		boolean ok = switch (type) {
			case ALLIANCE -> rel == Rel.NEUTRAL || rel == Rel.TRADE || rel == Rel.NON_AGGRESSION;
			case TRADE -> rel == Rel.NEUTRAL || rel == Rel.NON_AGGRESSION;
			case NON_AGGRESSION -> rel == Rel.NEUTRAL || rel == Rel.TRADE;
			case PEACE -> rel == Rel.WAR;
			default -> false;
		};
		if (!ok) return "err.wheelislands.bad_relation";
		long now0 = G.now(server);
		s.proposals.removeIf(pr -> pr.expires < now0);
		for (WIState.Proposal pr : s.proposals) if (pr.from == a.id && pr.to == b.id && pr.type == type) return "err.wheelislands.already_proposed";
		WIState.Proposal pr = new WIState.Proposal();
		pr.id = s.nextProposalId++;
		pr.from = a.id;
		pr.to = b.id;
		pr.type = type;
		pr.expires = G.now(server) + 12000;
		s.proposals.add(pr);
		s.addLog(G.now(server), "proposal", a.id, b.id, a.name, b.name, "$treaty.wheelislands." + TYPE_KEYS[type]);
		G.toKingdom(server, b, G.tr("msg.wheelislands.proposal_received", a.name, G.tr("treaty.wheelislands." + TYPE_KEYS[type])));
		s.markDirty();
		return null;
	}

	public static String respond(ServerPlayerEntity p, int proposalId, boolean accept) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		Kingdom me = king(p, s);
		if (me == null) return "err.wheelislands.no_rights";
		WIState.Proposal pr = null;
		for (WIState.Proposal x : s.proposals) if (x.id == proposalId && x.to == me.id) pr = x;
		if (pr == null) return "err.wheelislands.bad_target";
		if (pr.expires < G.now(server)) {
			s.proposals.remove(pr);
			s.markDirty();
			return "err.wheelislands.proposal_expired";
		}
		s.proposals.remove(pr);
		Kingdom a = s.kingdoms.get(pr.from);
		s.markDirty();
		if (a == null) return null;
		long now = G.now(server);
		if (!accept) {
			s.addLog(now, "proposal_rejected", me.id, a.id, me.name, a.name);
			G.toKingdom(server, a, G.tr("msg.wheelislands.proposal_rejected", me.name));
			return null;
		}
		switch (pr.type) {
			case ALLIANCE -> s.setRelation(a.id, me.id, Rel.ALLIANCE, now, 0);
			case TRADE -> s.setRelation(a.id, me.id, Rel.TRADE, now, 0);
			case NON_AGGRESSION -> s.setRelation(a.id, me.id, Rel.NON_AGGRESSION, now, now + 36000);
			case PEACE -> s.setRelation(a.id, me.id, Rel.NON_AGGRESSION, now, now + 6000);
			default -> {
			}
		}
		s.addLog(now, "treaty_signed", a.id, me.id, a.name, me.name, "$treaty.wheelislands." + TYPE_KEYS[pr.type]);
		Text msg = G.tr("msg.wheelislands.treaty_signed", a.name, me.name, G.tr("treaty.wheelislands." + TYPE_KEYS[pr.type]));
		G.toKingdom(server, a, msg);
		G.toKingdom(server, me, msg);
		G.playKingdom(server, a, ModSounds.EVENT_GOOD, 0.8f, 1.0f);
		G.playKingdom(server, me, ModSounds.EVENT_GOOD, 0.8f, 1.0f);
		return null;
	}

	public static String declareWar(ServerPlayerEntity p, int target) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		Kingdom a = s.kingdomOf(p.getUuid());
		if (a == null) return "err.wheelislands.no_kingdom";
		if (king(p, s) == null) return "err.wheelislands.no_rights";
		if (!WIConfig.get().enableWar) return "err.wheelislands.disabled";
		Kingdom b = s.kingdoms.get(target);
		if (b == null || b == a) return "err.wheelislands.bad_target";
		Rel rel = s.relation(a.id, b.id);
		if (rel == Rel.WAR) return "err.wheelislands.bad_relation";
		if (rel == Rel.ALLIANCE || rel == Rel.NON_AGGRESSION) return "err.wheelislands.break_first";
		long now = G.now(server);
		s.setRelation(a.id, b.id, Rel.WAR, now, 0);
		s.proposals.removeIf(pr -> (pr.from == a.id && pr.to == b.id) || (pr.from == b.id && pr.to == a.id));
		s.addLog(now, "war_declared", a.id, b.id, a.name, b.name);
		G.toAll(server, G.tr("msg.wheelislands.war_declared", a.name, b.name));
		titleAll(server, G.tr("title.wheelislands.war"), G.tr("title.wheelislands.war_sub", a.name, b.name));
		G.playAll(server, ModSounds.WAR_DECLARE, 1.0f, 1.0f);
		s.markDirty();
		return null;
	}

	public static String breakRel(ServerPlayerEntity p, int target) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		Kingdom a = s.kingdomOf(p.getUuid());
		if (a == null) return "err.wheelislands.no_kingdom";
		if (king(p, s) == null) return "err.wheelislands.no_rights";
		Kingdom b = s.kingdoms.get(target);
		if (b == null) return "err.wheelislands.bad_target";
		Rel rel = s.relation(a.id, b.id);
		if (rel == Rel.NEUTRAL || rel == Rel.WAR) return "err.wheelislands.bad_relation";
		long now = G.now(server);
		s.setRelation(a.id, b.id, Rel.NEUTRAL, now, 0);
		s.addLog(now, "relations_broken", a.id, b.id, a.name, b.name, "$" + rel.key());
		Text msg = G.tr("msg.wheelislands.relations_broken", a.name, b.name);
		G.toKingdom(server, a, msg);
		G.toKingdom(server, b, msg);
		return null;
	}

	public static String gift(ServerPlayerEntity p, int tid, int target) {
		MinecraftServer server = p.getServer();
		WIState s = G.state(server);
		Kingdom a = s.kingdomOf(p.getUuid());
		if (a == null) return "err.wheelislands.no_kingdom";
		if (king(p, s) == null) return "err.wheelislands.no_rights";
		Territory t = KingdomManager.byId(s, tid);
		Kingdom b = s.kingdoms.get(target);
		if (t == null || t.owner != a.id || b == null || b == a) return "err.wheelislands.bad_target";
		if (t.capital) return "err.wheelislands.is_capital";
		if (s.relation(a.id, b.id) == Rel.WAR) return "err.wheelislands.bad_relation";
		t.owner = b.id;
		t.capture = 0;
		t.captor = 0;
		s.addLog(G.now(server), "territory_gifted", a.id, b.id, a.name, b.name, TerritoryManager.terrName(t));
		Text msg = G.tr("msg.wheelislands.territory_gifted", a.name, b.name, TerritoryManager.terrName(t));
		G.toKingdom(server, a, msg);
		G.toKingdom(server, b, msg);
		s.markDirty();
		return null;
	}

	/** Expire proposals and timed treaties. */
	public static void tick(MinecraftServer server) {
		WIState s = G.state(server);
		long now = G.now(server);
		boolean dirty = s.proposals.removeIf(p -> p.expires < now);
		for (Iterator<Map.Entry<Long, WIState.RelRec>> it = new ArrayList<>(s.relations.entrySet()).iterator(); it.hasNext(); ) {
			Map.Entry<Long, WIState.RelRec> e = it.next();
			WIState.RelRec r = e.getValue();
			if (r.expires > 0 && r.expires < now) {
				s.relations.remove(e.getKey());
				int lo = (int) (e.getKey() >> 32), hi = (int) (long) e.getKey();
				s.addLog(now, "treaty_expired", lo, hi, G.arg(s.kingdoms.get(lo)), G.arg(s.kingdoms.get(hi)), "$" + r.rel.key());
				dirty = true;
			}
		}
		if (dirty) s.markDirty();
	}
}
