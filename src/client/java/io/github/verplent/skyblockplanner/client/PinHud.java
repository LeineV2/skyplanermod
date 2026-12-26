package io.github.verplent.skyblockplanner.client;

import io.github.verplent.skyblockplanner.Format;
import io.github.verplent.skyblockplanner.Materials;
import io.github.verplent.skyblockplanner.Pins;
import io.github.verplent.skyblockplanner.PlannerData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Shows what the pinned recipes still need, at the top left of the game. */
final class PinHud {
	private static final int MATERIALS_PER_PIN = 6;

	private record Line(String text, int color) {
	}

	private final PlannerData data;
	private final Pins pins;
	private List<Line> lines = List.of();
	private long nextUpdate;

	PinHud(PlannerData data, Pins pins) {
		this.data = data;
		this.pins = pins;
	}

	void draw(GuiGraphicsExtractor graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		if (client.screen instanceof PlannerScreen || pins.names().isEmpty()) return;
		// Twice a second is enough, and does not cost any frames.
		long now = System.currentTimeMillis();
		if (now >= nextUpdate) {
			nextUpdate = now + 500;
			lines = update();
		}
		int width = lines.stream().mapToInt(line -> client.font.width(line.text)).max().orElse(0);
		graphics.fill(2, 2, width + 10, lines.size() * 10 + 8, 0x90000000);
		int y = 6;
		for (Line line : lines) {
			graphics.text(client.font, line.text, 6, y, line.color);
			y += 10;
		}
	}

	private List<Line> update() {
		List<Line> result = new ArrayList<>();
		for (Materials.Plan plan : Materials.planAll(data, pins.names(), Inventory.count(data))) {
			boolean ready = plan.missing().isEmpty();
			result.add(new Line(plan.root().name() + (ready ? ": ready to make" : ""), ready ? Colors.DONE : Colors.TITLE));
			plan.missing().entrySet().stream().limit(MATERIALS_PER_PIN)
					.forEach(entry -> result.add(new Line("  " + Format.number(entry.getValue()) + "x " + entry.getKey(), Colors.TEXT)));
			int more = plan.missing().size() - MATERIALS_PER_PIN;
			if (more > 0) result.add(new Line("  and " + more + " more", Colors.DIM));
		}
		return result;
	}
}
