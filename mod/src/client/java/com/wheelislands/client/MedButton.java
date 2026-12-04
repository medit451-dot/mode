package com.wheelislands.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Leather-and-gold button with hover highlight. */
public class MedButton extends ButtonWidget {
	public int accent = 0;

	public MedButton(int x, int y, int w, int h, Text label, PressAction action) {
		super(x, y, w, h, label, action, DEFAULT_NARRATION_SUPPLIER);
	}

	@Override
	public void renderButton(DrawContext c, int mx, int my, float delta) {
		boolean hov = isHovered() && active;
		int x = getX(), y = getY();
		int border = !active ? 0xFF5F5340 : hov ? Draw.GOLD : Draw.GOLD_DARK;
		int top = !active ? 0xFF8F836A : hov ? 0xFF8A5A30 : (accent != 0 ? accent : 0xFF6A4528);
		int bot = !active ? 0xFF776B55 : hov ? 0xFF603A1E : (accent != 0 ? Draw.alpha(accent, 1f) - 0x00181818 : 0xFF4A2F1A);
		c.fill(x, y, x + width, y + height, 0xFF1E130A);
		c.fill(x + 1, y + 1, x + width - 1, y + height - 1, border);
		c.fillGradient(x + 2, y + 2, x + width - 2, y + height - 2, top, bot);
		var tr = MinecraftClient.getInstance().textRenderer;
		Text msg = getMessage();
		int tw = tr.getWidth(msg);
		int col = active ? 0xFFFFF1CC : 0xFFB5A98C;
		if (tw > width - 4) {
			String s = tr.trimToWidth(msg.getString(), width - 8) + "..";
			c.drawText(tr, s, x + 3, y + (height - 8) / 2, col, true);
		} else {
			c.drawText(tr, msg, x + (width - tw) / 2, y + (height - 8) / 2, col, true);
		}
	}
}
