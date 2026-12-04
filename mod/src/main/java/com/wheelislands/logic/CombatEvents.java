package com.wheelislands.logic;

import com.wheelislands.config.WIConfig;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Rel;
import com.wheelislands.data.WIState;
import com.wheelislands.entity.SoldierEntity;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/** Friendly-fire / PvP rules and the military rank system. */
public final class CombatEvents {
	public static final int[] RANK_POINTS = {0, 50, 150, 350, 700, 1400, 3000};

	private CombatEvents() {
	}

	public static int rankOf(int points) {
		int r = 0;
		for (int i = 0; i < RANK_POINTS.length; i++) if (points >= RANK_POINTS[i]) r = i;
		return r;
	}

	public static void register() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (entity.getWorld().isClient) return true;
			MinecraftServer server = entity.getServer();
			if (server == null) return true;
			Entity att = source.getAttacker();
			if (att == null) return true;
			WIState s = G.state(server);
			int ka = kingdomOf(s, att), kv = kingdomOf(s, entity);
			boolean attPlayer = att instanceof ServerPlayerEntity;
			boolean vicPlayer = entity instanceof ServerPlayerEntity;
			if (ka != 0 && kv != 0) {
				if (ka == kv) return false;
				Rel r = s.relation(ka, kv);
				if (r == Rel.WAR) return true;
				return !WIConfig.get().pvpOnlyAtWar && r == Rel.NEUTRAL;
			}
			if (attPlayer && vicPlayer && WIConfig.get().pvpOnlyAtWar && WIConfig.get().enableKingdoms) return false;
			// Soldiers may hurt players of kingdoms they are at war with, but never neutral players without a kingdom.
			if (att instanceof SoldierEntity && vicPlayer) return ka != 0 && s.atWar(ka, kv);
			return true;
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			MinecraftServer server = entity.getServer();
			if (server == null || !(source.getAttacker() instanceof ServerPlayerEntity killer)) return;
			WIState s = G.state(server);
			Kingdom k = s.kingdomOf(killer.getUuid());
			if (k == null) return;
			int kv = kingdomOf(s, entity);
			if (kv == 0 || !s.atWar(k.id, kv)) return;
			int pts = entity instanceof ServerPlayerEntity ? 25 : entity instanceof SoldierEntity su ? 4 + su.getUnitType().ordinal() : 0;
			if (pts > 0) addPoints(server, k, k.members.get(killer.getUuid()), pts);
		});
	}

	public static int kingdomOf(WIState s, Entity e) {
		if (e instanceof ServerPlayerEntity p) return s.kingdomId(p.getUuid());
		if (e instanceof SoldierEntity u) return u.getKingdomId();
		return 0;
	}

	public static void addPoints(MinecraftServer server, Kingdom k, Kingdom.Member m, int pts) {
		if (m == null) return;
		int old = rankOf(m.points);
		m.points += pts;
		int now = rankOf(m.points);
		G.state(server).markDirty();
		ServerPlayerEntity p = G.player(server, m.uuid);
		if (p != null) G.tell(p, "msg.wheelislands.points", pts, m.points);
		if (now > old) {
			G.toKingdom(server, k, G.tr("msg.wheelislands.rank_up", m.name, G.tr("rank.wheelislands." + now)));
			if (p != null) {
				KingdomManager.giveItem(p, Items.EMERALD, now * 3);
				p.giveItemStack(new ItemStack(Items.GOLDEN_APPLE, Math.min(4, now)));
			}
		}
	}
}
