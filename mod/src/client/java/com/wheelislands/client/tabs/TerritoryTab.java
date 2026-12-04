package com.wheelislands.client.tabs;

import com.wheelislands.client.ClientState;
import com.wheelislands.client.Draw;
import com.wheelislands.client.KingdomScreen;
import com.wheelislands.data.Resource;
import com.wheelislands.data.Role;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.Text;

/** Territory list: level, population, jobs, fortress, capture progress; claim / upgrade / rename / gift / release. */
public class TerritoryTab implements KingdomScreen.Tab {
	private int scroll = 0, selected = -1, giftIdx = 0;
	private String rename = "";

	@Override
	public void init(KingdomScreen s) {
		if (!ClientState.hasKingdom()) return;
		NbtCompound k = ClientState.k();
		Role role = Role.of(k.getInt("role"));
		int x = s.cx + 4;
		s.btn("ui.wheelislands.claim_here", x, s.cy + 2, 150, 18, () -> s.send("claim")).active = role.building() || role.economy();
		s.field(x + 160, s.cy + 3, 110, 16, rename, 24, v -> rename = v);
		s.btn("ui.wheelislands.rename", x + 274, s.cy + 2, 60, 18, () -> {
			NbtList l = k.getList("territories", NbtElement.COMPOUND_TYPE);
			if (selected >= 0 && selected < l.size()) {
				NbtCompound n = ClientState.action("rename");
				n.putInt("id", l.getCompound(selected).getInt("id"));
				n.putString("name", rename);
				s.send(n);
			}
		}).active = role.building();
		NbtList others = k.getList("relations", NbtElement.COMPOUND_TYPE);
		if (!others.isEmpty()) {
			giftIdx = Math.floorMod(giftIdx, others.size());
			s.btn(Text.translatable("ui.wheelislands.gift_to", others.getCompound(giftIdx).getString("name")), x + 340, s.cy + 2, 150, 18, () -> {
				giftIdx++;
				s.rebuild();
			});
		}
		NbtList terr = k.getList("territories", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < 12; i++) {
			int idx = i + scroll;
			if (idx >= terr.size()) break;
			NbtCompound t = terr.getCompound(idx);
			final int id = t.getInt("id");
			int y = s.cy + 48 + i * 22;
			s.btn(Text.translatable("ui.wheelislands.upgrade"), x + 360, y, 58, 18, () -> {
				NbtCompound n = ClientState.action("upgrade");
				n.putInt("id", id);
				s.send(n);
			}).active = role.economy() && t.getInt("level") < 5;
			if (!others.isEmpty()) {
				s.btn(Text.translatable("ui.wheelislands.gift"), x + 420, y, 46, 18, () -> {
					NbtCompound n = ClientState.action("gift");
					n.putInt("id", id);
					n.putInt("target", others.getCompound(Math.floorMod(giftIdx, others.size())).getInt("id"));
					s.send(n);
				}).active = role.diplomacy() && !t.getBoolean("capital");
			}
			s.btn(Text.translatable("ui.wheelislands.release"), x + 468, y, 52, 18, () -> {
				NbtCompound n = ClientState.action("unclaim");
				n.putInt("id", id);
				s.send(n);
			}).active = role.diplomacy() && !t.getBoolean("capital");
		}
	}

	@Override
	public void render(KingdomScreen s, DrawContext c, int mx, int my, float delta) {
		if (!ClientState.hasKingdom()) {
			s.txt(c, Text.translatable("ui.wheelislands.need_kingdom"), s.cx + 10, s.cy + 10, Draw.INK);
			return;
		}
		NbtCompound k = ClientState.k();
		int x = s.cx + 4;
		int[] cost = k.getIntArray("claimCost");
		s.txt(c, Text.translatable("ui.wheelislands.claim_cost", cost.length > 0 ? cost[Resource.GOLD.ordinal()] : 0, cost.length > 2 ? cost[Resource.WOOD.ordinal()] : 0, cost.length > 3 ? cost[Resource.STONE.ordinal()] : 0), x, s.cy + 25, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.terr_header"), x, s.cy + 37, Draw.INK_LIGHT);
		NbtList terr = k.getList("territories", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < 12; i++) {
			int idx = i + scroll;
			if (idx >= terr.size()) break;
			NbtCompound t = terr.getCompound(idx);
			int y = s.cy + 48 + i * 22;
			boolean sel = idx == selected;
			c.fill(x - 2, y - 2, x + 356, y + 20, sel ? 0x55D4A84B : (i % 2 == 0 ? 0x22000000 : 0x11000000));
			String nm = t.getString("name").isEmpty() ? "#" + t.getInt("id") : t.getString("name");
			s.txt(c, (t.getBoolean("capital") ? "\u2605 " : "") + nm, x + 2, y + 1, Draw.INK);
			s.txt(c, KingdomScreen.tr("ui.wheelislands.terr_line", t.getInt("level"), t.getInt("pop"), t.getInt("housing"), t.getInt("jobs"), t.getInt("fortress")), x + 2, y + 10, Draw.INK_LIGHT);
			if (t.getDouble("capture") > 0) {
				Draw.bar(c, x + 250, y + 4, 90, 8, t.getDouble("capture") / 100.0, 0xFFE04040);
				s.txt(c, Text.translatable("ui.wheelislands.under_attack"), x + 250, y + 13, Draw.BAD);
			}
			if (s.in(mx, my, x + 360, y, 58, 18)) {
				int[] up = t.getIntArray("upCost");
				StringBuilder sb = new StringBuilder();
				for (int r = 0; r < up.length && r < Resource.COUNT; r++) if (up[r] > 0) sb.append(KingdomScreen.tr(Resource.of(r).key())).append(' ').append(up[r]).append("  ");
				s.tip(KingdomScreen.tr("ui.wheelislands.upgrade_cost"), sb.toString().trim());
			}
		}
		if (terr.isEmpty()) s.txt(c, Text.translatable("ui.wheelislands.none"), x + 4, s.cy + 52, Draw.INK_LIGHT);
	}

	@Override
	public boolean mouseClicked(KingdomScreen s, double mx, double my, int button) {
		if (!ClientState.hasKingdom() || button != 0) return false;
		int x = s.cx + 4;
		for (int i = 0; i < 12; i++) {
			int y = s.cy + 48 + i * 22;
			if (s.in(mx, my, x, y, 250, 20)) {
				selected = i + scroll;
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(KingdomScreen s, double mx, double my, double amount) {
		int n = ClientState.k().getList("territories", NbtElement.COMPOUND_TYPE).size();
		int ns = Math.max(0, Math.min(Math.max(0, n - 12), scroll - (int) Math.signum(amount)));
		if (ns != scroll) {
			scroll = ns;
			s.rebuild();
		}
		return true;
	}
}
