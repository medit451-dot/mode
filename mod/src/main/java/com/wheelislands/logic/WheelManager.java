package com.wheelislands.logic;

import com.wheelislands.block.WheelCoreBlockEntity;
import com.wheelislands.block.WheelLampBlock;
import com.wheelislands.config.WIConfig;
import com.wheelislands.data.Kingdom;
import com.wheelislands.data.Resource;
import com.wheelislands.data.Role;
import com.wheelislands.data.UnitType;
import com.wheelislands.data.WIState;
import com.wheelislands.data.WheelEvent;
import com.wheelislands.entity.SoldierEntity;
import com.wheelislands.registry.ModSounds;
import com.wheelislands.world.IslandLayout;
import com.wheelislands.world.Structures;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;

/**
 * The Wheel of World Events. The server alone decides the result; clients only animate it.
 * State (spin, active events, history) is stored in {@link WIState} and survives restarts.
 */
public final class WheelManager {
	private WheelManager() {
	}

	public static boolean active(WIState s, WheelEvent e) {
		for (WIState.ActiveEvent a : s.wheel.active) if (a.event == e.ordinal()) return true;
		return false;
	}

	public static BlockPos hub(IslandLayout L) {
		return new BlockPos(L.wheelX(), IslandLayout.WHEEL_HUB_Y, L.wheelZ());
	}

	public static boolean eligible(WIState s, WheelEvent e) {
		if (active(s, e)) return false;
		switch (e) {
			case GREAT_TRADE:
			case ECONOMIC_CRISIS:
				return s.kingdoms.size() >= 2;
			case RECOVERY:
				for (WIState.RelRec r : s.relations.values()) if (r.rel == com.wheelislands.data.Rel.WAR) return true;
				return s.territories.values().stream().anyMatch(t -> t.capture > 0);
			case GOLDEN_AGE:
				for (Kingdom k : s.kingdoms.values()) if (TerritoryManager.count(s, k.id) >= 3) return true;
				return false;
			case SPECIAL:
				return s.wheel.spins >= 2;
			default:
				return true;
		}
	}

	public static void tryActivate(ServerPlayerEntity p) {
		MinecraftServer server = p.getServer();
		WIConfig cfg = WIConfig.get();
		WIState s = G.state(server);
		WIState.WheelData w = s.wheel;
		if (!cfg.enableWheel) {
			G.tell(p, "err.wheelislands.disabled");
			return;
		}
		IslandLayout L = G.layout(server);
		if (L == null) {
			G.tell(p, "err.wheelislands.no_wheel");
			return;
		}
		Kingdom k = s.kingdomOf(p.getUuid());
		if (k == null) {
			G.tell(p, "err.wheelislands.no_kingdom");
			return;
		}
		Kingdom.Member member = k.members.get(p.getUuid());
		if (member == null) {
			G.tell(p, "err.wheelislands.no_rights");
			return;
		}
		Role role = member.role;
		if (cfg.wheelKingOrGeneralOnly && !(role == Role.KING || role == Role.GENERAL)) {
			G.tell(p, "err.wheelislands.wheel_rights");
			return;
		}
		BlockPos hub = hub(L);
		double hd = Math.hypot(p.getX() - (hub.getX() + 0.5), p.getZ() - (hub.getZ() + 0.5));
		if (p.getWorld() != server.getOverworld() || hd > cfg.wheelUseRange + 4 || Math.abs(p.getY() - IslandLayout.PLAZA_Y) > 40) {
			G.tell(p, "err.wheelislands.wheel_far");
			return;
		}
		long now = G.now(server);
		if (w.spinning) {
			G.tell(p, "err.wheelislands.wheel_busy");
			return;
		}
		if (now < w.cooldownEnd) {
			G.tell(p, "err.wheelislands.wheel_cooldown", (w.cooldownEnd - now) / 20);
			return;
		}
		int cost = cfg.wheelCostGold;
		if (k.res[Resource.GOLD.ordinal()] < cost) {
			G.tell(p, "err.wheelislands.no_resources");
			return;
		}
		// the server selects the result (weighted among the events whose conditions hold)
		List<WheelEvent> pool = new ArrayList<>();
		int total = 0;
		for (WheelEvent e : WheelEvent.values()) {
			if (eligible(s, e)) {
				pool.add(e);
				total += e.weight;
			}
		}
		if (pool.isEmpty()) {
			G.tell(p, "err.wheelislands.wheel_cooldown", 0);
			return;
		}
		Random rng = server.getOverworld().getRandom();
		int roll = rng.nextInt(total);
		WheelEvent chosen = pool.get(0);
		for (WheelEvent e : pool) {
			roll -= e.weight;
			if (roll < 0) {
				chosen = e;
				break;
			}
		}
		k.res[Resource.GOLD.ordinal()] -= cost;
		int idx = chosen.ordinal();
		double startAngle = w.angle;
		double target = 90.0 - (idx + 0.5) * 22.5 + (rng.nextDouble() - 0.5) * 14.0;
		double delta = ((target - startAngle) % 360.0 + 360.0) % 360.0;
		double totalAngle = 360.0 * (4 + rng.nextInt(3)) + delta;
		w.spinning = true;
		w.result = idx;
		w.spinStart = now;
		w.spinEnd = now + cfg.wheelSpinSeconds * 20L;
		w.cooldownEnd = w.spinEnd + cfg.wheelCooldownMinutes * 1200L;
		w.startAngle = startAngle;
		w.total = totalAngle;
		w.angle = ((startAngle + totalAngle) % 360.0 + 360.0) % 360.0;
		w.by = k.id;
		ServerWorld ow = server.getOverworld();
		// The hub chunk is normally loaded (the player must be in range to start the Wheel); never force-load it.
		if (ow.getChunkManager().isChunkLoaded(hub.getX() >> 4, hub.getZ() >> 4)
				&& ow.getBlockEntity(hub) instanceof WheelCoreBlockEntity wc) {
			wc.start(w.spinStart, w.spinEnd, (float) startAngle, (float) totalAngle, idx);
		}
		s.addLog(now, "wheel_started", k.id, 0, k.name, p.getName().getString());
		G.toAll(server, G.tr("msg.wheelislands.wheel_started", p.getName().getString(), k.name));
		ow.playSound(null, hub, ModSounds.WHEEL_SPIN, SoundCategory.BLOCKS, 4.0f, 1.0f);
		s.markDirty();
	}

	/** Every server tick. */
	public static void tick(MinecraftServer server) {
		WIState s = G.state(server);
		WIState.WheelData w = s.wheel;
		if (w.spinning) {
			long now = G.now(server);
			if (now % 14 == 0) {
				IslandLayout L = G.layout(server);
				if (L != null) server.getOverworld().playSound(null, hub(L), ModSounds.MECHANISM, SoundCategory.BLOCKS, 3.0f, 0.8f);
			}
			if (now >= w.spinEnd) finish(server, s);
		}
		if (server.getTicks() % 20 == 0 && !w.active.isEmpty()) secondTick(server, s);
	}

	private static SoundEvent soundFor(WheelEvent e) {
		return switch (e.sound) {
			case "bad" -> ModSounds.EVENT_BAD;
			case "sea" -> ModSounds.EVENT_SEA;
			case "special" -> ModSounds.EVENT_SPECIAL;
			default -> ModSounds.EVENT_GOOD;
		};
	}

	private static void finish(MinecraftServer server, WIState s) {
		WIState.WheelData w = s.wheel;
		long now = G.now(server);
		w.spinning = false;
		WheelEvent ev = WheelEvent.of(w.result);
		long dur = Math.max(100, Math.round(ev.baseSeconds * WIConfig.get().eventDurationMultiplier * 20.0));
		w.active.removeIf(a -> a.event == ev.ordinal());
		WIState.ActiveEvent a = new WIState.ActiveEvent();
		a.event = ev.ordinal();
		a.end = now + dur;
		a.by = w.by;
		w.active.add(a);
		WIState.HistoryEntry h = new WIState.HistoryEntry();
		h.event = ev.ordinal();
		h.tick = now;
		h.by = w.by;
		w.history.add(0, h);
		while (w.history.size() > 10) w.history.remove(w.history.size() - 1);
		w.spins++;
		Kingdom by = s.kingdoms.get(w.by);
		s.addLog(now, "wheel_event", w.by, 0, "$" + ev.key(), G.arg(by));
		IslandLayout L = G.layout(server);
		ServerWorld ow = server.getOverworld();
		if (L != null) {
			setLamps(ow, L, w.result);
			BlockPos hub = hub(L);
			ow.playSound(null, hub, ModSounds.WHEEL_STOP, SoundCategory.BLOCKS, 4.0f, 1.0f);
			burst(ow, hub, ev);
		}
		DiplomacyManager.titleAll(server, G.tr(ev.key()).styled(st -> st.withColor(ev.color)), G.tr(ev.key() + ".desc"));
		G.toAll(server, G.tr("msg.wheelislands.event_started", G.tr(ev.key()), G.tr(ev.key() + ".desc")));
		G.playAll(server, soundFor(ev), 1.0f, 1.0f);
		startEffects(server, s, ev, dur, L);
		s.markDirty();
	}

	private static void burst(ServerWorld w, BlockPos hub, WheelEvent ev) {
		ParticleEffect p = switch (ev.sound) {
			case "bad" -> ParticleTypes.LARGE_SMOKE;
			case "sea" -> ParticleTypes.NAUTILUS;
			case "special" -> ParticleTypes.TOTEM_OF_UNDYING;
			default -> ParticleTypes.FIREWORK;
		};
		w.spawnParticles(p, hub.getX() + 0.5, hub.getY() + 0.5, hub.getZ() + 0.5, 160, 6, 6, 6, 0.15);
	}

	private static void setLamps(ServerWorld w, IslandLayout L, int idx) {
		for (int i = 0; i < 16; i++) {
			int[] o = L.lampOffset(i);
			BlockPos lp = new BlockPos(L.wheelX() + o[0], IslandLayout.PLAZA_Y, L.wheelZ() + o[1]);
			// Visual only: never force chunk generation just to switch lamps.
			if (!w.getChunkManager().isChunkLoaded(lp.getX() >> 4, lp.getZ() >> 4)) continue;
			BlockState st = w.getBlockState(lp);
			if (st.getBlock() instanceof WheelLampBlock) w.setBlockState(lp, st.with(WheelLampBlock.LIT, i == idx), 3);
		}
	}

	private static void startEffects(MinecraftServer server, WIState s, WheelEvent ev, long dur, IslandLayout L) {
		ServerWorld w = server.getOverworld();
		switch (ev) {
			case STRONG_STORM -> w.setWeather(0, (int) dur, true, true);
			case DROUGHT -> w.setWeather((int) dur, 0, false, false);
			case SEA_EVENT -> seaEvent(server, s, L);
			case SPECIAL -> {
				for (Kingdom k : s.kingdoms.values()) {
					k.garrison[UnitType.SWORDSMAN.ordinal()] += 5;
					k.garrison[UnitType.ARCHER.ordinal()] += 3;
					for (int i = 0; i < Resource.COUNT; i++) k.res[i] += 50;
				}
				if (L != null) {
					BlockPos hub = hub(L);
					for (int i = 0; i < 4; i++) {
						LightningEntity l = EntityType.LIGHTNING_BOLT.create(w);
						if (l != null) {
							l.setCosmetic(true);
							l.refreshPositionAfterTeleport(hub.getX() + (i % 2 == 0 ? 8 : -8), IslandLayout.PLAZA_Y + 1, hub.getZ() + (i < 2 ? 8 : -8));
							w.spawnEntity(l);
						}
					}
				}
			}
			default -> {
			}
		}
	}

	private static void seaEvent(MinecraftServer server, WIState s, IslandLayout L) {
		if (L == null) return;
		ServerWorld w = server.getOverworld();
		Random rng = w.getRandom();
		int placed = 0;
		for (int tries = 0; tries < 60 && placed < 4; tries++) {
			IslandLayout.Island is = L.islands[1 + rng.nextInt(6)];
			double a = rng.nextDouble() * Math.PI * 2;
			double r = is.radius() * 1.2 + 30 + rng.nextInt(80);
			int x = (int) (is.cx() + Math.cos(a) * r), z = (int) (is.cz() + Math.sin(a) * r);
			IslandLayout.Col c = L.sample(x, z);
			if (c.land() || c.height() > IslandLayout.SEA - 3) continue;
			BlockPos pos = new BlockPos(x, IslandLayout.SEA, z);
			// Spawning the loot barrel must not stall the tick loop with synchronous chunk generation.
			if (!w.getChunkManager().isChunkLoaded(x >> 4, z >> 4)) continue;
			w.setBlockState(pos, Blocks.BARREL.getDefaultState());
			if (w.getBlockEntity(pos) instanceof LootableContainerBlockEntity) {
				LootableContainerBlockEntity.setLootTable(w, rng, pos, Structures.TREASURE);
			}
			G.toAll(server, G.tr("msg.wheelislands.sea_cargo", x, z));
			placed++;
		}
	}

	private static void secondTick(MinecraftServer server, WIState s) {
		long now = G.now(server);
		ServerWorld w = server.getOverworld();
		boolean changed = false;
		for (WIState.ActiveEvent a : new ArrayList<>(s.wheel.active)) {
			WheelEvent ev = WheelEvent.of(a.event);
			if (now >= a.end) {
				s.wheel.active.remove(a);
				s.addLog(now, "event_ended", a.by, 0, "$" + ev.key());
				G.toAll(server, G.tr("msg.wheelislands.event_ended", G.tr(ev.key())));
				changed = true;
				continue;
			}
		}
		int t = server.getTicks();
		if (t % 100 == 0) {
			for (WIState.ActiveEvent a : s.wheel.active) {
				WheelEvent ev = WheelEvent.of(a.event);
				for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
					switch (ev) {
						case FESTIVAL -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 220, 0, true, false));
						case RECOVERY -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 220, 1, true, false));
						case GREAT_CONSTRUCTION -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.HASTE, 220, 0, true, false));
						case EXPLORATION -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 220, 0, true, false));
						case UNUSUAL_WEATHER -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 220, 0, true, false));
						case GOLDEN_AGE -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.LUCK, 220, 0, true, false));
						case SEA_EXPEDITION -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.DOLPHINS_GRACE, 220, 0, true, false));
						case IRON_AGE -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 220, 0, true, false));
						default -> {
						}
					}
				}
				if (ev == WheelEvent.RECOVERY) {
					for (SoldierEntity u : ArmyManager.LIVE) u.heal(2.0f);
				}
				if (ev == WheelEvent.FESTIVAL) {
					IslandLayout L = G.layout(server);
					if (L != null) {
						BlockPos hub = hub(L);
						w.spawnParticles(ParticleTypes.FIREWORK, hub.getX() + 0.5, IslandLayout.PLAZA_Y + 4, hub.getZ() + 0.5, 60, 10, 4, 10, 0.2);
					}
				}
			}
		}
		if (t % 1200 == 0 && active(s, WheelEvent.UNUSUAL_WEATHER)) {
			if (w.isRaining()) w.setWeather(1200, 0, false, false);
			else w.setWeather(0, 1200, true, w.getRandom().nextBoolean());
		}
		if (changed) s.markDirty();
	}

	public static String eventName(int idx) {
		return WheelEvent.of(idx).key();
	}

	public static Text unused() {
		return Text.empty();
	}
}
