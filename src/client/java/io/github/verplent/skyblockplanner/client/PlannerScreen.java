package io.github.verplent.skyblockplanner.client;

import io.github.verplent.skyblockplanner.Format;
import io.github.verplent.skyblockplanner.Materials;
import io.github.verplent.skyblockplanner.Pins;
import io.github.verplent.skyblockplanner.PlannerData;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Recipes on the left, what the chosen one needs on the right. The other page lists the Catacombs floors. */
public final class PlannerScreen extends Screen {
	private static final int ROW = 12;
	private static final int TOP = 32;
	private static final int MARGIN = 8;

	private record Line(String text, int color, int indent) {
	}

	private final PlannerData data;
	private final Pins pins;
	private String search;
	private String selected;
	private boolean catacombs;
	private List<String> results = List.of();
	private List<Line> details = List.of();
	private int resultScroll;
	private int detailScroll;

	public PlannerScreen(PlannerData data, Pins pins, String search) {
		super(Component.literal("SkyBlock Planner"));
		this.data = data;
		this.pins = pins;
		this.search = search;
		this.results = data.search(search);
		String first = search.isEmpty() ? null : results.stream().findFirst().orElse(null);
		this.selected = first != null ? first : pins.names().stream().findFirst().orElse(null);
	}

	@Override
	protected void init() {
		int x = MARGIN;
		if (!catacombs) {
			EditBox box = new EditBox(font, x, 8, listWidth(), 18, Component.literal("Search recipes"));
			box.setHint(Component.literal("Search recipes"));
			box.setValue(search);
			box.setResponder(this::search);
			addRenderableWidget(box);
			setInitialFocus(box);
		}
		int right = width - MARGIN;
		addRenderableWidget(Button.builder(Component.literal(catacombs ? "Recipes" : "Catacombs"), button -> {
			catacombs = !catacombs;
			detailScroll = 0;
			rebuildWidgets();
		}).bounds(right - 70, 7, 70, 20).build());
		if (!catacombs && selected != null) {
			addRenderableWidget(Button.builder(Component.literal(pins.has(selected) ? "Unpin" : "Pin"), button -> {
				try {
					pins.toggle(selected);
				} catch (IOException e) {
					button.setMessage(Component.literal("Not saved"));
					return;
				}
				rebuildWidgets();
			}).bounds(right - 144, 7, 70, 20).build());
		}
		updateDetails();
	}

	private void search(String text) {
		if (text.equals(search)) return;
		search = text;
		results = data.search(text);
		resultScroll = 0;
	}

	public void select(String name) {
		selected = name;
		detailScroll = 0;
		rebuildWidgets();
	}

	@Override
	public void tick() {
		// The inventory can change while the planner is open.
		updateDetails();
	}

	private void updateDetails() {
		List<Line> lines = new ArrayList<>();
		if (catacombs) {
			lines.add(new Line("Catacombs floors", Colors.TITLE, 0));
			for (PlannerData.Floor floor : data.floors()) {
				String needs = floor.catacombs() > 0
						? "Catacombs " + floor.catacombs() + " (" + Format.number(data.catacombsXp(floor.catacombs())) + " XP)"
						: "Combat " + floor.combat();
				lines.add(new Line(floor.name() + ": " + needs, Colors.TEXT, 0));
				lines.add(new Line(floor.boss(), Colors.DIM, 1));
			}
		} else if (selected != null) {
			addRecipe(lines);
		}
		details = lines;
		detailScroll = clamp(detailScroll, details.size());
	}

	private void addRecipe(List<Line> lines) {
		PlannerData.Recipe recipe = data.recipe(selected);
		lines.add(new Line(selected, Colors.tier(data.items().get(selected).tier()), 0));
		if (recipe == null) {
			lines.add(new Line("There is no single recipe to plan for this item.", Colors.DIM, 0));
			return;
		}
		String how = recipe.type().equals("forge") ? "Forge, " + Format.duration(recipe.seconds()) : "Crafting";
		lines.add(new Line(how + (recipe.count() > 1 ? ", makes " + recipe.count() : ""), Colors.DIM, 0));
		if (recipe.requires() != null) lines.add(new Line("Requires " + recipe.requires(), Colors.DIM, 0));

		Materials.Plan plan = Materials.plan(data, selected, 1, Inventory.count(data));
		lines.add(new Line("", Colors.TEXT, 0));
		lines.add(new Line("Recipe", Colors.TITLE, 0));
		for (Materials.Node child : plan.root().children()) addNode(lines, child, 0);
		lines.add(new Line("", Colors.TEXT, 0));
		lines.add(new Line(plan.missing().isEmpty() ? "You carry everything for this" : "Still missing", plan.missing().isEmpty() ? Colors.DONE : Colors.TITLE, 0));
		plan.missing().forEach((name, count) -> lines.add(new Line(Format.number(count) + "x " + name, Colors.TEXT, 0)));
	}

	private static void addNode(List<Line> lines, Materials.Node node, int indent) {
		String count = Format.number(node.have()) + "/" + Format.number(node.need());
		lines.add(new Line(count + " " + node.name(), node.done() ? Colors.DONE : Colors.TEXT, indent));
		for (Materials.Node child : node.children()) addNode(lines, child, indent + 1);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		int left = MARGIN;
		if (catacombs) {
			graphics.text(font, title, MARGIN, 13, Colors.TITLE);
		} else {
			graphics.fill(MARGIN, TOP, MARGIN + listWidth(), height - MARGIN, Colors.PANEL);
			int hovered = resultAt(mouseX, mouseY);
			graphics.enableScissor(MARGIN, TOP, MARGIN + listWidth(), height - MARGIN);
			for (int i = resultScroll; i < Math.min(results.size(), resultScroll + rows()); i++) {
				int y = TOP + (i - resultScroll) * ROW;
				String name = results.get(i);
				if (name.equals(selected)) graphics.fill(MARGIN, y, MARGIN + listWidth(), y + ROW, Colors.SELECTED);
				else if (i == hovered) graphics.fill(MARGIN, y, MARGIN + listWidth(), y + ROW, Colors.HOVERED);
				graphics.text(font, (pins.has(name) ? "★ " : "") + name, MARGIN + 4, y + 2, Colors.tier(data.items().get(name).tier()));
			}
			graphics.disableScissor();
			if (results.isEmpty()) graphics.text(font, "Nothing found", MARGIN + 4, TOP + 2, Colors.DIM);
			left += listWidth() + MARGIN;
		}

		graphics.fill(left, TOP, width - MARGIN, height - MARGIN, Colors.PANEL);
		graphics.enableScissor(left, TOP, width - MARGIN, height - MARGIN);
		for (int i = detailScroll; i < Math.min(details.size(), detailScroll + rows()); i++) {
			Line line = details.get(i);
			graphics.text(font, line.text, left + 4 + line.indent * 8, TOP + 2 + (i - detailScroll) * ROW, line.color);
		}
		graphics.disableScissor();
		if (details.isEmpty()) graphics.text(font, "Choose a recipe on the left", left + 4, TOP + 2, Colors.DIM);
		super.extractRenderState(graphics, mouseX, mouseY, delta);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int index = resultAt(event.x(), event.y());
		if (index >= 0) {
			select(results.get(index));
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		int by = (int) Math.round(-vertical * 3);
		if (!catacombs && x < MARGIN + listWidth()) resultScroll = clamp(resultScroll + by, results.size());
		else detailScroll = clamp(detailScroll + by, details.size());
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private int resultAt(double x, double y) {
		if (catacombs || x < MARGIN || x >= MARGIN + listWidth() || y < TOP || y >= height - MARGIN) return -1;
		int index = resultScroll + (int) (y - TOP) / ROW;
		return index < results.size() ? index : -1;
	}

	private int clamp(int scroll, int size) {
		return Math.max(0, Math.min(scroll, size - rows()));
	}

	private int rows() {
		return Math.max(1, (height - MARGIN - TOP) / ROW);
	}

	private int listWidth() {
		return Math.min(180, width * 2 / 5);
	}
}
