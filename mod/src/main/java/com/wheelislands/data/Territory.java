package com.wheelislands.data;

import net.minecraft.nbt.NbtCompound;

/** A plot of the world (plotChunks x plotChunks chunks). Stored only once claimed. */
public class Territory {
	public int id;
	public int px, pz;
	public int owner;
	public String name = "";
	public int level = 1;
	public int population = 8;
	public boolean capital;
	/** Capture progress 0..100 of the strongest attacker. */
	public double capture;
	public int captor;
	public int fortress;
	public int repair;
	// transient, recomputed every economy cycle (shown in UI)
	public int housing, jobs;

	public static long key(int px, int pz) {
		return ((long) px << 32) ^ (pz & 0xFFFFFFFFL);
	}

	public long key() {
		return key(px, pz);
	}

	public NbtCompound toNbt() {
		NbtCompound n = new NbtCompound();
		n.putInt("id", id);
		n.putInt("px", px);
		n.putInt("pz", pz);
		n.putInt("owner", owner);
		n.putString("name", name);
		n.putInt("level", level);
		n.putInt("pop", population);
		n.putBoolean("capital", capital);
		n.putDouble("capture", capture);
		n.putInt("captor", captor);
		n.putInt("fortress", fortress);
		n.putInt("repair", repair);
		return n;
	}

	public static Territory fromNbt(NbtCompound n) {
		Territory t = new Territory();
		t.id = n.getInt("id");
		t.px = n.getInt("px");
		t.pz = n.getInt("pz");
		t.owner = n.getInt("owner");
		t.name = n.getString("name");
		t.level = Math.max(1, n.getInt("level"));
		t.population = n.getInt("pop");
		t.capital = n.getBoolean("capital");
		t.capture = n.getDouble("capture");
		t.captor = n.getInt("captor");
		t.fortress = n.getInt("fortress");
		t.repair = n.getInt("repair");
		return t;
	}
}
