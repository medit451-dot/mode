package com.wheelislands.logic;

import com.wheelislands.data.Kingdom;
import com.wheelislands.data.WIState;
import com.wheelislands.world.IslandLayout;
import com.wheelislands.world.WheelChunkGenerator;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.world.gen.chunk.ChunkGenerator;

import java.util.UUID;

/** Small shared helpers used by all managers. */
public final class G {
	private G() {
	}

	public static WIState state(MinecraftServer s) {
		return WIState.get(s);
	}

	public static long now(MinecraftServer s) {
		return s.getOverworld().getTime();
	}

	/** Archipelago layout of the running world, or null if this is not a Wheel Islands world. */
	public static IslandLayout layout(MinecraftServer s) {
		ChunkGenerator g = s.getOverworld().getChunkManager().getChunkGenerator();
		return g instanceof WheelChunkGenerator w ? w.layout() : null;
	}

	public static MutableText tr(String key, Object... args) {
		return Text.translatable(key, args);
	}

	/** Action-bar feedback for one player. */
	public static void tell(ServerPlayerEntity p, String key, Object... args) {
		p.sendMessage(tr(key, args), true);
	}

	public static void chat(ServerPlayerEntity p, String key, Object... args) {
		p.sendMessage(tr(key, args), false);
	}

	public static ServerPlayerEntity player(MinecraftServer s, UUID id) {
		return s.getPlayerManager().getPlayer(id);
	}

	public static void toKingdom(MinecraftServer s, Kingdom k, Text t) {
		if (k == null) return;
		for (UUID u : k.members.keySet()) {
			ServerPlayerEntity p = player(s, u);
			if (p != null) p.sendMessage(t, false);
		}
	}

	public static void toAll(MinecraftServer s, Text t) {
		s.getPlayerManager().broadcast(t, false);
	}

	public static void playTo(ServerPlayerEntity p, SoundEvent ev, float vol, float pitch) {
		if (ev == null) return;
		p.networkHandler.sendPacket(new PlaySoundS2CPacket(Registries.SOUND_EVENT.getEntry(ev), SoundCategory.MASTER,
				p.getX(), p.getY(), p.getZ(), vol, pitch, p.getRandom().nextLong()));
	}

	public static void playAll(MinecraftServer s, SoundEvent ev, float vol, float pitch) {
		for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) playTo(p, ev, vol, pitch);
	}

	public static void playKingdom(MinecraftServer s, Kingdom k, SoundEvent ev, float vol, float pitch) {
		if (k == null) return;
		for (UUID u : k.members.keySet()) {
			ServerPlayerEntity p = player(s, u);
			if (p != null) playTo(p, ev, vol, pitch);
		}
	}

	public static ServerWorld overworld(MinecraftServer s) {
		return s.getOverworld();
	}

	public static String arg(Kingdom k) {
		return k == null ? "?" : k.name;
	}

	/** Member record of a player in their kingdom, or null if the membership maps are out of sync. */
	public static Kingdom.Member member(WIState s, ServerPlayerEntity p) {
		Kingdom k = s.kingdomOf(p.getUuid());
		return k == null ? null : k.members.get(p.getUuid());
	}

	/** True if the player's kingdom membership grants the given role check; false on any desync (never throws). */
	public static boolean hasRole(WIState s, ServerPlayerEntity p, java.util.function.Predicate<com.wheelislands.data.Role> check) {
		Kingdom.Member m = member(s, p);
		return m != null && check.test(m.role);
	}
}
