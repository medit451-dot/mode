package com.wheelislands.client;

import com.wheelislands.net.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.PacketByteBuf;

/** Last state received from the server. The client only renders this data. */
public final class ClientState {
	public static NbtCompound snap = new NbtCompound();
	public static NbtCompound map = new NbtCompound();
	public static byte[] mask;
	public static int maskN;
	public static boolean maskChanged;
	public static long lastSnapshotTick;

	private ClientState() {
	}

	public static NbtCompound k() {
		return snap.getCompound("k");
	}

	public static boolean hasKingdom() {
		return snap.getBoolean("has");
	}

	public static void send(NbtCompound n) {
		if (MinecraftClient.getInstance().getNetworkHandler() == null) return;
		PacketByteBuf b = PacketByteBufs.create();
		b.writeNbt(n);
		ClientPlayNetworking.send(Net.ACTION, b);
	}

	public static NbtCompound action(String a) {
		NbtCompound n = new NbtCompound();
		n.putString("a", a);
		return n;
	}

	public static void request() {
		send(action("request"));
	}

	/** Drops all cached server data, e.g. on disconnect, so a different server never shows stale map/snapshot. */
	public static void reset() {
		snap = new NbtCompound();
		map = new NbtCompound();
		mask = null;
		maskN = 0;
		maskChanged = false;
		lastSnapshotTick = 0;
	}

	public static void onSnapshot(NbtCompound n) {
		MinecraftClient mc = MinecraftClient.getInstance();
		snap = n;
		lastSnapshotTick = mc.world == null ? 0 : mc.world.getTime();
		int open = n.getInt("open");
		if (mc.currentScreen instanceof KingdomScreen ks) {
			if (open >= 0) ks.switchTab(open);
			else ks.onData();
		} else if (open >= 0 && mc.player != null) {
			mc.setScreen(new KingdomScreen(open));
		}
	}

	public static void onMap(NbtCompound n) {
		map = n;
		if (n.contains("mask")) {
			mask = n.getByteArray("mask");
			maskN = n.getInt("n");
			maskChanged = true;
		}
		if (MinecraftClient.getInstance().currentScreen instanceof KingdomScreen ks) ks.onMapData();
	}

	public static int kingdomColor(int id) {
		for (var e : snap.getList("kingdoms", 10)) {
			NbtCompound c = (NbtCompound) e;
			if (c.getInt("id") == id) return c.getInt("color");
		}
		return 0xCCCCCC;
	}

	public static String kingdomName(int id) {
		for (var e : snap.getList("kingdoms", 10)) {
			NbtCompound c = (NbtCompound) e;
			if (c.getInt("id") == id) return c.getString("name");
		}
		return "?";
	}
}
