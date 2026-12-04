package com.wheelislands.client;

import com.wheelislands.client.tabs.ArmyTab;
import com.wheelislands.client.tabs.BuildTab;
import com.wheelislands.client.tabs.DiplomacyTab;
import com.wheelislands.client.tabs.EconomyTab;
import com.wheelislands.client.tabs.HistoryTab;
import com.wheelislands.client.tabs.KingdomTab;
import com.wheelislands.client.tabs.MapTab;
import com.wheelislands.client.tabs.SettingsTab;
import com.wheelislands.client.tabs.TerritoryTab;
import com.wheelislands.client.tabs.WheelTab;
import com.wheelislands.registry.ModItems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The single, tabbed kingdom interface (medieval style). All data comes from the last server snapshot. */
public class KingdomScreen extends Screen {
	public interface Tab {
		void init(KingdomScreen s);

		void render(KingdomScreen s, DrawContext c, int mx, int my, float delta);

		default boolean mouseClicked(KingdomScreen s, double mx, double my, int button) {
			return false;
		}

		default boolean mouseScrolled(KingdomScreen s, double mx, double my, double amount) {
			return false;
		}

		default boolean mouseDragged(KingdomScreen s, double mx, double my, int button, double dx, double dy) {
			return false;
		}

		default boolean mouseReleased(KingdomScreen s, double mx, double my, int button) {
			return false;
		}

		default void tick(KingdomScreen s) {
		}

		default void onMap(KingdomScreen s) {
		}

		/** Seconds between automatic server refreshes (0 = none). */
		default int refreshTicks() {
			return 40;
		}
	}

	public static final String[] TAB_KEYS = {"kingdom", "map", "army", "economy", "diplomacy", "territories", "build", "wheel", "history", "settings"};
	private static ItemStack[] tabIcons;

	public int tab;
	public int x0, y0, tw, th, cx, cy, cw, ch;
	public List<Text> tooltip = new ArrayList<>();
	private int anim = 0;
	private int ticks = 0;
	private final Tab[] tabs = {new KingdomTab(), new MapTab(), new ArmyTab(), new EconomyTab(), new DiplomacyTab(), new TerritoryTab(), new BuildTab(), new WheelTab(), new HistoryTab(), new SettingsTab()};
	private final List<TextFieldWidget> fields = new ArrayList<>();

	public KingdomScreen(int tab) {
		super(Text.translatable("ui.wheelislands.title"));
		this.tab = Math.max(0, Math.min(tabs.length - 1, tab));
	}

	@Override
	protected void init() {
		tw = Math.min(width - 12, 720);
		th = Math.min(height - 12, 430);
		x0 = (width - tw) / 2;
		y0 = (height - th) / 2;
		cx = x0 + 102;
		cy = y0 + 26;
		cw = tw - 110;
		ch = th - 34;
		fields.clear();
		tabs[tab].init(this);
		if (tab == 1) {
			ClientState.send(withMask());
		}
	}

	private static NbtCompound withMask() {
		NbtCompound n = ClientState.action("map");
		n.putBoolean("mask", ClientState.mask == null);
		return n;
	}

	public void rebuild() {
		clearAndInit();
	}

	public Tab current() {
		return tabs[tab];
	}

	public void switchTab(int t) {
		if (t < 0 || t >= tabs.length) return;
		tab = t;
		anim = 0;
		ticks = 0;
		clearAndInit();
		ClientState.request();
	}

	/** New snapshot arrived: rebuild widgets unless the player is typing. */
	public void onData() {
		for (TextFieldWidget f : fields) if (f.isFocused()) return;
		clearAndInit();
	}

	public void onMapData() {
		tabs[tab].onMap(this);
	}

	@Override
	public void tick() {
		anim++;
		ticks++;
		tabs[tab].tick(this);
		int r = tabs[tab].refreshTicks();
		if (r > 0 && ticks % r == 0) {
			if (tab == 1) ClientState.send(withMask());
			ClientState.request();
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	// ------------------------------------------------------------------ helpers for tabs

	public MedButton btn(Text label, int x, int y, int w, int h, Runnable r) {
		MedButton b = new MedButton(x, y, w, h, label, bt -> r.run());
		addDrawableChild(b);
		return b;
	}

	public MedButton btn(String key, int x, int y, int w, int h, Runnable r) {
		return btn(Text.translatable(key), x, y, w, h, r);
	}

	public TextFieldWidget field(int x, int y, int w, int h, String initial, int max, Consumer<String> onChange) {
		TextFieldWidget f = new TextFieldWidget(textRenderer, x, y, w, h, Text.empty());
		f.setMaxLength(max);
		f.setText(initial == null ? "" : initial);
		f.setChangedListener(onChange);
		addDrawableChild(f);
		fields.add(f);
		return f;
	}

	public void send(NbtCompound n) {
		ClientState.send(n);
	}

	public void send(String action) {
		ClientState.send(ClientState.action(action));
	}

	public void txt(DrawContext c, String s, int x, int y, int color) {
		c.drawText(textRenderer, s, x, y, color, false);
	}

	public void txt(DrawContext c, Text s, int x, int y, int color) {
		c.drawText(textRenderer, s, x, y, color, false);
	}

	public void txtc(DrawContext c, Text s, int centerX, int y, int color) {
		c.drawText(textRenderer, s, centerX - textRenderer.getWidth(s) / 2, y, color, false);
	}

	public static String tr(String key, Object... args) {
		return Text.translatable(key, args).getString();
	}

	public boolean in(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && my >= y && mx < x + w && my < y + h;
	}

	public void tip(String... lines) {
		tooltip = new ArrayList<>();
		for (String l : lines) tooltip.add(Text.literal(l));
	}

	public void tip(List<Text> lines) {
		tooltip = lines;
	}

	// ------------------------------------------------------------------ rendering

	@Override
	public void render(DrawContext c, int mx, int my, float delta) {
		renderBackground(c);
		tooltip = new ArrayList<>();
		Draw.panel(c, x0, y0, tw, th);
		// title
		Text title = Text.translatable("ui.wheelislands.title");
		c.drawText(textRenderer, title, x0 + 12, y0 + 9, Draw.INK, false);
		if (ClientState.hasKingdom()) {
			String kn = ClientState.k().getString("name");
			c.drawText(textRenderer, kn, x0 + tw - 14 - textRenderer.getWidth(kn), y0 + 9, Draw.rgb(ClientState.k().getInt("color")), true);
		}
		// tab column
		if (tabIcons == null) {
			tabIcons = new ItemStack[]{new ItemStack(Items.GOLDEN_HELMET), new ItemStack(Items.FILLED_MAP), new ItemStack(Items.IRON_SWORD),
					new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.WRITABLE_BOOK), new ItemStack(Items.WHITE_BANNER), new ItemStack(Items.BRICKS),
					new ItemStack(ModItems.WHEEL_ICON), new ItemStack(Items.CLOCK), new ItemStack(Items.COMPARATOR)};
		}
		for (int i = 0; i < tabs.length; i++) {
			int ty = y0 + 24 + i * 27;
			boolean active = i == tab;
			boolean hov = in(mx, my, x0 + 8, ty, 90, 25);
			int off = active ? 6 : hov ? 3 : 0;
			c.fill(x0 + 8, ty, x0 + 98 + off - 6 + 6, ty + 25, active ? Draw.GOLD : 0xFF1E130A);
			c.fillGradient(x0 + 9, ty + 1, x0 + 97 + off, ty + 24, active ? 0xFFEBD28A : hov ? 0xFF7A5230 : 0xFF5A3A22, active ? 0xFFC9A55A : 0xFF3F2816);
			c.drawItem(tabIcons[i], x0 + 11, ty + 4);
			String label = tr("ui.wheelislands.tab." + TAB_KEYS[i]);
			c.drawText(textRenderer, textRenderer.trimToWidth(label, 66), x0 + 30, ty + 9, active ? Draw.INK : 0xFFFFE9B5, false);
		}
		Draw.inset(c, cx - 4, cy - 4, cw + 8, ch + 8);
		tabs[tab].render(this, c, mx, my, delta);
		super.render(c, mx, my, delta);
		// fade-in transition
		if (anim < 8) {
			float a = 1f - (anim + delta) / 8f;
			c.fill(cx - 3, cy - 3, cx + cw + 3, cy + ch + 3, Draw.alpha(0xFFD9C592, Math.max(0, a)));
		}
		if (!tooltip.isEmpty()) c.drawTooltip(textRenderer, tooltip, mx, my);
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button == 0) {
			for (int i = 0; i < tabs.length; i++) {
				int ty = y0 + 24 + i * 27;
				if (in(mx, my, x0 + 8, ty, 90, 25)) {
					if (i != tab) switchTab(i);
					return true;
				}
			}
		}
		if (super.mouseClicked(mx, my, button)) return true;
		return tabs[tab].mouseClicked(this, mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		if (tabs[tab].mouseScrolled(this, mx, my, amount)) return true;
		return super.mouseScrolled(mx, my, amount);
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (tabs[tab].mouseDragged(this, mx, my, button, dx, dy)) return true;
		return super.mouseDragged(mx, my, button, dx, dy);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		if (tabs[tab].mouseReleased(this, mx, my, button)) return true;
		return super.mouseReleased(mx, my, button);
	}

	public MinecraftClient mc() {
		return MinecraftClient.getInstance();
	}
}
