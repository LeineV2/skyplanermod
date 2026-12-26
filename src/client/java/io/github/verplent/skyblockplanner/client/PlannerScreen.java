package io.github.verplent.skyblockplanner.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.verplent.skyblockplanner.Format;
import io.github.verplent.skyblockplanner.Materials;
import io.github.verplent.skyblockplanner.Pins;
import io.github.verplent.skyblockplanner.PlannerData;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The planner in the look of the desktop app: pages on the left, the search on top and the chosen page below it. */
public final class PlannerScreen extends Screen {
	private static final int MATCHES = 8;

	private enum Kind {
		OVERVIEW("Overview"), LIBRARY("Item library"), CATACOMBS("Catacombs"), ITEM(null);

		private final String title;

		Kind(String title) {
			this.title = title;
		}
	}

	private static final class Page {
		private final Kind kind;
		private final String item;
		private int scroll;

		private Page(Kind kind, String item) {
			this.kind = kind;
			this.item = item;
		}
	}

	private final PlannerData data;
	private final Pins pins;
	private final List<Page> history = new ArrayList<>();
	private int position;
	private EditBox search;
	private String query = "";
	private List<String> matches = List.of();
	private String notice;

	/** What is on screen, for the clicks. */
	private Ui ui;
	private int contentHeight;
	private int viewHeight;

	private Map<String, Long> owned = Map.of();
	private final Map<String, Materials.Plan> plans = new HashMap<>();
	private final Map<String, Double> shares = new HashMap<>();

	/** @param item what to open right away, or an empty text */
	public PlannerScreen(PlannerData data, Pins pins, String item) {
		super(Component.literal("SkyBlock Planner"));
		this.data = data;
		this.pins = pins;
		history.add(new Page(Kind.OVERVIEW, null));
		if (!item.isBlank()) {
			List<String> found = data.search(item);
			if (found.isEmpty()) search(item);
			else openItem(found.getFirst());
		}
	}

	@Override
	protected void init() {
		// The box only does the typing. This screen draws it.
		search = new EditBox(font, 0, 0, 200, 20, Component.literal("Search items"));
		search.setMaxLength(60);
		search.setCanLoseFocus(false);
		search.setValue(query);
		search.setResponder(this::search);
		addWidget(search);
		setInitialFocus(search);
		tick();
	}

	private void search(String text) {
		query = text;
		matches = text.isBlank() ? List.of() : data.search(text);
	}

	@Override
	public void tick() {
		Map<String, Long> now = Inventory.count(data);
		if (now.equals(owned)) return;
		owned = now;
		forgetPlans();
	}

	private void forgetPlans() {
		plans.clear();
		shares.clear();
	}

	private Page page() {
		return history.get(position);
	}

	private void open(Page page) {
		history.subList(position + 1, history.size()).clear();
		history.add(page);
		position++;
		forgetPlans();
	}

	public void openItem(String name) {
		if (search != null) search.setValue("");
		if (name.equals(page().item) || !data.items().containsKey(name)) return;
		open(new Page(Kind.ITEM, name));
	}

	private void togglePin(String name) {
		try {
			pins.toggle(name);
			notice = null;
		} catch (IOException e) {
			notice = "The pin could not be saved: " + e.getMessage();
		}
		forgetPlans();
	}

	private Materials.Plan plan(String name) {
		return plans.computeIfAbsent(name, item -> Materials.plan(data, item, 1, owned));
	}

	private int tier(String name) {
		PlannerData.Item item = data.items().get(name);
		return Ui.tier(item == null ? "COMMON" : item.tier());
	}

	private String tierName(String name) {
		PlannerData.Item item = data.items().get(name);
		return item == null ? "COMMON" : item.tier().replace('_', ' ');
	}

	// ---- Drawing ----

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		// The planner fills the whole window.
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int guiX, int guiY, float delta) {
		int guiScale = Minecraft.getInstance().getWindow().getGuiScale();
		ui = new Ui(graphics, data, (guiX + 0.5) * guiScale, (guiY + 0.5) * guiScale);
		ui.fill(0, 0, ui.width + guiScale, ui.height + guiScale, Ui.BACKGROUND);

		int side = ui.px(ui.logicalWidth() < 900 ? 200 : 230);
		int top = ui.px(60);
		int searchWidth = Math.min(ui.px(480), ui.width - side - ui.px(200));
		int searchX = side + (ui.width - side - searchWidth) / 2 + ui.px(20);
		int row = ui.px(40);
		boolean open = !query.isBlank();
		Ui.Rect results = new Ui.Rect(searchX, top, searchWidth, Math.max(1, Math.min(MATCHES, matches.size())) * row + ui.px(16));
		if (open) ui.cover(results);

		int margin = ui.px(ui.logicalWidth() < 900 ? 18 : 28);
		int space = Math.min(ui.width - side - 2 * margin, ui.px(1200));
		int x = side + (ui.width - side - space) / 2;
		Page page = page();
		viewHeight = ui.height - top;
		ui.clip(side, top, ui.width - side, viewHeight);
		int start = top + ui.px(24) - page.scroll;
		int end = switch (page.kind) {
			case OVERVIEW -> drawOverview(x, start, space);
			case LIBRARY -> drawLibrary(x, start, space);
			case CATACOMBS -> drawCatacombs(x, start, space);
			case ITEM -> drawItem(page.item, x, start, space);
		};
		contentHeight = end + page.scroll - top + ui.px(24);
		page.scroll = Math.clamp(page.scroll, 0, Math.max(0, contentHeight - viewHeight));
		if (contentHeight > viewHeight) {
			int bar = Math.max(ui.px(30), viewHeight * viewHeight / contentHeight);
			int way = (int) ((long) (viewHeight - bar) * page.scroll / (contentHeight - viewHeight));
			ui.round(ui.width - ui.px(8), top + way, ui.px(5), bar, ui.px(2), 0xFF434348);
		}
		ui.unclip();

		drawTop(side, top, searchX, searchWidth);
		drawSide(side);
		if (open) {
			ui.uncover();
			drawMatches(results, row);
		}
		ui.end();
	}

	private void drawSide(int side) {
		ui.fill(0, 0, side, ui.height, Ui.SIDE);
		ui.fill(side - ui.px(1), 0, ui.px(1), ui.height, Ui.EDGE);
		int logo = ui.px(38);
		ui.logo(ui.px(16), ui.px(16), logo);
		int x = ui.px(64);
		int end = ui.text("SkyBlock Planner", x, ui.px(27), 14, true, Ui.TEXT);
		ui.text(".", end, ui.px(27), 14, true, Ui.ACCENT);
		ui.text("by verplent", x, ui.px(45), 12, false, Ui.MUTED);

		int y = ui.px(74);
		for (Kind kind : Kind.values()) {
			if (kind.title == null) continue;
			int h = ui.px(38);
			int w = side - ui.px(24);
			boolean over = ui.zone(kind.title, ui.px(12), y, w, h, () -> {
				if (page().kind != kind) open(new Page(kind, null));
			});
			boolean active = page().kind == kind;
			if (active || over) ui.round(ui.px(12), y, w, h, ui.px(9), active ? Ui.ACCENT_SOFT : Ui.RAISED);
			ui.icon(kind.ordinal(), ui.px(22), y + ui.px(8), ui.px(22));
			ui.text(kind.title, ui.px(54), y + h / 2, 14, false, Ui.TEXT);
			y += ui.px(41);
		}

		if (pins.names().isEmpty()) return;
		y += ui.px(14);
		ui.text("Pinned", ui.px(22), y, 12, true, Ui.MUTED);
		y += ui.px(14);
		for (String name : pins.names()) {
			int h = ui.px(34);
			if (y + h > ui.height) break;
			int w = side - ui.px(24);
			boolean active = name.equals(page().item);
			boolean over = ui.zone(ui.px(12), y, w, h, () -> openItem(name));
			if (active || over) ui.round(ui.px(12), y, w, h, ui.px(9), active ? Ui.ACCENT_SOFT : Ui.RAISED);
			ui.icon(name, ui.px(22), y + ui.px(6), ui.px(22));
			ui.text(ui.cut(name, w - ui.px(50), 14, false), ui.px(54), y + h / 2, 14, false, tier(name));
			y += ui.px(36);
		}
	}

	private void drawTop(int side, int top, int searchX, int searchWidth) {
		ui.fill(side, 0, ui.width - side, top, Ui.SIDE);
		ui.line(side, top - ui.px(1), ui.width - side);
		arrow("←", side + ui.px(20), position > 0, -1);
		arrow("→", side + ui.px(64), position < history.size() - 1, 1);

		int h = ui.px(40);
		int y = ui.px(10);
		ui.box(searchX, y, searchWidth, h, ui.px(10), Ui.RAISED, query.isEmpty() ? Ui.EDGE : Ui.ACCENT);
		int x = searchX + ui.px(14);
		int middle = y + h / 2;
		if (query.isEmpty()) ui.text("Search items…", x, middle, 14, false, Ui.MUTED);
		String marked = search.getHighlighted();
		int cursor = search.getCursorPosition();
		if (!marked.isEmpty()) {
			boolean before = query.substring(0, cursor).endsWith(marked);
			int from = ui.textWidth(query.substring(0, before ? cursor - marked.length() : cursor), 14, false);
			ui.fill(x + from, middle - ui.px(10), ui.textWidth(marked, 14, false), ui.px(20), 0xFF5A3A24);
		}
		ui.text(query, x, middle, 14, false, Ui.TEXT);
		if (System.currentTimeMillis() / 500 % 2 == 0) {
			ui.fill(x + ui.textWidth(query.substring(0, cursor), 14, false), middle - ui.px(9), Math.max(1, ui.px(1)), ui.px(18), Ui.ACCENT);
		}
	}

	private void arrow(String text, int x, boolean enabled, int step) {
		int size = ui.px(38);
		int y = ui.px(11);
		boolean over = enabled && ui.zone(x, y, size, size, () -> {
			position += step;
			forgetPlans();
		});
		ui.box(x, y, size, size, ui.px(10), over ? Ui.HOVERED : Ui.RAISED, Ui.EDGE);
		ui.text(text, x + (size - ui.textWidth(text, 16, true)) / 2, y + size / 2, 16, true, enabled ? Ui.TEXT : 0xFF5A5A60);
	}

	private void drawMatches(Ui.Rect box, int row) {
		ui.box(box.x(), box.y(), box.width(), box.height(), ui.px(12), Ui.CARD, 0xFF434348);
		// A click next to a result must not reach the page behind it.
		ui.zone(box.x(), box.y(), box.width(), box.height(), () -> { });
		int y = box.y() + ui.px(8);
		if (matches.isEmpty()) ui.text("No item with a recipe has this name.", box.x() + ui.px(18), y + row / 2, 14, false, Ui.MUTED);
		for (String name : matches.subList(0, Math.min(MATCHES, matches.size()))) {
			itemRow(name, box.x() + ui.px(8), y, box.width() - ui.px(16), row);
			y += row;
		}
	}

	/** An item to click, with its icon and rarity. */
	private void itemRow(String name, int x, int y, int w, int h) {
		if (ui.zone(x, y, w, h, () -> openItem(name))) ui.round(x, y, w, h, ui.px(8), Ui.HOVERED);
		int icon = ui.px(24);
		ui.icon(name, x + ui.px(8), y + (h - icon) / 2, icon);
		int badge = ui.textWidth(tierName(name), 12, true) + ui.px(12);
		int left = x + ui.px(42);
		int end = ui.text(ui.cut(name, w - ui.px(60) - badge, 14, true), left, y + h / 2, 14, true, tier(name));
		ui.badge(tierName(name), end + ui.px(8), y + h / 2, tier(name));
	}

	private int heading(String title, String subtitle, int x, int y) {
		ui.text(title, x, y + ui.px(14), 26, true, Ui.TEXT);
		ui.text(subtitle, x, y + ui.px(44), 14, false, Ui.MUTED);
		return y + ui.px(70);
	}

	// ---- Pages ----

	private int drawOverview(int x, int y, int w) {
		y = heading("Overview", "Your pinned recipes and what you still need for them.", x, y);
		if (pins.names().isEmpty()) {
			ui.card(x, y, w, ui.px(118));
			ui.text("Nothing pinned yet", x + ui.px(20), y + ui.px(27), 16, true, Ui.TEXT);
			ui.text("Search for an item and pin it. Its materials then show here and while you play.", x + ui.px(20), y + ui.px(51), 14, false, Ui.MUTED);
			ui.button("Open item library →", x + ui.px(20), y + ui.px(68), true, () -> open(new Page(Kind.LIBRARY, null)));
			return y + ui.px(118);
		}
		// The pins share the items, so what the first one uses is gone for the next.
		List<Materials.Plan> all = Materials.planAll(data, pins.names(), owned);
		int gap = ui.px(16);
		int columns = w >= ui.px(620) ? 2 : 1;
		int cardWidth = (w - gap * (columns - 1)) / columns;
		int cardHeight = ui.px(246);
		for (int i = 0; i < all.size(); i++) {
			int cardX = x + i % columns * (cardWidth + gap);
			int cardY = y + i / columns * (cardHeight + gap);
			if (ui.visible(cardY, cardHeight)) drawPin(all.get(i), cardX, cardY, cardWidth, cardHeight);
		}
		return y + Math.ceilDiv(all.size(), columns) * (cardHeight + gap) - gap;
	}

	private void drawPin(Materials.Plan plan, int x, int y, int w, int h) {
		String name = plan.root().name();
		ui.card(x, y, w, h);
		int left = x + ui.px(18);
		int right = x + w - ui.px(18);
		frame(name, left, y + ui.px(16), ui.px(34));
		int badge = ui.textWidth(tierName(name), 12, true) + ui.px(12);
		int end = ui.text(ui.cut(name, right - left - ui.px(54) - badge, 16, true), left + ui.px(44), y + ui.px(33), 16, true, tier(name));
		ui.badge(tierName(name), end + ui.px(8), y + ui.px(33), tier(name));

		double share = shares.computeIfAbsent(name, item -> plan.progress(data));
		ui.text(plan.missing().isEmpty() ? "Ready to make" : plan.missing().size() + (plan.missing().size() == 1 ? " material missing" : " materials missing"), left, y + ui.px(68), 14, false, Ui.MUTED);
		ui.textRight(percent(share), right, y + ui.px(68), 14, true, Ui.TEXT);
		ui.progress(left, y + ui.px(84), right - left, share);

		int row = y + ui.px(110);
		int shown = 0;
		for (Map.Entry<String, Long> entry : plan.missing().entrySet()) {
			if (++shown > 3) break;
			ui.icon(entry.getKey(), left, row - ui.px(9), ui.px(18));
			String count = Format.number(entry.getValue()) + " ×";
			ui.text(ui.cut(entry.getKey(), right - left - ui.px(40) - ui.textWidth(count, 14, true), 14, false), left + ui.px(26), row, 14, false, tier(entry.getKey()));
			ui.textRight(count, right, row, 14, true, Ui.GOLD);
			row += ui.px(24);
		}
		int buttons = y + h - ui.px(52);
		ui.button("Open recipe →", left, buttons, false, () -> openItem(name));
		ui.button("Unpin", right - ui.buttonWidth("Unpin"), buttons, false, () -> togglePin(name));
	}

	private int drawLibrary(int x, int y, int w) {
		List<String> names = data.search("");
		y = heading("Item library", Format.number(names.size()) + " items with a recipe.", x, y);
		int columns = Math.max(1, w / ui.px(330));
		int row = ui.px(42);
		int rows = Math.ceilDiv(names.size(), columns);
		int pad = ui.px(10);
		int cell = (w - 2 * pad) / columns;
		int h = rows * row + 2 * pad;
		// Only what is in view, because a card this tall and thousands of rows would cost frames.
		ui.card(x, Math.max(y, -ui.px(40)), w, Math.min(y + h, ui.height + ui.px(40)) - Math.max(y, -ui.px(40)));
		for (int i = Math.max(0, -(y + pad) / row) * columns; i < names.size(); i++) {
			int rowY = y + pad + i / columns * row;
			if (rowY > ui.height) break;
			itemRow(names.get(i), x + pad + i % columns * cell, rowY, cell - ui.px(4), row);
		}
		return y + h;
	}

	private int drawCatacombs(int x, int y, int w) {
		y = heading("Catacombs", "You also have to beat the floor before it. Master Mode opens after Floor VII.", x, y);
		int row = ui.px(34);
		int pad = ui.px(20);
		int table = y + ui.px(52);
		int height = ui.px(52) + (data.floors().size() + 1) * row + pad;
		ui.card(x, y, w, height);
		ui.text("Floor requirements", x + pad, y + ui.px(28), 16, true, Ui.TEXT);
		int inner = w - 2 * pad;
		int[] columns = {ui.px(14), inner * 26 / 100, inner * 58 / 100, inner * 80 / 100};
		ui.fill(x + pad, table, inner, row, 0xFF26262B);
		String[] titles = {"Floor", "Boss", "Required level", "Total XP"};
		for (int i = 0; i < titles.length; i++) ui.text(titles[i], x + pad + columns[i], table + row / 2, 14, true, Ui.TEXT);
		for (PlannerData.Floor floor : data.floors()) {
			table += row;
			String[] cells = {floor.name(), floor.boss(),
				floor.catacombs() > 0 ? "Catacombs " + floor.catacombs() : "Combat " + floor.combat(),
				floor.catacombs() > 0 ? Format.number(data.catacombsXp(floor.catacombs())) : "–"};
			for (int i = 0; i < cells.length; i++) {
				int space = (i + 1 < cells.length ? columns[i + 1] : inner) - columns[i] - ui.px(8);
				ui.text(ui.cut(cells[i], space, 14, false), x + pad + columns[i], table + row / 2, 14, false, i == 0 ? Ui.TEXT : 0xFFCFCFD5);
			}
			ui.line(x + pad, table + row, inner);
		}
		return y + height;
	}

	private int drawItem(String name, int x, int y, int w) {
		PlannerData.Recipe recipe = data.recipe(name);
		ui.text("Item library / " + (recipe == null ? "Material" : recipe.forge() ? "The Forge" : "Crafting"), x, y + ui.px(4), 12, false, Ui.MUTED);
		frame(name, x, y + ui.px(18), ui.px(40));
		int badge = ui.textWidth(tierName(name), 12, true) + ui.px(12);
		int end = ui.text(ui.cut(name, w - ui.px(70) - badge, 26, true), x + ui.px(52), y + ui.px(38), 26, true, tier(name));
		ui.badge(tierName(name), end + ui.px(14), y + ui.px(39), tier(name));
		y += ui.px(72);

		if (recipe == null) {
			ui.card(x, y, w, ui.px(76));
			ui.text("No recipe", x + ui.px(20), y + ui.px(26), 16, true, Ui.TEXT);
			ui.text(ui.cut("You have to collect this one. You carry " + Format.number(owned.getOrDefault(name, 0L)) + ".", w - ui.px(40), 14, false),
					x + ui.px(20), y + ui.px(50), 14, false, Ui.MUTED);
			return y + ui.px(76);
		}
		int tag = ui.tag(recipe.forge() ? "Forge" : "Crafting", x, y, false) + ui.px(6);
		if (recipe.requires() != null) tag = ui.tag(ui.cut(recipe.requires(), w / 2, 12, false), tag, y, false) + ui.px(6);
		if (recipe.seconds() > 0) ui.tag("Forge Time: " + Format.duration(recipe.seconds()), tag, y, true);
		y += ui.px(39);
		boolean pinned = pins.has(name);
		int button = ui.button(pinned ? "Unpin recipe" : "Pin recipe", x, y, !pinned, () -> togglePin(name));
		if (notice != null) ui.text(notice, button + ui.px(12), y + ui.px(18), 14, false, 0xFFFF7777);
		y += ui.px(52);

		// Two columns like in the app, or one below the other when there is no space.
		int gap = ui.px(16);
		boolean wide = w >= ui.px(700);
		int right = wide ? Math.max(ui.px(270), w * 36 / 100) : w;
		int left = wide ? w - right - gap : w;
		Materials.Plan plan = plan(name);
		int leftEnd = drawTree(plan, x, drawRecipe(name, recipe, x, y, left) + gap, left);
		int rightEnd = drawMissing(plan, wide ? x + left + gap : x, wide ? y : leftEnd + gap, right);
		return Math.max(leftEnd, rightEnd);
	}

	private int drawRecipe(String name, PlannerData.Recipe recipe, int x, int y, int w) {
		Map<String, Integer> ingredients = recipe.ingredients();
		int pad = ui.px(20);
		int row = ui.px(36);
		int slot = ui.px(42);
		int rows = recipe.forge() ? Math.ceilDiv(recipe.slots().size(), 3) : 3;
		int benchWidth = 3 * slot + ui.px(24) + ui.px(48) + ui.px(54);
		int benchHeight = Math.max(rows * slot, ui.px(54)) + ui.px(24);
		boolean beside = w >= benchWidth + 2 * pad + ui.px(240);
		int list = ingredients.size() * row;
		int inner = beside ? Math.max(benchHeight, list) : benchHeight + ui.px(12) + list;
		int h = ui.px(52) + inner + pad;
		ui.card(x, y, w, h);
		ui.text(ui.cut((recipe.forge() ? "The Forge · " : "Crafting Table · ") + recipe.count() + " × " + name, w - 2 * pad, 16, true), x + pad, y + ui.px(28), 16, true, Ui.TEXT);

		int top = y + ui.px(52);
		int benchY = beside ? top + (inner - benchHeight) / 2 : top;
		drawBench(name, recipe, x + pad, benchY, benchWidth, benchHeight, slot, rows);

		int listX = beside ? x + pad + benchWidth + ui.px(20) : x + pad;
		int listEnd = x + w - pad;
		int rowY = beside ? top : top + benchHeight + ui.px(12);
		boolean first = true;
		for (Map.Entry<String, Integer> entry : ingredients.entrySet()) {
			String item = entry.getKey();
			if (!first) ui.line(listX, rowY, listEnd - listX);
			first = false;
			if (ui.zone(listX, rowY, listEnd - listX, row, () -> openItem(item))) ui.round(listX - ui.px(6), rowY + ui.px(2), listEnd - listX + ui.px(12), row - ui.px(3), ui.px(8), Ui.HOVERED);
			long have = owned.getOrDefault(item, 0L);
			String count = Format.number(have) + " / " + Format.number(entry.getValue());
			ui.icon(item, listX, rowY + ui.px(6), ui.px(24));
			int space = listEnd - listX - ui.px(46) - ui.textWidth(count, 14, true);
			ui.text(ui.cut(item, space, 14, true), listX + ui.px(34), rowY + row / 2, 14, true, tier(item));
			ui.textRight(count, listEnd, rowY + row / 2, 14, true, have >= entry.getValue() ? Ui.DONE : Ui.TEXT);
			rowY += row;
		}
		return y + h;
	}

	/** The crafting table of the game, like the app draws it. */
	private void drawBench(String name, PlannerData.Recipe recipe, int x, int y, int w, int h, int slot, int rows) {
		int line = ui.px(3);
		ui.round(x, y, w, h, ui.px(4), 0xFF111111);
		ui.fill(x + 1, y + 1, w - 2, h - 2, 0xFF555555);
		ui.fill(x + 1, y + 1, w - 2 - line, h - 2 - line, 0xFFFFFFFF);
		ui.fill(x + 1 + line, y + 1 + line, w - 2 - 2 * line, h - 2 - 2 * line, 0xFFC6C6C6);
		int left = x + ui.px(12);
		int top = y + (h - rows * slot) / 2;
		for (int i = 0; i < rows * 3; i++) {
			String item = i < recipe.slots().size() ? recipe.slots().get(i) : null;
			drawSlot(item, item == null ? 0 : recipe.counts().get(i), left + i % 3 * slot, top + i / 3 * slot, slot);
		}
		int arrow = left + 3 * slot + ui.px(9);
		int middle = y + h / 2;
		ui.fill(arrow, middle - ui.px(4), ui.px(16), ui.px(8), 0xFF888888);
		int tip = ui.px(12);
		for (int i = 0; i < tip; i++) ui.fill(arrow + ui.px(16) + i, middle - tip + i, 1, 2 * (tip - i), 0xFF888888);
		int out = ui.px(54);
		drawSlot(name, recipe.count(), x + w - ui.px(12) - out, middle - out / 2, out);
	}

	private void drawSlot(String item, int count, int x, int y, int size) {
		int line = Math.max(1, ui.px(2));
		boolean over = item != null && ui.zone(x, y, size, size, () -> openItem(item));
		ui.fill(x, y, size, size, 0xFFEEEEEE);
		ui.fill(x, y, size - line, size - line, 0xFF393939);
		ui.fill(x + line, y + line, size - 2 * line, size - 2 * line, over ? 0xFFA8A8A8 : 0xFF898989);
		if (item == null) return;
		int icon = size - ui.px(12);
		ui.icon(item, x + ui.px(6), y + ui.px(6), icon);
		if (count > 1) {
			String text = Format.number(count);
			int middle = y + size - ui.px(10);
			ui.textRight(text, x + size - ui.px(2), middle + ui.px(1), 14, true, 0xFF222222);
			ui.textRight(text, x + size - ui.px(3), middle, 14, true, 0xFFFFFFFF);
		}
	}

	private int drawTree(Materials.Plan plan, int x, int y, int w) {
		List<Runnable> rows = new ArrayList<>();
		int pad = ui.px(20);
		int row = ui.px(32);
		int top = y + ui.px(72);
		for (Materials.Node child : plan.root().children()) addNode(rows, child, 0, x + pad, top, w - 2 * pad, row);
		int h = ui.px(72) + rows.size() * row + ui.px(14);
		ui.card(x, y, w, h);
		ui.text("Crafting tree", x + pad, y + ui.px(27), 16, true, Ui.TEXT);
		ui.text(ui.cut("Quantities are already multiplied. Your inventory is taken off.", w - 2 * pad, 14, false), x + pad, y + ui.px(50), 14, false, Ui.MUTED);
		rows.forEach(Runnable::run);
		return y + h;
	}

	private void addNode(List<Runnable> rows, Materials.Node node, int depth, int x, int top, int w, int row) {
		int y = top + rows.size() * row;
		rows.add(() -> {
			if (!ui.visible(y, row)) return;
			if (ui.zone(x, y, w, row, () -> openItem(node.name()))) ui.round(x - ui.px(6), y, w + ui.px(12), row, ui.px(8), Ui.HOVERED);
			int left = x + Math.min(depth * ui.px(20), w / 3);
			for (int i = 1; i <= depth; i++) {
				int guide = x + i * ui.px(20) - ui.px(10);
				if (guide < left) ui.fill(guide, y, Math.max(1, ui.px(1)), row, Ui.EDGE);
			}
			ui.icon(node.name(), left, y + ui.px(6), ui.px(20));
			String count = Format.number(node.have()) + " / " + Format.number(node.need());
			int space = x + w - left - ui.px(38) - ui.textWidth(count, 14, true);
			ui.text(ui.cut(node.name(), space, 14, true), left + ui.px(28), y + row / 2, 14, true, tier(node.name()));
			ui.textRight(count, x + w, y + row / 2, 14, true, node.done() ? Ui.DONE : Ui.GOLD);
		});
		for (Materials.Node child : node.children()) addNode(rows, child, depth + 1, x, top, w, row);
	}

	private int drawMissing(Materials.Plan plan, int x, int y, int w) {
		int pad = ui.px(20);
		double share = shares.computeIfAbsent(plan.root().name(), item -> plan.progress(data));
		ui.card(x, y, w, ui.px(86));
		ui.text("Progress", x + pad, y + ui.px(28), 16, true, Ui.TEXT);
		ui.textRight(percent(share), x + w - pad, y + ui.px(28), 16, true, Ui.TEXT);
		ui.progress(x + pad, y + ui.px(54), w - 2 * pad, share);
		y += ui.px(102);

		int row = ui.px(34);
		boolean ready = plan.missing().isEmpty();
		int h = ui.px(72) + (ready ? 0 : plan.missing().size() * row + ui.px(10));
		ui.card(x, y, w, h);
		ui.text("Still missing", x + pad, y + ui.px(27), 16, true, Ui.TEXT);
		ui.text(ui.cut(ready ? "You carry everything for this." : "Raw materials, everything combined.", w - 2 * pad, 14, false), x + pad, y + ui.px(50), 14, false, ready ? Ui.DONE : Ui.MUTED);
		int rowY = y + ui.px(72);
		for (Map.Entry<String, Long> entry : plan.missing().entrySet()) {
			String item = entry.getKey();
			if (ui.visible(rowY, row)) {
				ui.line(x + pad, rowY, w - 2 * pad);
				if (ui.zone(x + pad, rowY, w - 2 * pad, row, () -> openItem(item))) ui.round(x + pad - ui.px(6), rowY + ui.px(2), w - 2 * pad + ui.px(12), row - ui.px(3), ui.px(8), Ui.HOVERED);
				String count = Format.number(entry.getValue()) + " ×";
				ui.icon(item, x + pad, rowY + ui.px(6), ui.px(22));
				ui.text(ui.cut(item, w - 2 * pad - ui.px(42) - ui.textWidth(count, 14, true), 14, true), x + pad + ui.px(32), rowY + row / 2, 14, true, tier(item));
				ui.textRight(count, x + w - pad, rowY + row / 2, 14, true, Ui.GOLD);
			}
			rowY += row;
		}
		return y + h;
	}

	/** An icon in a frame of the item's rarity. */
	private void frame(String name, int x, int y, int size) {
		int color = tier(name);
		ui.box(x, y, size, size, ui.px(5), Ui.mix(color, 0xFF0A111D, 0.13), Ui.mix(color, Ui.CARD, 0.7));
		int inset = ui.px(4);
		ui.icon(name, x + inset, y + inset, size - 2 * inset);
	}

	private static String percent(double share) {
		return (int) Math.floor(share * 100 + 1e-9) + " %";
	}

	// ---- Input ----

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int guiScale = Minecraft.getInstance().getWindow().getGuiScale();
		// The search keeps the keyboard, so nothing here goes to the box itself.
		return ui != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT && ui.click(event.x() * guiScale, event.y() * guiScale);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (ui == null) return false;
		Page page = page();
		page.scroll = Math.clamp(page.scroll - Math.round(vertical * ui.px(90)), 0, Math.max(0, contentHeight - viewHeight));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		boolean enter = event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER;
		if (enter && !matches.isEmpty()) {
			openItem(matches.getFirst());
			return true;
		}
		return super.keyPressed(event);
	}

	/** Where a button is in pixels of the window, for the test in the game. */
	public double[] find(String label) {
		return ui == null ? null : ui.find(label);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
