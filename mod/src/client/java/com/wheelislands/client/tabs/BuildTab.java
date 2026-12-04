package com.wheelislands.client.tabs;

import com.wheelislands.client.ClientState;
import com.wheelislands.client.Draw;
import com.wheelislands.client.KingdomScreen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Catalogue of state buildings and mechanical blocks: what they do and how the economy uses them. */
public class BuildTab implements KingdomScreen.Tab {
	private static final String[] ITEMS = {"town_hall", "barracks", "arsenal", "warehouse", "house", "sawmill", "foundry", "mechanical_farm",
			"port", "signal_tower", "watchtower", "fortress_wall", "fortress_gate", "windmill_generator", "cogwheel"};
	private static ItemStack[] stacks;

	@Override
	public void init(KingdomScreen s) {
		s.btn("ui.wheelislands.claim_here", s.cx + 4, s.cy + 2, 150, 18, () -> s.send("claim"));
	}

	@Override
	public void render(KingdomScreen s, DrawContext c, int mx, int my, float delta) {
		if (stacks == null) {
			stacks = new ItemStack[ITEMS.length];
			for (int i = 0; i < ITEMS.length; i++) stacks[i] = new ItemStack(Registries.ITEM.get(new Identifier("wheelislands", ITEMS[i])));
		}
		int x = s.cx + 4;
		s.txt(c, Text.translatable("ui.wheelislands.build_header"), x + 160, s.cy + 6, Draw.INK_LIGHT);
		for (int i = 0; i < ITEMS.length; i++) {
			int y = s.cy + 26 + i * 24;
			c.fill(x - 2, y - 2, x + 584, y + 21, i % 2 == 0 ? 0x22000000 : 0x11000000);
			c.drawItem(stacks[i], x + 2, y + 1);
			s.txt(c, Text.translatable("block.wheelislands." + ITEMS[i]), x + 26, y + 1, Draw.INK);
			s.txt(c, Text.translatable("build.wheelislands." + ITEMS[i]), x + 26, y + 11, Draw.INK_LIGHT);
		}
		if (!ClientState.hasKingdom()) s.txt(c, Text.translatable("ui.wheelislands.need_kingdom"), x, s.cy + ITEMS.length * 24 + 32, Draw.BAD);
		else s.txt(c, Text.translatable("ui.wheelislands.build_perm_hint"), x, s.cy + ITEMS.length * 24 + 32, Draw.INK_LIGHT);
	}
}
