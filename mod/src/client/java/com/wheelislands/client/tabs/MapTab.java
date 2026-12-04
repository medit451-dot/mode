package com.wheelislands.client.tabs;

import com.wheelislands.client.ClientState;
import com.wheelislands.client.Draw;
import com.wheelislands.client.KingdomScreen;
import com.wheelislands.data.Rel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Interactive archipelago map: zoom, pan, territory ownership colours, capitals, ports, armies, routes. */
public class MapTab implements KingdomScreen.Tab {
	private static NativeImageBackedTexture tex;
	private static Identifier texId;
	private static final int[] PALETTE = {
			0xFF1F3F7A, 0xFF3A78B0, 0xFFE0D197, 0xFF86C26B, 0xFF3F8F4A, 0xFF8A8478, 0xFFF3F7FA,
			0xFF2F8F3A, 0xFFE3C878, 0xFFA060B0, 0xFF4FA040, 0xFF9A9A9A};

	private double scale = 0.16, offX, offZ;
	private boolean centered, dragging, moved;
	private long selected = Long.MIN_VALUE;
	private int ax, ay, aw, ah;
	private final Map<Long, Integer> plotIdx = new HashMap<>();
	private final Map<Integer, Integer> kRel = new HashMap<>(), kColor = new HashMap<>();
	private final Map<Integer, String> kName = new HashMap<>();

	@Override
	public void init(KingdomScreen s) {
		aw = s.cw - 156;
		ah = s.ch;
		ax = s.cx;
		ay = s.cy;
		int rx = s.cx + aw + 8;
		s.btn(Text.literal("+"), rx, s.cy, 68, 18, () -> zoom(1.4, ax + aw / 2.0, ay + ah / 2.0));
		s.btn(Text.literal("-"), rx + 72, s.cy, 68, 18, () -> zoom(1 / 1.4, ax + aw / 2.0, ay + ah / 2.0));
		s.btn("ui.wheelislands.map_me", rx, s.cy + 22, 68, 18, () -> {
			var p = s.mc().player;
			if (p != null) {
				offX = p.getX();
				offZ = p.getZ();
			}
		});
		s.btn("ui.wheelislands.map_wheel", rx + 72, s.cy + 22, 68, 18, () -> {
			offX = ClientState.map.getInt("wx");
			offZ = ClientState.map.getInt("wz");
		});
		if (!centered) {
			var p = s.mc().player;
			offX = p != null ? p.getX() : 0;
			offZ = p != null ? p.getZ() : 0;
			centered = true;
		}
		rebuild();
	}

	private void rebuild() {
		NbtCompound m = ClientState.map;
		plotIdx.clear();
		int[] px = m.getIntArray("px"), pz = m.getIntArray("pz");
		for (int i = 0; i < px.length && i < pz.length; i++) plotIdx.put(((long) px[i] << 32) ^ (pz[i] & 0xFFFFFFFFL), i);
		kRel.clear();
		kColor.clear();
		kName.clear();
		for (NbtElement e : m.getList("kingdoms", NbtElement.COMPOUND_TYPE)) {
			NbtCompound k = (NbtCompound) e;
			kRel.put(k.getInt("id"), k.getInt("rel"));
			kColor.put(k.getInt("id"), k.getInt("color"));
			kName.put(k.getInt("id"), k.getString("name"));
		}
	}

	@Override
	public void onMap(KingdomScreen s) {
		rebuild();
	}

	@Override
	public int refreshTicks() {
		return 20;
	}

	private void zoom(double f, double mx, double my) {
		double wx = offX + (mx - (ax + aw / 2.0)) / scale;
		double wz = offZ + (my - (ay + ah / 2.0)) / scale;
		scale = Math.max(0.03, Math.min(3.0, scale * f));
		offX = wx - (mx - (ax + aw / 2.0)) / scale;
		offZ = wz - (my - (ay + ah / 2.0)) / scale;
	}

	private int sx(double wx) {
		return (int) Math.round(ax + aw / 2.0 + (wx - offX) * scale);
	}

	private int sy(double wz) {
		return (int) Math.round(ay + ah / 2.0 + (wz - offZ) * scale);
	}

	private double wx(double mx) {
		return offX + (mx - (ax + aw / 2.0)) / scale;
	}

	private double wz(double my) {
		return offZ + (my - (ay + ah / 2.0)) / scale;
	}

	/** Releases the dynamic map texture (GPU memory) and forgets it so it is re-created on demand. */
	public static void closeTexture() {
		if (tex != null) {
			tex.close();
			tex = null;
		}
		texId = null;
		if (ClientState.mask != null) ClientState.maskChanged = true;
	}

	private void ensureTexture() {
		if (ClientState.mask == null) return;
		if (tex != null && !ClientState.maskChanged) return;
		int n = ClientState.maskN;
		if (n <= 0 || ClientState.mask.length < n * n) return;
		NativeImage img = new NativeImage(NativeImage.Format.RGBA, n, n, false);
		for (int y = 0; y < n; y++) {
			for (int x = 0; x < n; x++) {
				int code = Math.min(PALETTE.length - 1, ClientState.mask[y * n + x]);
				int argb = PALETTE[code];
				int abgr = (argb & 0xFF00FF00) | ((argb & 0xFF) << 16) | ((argb >> 16) & 0xFF);
				img.setColor(x, y, abgr);
			}
		}
		if (tex != null) tex.close();
		tex = new NativeImageBackedTexture(img);
		texId = MinecraftClient.getInstance().getTextureManager().registerDynamicTexture("wheelislands_map", tex);
		ClientState.maskChanged = false;
	}

	private int relColor(int owner) {
		int rel = kRel.getOrDefault(owner, 0);
		if (rel == -1) return 0xFF3FD04F;
		if (rel == Rel.ALLIANCE.ordinal()) return 0xFF4F8FFF;
		if (rel == Rel.WAR.ordinal()) return 0xFFE04040;
		return 0xFFA8A8A8;
	}

	@Override
	public void render(KingdomScreen s, DrawContext c, int mx, int my, float delta) {
		NbtCompound m = ClientState.map;
		c.fill(ax - 1, ay - 1, ax + aw + 1, ay + ah + 1, Draw.WOOD_DARK);
		c.fill(ax, ay, ax + aw, ay + ah, 0xFF1F3F7A);
		c.enableScissor(ax, ay, ax + aw, ay + ah);
		if (!m.getBoolean("layout")) {
			s.txtc(c, Text.translatable("ui.wheelislands.no_layout"), ax + aw / 2, ay + ah / 2, 0xFFFFFFFF);
		} else {
			ensureTexture();
			int n = m.getInt("n"), cell = m.getInt("cell"), origin = m.getInt("origin");
			if (texId != null && n > 0) {
				int x0 = sx(origin), y0 = sy(origin);
				int w = Math.max(1, sx(origin + (double) n * cell) - x0), h = Math.max(1, sy(origin + (double) n * cell) - y0);
				c.drawTexture(texId, x0, y0, w, h, 0, 0, n, n, n, n);
			}
			// island names
			for (NbtElement e : m.getList("islands", NbtElement.COMPOUND_TYPE)) {
				NbtCompound i = (NbtCompound) e;
				String key = com.wheelislands.world.IslandLayout.KEYS[Math.max(0, Math.min(6, i.getInt("i")))];
				Text name = Text.translatable("island.wheelislands." + key);
				int x = sx(i.getInt("x")), y = sy(i.getInt("z") - i.getInt("r") * 1.05);
				c.drawText(s.mc().textRenderer, name, x - s.mc().textRenderer.getWidth(name) / 2, y - 10, 0xFFFFFFFF, true);
			}
			int plot = Math.max(1, m.getInt("plot"));
			int[] px = m.getIntArray("px"), pz = m.getIntArray("pz"), ow = m.getIntArray("owner"), fl = m.getIntArray("flags"), cp = m.getIntArray("capture");
			long now = s.mc().world == null ? 0 : s.mc().world.getTime();
			// Guard every parallel array: a mismatched server payload must never crash the client.
			int plots = Math.min(Math.min(px.length, pz.length), Math.min(Math.min(ow.length, fl.length), cp.length));
			for (int i = 0; i < plots; i++) {
				int x1 = sx((double) px[i] * plot), y1 = sy((double) pz[i] * plot);
				int x2 = sx((double) (px[i] + 1) * plot), y2 = sy((double) (pz[i] + 1) * plot);
				if (x2 < ax || x1 > ax + aw || y2 < ay || y1 > ay + ah) continue;
				int rc = relColor(ow[i]);
				c.fill(x1, y1, x2, y2, Draw.alpha(rc, 0.42f));
				int kc = Draw.rgb(kColor.getOrDefault(ow[i], 0xFFFFFF));
				c.drawBorder(x1, y1, Math.max(2, x2 - x1), Math.max(2, y2 - y1), kc);
				boolean cap = (fl[i] & 1) != 0;
				if (cap) {
					int cxp = (x1 + x2) / 2, cyp = (y1 + y2) / 2;
					c.fill(cxp - 3, cyp - 3, cxp + 4, cyp + 4, Draw.WOOD_DARK);
					c.fill(cxp - 2, cyp - 2, cxp + 3, cyp + 3, Draw.GOLD);
					c.fill(cxp - 1, cyp - 4, cxp + 2, cyp - 3, Draw.GOLD);
				} else if (scale > 0.35) {
					int cxp = (x1 + x2) / 2, cyp = (y1 + y2) / 2;
					c.fill(cxp - 1, cyp - 1, cxp + 2, cyp + 2, 0xFFFFFFFF);
				}
				if ((fl[i] & 2) != 0) {
					boolean blink = (now / 6) % 2 == 0;
					c.drawBorder(x1 + 1, y1 + 1, Math.max(2, x2 - x1 - 2), Math.max(2, y2 - y1 - 2), blink ? 0xFFFF3030 : 0xFFFFD030);
					int bw = Math.max(6, x2 - x1 - 4);
					Draw.bar(c, x1 + 2, y2 - 6, bw, 4, cp[i] / 100.0, 0xFFE04040);
				}
				if (plotKey(px[i], pz[i]) == selected) c.drawBorder(x1 - 1, y1 - 1, Math.max(2, x2 - x1) + 2, Math.max(2, y2 - y1) + 2, 0xFFFFFFFF);
			}
			// trade routes
			for (NbtElement e : m.getList("routes", NbtElement.COMPOUND_TYPE)) {
				NbtCompound r = (NbtCompound) e;
				Draw.line(c, sx(r.getInt("ax")), sy(r.getInt("az")), sx(r.getInt("bx")), sy(r.getInt("bz")), 0xFFFFD040);
			}
			// ports / towers
			int[] portX = m.getIntArray("portX"), portZ = m.getIntArray("portZ");
			for (int i = 0; i < portX.length && i < portZ.length; i++) {
				int x = sx(portX[i]), y = sy(portZ[i]);
				c.fill(x - 3, y - 3, x + 4, y + 4, 0xFF10285A);
				c.fill(x - 2, y - 2, x + 3, y + 3, 0xFF58B0FF);
			}
			int[] towX = m.getIntArray("towX"), towZ = m.getIntArray("towZ");
			for (int i = 0; i < towX.length && i < towZ.length; i++) {
				int x = sx(towX[i]), y = sy(towZ[i]);
				c.fill(x - 2, y - 2, x + 3, y + 3, 0xFF202020);
				c.fill(x - 1, y - 1, x + 2, y + 2, 0xFFD0D0D0);
			}
			// wheel
			int wxs = sx(m.getInt("wx")), wys = sy(m.getInt("wz"));
			c.fill(wxs - 5, wys - 5, wxs + 6, wys + 6, Draw.WOOD_DARK);
			c.fill(wxs - 4, wys - 4, wxs + 5, wys + 5, Draw.GOLD);
			c.fill(wxs - 1, wys - 1, wxs + 2, wys + 2, Draw.WOOD_DARK);
			// armies
			int[] ux = m.getIntArray("ux"), uz = m.getIntArray("uz"), uk = m.getIntArray("uk");
			for (int i = 0; i < ux.length && i < uz.length && i < uk.length; i++) {
				int x = sx(ux[i]), y = sy(uz[i]);
				c.fill(x - 2, y - 2, x + 2, y + 2, 0xFF000000);
				c.fill(x - 1, y - 1, x + 1, y + 1, Draw.rgb(kColor.getOrDefault(uk[i], 0xFFFFFF)));
			}
			// player
			var p = s.mc().player;
			if (p != null) {
				int x = sx(p.getX()), y = sy(p.getZ());
				c.fill(x - 3, y - 3, x + 4, y + 4, 0xFF000000);
				c.fill(x - 2, y - 2, x + 3, y + 3, 0xFFFFFFFF);
			}
		}
		c.disableScissor();

		// hover tooltip
		if (s.in(mx, my, ax, ay, aw, ah) && m.getBoolean("layout")) {
			int plot = Math.max(1, m.getInt("plot"));
			int ppx = Math.floorDiv((int) wx(mx), plot), ppz = Math.floorDiv((int) wz(my), plot);
			Integer idx = plotIdx.get(plotKey(ppx, ppz));
			if (idx != null) {
				int owner = m.getIntArray("owner")[idx];
				s.tip(kName.getOrDefault(owner, "?"), KingdomScreen.tr("ui.wheelislands.map_plot", ppx, ppz) + (((m.getIntArray("flags")[idx] & 1) != 0) ? " \u2605" : ""));
			} else {
				s.tip(KingdomScreen.tr("ui.wheelislands.map_coords", (int) wx(mx), (int) wz(my)));
			}
		}

		// side panel
		int rx = s.cx + aw + 8;
		int y = s.cy + 48;
		s.txt(c, Text.translatable("ui.wheelislands.map_selected"), rx, y, Draw.INK);
		Integer idx = plotIdx.get(selected);
		if (idx == null) {
			s.txt(c, Text.translatable("ui.wheelislands.map_none"), rx, y + 12, Draw.INK_LIGHT);
		} else {
			int owner = m.getIntArray("owner")[idx];
			s.txt(c, Text.literal(kName.getOrDefault(owner, "?")), rx, y + 12, Draw.rgb(kColor.getOrDefault(owner, 0)) | 0xFF000000 & 0xFF000000);
			int rel = kRel.getOrDefault(owner, 0);
			s.txt(c, rel == -1 ? Text.translatable("ui.wheelislands.map_own") : Text.translatable(Rel.of(rel).key()), rx, y + 24, Draw.INK_LIGHT);
			s.txt(c, Text.translatable("ui.wheelislands.map_plot", m.getIntArray("px")[idx], m.getIntArray("pz")[idx]), rx, y + 36, Draw.INK_LIGHT);
			if ((m.getIntArray("flags")[idx] & 1) != 0) s.txt(c, Text.translatable("ui.wheelislands.map_capital"), rx, y + 48, Draw.INK);
			int cap = m.getIntArray("capture")[idx];
			if (cap > 0) {
				s.txt(c, Text.translatable("ui.wheelislands.map_capture", cap), rx, y + 60, Draw.BAD);
				Draw.bar(c, rx, y + 72, 140, 6, cap / 100.0, 0xFFE04040);
			}
		}
		int ly = s.cy + s.ch - 112;
		legend(s, c, rx, ly, 0xFF3FD04F, "ui.wheelislands.legend_own");
		legend(s, c, rx, ly + 14, 0xFFE04040, "ui.wheelislands.legend_enemy");
		legend(s, c, rx, ly + 28, 0xFF4F8FFF, "ui.wheelislands.legend_ally");
		legend(s, c, rx, ly + 42, 0xFFA8A8A8, "ui.wheelislands.legend_neutral");
		s.txt(c, Text.translatable("ui.wheelislands.map_hint1"), rx, ly + 60, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.map_hint2"), rx, ly + 72, Draw.INK_LIGHT);
		s.txt(c, Text.translatable("ui.wheelislands.map_hint3"), rx, ly + 84, Draw.INK_LIGHT);
	}

	private void legend(KingdomScreen s, DrawContext c, int x, int y, int color, String key) {
		c.fill(x, y, x + 10, y + 10, Draw.WOOD_DARK);
		c.fill(x + 1, y + 1, x + 9, y + 9, color);
		s.txt(c, Text.translatable(key), x + 14, y + 1, Draw.INK);
	}

	private static long plotKey(int px, int pz) {
		return ((long) px << 32) ^ (pz & 0xFFFFFFFFL);
	}

	@Override
	public boolean mouseClicked(KingdomScreen s, double mx, double my, int button) {
		if (!s.in(mx, my, ax, ay, aw, ah)) return false;
		if (button == 0) {
			dragging = true;
			moved = false;
			return true;
		}
		if (button == 1 && ClientState.map.getBoolean("layout")) {
			NbtCompound n = ClientState.action("command");
			n.putInt("cmd", com.wheelislands.logic.CommandType.MOVE.ordinal());
			n.putBoolean("hasPos", true);
			n.putInt("x", (int) wx(mx));
			n.putInt("z", (int) wz(my));
			s.send(n);
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(KingdomScreen s, double mx, double my, int button, double dx, double dy) {
		if (!dragging) return false;
		if (Math.abs(dx) + Math.abs(dy) > 0.5) moved = true;
		offX -= dx / scale;
		offZ -= dy / scale;
		return true;
	}

	@Override
	public boolean mouseReleased(KingdomScreen s, double mx, double my, int button) {
		if (dragging && button == 0) {
			dragging = false;
			if (!moved && s.in(mx, my, ax, ay, aw, ah)) {
				int plot = Math.max(1, ClientState.map.getInt("plot"));
				selected = plotKey(Math.floorDiv((int) wx(mx), plot), Math.floorDiv((int) wz(my), plot));
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(KingdomScreen s, double mx, double my, double amount) {
		if (!s.in(mx, my, ax, ay, aw, ah)) return false;
		zoom(amount > 0 ? 1.18 : 1 / 1.18, mx, my);
		return true;
	}
}
