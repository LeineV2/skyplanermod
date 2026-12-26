package io.github.verplent.skyblockplanner.client;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.verplent.skyblockplanner.PlannerData;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Draws in the look of the desktop planner. It works in pixels of the window and not in the game's GUI scale, so that
 * letters and round corners are as fine as in the app. {@link #px} turns the app's sizes into pixels.
 */
final class Ui {
	static final int BACKGROUND = 0xFF101011;
	static final int SIDE = 0xFF141416;
	static final int CARD = 0xFF19191B;
	static final int RAISED = 0xFF212124;
	static final int HOVERED = 0xFF2A2A2E;
	static final int EDGE = 0xFF303034;
	static final int TEXT = 0xFFF1F1F3;
	static final int MUTED = 0xFFA5A5AD;
	static final int ACCENT = 0xFFFF8B38;
	static final int ACCENT_SOFT = 0xFF4A2A19;
	static final int ON_ACCENT = 0xFF1A1009;
	static final int GOLD = 0xFFFFB479;
	static final int DONE = 0xFF66EF77;

	private static final int ICON = 48;
	private static final int ICON_COLUMNS = 60;
	private static final int ICON_WIDTH = ICON * ICON_COLUMNS;
	/** The icons before those of the items: Overview, Item library and Catacombs. */
	private static final int PAGE_ICONS = 3;
	private static final Identifier ICONS = id("textures/icons.png");
	private static final Identifier LOGO = id("textures/logo.png");

	private static final Map<Integer, Identifier> DISCS = new HashMap<>();
	private static final Map<String, Style> FONTS = new HashMap<>();
	private static Map<String, Integer> icons;
	private static int iconHeight;

	record Rect(int x, int y, int width, int height) {
		boolean has(double px, double py) {
			return px >= x && py >= y && px < x + width && py < y + height;
		}

		Rect cut(Rect other) {
			int left = Math.max(x, other.x);
			int top = Math.max(y, other.y);
			return new Rect(left, top, Math.max(0, Math.min(x + width, other.x + other.width) - left),
					Math.max(0, Math.min(y + height, other.y + other.height) - top));
		}
	}

	private record Zone(Rect rect, String label, Runnable action) {
	}

	private final GuiGraphicsExtractor graphics;
	private final Font font;
	private final int guiScale;
	private final float scale;
	private final double mouseX;
	private final double mouseY;
	private final List<Zone> zones = new ArrayList<>();
	private Rect clip;
	/** Covers what is below it, like the search results. */
	private Rect cover;
	final int width;
	final int height;

	/** Everything between this and {@link #end} is in pixels of the window. */
	Ui(GuiGraphicsExtractor graphics, PlannerData data, double mouseX, double mouseY) {
		Minecraft client = Minecraft.getInstance();
		this.graphics = graphics;
		this.font = client.font;
		this.guiScale = client.getWindow().getGuiScale();
		this.width = client.getWindow().getWidth();
		this.height = client.getWindow().getHeight();
		this.scale = scaleFor(width, height);
		this.mouseX = mouseX;
		this.mouseY = mouseY;
		this.clip = new Rect(0, 0, width, height);
		if (icons == null) {
			icons = new HashMap<>();
			for (String name : data.items().keySet()) icons.put(name, PAGE_ICONS + icons.size());
			iconHeight = Math.ceilDiv(PAGE_ICONS + icons.size(), ICON_COLUMNS) * ICON;
		}
		graphics.pose().pushMatrix();
		graphics.pose().scale(1f / guiScale);
	}

	void end() {
		graphics.pose().popMatrix();
	}

	/** There are only fonts for these sizes, see scripts/make-assets.py. */
	private static float scaleFor(int width, int height) {
		for (float scale : new float[] {3, 2, 1.5f}) {
			if (height >= 640 * scale && width >= 960 * scale) return scale;
		}
		return 1;
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("skyblock-planner", path);
	}

	int px(double size) {
		return (int) Math.round(size * scale);
	}

	/** The window in the app's sizes. */
	int logicalWidth() {
		return (int) (width / scale);
	}

	// ---- Shapes ----

	void fill(int x, int y, int w, int h, int color) {
		if (w > 0 && h > 0) graphics.fill(x, y, x + w, y + h, color);
	}

	void round(int x, int y, int w, int h, int radius, int color) {
		int r = Math.min(radius, Math.min(w, h) / 2);
		if (r <= 0) {
			fill(x, y, w, h, color);
			return;
		}
		Identifier disc = DISCS.computeIfAbsent(r, Ui::disc);
		int size = 2 * r;
		corner(disc, x, y, 0, 0, r, size, color);
		corner(disc, x + w - r, y, r, 0, r, size, color);
		corner(disc, x, y + h - r, 0, r, r, size, color);
		corner(disc, x + w - r, y + h - r, r, r, r, size, color);
		fill(x + r, y, w - size, r, color);
		fill(x, y + r, w, h - size, color);
		fill(x + r, y + h - r, w - size, r, color);
	}

	private void corner(Identifier disc, int x, int y, int u, int v, int r, int size, int color) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, disc, x, y, u, v, r, r, r, r, size, size, color);
	}

	/** A white circle with smooth edges, which the corners take their quarters from. */
	private static Identifier disc(int radius) {
		int size = 2 * radius;
		NativeImage image = new NativeImage(size, size, true);
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				double distance = Math.hypot(x + 0.5 - radius, y + 0.5 - radius);
				int alpha = (int) Math.round(255 * Math.clamp(radius - distance + 0.5, 0, 1));
				image.setPixel(x, y, alpha << 24 | 0xFFFFFF);
			}
		}
		Identifier id = id("disc/" + radius);
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
		return id;
	}

	void box(int x, int y, int w, int h, int radius, int color, int edge) {
		int line = Math.max(1, (int) scale);
		round(x, y, w, h, radius, edge);
		round(x + line, y + line, w - 2 * line, h - 2 * line, radius - line, color);
	}

	void card(int x, int y, int w, int h) {
		box(x, y, w, h, px(12), CARD, EDGE);
	}

	void line(int x, int y, int w) {
		fill(x, y, w, Math.max(1, (int) scale), EDGE);
	}

	void progress(int x, int y, int w, double share) {
		int h = px(6);
		round(x, y, w, h, h / 2, 0xFF2A2A2F);
		if (share > 0) round(x, y, Math.max(h, (int) (w * share)), h, h / 2, share >= 1 ? DONE : ACCENT);
	}

	// ---- Text ----

	private Component styled(String text, int size, boolean bold) {
		String file = (bold ? "semibold_" : "regular_") + Math.round(size * scale);
		return Component.literal(text).withStyle(FONTS.computeIfAbsent(file, name -> Style.EMPTY.withFont(new FontDescription.Resource(id(name)))));
	}

	int textWidth(String text, int size, boolean bold) {
		return font.width(styled(text, size, bold));
	}

	/** Draws the text with its capital letters centered on the given height, and returns where it ends. */
	int text(String text, int x, int middle, int size, boolean bold, int color) {
		// The game puts the bottom of the letters 7 below the given height, whatever the size of the font.
		int bottom = middle + Math.round(size * scale * 0.364f);
		Component styled = styled(text, size, bold);
		graphics.text(font, styled, x, bottom - 7, color, false);
		return x + font.width(styled);
	}

	void textRight(String text, int right, int middle, int size, boolean bold, int color) {
		text(text, right - textWidth(text, size, bold), middle, size, bold, color);
	}

	/** Shortens the text with an ellipsis when it is too wide. */
	String cut(String text, int space, int size, boolean bold) {
		if (textWidth(text, size, bold) <= space) return text;
		int length = text.length();
		while (length > 1 && textWidth(text.substring(0, length).stripTrailing() + "…", size, bold) > space) length--;
		return text.substring(0, length).stripTrailing() + "…";
	}

	/** A small label with a colored edge, like EPIC. Returns where it ends. */
	int badge(String text, int x, int middle, int color) {
		int w = textWidth(text, 12, true) + px(12);
		int h = px(19);
		box(x, middle - h / 2, w, h, px(5), mix(color, CARD, 0.08), mix(color, CARD, 0.45));
		text(text, x + px(6), middle, 12, true, color);
		return x + w;
	}

	/** A pill, like Crafting. Returns where it ends. */
	int tag(String text, int x, int y, boolean accent) {
		int w = textWidth(text, 12, false) + px(20);
		int h = px(25);
		box(x, y, w, h, h / 2, accent ? mix(ACCENT, BACKGROUND, 0.12) : RAISED, accent ? mix(ACCENT, BACKGROUND, 0.55) : EDGE);
		text(text, x + px(10), y + h / 2, 12, false, accent ? GOLD : 0xFFCFCFD5);
		return x + w;
	}

	static int mix(int color, int base, double share) {
		int result = 0xFF;
		for (int shift = 16; shift >= 0; shift -= 8) {
			result = result << 8 | (int) Math.round((color >> shift & 0xFF) * share + (base >> shift & 0xFF) * (1 - share));
		}
		return result;
	}

	static int tier(String tier) {
		return switch (tier) {
			case "UNCOMMON" -> 0xFF66EF77;
			case "RARE" -> 0xFF77AAFF;
			case "EPIC" -> 0xFFD2A0FF;
			case "LEGENDARY" -> 0xFFFFC45C;
			case "MYTHIC" -> 0xFFFF83EF;
			case "SUPREME" -> 0xFF66F3FA;
			case "SPECIAL", "VERY_SPECIAL", "UNOBTAINABLE" -> 0xFFFF7777;
			default -> 0xFFF1F3F5;
		};
	}

	// ---- Pictures ----

	void icon(String item, int x, int y, int size) {
		Integer index = icons.get(item);
		if (index != null) icon(index, x, y, size);
	}

	/** @param index 0 for Overview, 1 for the item library, 2 for the Catacombs */
	void icon(int index, int x, int y, int size) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, ICONS, x, y, index % ICON_COLUMNS * ICON, index / ICON_COLUMNS * ICON,
				size, size, ICON, ICON, ICON_WIDTH, iconHeight, -1);
	}

	void logo(int x, int y, int size) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, LOGO, x, y, 0, 0, size, size, 128, 128, 128, 128, -1);
	}

	// ---- Mouse ----

	void clip(int x, int y, int w, int h) {
		clip = new Rect(x, y, w, h);
		// The game cuts in its own scale, so this can be off by less than one GUI pixel.
		graphics.enableScissor(x, y, x + w, y + h);
	}

	void unclip() {
		graphics.disableScissor();
		clip = new Rect(0, 0, width, height);
	}

	boolean visible(int y, int h) {
		return y + h > clip.y && y < clip.y + clip.height;
	}

	void cover(Rect rect) {
		cover = rect;
	}

	void uncover() {
		cover = null;
	}

	boolean hovered(int x, int y, int w, int h) {
		return new Rect(x, y, w, h).cut(clip).has(mouseX, mouseY) && (cover == null || !cover.has(mouseX, mouseY));
	}

	/** Runs the action on a click there, and returns if the mouse is over it. */
	boolean zone(int x, int y, int w, int h, Runnable action) {
		return zone(null, x, y, w, h, action);
	}

	/** @param label what the zone says, for {@link #find} */
	boolean zone(String label, int x, int y, int w, int h, Runnable action) {
		zones.add(new Zone(new Rect(x, y, w, h).cut(clip), label, action));
		return hovered(x, y, w, h);
	}

	/** A button as wide as its text. Returns where it ends. */
	int button(String text, int x, int y, boolean primary, Runnable action) {
		int w = textWidth(text, 14, true) + px(28);
		int h = px(36);
		boolean over = zone(text, x, y, w, h, action);
		if (primary) round(x, y, w, h, px(9), over ? GOLD : ACCENT);
		else box(x, y, w, h, px(9), over ? HOVERED : RAISED, EDGE);
		text(text, x + px(14), y + h / 2, 14, true, primary ? ON_ACCENT : TEXT);
		return x + w;
	}

	int buttonWidth(String text) {
		return textWidth(text, 14, true) + px(28);
	}

	/** What was drawn last is on top, so it gets the click. */
	boolean click(double x, double y) {
		for (Zone zone : zones.reversed()) {
			if (zone.rect.has(x, y)) {
				zone.action.run();
				return true;
			}
		}
		return false;
	}

	/** The middle of the zone with this label in pixels of the window, or null. */
	double[] find(String label) {
		for (Zone zone : zones) {
			if (label.equals(zone.label)) return new double[] {zone.rect.x + zone.rect.width / 2.0, zone.rect.y + zone.rect.height / 2.0};
		}
		return null;
	}
}
