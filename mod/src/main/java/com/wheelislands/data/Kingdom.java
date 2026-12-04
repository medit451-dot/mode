package com.wheelislands.data;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class Kingdom {
	public int id;
	public String name = "";
	public String capitalName = "";
	public int color = 0xC0392B;
	public int emblem;
	public int flag;
	public boolean hasCapital;
	public long capitalKey;
	public long created;
	public int wins, defeats;

	public final Map<UUID, Member> members = new LinkedHashMap<>();
	public final long[] res = new long[Resource.COUNT];
	public final long[] delta = new long[Resource.COUNT];
	public final int[] garrison = new int[UnitType.COUNT];
	public final int[] deployed = new int[UnitType.COUNT];
	public final List<QueueItem> queue = new ArrayList<>();
	/** Transient: pending invitations (player uuid -> expiry tick). */
	public final Map<UUID, Long> invites = new HashMap<>();

	public static class Member {
		public UUID uuid;
		public String name = "";
		public Role role = Role.CITIZEN;
		public boolean canBuild;
		public int points;

		public Member(UUID uuid, String name, Role role) {
			this.uuid = uuid;
			this.name = name;
			this.role = role;
		}

		public boolean mayBuild() {
			return role.building() || canBuild;
		}
	}

	public static class QueueItem {
		public int type;
		public int count;
		public double progress;
		public int total;

		public QueueItem(int type, int count, int total) {
			this.type = type;
			this.count = count;
			this.total = total;
		}
	}

	public String kingName() {
		for (Member m : members.values()) if (m.role == Role.KING) return m.name;
		return "-";
	}

	public int armyTotal() {
		int t = 0;
		for (int i = 0; i < UnitType.COUNT; i++) t += garrison[i] + deployed[i];
		return t;
	}

	public int queuedTotal() {
		int t = 0;
		for (QueueItem q : queue) t += q.count;
		return t;
	}

	public boolean canAfford(int[] cost, double mult) {
		for (int i = 0; i < Resource.COUNT; i++) if (res[i] < Math.ceil(cost[i] * mult)) return false;
		return true;
	}

	public void pay(int[] cost, double mult) {
		for (int i = 0; i < Resource.COUNT; i++) res[i] -= (long) Math.ceil(cost[i] * mult);
	}

	public NbtCompound toNbt() {
		NbtCompound n = new NbtCompound();
		n.putInt("id", id);
		n.putString("name", name);
		n.putString("capitalName", capitalName);
		n.putInt("color", color);
		n.putInt("emblem", emblem);
		n.putInt("flag", flag);
		n.putBoolean("hasCapital", hasCapital);
		n.putLong("capitalKey", capitalKey);
		n.putLong("created", created);
		n.putInt("wins", wins);
		n.putInt("defeats", defeats);
		n.putLongArray("res", res);
		n.putLongArray("delta", delta);
		n.putIntArray("garrison", garrison);
		n.putIntArray("deployed", deployed);
		NbtList ml = new NbtList();
		for (Member m : members.values()) {
			NbtCompound c = new NbtCompound();
			c.putUuid("uuid", m.uuid);
			c.putString("name", m.name);
			c.putInt("role", m.role.ordinal());
			c.putBoolean("canBuild", m.canBuild);
			c.putInt("points", m.points);
			ml.add(c);
		}
		n.put("members", ml);
		NbtList ql = new NbtList();
		for (QueueItem q : queue) {
			NbtCompound c = new NbtCompound();
			c.putInt("type", q.type);
			c.putInt("count", q.count);
			c.putDouble("progress", q.progress);
			c.putInt("total", q.total);
			ql.add(c);
		}
		n.put("queue", ql);
		return n;
	}

	public static Kingdom fromNbt(NbtCompound n) {
		Kingdom k = new Kingdom();
		k.id = n.getInt("id");
		k.name = n.getString("name");
		k.capitalName = n.getString("capitalName");
		k.color = n.getInt("color") & 0xFFFFFF;
		k.emblem = Math.max(0, Math.min(11, n.getInt("emblem")));
		k.flag = Math.max(0, Math.min(9, n.getInt("flag")));
		k.hasCapital = n.getBoolean("hasCapital");
		k.capitalKey = n.getLong("capitalKey");
		k.created = n.getLong("created");
		k.wins = n.getInt("wins");
		k.defeats = n.getInt("defeats");
		copy(n.getLongArray("res"), k.res);
		copy(n.getLongArray("delta"), k.delta);
		copy(n.getIntArray("garrison"), k.garrison);
		copy(n.getIntArray("deployed"), k.deployed);
		for (NbtElement e : n.getList("members", NbtElement.COMPOUND_TYPE)) {
			NbtCompound c = (NbtCompound) e;
			Member m = new Member(c.getUuid("uuid"), c.getString("name"), Role.of(c.getInt("role")));
			m.canBuild = c.getBoolean("canBuild");
			m.points = c.getInt("points");
			k.members.put(m.uuid, m);
		}
		for (NbtElement e : n.getList("queue", NbtElement.COMPOUND_TYPE)) {
			NbtCompound c = (NbtCompound) e;
			QueueItem q = new QueueItem(c.getInt("type"), c.getInt("count"), c.getInt("total"));
			q.progress = c.getDouble("progress");
			k.queue.add(q);
		}
		return k;
	}

	private static void copy(long[] src, long[] dst) {
		System.arraycopy(src, 0, dst, 0, Math.min(src.length, dst.length));
	}

	private static void copy(int[] src, int[] dst) {
		System.arraycopy(src, 0, dst, 0, Math.min(src.length, dst.length));
	}
}
