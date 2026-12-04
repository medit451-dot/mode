package com.wheelislands.client.tabs;

import com.wheelislands.client.ClientState;
import com.wheelislands.client.Draw;
import com.wheelislands.client.KingdomScreen;
import com.wheelislands.data.Rel;
import com.wheelislands.data.Resource;
import com.wheelislands.data.Role;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.Text;

/** Treasury, taxes, withdrawal/deposit, warehouses and trade routes. */
public class EconomyTab implements KingdomScreen.Tab {
	@Override
	public void init(KingdomScreen s) {
		if (!ClientState.hasKingdom()) return;
		NbtCompound k = ClientState.k();
		Role role = Role.of(k.getInt("role"));
		boolean eco = role.economy();
		int x = s.cx + 4;
		for (int i = 0; i < Resource.COUNT; i++) {
			final int r = i;
			int y = s.cy + 24 + i * 22;
			for (int j = 0; j < 3; j++) {
				final int amt = new int[]{1, 16, 64}[j];
				s.btn(Text.translatable("ui.wheelislands.withdraw", amt), x + 360 + j * 62, y, 60, 18, () -> {
					NbtCompound n = ClientState.action("withdraw");
					n.putInt("res", r);
					n.putInt("amount", amt);
					s.send(n);
				}).active = eco;
			}
		}
		s.btn("ui.wheelislands.deposit_hand", x + 360, s.cy + 2, 186, 18, () -> s.send("deposit"));
		// routes
		NbtList routes = k.getList("routes", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < routes.size() && i < 4; i++) {
			final int id = routes.getCompound(i).getInt("id");
			s.btn(Text.literal("\u2716"), x + 362, s.cy + 218 + i * 18, 18, 16, () -> {
				NbtCompound n = ClientState.action("route_del");
				n.putInt("id", id);
				s.send(n);
			}).active = eco;
		}
		int bx = x;
		s.btn("ui.wheelislands.route_own", bx, s.cy + 318, 130, 18, () -> addRoute(s, k.getInt("id"))).active = eco;
		bx += 134;
		NbtList rel = k.getList("relations", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < rel.size() && i < 3; i++) {
			NbtCompound r = rel.getCompound(i);
			Rel rr = Rel.of(r.getInt("rel"));
			final int id = r.getInt("id");
			var b = s.btn(Text.translatable("ui.wheelislands.route_to", r.getString("name")), bx + i * 134, s.cy + 318, 130, 18, () -> addRoute(s, id));
			b.active = eco && (rr == Rel.TRADE || rr == Rel.ALLIANCE);
		}
	}

	private void addRoute(KingdomScreen s, int target) {
		NbtCompound n = ClientState.action("route_add");
		n.putInt("target", target);
		s.send(n);
	}

	@Override
	public void render(KingdomScreen s, DrawContext c, int mx, int my, float delta) {
		if (!ClientState.hasKingdom()) {
			s.txt(c, Text.translatable("ui.wheelislands.need_kingdom"), s.cx + 10, s.cy + 10, Draw.INK);
			return;
		}
		NbtCompound k = ClientState.k();
		int x = s.cx + 4;
		long[] res = k.getLongArray("res"), dl = k.getLongArray("delta");
		long cap = k.getLong("cap");
		s.txt(c, Text.translatable("ui.wheelislands.treasury_cap", cap), x, s.cy + 6, Draw.INK);
		for (int i = 0; i < Resource.COUNT && i < res.length; i++) {
			int y = s.cy + 24 + i * 22;
			c.fill(x - 2, y - 2, x + 350, y + 20, i % 2 == 0 ? 0x22000000 : 0x11000000);
			c.drawItem(new ItemStack(Resource.of(i).item), x, y);
			s.txt(c, Text.translatable(Resource.of(i).key()), x + 22, y + 5, Draw.INK);
			Draw.bar(c, x + 100, y + 4, 120, 9, res[i] / (double) Math.max(1, cap), Draw.rgb(Resource.of(i).color));
			s.txt(c, String.valueOf(res[i]), x + 226, y + 5, Draw.INK);
			if (i < dl.length) s.txt(c, (dl[i] >= 0 ? "+" : "") + dl[i], x + 290, y + 5, dl[i] >= 0 ? Draw.GOOD : Draw.BAD);
		}
		int iy = s.cy + 182;
		s.txt(c, Text.translatable("ui.wheelislands.econ_info1", k.getInt("pop")), x, iy, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.econ_info2"), x, iy + 11, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.econ_info3"), x, iy + 22, Draw.INK_LIGHT);
		int[] bc = k.getIntArray("buildings");
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < bc.length; i++) if (bc[i] > 0) sb.append(KingdomScreen.tr(com.wheelislands.data.BuildingType.of(i).key())).append(" x").append(bc[i]).append("  ");
		s.txt(c, Text.translatable("ui.wheelislands.buildings_owned", sb.length() == 0 ? "-" : sb.toString().trim()), x, iy + 33, Draw.INK);
		// routes
		int ry = s.cy + 206;
		s.txt(c, Text.translatable("ui.wheelislands.routes"), x, ry, Draw.INK);
		NbtList routes = k.getList("routes", NbtElement.COMPOUND_TYPE);
		if (routes.isEmpty()) s.txt(c, Text.translatable("ui.wheelislands.none"), x + 4, ry + 14, Draw.INK_LIGHT);
		for (int i = 0; i < routes.size() && i < 4; i++) {
			NbtCompound r = routes.getCompound(i);
			s.txt(c, Text.literal(r.getString("a") + " \u2192 " + r.getString("b") + "  (" + r.getInt("dist") + " m)"), x + 4, ry + 14 + i * 18 + 2, Draw.INK);
		}
		s.txt(c, Text.translatable("ui.wheelislands.route_help"), x, s.cy + 300, Draw.INK_LIGHT);
	}
}
