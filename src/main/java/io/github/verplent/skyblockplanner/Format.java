package io.github.verplent.skyblockplanner;

import java.util.Locale;

public final class Format {
	private Format() {
	}

	public static String number(long value) {
		return String.format(Locale.ROOT, "%,d", value);
	}

	public static String duration(int seconds) {
		StringBuilder text = new StringBuilder();
		int[] units = {86400, 3600, 60, 1};
		for (int i = 0; i < units.length; i++) {
			int count = seconds / units[i];
			seconds %= units[i];
			if (count > 0) text.append(text.isEmpty() ? "" : " ").append(count).append("dhms".charAt(i));
		}
		return text.toString();
	}
}
