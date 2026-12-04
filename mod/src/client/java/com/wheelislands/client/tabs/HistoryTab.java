package com.wheelislands.client.tabs;

import com.wheelislands.client.ClientState;
import com.wheelislands.client.Draw;
import com.wheelislands.client.KingdomScreen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.Text;

import java.text.SimpleDateFormat;
import java.util.Date;

/** Chronicle of diplomacy, wars, captures, trade and wheel events. */
public class HistoryTab implements KingdomScreen.Tab {
	private int scroll = 0;

	@Override
	public void init(KingdomScreen s) {
	}

	public static Text format(NbtCompound e) {
		NbtList args = e.getList("args", NbtElement.STRING_TYPE);
		Object[] a = new Object[args.size()];
		for (int i = 0; i < a.length; i++) {
			String v = args.getString(i);
			a[i] = v.startsWith("$") ? Text.translatable(v.substring(1)) : Text.literal(v);
		}
		return Text.translatable("log.wheelislands." + e.getString("key"), a);
	}

	@Override
	public void render(KingdomScreen s, DrawContext c, int mx, int my, float delta) {
		NbtList log = ClientState.snap.getList("log", NbtElement.COMPOUND_TYPE);
		s.txt(c, Text.translatable("ui.wheelislands.history_header", log.size()), s.cx + 6, s.cy + 4, Draw.INK);
		SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss");
		int rows = (s.ch - 24) / 12;
		for (int i = 0; i < rows; i++) {
			int idx = i + scroll;
			if (idx >= log.size()) break;
			NbtCompound e = log.getCompound(idx);
			int y = s.cy + 20 + i * 12;
			if (i % 2 == 0) c.fill(s.cx + 2, y - 1, s.cx + s.cw - 2, y + 11, 0x15000000);
			s.txt(c, fmt.format(new Date(e.getLong("wall"))), s.cx + 6, y + 1, Draw.INK_LIGHT);
			String line = format(e).getString();
			s.txt(c, s.mc().textRenderer.trimToWidth(line, s.cw - 80), s.cx + 62, y + 1, Draw.INK);
		}
		if (log.isEmpty()) s.txt(c, Text.translatable("ui.wheelislands.none"), s.cx + 10, s.cy + 24, Draw.INK_LIGHT);
	}

	@Override
	public boolean mouseScrolled(KingdomScreen s, double mx, double my, double amount) {
		int n = ClientState.snap.getList("log", NbtElement.COMPOUND_TYPE).size();
		scroll = Math.max(0, Math.min(Math.max(0, n - (s.ch - 24) / 12), scroll - (int) Math.signum(amount) * 3));
		return true;
	}
}
