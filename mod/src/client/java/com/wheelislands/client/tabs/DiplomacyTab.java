package com.wheelislands.client.tabs;

import com.wheelislands.client.ClientState;
import com.wheelislands.client.Draw;
import com.wheelislands.client.KingdomScreen;
import com.wheelislands.data.Rel;
import com.wheelislands.data.Role;
import com.wheelislands.logic.DiplomacyManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.Text;

/** Alliances, trade pacts, non-aggression, war, peace; incoming and outgoing proposals. */
public class DiplomacyTab implements KingdomScreen.Tab {
	@Override
	public void init(KingdomScreen s) {
		if (!ClientState.hasKingdom()) return;
		NbtCompound k = ClientState.k();
		boolean king = Role.of(k.getInt("role")).diplomacy();
		NbtList rel = k.getList("relations", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < rel.size() && i < 6; i++) {
			NbtCompound r = rel.getCompound(i);
			final int id = r.getInt("id");
			Rel cur = Rel.of(r.getInt("rel"));
			int y = s.cy + 24 + i * 26;
			int bx = s.cx + 250;
			propose(s, bx, y, 52, "ui.wheelislands.dip_ally", id, DiplomacyManager.ALLIANCE, king && (cur == Rel.NEUTRAL || cur == Rel.TRADE || cur == Rel.NON_AGGRESSION));
			propose(s, bx + 54, y, 52, "ui.wheelislands.dip_trade", id, DiplomacyManager.TRADE, king && (cur == Rel.NEUTRAL || cur == Rel.NON_AGGRESSION));
			propose(s, bx + 108, y, 52, "ui.wheelislands.dip_pact", id, DiplomacyManager.NON_AGGRESSION, king && (cur == Rel.NEUTRAL || cur == Rel.TRADE));
			propose(s, bx + 162, y, 52, "ui.wheelislands.dip_peace", id, DiplomacyManager.PEACE, king && cur == Rel.WAR);
			s.btn("ui.wheelislands.dip_war", bx + 216, y, 52, 20, () -> {
				NbtCompound n = ClientState.action("war");
				n.putInt("target", id);
				s.send(n);
			}).active = king && cur != Rel.WAR;
			s.btn("ui.wheelislands.dip_break", bx + 270, y, 52, 20, () -> {
				NbtCompound n = ClientState.action("break");
				n.putInt("target", id);
				s.send(n);
			}).active = king && (cur == Rel.ALLIANCE || cur == Rel.TRADE || cur == Rel.NON_AGGRESSION);
		}
		NbtList props = k.getList("proposals", NbtElement.COMPOUND_TYPE);
		int py = s.cy + 24 + 6 * 26 + 28;
		for (int i = 0; i < props.size() && i < 5; i++) {
			NbtCompound p = props.getCompound(i);
			if (p.getInt("to") != k.getInt("id")) continue;
			final int id = p.getInt("id");
			s.btn("ui.wheelislands.accept", s.cx + 330, py + i * 20 - 2, 60, 18, () -> respond(s, id, true)).active = king;
			s.btn("ui.wheelislands.reject", s.cx + 394, py + i * 20 - 2, 60, 18, () -> respond(s, id, false)).active = king;
		}
	}

	private void propose(KingdomScreen s, int x, int y, int w, String key, int target, int type, boolean active) {
		s.btn(key, x, y, w, 20, () -> {
			NbtCompound n = ClientState.action("propose");
			n.putInt("target", target);
			n.putInt("type", type);
			s.send(n);
		}).active = active;
	}

	private void respond(KingdomScreen s, int id, boolean accept) {
		NbtCompound n = ClientState.action("respond");
		n.putInt("id", id);
		n.putBoolean("accept", accept);
		s.send(n);
	}

	@Override
	public void render(KingdomScreen s, DrawContext c, int mx, int my, float delta) {
		if (!ClientState.hasKingdom()) {
			s.txt(c, Text.translatable("ui.wheelislands.need_kingdom"), s.cx + 10, s.cy + 10, Draw.INK);
			return;
		}
		NbtCompound k = ClientState.k();
		s.txt(c, Text.translatable("ui.wheelislands.diplomacy_header"), s.cx + 6, s.cy + 6, Draw.INK);
		NbtList rel = k.getList("relations", NbtElement.COMPOUND_TYPE);
		if (rel.isEmpty()) s.txt(c, Text.translatable("ui.wheelislands.no_other_kingdoms"), s.cx + 10, s.cy + 30, Draw.INK_LIGHT);
		long now = s.mc().world == null ? 0 : s.mc().world.getTime();
		for (int i = 0; i < rel.size() && i < 6; i++) {
			NbtCompound r = rel.getCompound(i);
			int y = s.cy + 24 + i * 26;
			Rel cur = Rel.of(r.getInt("rel"));
			c.fill(s.cx + 2, y - 2, s.cx + 584, y + 22, i % 2 == 0 ? 0x22000000 : 0x11000000);
			c.fill(s.cx + 6, y + 2, s.cx + 18, y + 14, Draw.rgb(r.getInt("color")));
			c.drawBorder(s.cx + 6, y + 2, 12, 12, Draw.WOOD_DARK);
			s.txt(c, Text.literal(r.getString("name")), s.cx + 24, y + 2, Draw.INK);
			int col = cur == Rel.WAR ? Draw.BAD : cur == Rel.ALLIANCE ? Draw.BLUE : cur == Rel.NEUTRAL ? Draw.INK_LIGHT : Draw.GOOD;
			s.txt(c, Text.translatable(cur.key()), s.cx + 24, y + 12, col);
			if (r.getLong("expires") > 0) s.txt(c, Draw.time(r.getLong("expires") - now), s.cx + 130, y + 12, Draw.INK_LIGHT);
		}
		int py = s.cy + 24 + 6 * 26 + 12;
		s.txt(c, Text.translatable("ui.wheelislands.proposals"), s.cx + 6, py, Draw.INK);
		NbtList props = k.getList("proposals", NbtElement.COMPOUND_TYPE);
		if (props.isEmpty()) s.txt(c, Text.translatable("ui.wheelislands.none"), s.cx + 10, py + 16, Draw.INK_LIGHT);
		for (int i = 0; i < props.size() && i < 5; i++) {
			NbtCompound p = props.getCompound(i);
			boolean incoming = p.getInt("to") == k.getInt("id");
			Text type = Text.translatable("treaty.wheelislands." + DiplomacyManager.TYPE_KEYS[Math.max(0, Math.min(3, p.getInt("type")))]);
			Text line = incoming
					? Text.translatable("ui.wheelislands.proposal_in", p.getString("fromName"), type)
					: Text.translatable("ui.wheelislands.proposal_out", p.getString("toName"), type);
			s.txt(c, line, s.cx + 10, py + 18 + i * 20, incoming ? Draw.INK : Draw.INK_LIGHT);
			s.txt(c, Draw.time(p.getLong("expires") - now), s.cx + 270, py + 18 + i * 20, Draw.INK_LIGHT);
		}
	}
}
