package com.wheelislands.client.tabs;

import com.wheelislands.client.ClientState;
import com.wheelislands.client.Draw;
import com.wheelislands.client.KingdomScreen;
import com.wheelislands.data.WheelEvent;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

/** 2D view of the Wheel: the same server-driven rotation as the physical wheel, spin button, events and history. */
public class WheelTab implements KingdomScreen.Tab {
	private int selected = -1;

	@Override
	public void init(KingdomScreen s) {
		NbtCompound w = ClientState.snap.getCompound("wheel");
		long now = s.mc().world == null ? 0 : s.mc().world.getTime();
		boolean ready = w.getBoolean("present") && !w.getBoolean("spinning") && now >= w.getLong("cooldownEnd") && ClientState.hasKingdom();
		s.btn("ui.wheelislands.spin", s.cx + 312, s.cy + 4, 170, 22, () -> s.send("spin")).active = ready;
	}

	@Override
	public int refreshTicks() {
		return 20;
	}

	private double angle(NbtCompound w, long now, float delta) {
		if (w.getBoolean("spinning") && now < w.getLong("spinEnd")) {
			double t = (now + delta - w.getLong("spinStart")) / Math.max(1.0, w.getLong("spinEnd") - w.getLong("spinStart"));
			t = Math.max(0, Math.min(1, t));
			double u = t * t * (3 - 2 * t);
			double inv = 1 - u;
			return w.getDouble("startAngle") + w.getDouble("total") * (1 - inv * inv * inv);
		}
		return w.getDouble("angle");
	}

	@Override
	public void render(KingdomScreen s, DrawContext c, int mx, int my, float delta) {
		NbtCompound w = ClientState.snap.getCompound("wheel");
		long now = s.mc().world == null ? 0 : s.mc().world.getTime();
		int ccx = s.cx + 150, ccy = s.cy + 168;
		float rOut = 128, rHub = 30;
		double ang = angle(w, now, delta);
		boolean spinning = w.getBoolean("spinning") && now < w.getLong("spinEnd");
		int result = w.getInt("result");
		// rim
		Draw.sector(c, ccx, ccy, rOut, rOut + 9, 0, 360, 0xFF8B5A2B);
		Draw.sector(c, ccx, ccy, rOut + 5, rOut + 9, 0, 360, 0xFFB87333);
		for (int i = 0; i < 16; i++) {
			double a0 = ang + i * 22.5, a1 = a0 + 22.5;
			int rgb = WheelEvent.of(i).color;
			boolean hot = !spinning && i == result && w.getInt("result") >= 0;
			int col = Draw.rgb(rgb);
			if (!hot) col = Draw.alpha(col, 1f) - 0x00202020;
			Draw.sector(c, ccx, ccy, rHub, rOut, a0 + 0.6, a1 - 0.6, col);
			if (hot) Draw.sector(c, ccx, ccy, rOut - 4, rOut, a0 + 0.6, a1 - 0.6, 0xFFFFFFFF);
			Draw.sector(c, ccx, ccy, rHub, rOut, a0 - 0.7, a0 + 0.7, 0xFF3A2410);
			double mid = Math.toRadians(a0 + 11.25);
			float ix = (float) (ccx + Math.cos(mid) * 88), iy = (float) (ccy - Math.sin(mid) * 88);
			c.getMatrices().push();
			c.getMatrices().translate(ix - 12, iy - 12, 0);
			c.getMatrices().scale(1.5f, 1.5f, 1f);
			c.drawItem(new ItemStack(WheelEvent.of(i).icon), 0, 0);
			c.getMatrices().pop();
		}
		Draw.sector(c, ccx, ccy, 0, rHub, 0, 360, 0xFFB87333);
		Draw.sector(c, ccx, ccy, 0, rHub - 8, 0, 360, 0xFFE8C060);
		Draw.sector(c, ccx, ccy, 0, 6, 0, 360, 0xFF4A3322);
		// pointer
		Draw.sector(c, ccx, ccy, rOut - 6, rOut + 18, 87, 93, 0xFFE03030);
		Draw.sector(c, ccx, ccy, rOut + 12, rOut + 20, 83, 97, 0xFFE03030);

		// status panel
		int px = s.cx + 312;
		boolean cd = now < w.getLong("cooldownEnd");
		Text status = !w.getBoolean("present") ? Text.translatable("ui.wheelislands.wheel_absent")
				: spinning ? Text.translatable("ui.wheelislands.wheel_spinning")
				: cd ? Text.translatable("ui.wheelislands.wheel_cooldown", Draw.time(w.getLong("cooldownEnd") - now))
				: Text.translatable("ui.wheelislands.wheel_ready");
		s.txt(c, status, px, s.cy + 32, spinning ? Draw.BLUE : cd ? Draw.BAD : Draw.GOOD);
		s.txt(c, Text.translatable("ui.wheelislands.wheel_cost", w.getInt("cost")), px, s.cy + 44, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.wheel_help"), px, s.cy + 56, Draw.INK_LIGHT);

		int y = s.cy + 74;
		s.txt(c, Text.translatable("ui.wheelislands.active_events"), px, y, Draw.INK);
		NbtList act = w.getList("active", NbtElement.COMPOUND_TYPE);
		if (act.isEmpty()) s.txt(c, Text.translatable("ui.wheelislands.none"), px + 4, y + 12, Draw.INK_LIGHT);
		for (int i = 0; i < act.size() && i < 3; i++) {
			NbtCompound a = act.getCompound(i);
			WheelEvent e = WheelEvent.of(a.getInt("event"));
			c.drawItem(new ItemStack(e.icon), px, y + 10 + i * 20);
			s.txt(c, Text.translatable(e.key()), px + 20, y + 12 + i * 20, Draw.INK);
			s.txt(c, Draw.time(a.getLong("end") - now) + "  " + a.getString("by"), px + 20, y + 21 + i * 20, Draw.INK_LIGHT);
			if (s.in(mx, my, px, y + 10 + i * 20, 260, 20)) s.tip(KingdomScreen.tr(e.key() + ".desc"));
		}
		y += 78;
		s.txt(c, Text.translatable("ui.wheelislands.history"), px, y, Draw.INK);
		NbtList his = w.getList("history", NbtElement.COMPOUND_TYPE);
		if (his.isEmpty()) s.txt(c, Text.translatable("ui.wheelislands.none"), px + 4, y + 12, Draw.INK_LIGHT);
		for (int i = 0; i < his.size() && i < 6; i++) {
			NbtCompound h = his.getCompound(i);
			WheelEvent e = WheelEvent.of(h.getInt("event"));
			c.drawItem(new ItemStack(e.icon), px, y + 10 + i * 17);
			s.txt(c, Text.translatable(e.key()).append(" - " + h.getString("by")), px + 20, y + 14 + i * 17, Draw.INK);
		}
		// selected sector info
		y += 118;
		if (selected >= 0) {
			WheelEvent e = WheelEvent.of(selected);
			s.txt(c, Text.translatable(e.key()), px, y, Draw.INK);
			double mult = 1.0;
			String cfg = ClientState.snap.getCompound("cfg").getString("eventDurationMultiplier");
			if (cfg.startsWith("d:")) {
				try {
					mult = Double.parseDouble(cfg.substring(2));
				} catch (NumberFormatException ignored) {
				}
			}
			s.txt(c, Text.translatable("ui.wheelislands.event_duration", String.format("%.1f", e.baseSeconds * mult / 60.0)), px + 130, y, Draw.INK_LIGHT);
			int ly = y + 11;
			for (OrderedText line : s.mc().textRenderer.wrapLines(Text.translatable(e.key() + ".desc"), 270)) {
				c.drawText(s.mc().textRenderer, line, px, ly, Draw.INK_LIGHT, false);
				ly += 10;
			}
			for (OrderedText line : s.mc().textRenderer.wrapLines(Text.translatable("ui.wheelislands.event_condition", Text.translatable(e.key() + ".cond")), 270)) {
				c.drawText(s.mc().textRenderer, line, px, ly, 0xFF5A4A9A, false);
				ly += 10;
			}
		} else {
			s.txt(c, Text.translatable("ui.wheelislands.wheel_click_hint"), px, y, Draw.INK_LIGHT);
		}
		// hover on wheel
		int hov = sectorAt(mx, my, ccx, ccy, rHub, rOut, ang);
		if (hov >= 0) s.tip(KingdomScreen.tr(WheelEvent.of(hov).key()));
	}

	private int sectorAt(double mx, double my, int ccx, int ccy, float r0, float r1, double ang) {
		double dx = mx - ccx, dy = ccy - my;
		double d = Math.sqrt(dx * dx + dy * dy);
		if (d < r0 || d > r1) return -1;
		double a = Math.toDegrees(Math.atan2(dy, dx));
		double rel = ((a - ang) % 360 + 360) % 360;
		return (int) (rel / 22.5) % 16;
	}

	@Override
	public boolean mouseClicked(KingdomScreen s, double mx, double my, int button) {
		NbtCompound w = ClientState.snap.getCompound("wheel");
		long now = s.mc().world == null ? 0 : s.mc().world.getTime();
		int idx = sectorAt(mx, my, s.cx + 150, s.cy + 168, 30, 128, angle(w, now, 0));
		if (idx >= 0) {
			selected = idx;
			return true;
		}
		return false;
	}
}
