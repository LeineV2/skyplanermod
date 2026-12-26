package io.github.verplent.skyblockplanner.client;

final class Colors {
	static final int TITLE = 0xFFFFB454;
	static final int TEXT = 0xFFE8E8E8;
	static final int DIM = 0xFF9A9A9A;
	static final int DONE = 0xFF6BE675;
	static final int PANEL = 0xB0101014;
	static final int SELECTED = 0x60FFB454;
	static final int HOVERED = 0x30FFFFFF;

	private Colors() {
	}

	static int tier(String tier) {
		return switch (tier) {
			case "UNCOMMON" -> 0xFF55FF55;
			case "RARE" -> 0xFF7C8CFF;
			case "EPIC" -> 0xFFD070FF;
			case "LEGENDARY" -> 0xFFFFAA00;
			case "MYTHIC" -> 0xFFFF7DFF;
			case "SUPREME" -> 0xFF55FFFF;
			case "SPECIAL", "VERY_SPECIAL", "UNOBTAINABLE" -> 0xFFFF6666;
			default -> TEXT;
		};
	}
}
