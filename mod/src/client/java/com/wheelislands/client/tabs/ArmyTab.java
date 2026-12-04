package com.wheelislands.client.tabs;

import com.wheelislands.client.ClientState;
import com.wheelislands.client.Draw;
import com.wheelislands.client.KingdomScreen;
import com.wheelislands.data.Resource;
import com.wheelislands.data.Role;
import com.wheelislands.data.UnitType;
import com.wheelislands.logic.CommandType;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.Text;

/** Barracks + army command: hire, queue, deploy, selection, orders. */
public class ArmyTab implements KingdomScreen.Tab {
	private static final ItemStack[] ICONS = {new ItemStack(Items.IRON_SWORD), new ItemStack(Items.BOW), new ItemStack(Items.TRIDENT),
			new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.SPYGLASS), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.CROSSBOW)};

	@Override
	public void init(KingdomScreen s) {
		if (!ClientState.hasKingdom()) return;
		NbtCompound k = ClientState.k();
		boolean can = Role.of(k.getInt("role")).army();
		int x = s.cx + 4;
		for (int i = 0; i < UnitType.COUNT; i++) {
			final int t = i;
			int y = s.cy + 22 + i * 18;
			int bx = x + 352;
			s.btn(Text.literal("+1"), bx, y, 28, 16, () -> hire(s, t, 1)).active = can;
			s.btn(Text.literal("+5"), bx + 30, y, 28, 16, () -> hire(s, t, 5)).active = can;
			s.btn(Text.translatable("ui.wheelislands.deploy1"), bx + 62, y, 44, 16, () -> deploy(s, t, 1)).active = can;
			s.btn(Text.translatable("ui.wheelislands.deploy5"), bx + 108, y, 44, 16, () -> deploy(s, t, 5)).active = can;
		}
		int cy = s.cy + 270;
		CommandType[] cmds = CommandType.values();
		for (int i = 0; i < cmds.length; i++) {
			final CommandType ct = cmds[i];
			s.btn(Text.translatable(ct.key()), x + 300 + (i % 4) * 74, cy + 24 + (i / 4) * 20, 72, 18, () -> {
				NbtCompound n = ClientState.action("command");
				n.putInt("cmd", ct.ordinal());
				s.send(n);
			}).active = can;
		}
	}

	private void hire(KingdomScreen s, int t, int n) {
		NbtCompound a = ClientState.action("hire");
		a.putInt("type", t);
		a.putInt("count", n);
		s.send(a);
	}

	private void deploy(KingdomScreen s, int t, int n) {
		NbtCompound a = ClientState.action("deploy");
		a.putInt("type", t);
		a.putInt("count", n);
		s.send(a);
	}

	@Override
	public void render(KingdomScreen s, DrawContext c, int mx, int my, float delta) {
		if (!ClientState.hasKingdom()) {
			s.txt(c, Text.translatable("ui.wheelislands.need_kingdom"), s.cx + 10, s.cy + 10, Draw.INK);
			return;
		}
		NbtCompound k = ClientState.k();
		int x = s.cx + 4;
		int[] gar = k.getIntArray("garrison"), dep = k.getIntArray("deployed");
		int total = 0;
		for (int i = 0; i < UnitType.COUNT; i++) total += gar[i] + dep[i];
		s.txt(c, Text.translatable("ui.wheelislands.army_header", total, k.getInt("armyCap"), String.format("%.2f", k.getDouble("costMult")), String.format("%.2f", k.getDouble("speedMult"))), x, s.cy + 4, Draw.INK);
		for (int i = 0; i < UnitType.COUNT; i++) {
			UnitType t = UnitType.of(i);
			int y = s.cy + 22 + i * 18;
			c.fill(x - 2, y - 1, x + 520, y + 17, i % 2 == 0 ? 0x22000000 : 0x11000000);
			c.drawItem(ICONS[i], x, y);
			s.txt(c, Text.translatable(t.key()), x + 20, y + 4, Draw.INK);
			s.txt(c, "HP" + (int) t.health + " D" + (int) t.damage + " A" + (int) t.armor, x + 98, y + 4, Draw.INK_LIGHT);
			s.txt(c, gar[i] + "/" + dep[i], x + 178, y + 4, Draw.INK);
			// cost icons
			double mult = k.getDouble("costMult");
			int cxp = x + 214;
			for (int r = 0; r < Resource.COUNT; r++) {
				if (t.cost[r] == 0) continue;
				c.getMatrices().push();
				c.getMatrices().translate(cxp, y + 4, 0);
				c.getMatrices().scale(0.55f, 0.55f, 1f);
				c.drawItem(new ItemStack(Resource.of(r).item), 0, 0);
				c.getMatrices().pop();
				s.txt(c, String.valueOf((int) Math.ceil(t.cost[r] * mult)), cxp + 10, y + 5, Draw.INK);
				cxp += 24;
			}
			if (s.in(mx, my, x, y, 350, 17)) {
				java.util.List<Text> tip = new java.util.ArrayList<>();
				tip.add(Text.translatable(t.key()));
				tip.add(Text.translatable("ui.wheelislands.unit_stats", (int) t.health, (int) t.damage, (int) t.armor, String.format("%.2f", t.speed)).styled(st -> st.withColor(0xAAAAAA)));
				tip.add(Text.translatable("ui.wheelislands.unit_train", t.trainSeconds, t.upkeepFood(), t.upkeepGold()).styled(st -> st.withColor(0xAAAAAA)));
				tip.add(Text.translatable("unit.wheelislands." + t.name().toLowerCase() + ".desc").styled(st -> st.withColor(0xFFE9B5)));
				if (t.needsArsenal) tip.add(Text.translatable("ui.wheelislands.needs_arsenal").styled(st -> st.withColor(0xFF7777)));
				s.tip(tip);
			}
		}
		// queue
		int qy = s.cy + 172;
		s.txt(c, Text.translatable("ui.wheelislands.queue"), x, qy, Draw.INK);
		NbtList q = k.getList("queue", NbtElement.COMPOUND_TYPE);
		if (q.isEmpty()) s.txt(c, Text.translatable("ui.wheelislands.queue_empty"), x + 4, qy + 14, Draw.INK_LIGHT);
		for (int i = 0; i < q.size() && i < 5; i++) {
			NbtCompound it = q.getCompound(i);
			UnitType t = UnitType.of(it.getInt("type"));
			c.drawItem(ICONS[t.ordinal()], x, qy + 12 + i * 18);
			s.txt(c, Text.translatable(t.key()).append(" x" + it.getInt("count")), x + 20, qy + 16 + i * 18, Draw.INK);
			Draw.bar(c, x + 170, qy + 15 + i * 18, 90, 8, i == 0 ? it.getDouble("progress") / Math.max(1, it.getInt("total")) : 0, 0xFF3F8F3F);
		}
		// selection toggles + orders
		int sx = x + 300, sy = s.cy + 172;
		s.txt(c, Text.translatable("ui.wheelislands.selection"), sx, sy, Draw.INK);
		int mask = k.getInt("selection");
		for (int i = 0; i < UnitType.COUNT; i++) {
			int ix = sx + i * 36, iy = sy + 12;
			boolean on = (mask & (1 << i)) != 0;
			c.fill(ix - 1, iy - 1, ix + 19, iy + 19, on ? Draw.GOLD : Draw.WOOD_DARK);
			c.fill(ix, iy, ix + 18, iy + 18, on ? 0xFFEBD28A : 0xFF9C8A62);
			c.drawItem(ICONS[i], ix + 1, iy + 1);
			if (s.in(mx, my, ix, iy, 18, 18)) s.tip(KingdomScreen.tr(UnitType.of(i).key()), KingdomScreen.tr("ui.wheelislands.toggle_select"));
		}
		s.txt(c, Text.translatable("ui.wheelislands.orders"), sx, s.cy + 270 + 8, Draw.INK);
		s.txt(c, Text.translatable("ui.wheelislands.orders_help"), x, s.cy + 270 + 8, Draw.INK_LIGHT);
		// deployed units
		int uy = s.cy + 270 + 64;
		s.txt(c, Text.translatable("ui.wheelislands.units"), x, s.cy + 282, Draw.INK);
		NbtList units = k.getList("units", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < units.size() && i < 7; i++) {
			NbtCompound u = units.getCompound(i);
			s.txt(c, Text.translatable(UnitType.of(u.getInt("type")).key()).append(" " + u.getInt("hp") + "hp @" + u.getInt("x") + "," + u.getInt("z") + " ").append(Text.translatable(CommandType.of(u.getInt("cmd")).key())), x + 4, s.cy + 294 + i * 11, Draw.INK);
		}
	}

	@Override
	public boolean mouseClicked(KingdomScreen s, double mx, double my, int button) {
		if (!ClientState.hasKingdom() || button != 0) return false;
		int sx = s.cx + 4 + 300, sy = s.cy + 172;
		for (int i = 0; i < UnitType.COUNT; i++) {
			int ix = sx + i * 36, iy = sy + 12;
			if (s.in(mx, my, ix, iy, 18, 18)) {
				NbtCompound n = ClientState.action("select");
				n.putInt("mask", ClientState.k().getInt("selection") ^ (1 << i));
				s.send(n);
				return true;
			}
		}
		return false;
	}
}
