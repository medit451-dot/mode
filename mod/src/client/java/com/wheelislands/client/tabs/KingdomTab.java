package com.wheelislands.client.tabs;

import com.wheelislands.client.ClientState;
import com.wheelislands.client.Draw;
import com.wheelislands.client.KingdomScreen;
import com.wheelislands.data.Resource;
import com.wheelislands.data.Role;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.Text;

import java.util.UUID;

/** Kingdom overview, members, and the kingdom creation form (name, emblem, flag, colour, capital, start territory). */
public class KingdomTab implements KingdomScreen.Tab {
	public static final int[] COLORS = {0xC0392B, 0xE67E22, 0xF1C40F, 0x27AE60, 0x16A085, 0x2980B9, 0x8E44AD, 0xD81B60,
			0x7F8C8D, 0x2C3E50, 0x6D4C41, 0xEEEEEE, 0x1B5E20, 0x00ACC1, 0x5E35B1, 0xFF7043};
	public static final ItemStack[] EMBLEMS = {new ItemStack(Items.SHIELD), new ItemStack(Items.GOLDEN_HELMET), new ItemStack(Items.IRON_SWORD),
			new ItemStack(Items.BOW), new ItemStack(Items.TRIDENT), new ItemStack(Items.CROSSBOW), new ItemStack(Items.TOTEM_OF_UNDYING),
			new ItemStack(Items.NETHER_STAR), new ItemStack(Items.GOLDEN_APPLE), new ItemStack(Items.EMERALD), new ItemStack(Items.COMPASS), new ItemStack(Items.BELL)};

	private String name = "", capital = "", invite = "";
	private int color = COLORS[0], emblem = 0, flag = 0, size = 1;

	@Override
	public void init(KingdomScreen s) {
		if (!ClientState.hasKingdom()) initCreate(s);
		else initInfo(s);
	}

	private void initCreate(KingdomScreen s) {
		int x = s.cx + 8, y = s.cy + 4;
		s.field(x, y + 22, 170, 16, name, 24, v -> name = v);
		s.field(x, y + 58, 170, 16, capital, 24, v -> capital = v);
		s.btn(Text.translatable("ui.wheelislands.flag", KingdomScreen.tr("ui.wheelislands.flag." + flag)), x, y + 196, 170, 18, () -> {
			flag = (flag + 1) % 10;
			s.rebuild();
		});
		for (int i = 0; i < 3; i++) {
			final int sz = i;
			var b = s.btn(Text.translatable("ui.wheelislands.size." + i), x + i * 58, y + 232, 56, 18, () -> {
				size = sz;
				s.rebuild();
			});
			b.active = size != i;
		}
		s.btn("ui.wheelislands.create_kingdom", x, y + 262, 170, 22, () -> {
			NbtCompound n = ClientState.action("create");
			n.putString("name", name);
			n.putString("capital", capital);
			n.putInt("color", color);
			n.putInt("emblem", emblem);
			n.putInt("flag", flag);
			n.putInt("size", size);
			s.send(n);
		});
		NbtList inv = ClientState.snap.getList("invites", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < inv.size() && i < 5; i++) {
			NbtCompound c = inv.getCompound(i);
			final int id = c.getInt("id");
			s.btn(Text.translatable("ui.wheelislands.accept_invite", c.getString("name")), s.cx + 300, s.cy + 190 + i * 22, 270, 18, () -> {
				NbtCompound n = ClientState.action("accept");
				n.putInt("id", id);
				s.send(n);
			});
		}
	}

	private void initInfo(KingdomScreen s) {
		NbtCompound k = ClientState.k();
		Role myRole = Role.of(k.getInt("role"));
		NbtList members = k.getList("members", NbtElement.COMPOUND_TYPE);
		int x = s.cx + 276, y = s.cy + 26;
		for (int i = 0; i < members.size() && i < 9; i++) {
			NbtCompound m = members.getCompound(i);
			UUID uuid = m.getUuid("uuid");
			Role r = Role.of(m.getInt("role"));
			int ry = y + i * 20;
			if (myRole == Role.KING && r != Role.KING) {
				s.btn(Text.translatable(r.key()), x + 110, ry, 66, 16, () -> {
					NbtCompound n = ClientState.action("role");
					n.putUuid("uuid", uuid);
					Role[] order = {Role.GENERAL, Role.TREASURER, Role.BUILDER, Role.CITIZEN};
					int idx = 0;
					for (int j = 0; j < order.length; j++) if (order[j] == r) idx = j;
					n.putInt("role", order[(idx + 1) % order.length].ordinal());
					s.send(n);
				});
				s.btn(Text.literal("\u2692"), x + 178, ry, 18, 16, () -> {
					NbtCompound n = ClientState.action("build");
					n.putUuid("uuid", uuid);
					n.putBoolean("value", !m.getBoolean("build"));
					s.send(n);
				});
				s.btn(Text.literal("\u265B"), x + 198, ry, 18, 16, () -> {
					NbtCompound n = ClientState.action("transfer");
					n.putUuid("uuid", uuid);
					s.send(n);
				});
				s.btn(Text.literal("\u2716"), x + 218, ry, 18, 16, () -> {
					NbtCompound n = ClientState.action("kick");
					n.putUuid("uuid", uuid);
					s.send(n);
				});
			}
		}
		if (myRole == Role.KING) {
			s.field(s.cx + 276, s.cy + 218, 140, 16, invite, 16, v -> invite = v);
			s.btn("ui.wheelislands.invite", s.cx + 420, s.cy + 216, 70, 18, () -> {
				NbtCompound n = ClientState.action("invite");
				n.putString("name", invite);
				s.send(n);
			});
		}
		s.btn("ui.wheelislands.leave", s.cx + 276, s.cy + s.ch - 24, 110, 20, () -> s.send("leave"));
		if (myRole == Role.KING) s.btn("ui.wheelislands.disband", s.cx + 392, s.cy + s.ch - 24, 110, 20, () -> s.send("disband"));
	}

	@Override
	public void render(KingdomScreen s, DrawContext c, int mx, int my, float delta) {
		if (!ClientState.hasKingdom()) renderCreate(s, c, mx, my);
		else renderInfo(s, c, mx, my);
	}

	private void renderCreate(KingdomScreen s, DrawContext c, int mx, int my) {
		int x = s.cx + 8, y = s.cy + 4;
		s.txt(c, Text.translatable("ui.wheelislands.found_title"), x, y, Draw.INK);
		s.txt(c, Text.translatable("ui.wheelislands.kingdom_name"), x, y + 12, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.capital_name"), x, y + 48, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.color"), x, y + 82, Draw.INK_LIGHT);
		for (int i = 0; i < COLORS.length; i++) {
			int sx = x + (i % 8) * 21, sy = y + 94 + (i / 8) * 21;
			c.fill(sx - 1, sy - 1, sx + 19, sy + 19, COLORS[i] == color ? Draw.GOLD : Draw.WOOD_DARK);
			c.fill(sx, sy, sx + 18, sy + 18, Draw.rgb(COLORS[i]));
		}
		s.txt(c, Text.translatable("ui.wheelislands.emblem"), x, y + 140, Draw.INK_LIGHT);
		for (int i = 0; i < EMBLEMS.length; i++) {
			int sx = x + (i % 6) * 28, sy = y + 152 + (i / 6) * 22;
			c.fill(sx - 1, sy - 1, sx + 19, sy + 19, i == emblem ? Draw.GOLD : Draw.WOOD_DARK);
			c.fill(sx, sy, sx + 18, sy + 18, 0xFFCDB98A);
			c.drawItem(EMBLEMS[i], sx + 1, sy + 1);
		}
		s.txt(c, Text.translatable("ui.wheelislands.start_territory"), x, y + 222, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.size_desc." + size), x, y + 252, Draw.INK);

		// preview card
		int px = s.cx + 220, py = s.cy + 8;
		Draw.inset(c, px, py, 350, 170);
		c.fill(px + 10, py + 10, px + 90, py + 130, Draw.rgb(color));
		c.fill(px + 10, py + 126, px + 50, py + 150, Draw.rgb(color));
		c.fill(px + 50, py + 126, px + 90, py + 150, Draw.rgb(color));
		c.fill(px + 50, py + 140, px + 50, py + 150, 0);
		c.drawBorder(px + 10, py + 10, 80, 120, Draw.GOLD);
		c.getMatrices().push();
		c.getMatrices().translate(px + 28, py + 46, 0);
		c.getMatrices().scale(2.4f, 2.4f, 1f);
		c.drawItem(EMBLEMS[emblem], 0, 0);
		c.getMatrices().pop();
		s.txt(c, name.isEmpty() ? Text.translatable("ui.wheelislands.kingdom_name") : Text.literal(name), px + 104, py + 14, Draw.INK);
		s.txt(c, Text.literal(capital.isEmpty() ? "-" : capital), px + 104, py + 28, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.found_help1"), px + 104, py + 52, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.found_help2"), px + 104, py + 64, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.found_help3"), px + 104, py + 76, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.found_help4"), px + 104, py + 88, Draw.INK_LIGHT);
		NbtList inv = ClientState.snap.getList("invites", NbtElement.COMPOUND_TYPE);
		s.txt(c, Text.translatable("ui.wheelislands.invitations", inv.size()), s.cx + 300, s.cy + 176, Draw.INK);
		// other kingdoms
		NbtList all = ClientState.snap.getList("kingdoms", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < all.size() && i < 6; i++) {
			NbtCompound k = all.getCompound(i);
			s.txt(c, Text.literal(k.getString("name") + " - " + k.getString("king")), px + 6, s.cy + 8 + 176 + i * 11 - 6, Draw.rgb(k.getInt("color")) | 0xFF000000);
		}
	}

	private void renderInfo(KingdomScreen s, DrawContext c, int mx, int my) {
		NbtCompound k = ClientState.k();
		int x = s.cx + 8, y = s.cy + 4;
		int col = Draw.rgb(k.getInt("color"));
		// banner card
		c.fill(x, y, x + 60, y + 100, col);
		c.fill(x, y + 96, x + 30, y + 112, col);
		c.fill(x + 30, y + 96, x + 60, y + 112, col);
		c.drawBorder(x, y, 60, 100, Draw.GOLD);
		c.getMatrices().push();
		c.getMatrices().translate(x + 11, y + 32, 0);
		c.getMatrices().scale(2.2f, 2.2f, 1f);
		c.drawItem(EMBLEMS[Math.max(0, Math.min(EMBLEMS.length - 1, k.getInt("emblem")))], 0, 0);
		c.getMatrices().pop();
		s.txt(c, Text.literal(k.getString("name")), x + 70, y + 2, Draw.INK);
		s.txt(c, Text.translatable("ui.wheelislands.king", k.getString("king")), x + 70, y + 14, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.capital", k.getString("capital")), x + 70, y + 26, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.my_role", Text.translatable(Role.of(k.getInt("role")).key()), Text.translatable("rank.wheelislands." + k.getInt("rank")), k.getInt("points")), x + 70, y + 38, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.stat_territories", countTerr(k)), x + 70, y + 54, Draw.INK);
		s.txt(c, Text.translatable("ui.wheelislands.stat_population", k.getInt("pop")), x + 70, y + 66, Draw.INK);
		int army = 0;
		for (int v : k.getIntArray("garrison")) army += v;
		for (int v : k.getIntArray("deployed")) army += v;
		s.txt(c, Text.translatable("ui.wheelislands.stat_army", army, k.getInt("armyCap")), x + 70, y + 78, Draw.INK);
		s.txt(c, Text.translatable("ui.wheelislands.stat_record", k.getInt("wins"), k.getInt("defeats")), x + 70, y + 90, Draw.INK);
		// treasury
		s.txt(c, Text.translatable("ui.wheelislands.treasury"), x, y + 122, Draw.INK);
		long[] res = k.getLongArray("res"), delta = k.getLongArray("delta");
		for (int i = 0; i < Resource.COUNT && i < res.length; i++) {
			int rx = x + (i % 2) * 120, ry = y + 136 + (i / 2) * 20;
			c.drawItem(new ItemStack(Resource.of(i).item), rx, ry);
			s.txt(c, String.valueOf(res[i]), rx + 20, ry + 4, Draw.INK);
			if (i < delta.length && delta[i] != 0) s.txt(c, (delta[i] > 0 ? "+" : "") + delta[i], rx + 62, ry + 4, delta[i] > 0 ? Draw.GOOD : Draw.BAD);
			if (s.in(mx, my, rx, ry, 100, 18)) s.tip(KingdomScreen.tr(Resource.of(i).key()), KingdomScreen.tr("ui.wheelislands.per_cycle"));
		}
		// active events
		int ey = y + 226;
		s.txt(c, Text.translatable("ui.wheelislands.active_events"), x, ey, Draw.INK);
		NbtList act = ClientState.snap.getCompound("wheel").getList("active", NbtElement.COMPOUND_TYPE);
		long now = s.mc().world == null ? 0 : s.mc().world.getTime();
		if (act.isEmpty()) s.txt(c, Text.translatable("ui.wheelislands.none"), x + 4, ey + 12, Draw.INK_LIGHT);
		for (int i = 0; i < act.size() && i < 4; i++) {
			NbtCompound a = act.getCompound(i);
			var ev = com.wheelislands.data.WheelEvent.of(a.getInt("event"));
			c.drawItem(new ItemStack(ev.icon), x, ey + 10 + i * 18);
			s.txt(c, Text.translatable(ev.key()), x + 20, ey + 14 + i * 18, Draw.rgb(ev.color) == 0 ? Draw.INK : Draw.INK);
			s.txt(c, Draw.time(a.getLong("end") - now), x + 140, ey + 14 + i * 18, Draw.INK_LIGHT);
		}
		// relations
		s.txt(c, Text.translatable("ui.wheelislands.relations"), x, ey + 86, Draw.INK);
		NbtList rel = k.getList("relations", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < rel.size() && i < 4; i++) {
			NbtCompound r = rel.getCompound(i);
			s.txt(c, Text.literal(r.getString("name") + ": ").append(Text.translatable(com.wheelislands.data.Rel.of(r.getInt("rel")).key())), x + 4, ey + 98 + i * 11, Draw.rgb(r.getInt("color")));
		}
		// members
		int mxp = s.cx + 276;
		s.txt(c, Text.translatable("ui.wheelislands.members"), mxp, s.cy + 8, Draw.INK);
		NbtList members = k.getList("members", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < members.size() && i < 9; i++) {
			NbtCompound m = members.getCompound(i);
			int ry = s.cy + 26 + i * 20;
			c.fill(mxp - 2, ry - 1, mxp + 242, ry + 17, i % 2 == 0 ? 0x22000000 : 0x11000000);
			c.fill(mxp, ry + 4, mxp + 6, ry + 10, m.getBoolean("online") ? 0xFF3FBF3F : 0xFF888888);
			s.txt(c, Text.literal(m.getString("name")), mxp + 10, ry + 4, Draw.INK);
			Role r = Role.of(m.getInt("role"));
			if (r == Role.KING || Role.of(k.getInt("role")) != Role.KING) {
				s.txt(c, Text.translatable(r.key()), mxp + 112, ry + 4, r == Role.KING ? 0xFF8B6B00 : Draw.INK_LIGHT);
				s.txt(c, m.getBoolean("build") || r == Role.BUILDER || r == Role.KING ? "\u2692" : "", mxp + 178, ry + 4, Draw.INK);
			}
			if (s.in(mx, my, mxp, ry, 240, 17)) s.tip(m.getString("name"), KingdomScreen.tr("rank.wheelislands." + m.getInt("rank")) + " (" + m.getInt("points") + ")");
		}
		if (Role.of(k.getInt("role")) == Role.KING) s.txt(c, Text.translatable("ui.wheelislands.member_help"), mxp, s.cy + 206, Draw.INK_LIGHT);
	}

	private static int countTerr(NbtCompound k) {
		return k.getList("territories", NbtElement.COMPOUND_TYPE).size();
	}

	@Override
	public boolean mouseClicked(KingdomScreen s, double mx, double my, int button) {
		if (ClientState.hasKingdom() || button != 0) return false;
		int x = s.cx + 8, y = s.cy + 4;
		for (int i = 0; i < COLORS.length; i++) {
			int sx = x + (i % 8) * 21, sy = y + 94 + (i / 8) * 21;
			if (s.in(mx, my, sx, sy, 18, 18)) {
				color = COLORS[i];
				return true;
			}
		}
		for (int i = 0; i < EMBLEMS.length; i++) {
			int sx = x + (i % 6) * 28, sy = y + 152 + (i / 6) * 22;
			if (s.in(mx, my, sx, sy, 18, 18)) {
				emblem = i;
				return true;
			}
		}
		return false;
	}

	@Override
	public int refreshTicks() {
		return ClientState.hasKingdom() ? 40 : 100;
	}
}
