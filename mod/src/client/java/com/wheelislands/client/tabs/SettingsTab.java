package com.wheelislands.client.tabs;

import com.wheelislands.client.ClientState;
import com.wheelislands.client.Draw;
import com.wheelislands.client.KingdomScreen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** In-game editor for config/wheelislands.json (operators only). Values are applied and saved by the server. */
public class SettingsTab implements KingdomScreen.Tab {
	private static final int ROWS = 14;
	private int scroll = 0;
	private final List<String> keys = new ArrayList<>();

	private static String label(String key) {
		String k = "cfg.wheelislands." + key;
		if (I18n.hasTranslation(k)) return I18n.translate(k);
		StringBuilder sb = new StringBuilder();
		for (char ch : key.toCharArray()) {
			if (Character.isUpperCase(ch)) sb.append(' ');
			sb.append(sb.length() == 0 ? Character.toUpperCase(ch) : ch);
		}
		return sb.toString();
	}

	private static boolean generation(String key) {
		return key.endsWith("IslandSize") || key.equals("islandRingRadius");
	}

	@Override
	public void init(KingdomScreen s) {
		keys.clear();
		NbtCompound cfg = ClientState.snap.getCompound("cfg");
		NbtList order = cfg.getList("_order", NbtElement.STRING_TYPE);
		for (int i = 0; i < order.size(); i++) keys.add(order.getString(i));
		boolean op = ClientState.snap.getBoolean("op");
		for (int i = 0; i < ROWS; i++) {
			int idx = i + scroll;
			if (idx >= keys.size()) break;
			String key = keys.get(idx);
			String raw = cfg.getString(key);
			String type = raw.substring(0, 1);
			String val = raw.substring(2);
			int y = s.cy + 22 + i * 24;
			if (type.equals("b")) {
				s.btn(Text.translatable(val.equals("true") ? "ui.wheelislands.on" : "ui.wheelislands.off"), s.cx + 380, y, 70, 18, () -> {
					NbtCompound n = ClientState.action("cfg");
					n.putString("key", key);
					n.putString("value", String.valueOf(!val.equals("true")));
					s.send(n);
				}).active = op;
			} else {
				String[] cur = {val};
				var f = s.field(s.cx + 380, y + 1, 100, 16, val, 12, v -> cur[0] = v);
				f.setEditable(op);
				s.btn("ui.wheelislands.apply", s.cx + 484, y, 60, 18, () -> {
					NbtCompound n = ClientState.action("cfg");
					n.putString("key", key);
					n.putString("value", cur[0]);
					s.send(n);
				}).active = op;
			}
		}
	}

	@Override
	public int refreshTicks() {
		return 0;
	}

	@Override
	public void render(KingdomScreen s, DrawContext c, int mx, int my, float delta) {
		boolean op = ClientState.snap.getBoolean("op");
		s.txt(c, Text.translatable(op ? "ui.wheelislands.settings_op" : "ui.wheelislands.settings_ro"), s.cx + 6, s.cy + 4, op ? Draw.INK : Draw.BAD);
		s.txt(c, Text.translatable("ui.wheelislands.settings_note"), s.cx + 6, s.cy + 13, Draw.INK_LIGHT);
		for (int i = 0; i < ROWS; i++) {
			int idx = i + scroll;
			if (idx >= keys.size()) break;
			String key = keys.get(idx);
			int y = s.cy + 22 + i * 24;
			c.fill(s.cx + 2, y - 2, s.cx + s.cw - 2, y + 21, i % 2 == 0 ? 0x22000000 : 0x11000000);
			s.txt(c, label(key), s.cx + 8, y + 5, Draw.INK);
			if (generation(key)) s.txt(c, Text.translatable("ui.wheelislands.new_worlds"), s.cx + 290, y + 5, 0xFF8A5A00);
		}
		s.txt(c, scroll + 1 + "-" + Math.min(keys.size(), scroll + ROWS) + " / " + keys.size(), s.cx + s.cw - 70, s.cy + 4, Draw.INK_LIGHT);
	}

	@Override
	public boolean mouseScrolled(KingdomScreen s, double mx, double my, double amount) {
		int ns = Math.max(0, Math.min(Math.max(0, keys.size() - ROWS), scroll - (int) Math.signum(amount) * 2));
		if (ns != scroll) {
			scroll = ns;
			s.rebuild();
		}
		return true;
	}
}
