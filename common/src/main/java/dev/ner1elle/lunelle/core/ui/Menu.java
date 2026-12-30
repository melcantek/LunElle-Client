package dev.ner1elle.lunelle.core.ui;

import dev.ner1elle.lunelle.core.Catalog;
import dev.ner1elle.lunelle.core.State;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The whole interface: layout, cinematic opening, clicks. Shared by both Minecraft versions. */
public final class Menu {
	private static final int SILVER = 0xC9CEDC, WHITE = 0xFFFFFF, DIM = 0x7C8196, PINK = 0xFF9ECF, BLACK = 0x0A0A10;
	public static final String[] TABS = {"Tools", "Head", "Back", "Body", "Special", "Presets", "Settings"};
	private static final String[] TOOL_TITLES = {"Sword", "Pickaxe", "Axe", "Shovel", "Hoe", "Spear"};
	private static final int PER_PAGE = 6;

	private record Hit(int x0, int y0, int x1, int y1, Runnable action) {
	}

	private final Catalog catalog;
	private final State state;
	private final ModelPreview preview;
	private final List<Hit> hits = new ArrayList<>();
	private final long opened;

	private int tab = 1, toolCategory, page;
	private String hovered = "", toolFocus;
	private float yaw = 25, pitch = 4, zoom = 1;
	private boolean dragging;
	private double lastX, lastY;
	private float fade = 1;
	private int[] viewport = new int[4];

	/** Set by the screen: asks the platform to open a text prompt for a preset. */
	public State.Preset renameRequest;
	public boolean closeRequest;

	public Menu(Catalog catalog, State state, ModelPreview preview, long now) {
		this.catalog = catalog;
		this.state = state;
		this.preview = preview;
		this.opened = now;
	}

	private static float ease(float t) {
		float c = Math.max(0, Math.min(1, t));
		return 1 - (1 - c) * (1 - c) * (1 - c);
	}

	private int color(int rgb, float alpha) {
		return (Math.round(Math.max(0, Math.min(1, alpha)) * 255) << 24) | rgb;
	}

	private void round(Gfx g, int x0, int y0, int x1, int y1, int argb) {
		g.fill(x0 + 3, y0, x1 - 3, y0 + 1, argb);
		g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 3, argb);
		g.fill(x0, y0 + 3, x1, y1 - 3, argb);
		g.fill(x0 + 1, y1 - 3, x1 - 1, y1 - 1, argb);
		g.fill(x0 + 3, y1 - 1, x1 - 3, y1, argb);
	}

	private void panel(Gfx g, int x0, int y0, int x1, int y1) {
		round(g, x0 - 1, y0 - 1, x1 + 1, y1 + 1, color(SILVER, 0.45F * fade));
		round(g, x0, y0, x1, y1, color(BLACK, 0.88F * fade));
	}

	private String clip(Gfx g, String s, int width) {
		if (g.textWidth(s) <= width) return s;
		while (s.length() > 1 && g.textWidth(s + "..") > width) s = s.substring(0, s.length() - 1);
		return s + "..";
	}

	private void text(Gfx g, String s, int x, int y, int rgb) {
		if (fade > 0.05F) g.text(s, x, y, color(rgb, fade));   // very low alpha would draw opaque
	}

	private void button(Gfx g, int x0, int y0, int x1, int y1, String label, boolean active, double mx, double my, Runnable action) {
		boolean hover = mx >= x0 && mx < x1 && my >= y0 && my < y1;
		round(g, x0, y0, x1, y1, color(active ? PINK : hover ? WHITE : 0x3B3F52, fade));
		round(g, x0 + 1, y0 + 1, x1 - 1, y1 - 1, color(active ? 0x2B1624 : hover ? 0x22222E : 0x14141E, fade));
		String shown = clip(g, label, x1 - x0 - 6);
		text(g, shown, x0 + (x1 - x0 - g.textWidth(shown)) / 2, y0 + (y1 - y0 - 8) / 2, active || hover ? WHITE : SILVER);
		hits.add(new Hit(x0, y0, x1, y1, action));
	}

	public static int[] tabBounds(int width, int index) {
		int available = (width - 156) / TABS.length >= 46 ? width - 156 : width - 28;
		int w = Math.min(58, available / TABS.length);
		int x = width - 24 - (TABS.length - index) * w;
		return new int[] {x, x + w - 2};
	}

	public void render(Gfx g, int width, int height, double mx, double my, long now) {
		hits.clear();
		hovered = "";
		State.Settings s = state.settings();
		float time = s.cinematic ? (now - opened) / 1000.0F : 99;
		float dolly = ease((time - 0.15F) / 1.35F);   // camera push-in
		fade = ease((time - 1.15F) / 0.6F);           // interface fades in afterwards
		background(g, width, height, ease(time / 0.45F));

		int side = s.uiScale == 0 ? 132 : s.uiScale == 2 ? 176 : 154;
		side = Math.min(side, width / 2 - 20);
		int left = 6, top = 24, bottom = height - 6;
		int previewLeft = left + side + 6, previewRight = width - 6;
		viewport = new int[] {previewLeft, top, previewRight, bottom};

		// the character: starts small and turned away, ends as the focus of the screen
		float full = Math.min((bottom - top) * 0.36F, (previewRight - previewLeft) * 0.42F);
		float size = full * (0.45F + 0.55F * dolly) * zoom;
		float cinematicYaw = yaw + (1 - dolly) * 150;
		int cx = Math.round(width / 2.0F + ((previewLeft + previewRight) / 2.0F - width / 2.0F) * fade);
		int half = (previewRight - previewLeft) / 2;
		g.fill(cx - 46, bottom - 16, cx + 46, bottom - 15, color(PINK, 0.55F * dolly));
		g.player(cx - half, top, cx + half, bottom - 8, size, cinematicYaw, pitch);
		if (time < 1.7F) {   // letterbox bars
			int bar = Math.round(height * 0.11F * (1 - ease((time - 1.1F) / 0.6F)));
			g.fill(0, 0, width, bar, 0xFF000000);
			g.fill(0, height - bar, width, height, 0xFF000000);
		}
		if (fade <= 0) return;

		// on narrow screens the tabs take the whole bar and the title is left out
		if ((width - 156) / TABS.length >= 46) {
			text(g, "LUNELLE", left + 2, 8, PINK);
			text(g, "CUSTOMIZER", left + 6 + g.textWidth("LUNELLE"), 8, SILVER);
		}
		for (int i = 0; i < TABS.length; i++) {
			final int index = i;
			int[] r = tabBounds(width, i);
			button(g, r[0], 4, r[1], 19, TABS[i], tab == i, mx, my, () -> {
				tab = index;
				page = 0;
				toolFocus = null;
			});
		}
		button(g, width - 20, 4, width - 4, 19, "x", false, mx, my, () -> closeRequest = true);

		panel(g, left, top, left + side, bottom);
		int x0 = left + 5, x1 = left + side - 5;
		if (tab == 0) tools(g, x0, x1, top + 5, bottom - 5, mx, my, now);
		else if (tab <= 4) cosmetics(g, TABS[tab].toLowerCase(Locale.ROOT), x0, x1, top + 5, bottom - 5, mx, my);
		else if (tab == 5) presets(g, x0, x1, top + 5, bottom - 5, mx, my);
		else settings(g, x0, x1, top + 5, bottom - 5, mx, my);

		if (!hovered.isEmpty()) {
			String line = clip(g, hovered, previewRight - previewLeft - 8);
			int w = g.textWidth(line) + 8;
			int hx = (previewLeft + previewRight - w) / 2;
			round(g, hx, bottom - 13, hx + w, bottom, color(BLACK, 0.85F));
			text(g, line, hx + 4, bottom - 10, SILVER);
		}
	}

	private void background(Gfx g, int width, int height, float in) {
		int style = state.settings().background;
		if (style == 2) return;
		if (style == 0) {
			g.fill(0, 0, width, height, color(0x06060A, 0.82F * in));
			return;
		}
		for (int i = 0; i < 24; i++) {
			float t = i / 23.0F;
			int rgb = (int) (8 + 34 * t) << 16 | (int) (8 + 10 * t) << 8 | (int) (16 + 26 * t);
			g.fill(0, height * i / 24, width, height * (i + 1) / 24, color(rgb, 0.93F * in));
		}
	}

	/** Splits a list into pages sized to the panel and returns the first visible index. */
	private int pager(Gfx g, int count, int rows, int x0, int x1, int y, double mx, double my) {
		int pages = Math.max(1, (count + rows - 1) / rows);
		page = Math.max(0, Math.min(page, pages - 1));
		button(g, x0, y, x0 + 18, y + 14, "<", false, mx, my, () -> page--);
		button(g, x1 - 18, y, x1, y + 14, ">", false, mx, my, () -> page++);
		String label = (page + 1) + " / " + pages;
		text(g, label, (x0 + x1 - g.textWidth(label)) / 2, y + 3, DIM);
		return page * rows;
	}

	private void cosmetics(Gfx g, String category, int x0, int x1, int y0, int y1, double mx, double my) {
		List<Catalog.Cosmetic> list = new ArrayList<>();
		for (Catalog.Cosmetic c : catalog.cosmetics) {
			if (c.category.equals(category)) list.add(c);
		}
		int rows = Math.max(1, Math.min(PER_PAGE, (y1 - y0 - 34) / 22));
		int first = pager(g, list.size(), rows, x0, x1, y1 - 14, mx, my);
		for (int i = first; i < Math.min(list.size(), first + rows); i++) {
			Catalog.Cosmetic c = list.get(i);
			int y = y0 + (i - first) * 22;
			if (mx >= x0 && mx < x1 && my >= y && my < y + 20) hovered = c.slot + " | " + c.theme + " | " + c.description;
			button(g, x0, y, x1, y + 20, c.name, state.isEquipped(c), mx, my, () -> state.toggle(c));
		}
		button(g, x0, y1 - 31, x1, y1 - 17, "Lepas semua", false, mx, my, state::clearCosmetics);
	}

	private void tools(Gfx g, int x0, int x1, int y0, int y1, double mx, double my, long now) {
		int w = (x1 - x0) / 3;
		for (int i = 0; i < TOOL_TITLES.length; i++) {
			final int index = i;
			int x = x0 + (i % 3) * w, y = y0 + (i / 3) * 15;
			button(g, x, y, x + w - 2, y + 13, TOOL_TITLES[i], toolCategory == i, mx, my, () -> {
				toolCategory = index;
				toolFocus = null;
			});
		}
		String category = Catalog.TOOL_CATEGORIES[toolCategory];
		List<Catalog.Tool> list = catalog.tools.getOrDefault(category, List.of());
		String selected = state.tool(category);
		int y = y0 + 33;
		int rowHeight = Math.max(11, Math.min(17, (y1 - y - 34) / 6));
		button(g, x0, y, x1, y + rowHeight - 1, "Vanilla", selected == null, mx, my, () -> {
			state.selectTool(category, null);
			toolFocus = null;
		});
		for (Catalog.Tool t : list) {
			y += rowHeight;
			if (mx >= x0 && mx < x1 && my >= y && my < y + rowHeight) {
				hovered = t.name + " | " + t.description;
				toolFocus = t.id;
			}
			button(g, x0, y, x1, y + rowHeight - 1, t.name, t.id.equals(selected), mx, my, () -> state.selectTool(category, t.id));
		}
		button(g, x0, y1 - 15, x1, y1, "Reset All", false, mx, my, state::resetTools);
		// design preview floats beside the character
		Catalog.Tool shown = catalog.tool(category, toolFocus != null ? toolFocus : selected);
		if (shown != null && preview != null && fade > 0.9F) {
			int cell = state.settings().previewQuality == 0 ? 2 : 1;
			int px = viewport[2] - 116, py = viewport[1] + 4;
			panel(g, px, py, px + 112, py + 140);
			preview.draw(g, category, shown, px, py + 2, cell, now / 900.0F, 0.2F, state.settings().animations, now);
			text(g, clip(g, shown.name, 104), px + 4, py + 130, WHITE);
		}
	}

	private void presets(Gfx g, int x0, int x1, int y0, int y1, double mx, double my) {
		int w = (x1 - x0) / 2;
		button(g, x0, y0, x0 + w - 2, y0 + 15, "+ Look", false, mx, my, () -> state.createPreset(false));
		button(g, x0 + w, y0, x1, y0 + 15, "+ Look + Tools", false, mx, my, () -> state.createPreset(true));
		int rows = Math.max(1, (y1 - y0 - 36) / 32);
		List<State.Preset> list = state.presets();
		int first = pager(g, list.size(), rows, x0, x1, y1 - 14, mx, my);
		if (list.isEmpty()) text(g, "Belum ada preset", x0 + 4, y0 + 24, DIM);
		for (int i = first; i < Math.min(list.size(), first + rows); i++) {
			State.Preset p = list.get(i);
			int y = y0 + 20 + (i - first) * 32;
			button(g, x0, y, x1, y + 14, p.name + (p.includesTools ? " (+tools)" : ""), false, mx, my, () -> state.applyPreset(p));
			button(g, x0, y + 15, x0 + w - 2, y + 28, "Rename", false, mx, my, () -> renameRequest = p);
			button(g, x0 + w, y + 15, x1, y + 28, "Delete", false, mx, my, () -> state.deletePreset(p));
		}
	}

	private void settings(Gfx g, int x0, int x1, int y0, int y1, double mx, double my) {
		State.Settings s = state.settings();
		String[][] rows = {
			{"Animation", s.animations ? "On" : "Off"}, {"Anim. speed", s.speed + "x"},
			{"Anim. quality", new String[] {"Low", "Medium", "High"}[s.quality]}, {"Particles", s.particles ? "On" : "Off"},
			{"Cosmetics", s.cosmetics ? "Shown" : "Hidden"}, {"Familiar 1st person", s.familiarsFirstPerson ? "On" : "Off"},
			{"UI scale", new String[] {"Compact", "Normal", "Large"}[s.uiScale]},
			{"Background", new String[] {"Dim", "Gradient", "Clear"}[s.background]},
			{"Cinematic", s.cinematic ? "On" : "Off"}, {"Preview quality", s.previewQuality == 0 ? "Low" : "High"},
			{"Reset settings", "Reset"}};
		Runnable[] actions = {
			() -> s.animations = !s.animations,
			() -> s.speed = s.speed >= 2 ? 0.5F : s.speed + 0.5F,
			() -> s.quality = (s.quality + 1) % 3,
			() -> s.particles = !s.particles,
			() -> s.cosmetics = !s.cosmetics,
			() -> s.familiarsFirstPerson = !s.familiarsFirstPerson,
			() -> s.uiScale = (s.uiScale + 1) % 3,
			() -> s.background = (s.background + 1) % 3,
			() -> s.cinematic = !s.cinematic,
			() -> s.previewQuality = 1 - s.previewQuality,
			state::resetSettings};
		int rowHeight = Math.min(18, (y1 - y0) / rows.length);
		for (int i = 0; i < rows.length; i++) {
			final int index = i;
			int y = y0 + i * rowHeight;
			text(g, clip(g, rows[i][0], x1 - x0 - 58), x0 + 2, y + (rowHeight - 9) / 2, SILVER);
			button(g, x1 - 52, y, x1, y + rowHeight - 1, rows[i][1], false, mx, my, () -> {
				actions[index].run();
				if (index != rows.length - 1) state.save();
			});
		}
	}

	public boolean press(double x, double y) {
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (x >= h.x0 && x < h.x1 && y >= h.y0 && y < h.y1) {
				h.action.run();
				return true;
			}
		}
		if (x >= viewport[0] && x < viewport[2] && y >= viewport[1] && y < viewport[3]) {
			dragging = true;
			lastX = x;
			lastY = y;
		}
		return false;
	}

	public void move(double x, double y) {
		if (!dragging) return;
		yaw += (float) (x - lastX) * 1.4F;
		pitch = Math.max(-25, Math.min(30, pitch + (float) (y - lastY) * 0.5F));
		lastX = x;
		lastY = y;
	}

	public void release() {
		dragging = false;
	}

	public void scroll(double amount) {
		zoom = Math.max(0.55F, Math.min(1.8F, zoom + (float) Math.signum(amount) * 0.08F));
	}
}
