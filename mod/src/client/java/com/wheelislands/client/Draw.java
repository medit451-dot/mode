package com.wheelislands.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

/** Medieval style drawing helpers (parchment, wood, gold) used by every screen. */
public final class Draw {
	public static final int PARCH = 0xFFEBDBAA, PARCH_DARK = 0xFFC8B07A, INK = 0xFF3B2A14, INK_LIGHT = 0xFF6B5330;
	public static final int GOLD = 0xFFD4A84B, GOLD_DARK = 0xFF8B6B2A, WOOD = 0xFF4A3322, WOOD_DARK = 0xFF2A1B10;
	public static final int GOOD = 0xFF2E7D32, BAD = 0xFFB3261E, BLUE = 0xFF1E5AA8;

	private Draw() {
	}

	/** Framed parchment panel with gold border and corner ornaments. */
	public static void panel(DrawContext c, int x, int y, int w, int h) {
		c.fill(x, y, x + w, y + h, WOOD_DARK);
		c.fill(x + 1, y + 1, x + w - 1, y + h - 1, GOLD_DARK);
		c.fill(x + 2, y + 2, x + w - 2, y + h - 2, GOLD);
		c.fill(x + 3, y + 3, x + w - 3, y + h - 3, WOOD);
		c.fillGradient(x + 5, y + 5, x + w - 5, y + h - 5, PARCH, PARCH_DARK);
		for (int i = 0; i < 2; i++) {
			int ox = i == 0 ? x + 1 : x + w - 6, oy = y + 1;
			c.fill(ox, oy, ox + 5, oy + 5, GOLD);
			c.fill(ox + 1, oy + 1, ox + 4, oy + 4, WOOD_DARK);
			int by = y + h - 6;
			c.fill(ox, by, ox + 5, by + 5, GOLD);
			c.fill(ox + 1, by + 1, ox + 4, by + 4, WOOD_DARK);
		}
	}

	/** Flat inset area (lists, cards) in a slightly darker parchment. */
	public static void inset(DrawContext c, int x, int y, int w, int h) {
		c.fill(x, y, x + w, y + h, 0xFF7A6238);
		c.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFD9C592);
	}

	public static void bar(DrawContext c, int x, int y, int w, int h, double frac, int color) {
		frac = Math.max(0, Math.min(1, frac));
		c.fill(x, y, x + w, y + h, 0xFF2A1B10);
		c.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF8F7C52);
		int fw = (int) Math.round((w - 2) * frac);
		if (fw > 0) c.fill(x + 1, y + 1, x + 1 + fw, y + h - 1, color);
	}

	public static int alpha(int argb, float a) {
		int al = Math.max(0, Math.min(255, (int) (((argb >>> 24) & 255) * a)));
		return (al << 24) | (argb & 0xFFFFFF);
	}

	public static int rgb(int rgb) {
		return 0xFF000000 | (rgb & 0xFFFFFF);
	}

	/** Ring segment (a0..a1 in degrees, mathematical orientation: 0 = right, 90 = up on screen). */
	public static void sector(DrawContext c, float cx, float cy, float r0, float r1, double a0, double a1, int argb) {
		int steps = Math.max(2, (int) Math.ceil(Math.abs(a1 - a0) / 6.0));
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShader(GameRenderer::getPositionColorProgram);
		BufferBuilder bb = Tessellator.getInstance().getBuffer();
		bb.begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
		Matrix4f m = c.getMatrices().peek().getPositionMatrix();
		int a = argb >>> 24 & 255, r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
		for (int i = 0; i <= steps; i++) {
			double ang = Math.toRadians(a0 + (a1 - a0) * i / steps);
			float cs = (float) Math.cos(ang), sn = (float) Math.sin(ang);
			bb.vertex(m, cx + cs * r0, cy - sn * r0, 0).color(r, g, b, a).next();
			bb.vertex(m, cx + cs * r1, cy - sn * r1, 0).color(r, g, b, a).next();
		}
		Tessellator.getInstance().draw();
		RenderSystem.disableBlend();
	}

	public static void line(DrawContext c, int x0, int y0, int x1, int y1, int color) {
		int dx = x1 - x0, dy = y1 - y0;
		int n = Math.max(Math.abs(dx), Math.abs(dy));
		if (n == 0) {
			c.fill(x0, y0, x0 + 1, y0 + 1, color);
			return;
		}
		for (int i = 0; i <= n; i += 2) {
			int x = x0 + dx * i / n, y = y0 + dy * i / n;
			c.fill(x, y, x + 2, y + 2, color);
		}
	}

	public static String time(long ticks) {
		long s = Math.max(0, ticks) / 20;
		return String.format("%d:%02d", s / 60, s % 60);
	}
}
