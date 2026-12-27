package io.github.verplent.skyblockplanner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The file shared with the desktop planner, in the shape that its src-tauri/src/shared.rs reads and writes. */
class SharedProgressTest {
	@TempDir
	Path folder;

	@Test
	void everySaveIsNewerAndReplacesTheLast() throws IOException {
		SharedProgress shared = new SharedProgress(folder);
		assertEquals(0, shared.changed());
		assertTrue(shared.read().get("data").isJsonNull());

		JsonObject sales = new JsonObject();
		sales.addProperty("verplent-item-sales", "{}");
		long first = shared.write(sales);
		JsonObject pins = new JsonObject();
		pins.addProperty("verplent-mining-planner-v2", "{\"pins\":[]}");
		long second = shared.write(pins);

		assertTrue(second > first);
		JsonObject saved = shared.read();
		assertEquals(second, saved.get("changed").getAsLong());
		assertEquals("game", saved.get("by").getAsString());
		assertEquals(pins, saved.getAsJsonObject("data"));
		assertEquals(-1, shared.writeAfter(first, sales));
		assertEquals(saved, shared.read());
		assertTrue(shared.writeAfter(second, sales) > second);
		try (var files = Files.list(folder)) {
			assertEquals(1, files.count()); // No file was left over.
		}
	}

	@Test
	void aSaveOfTheDesktopPlannerIsRead() throws IOException {
		Files.writeString(folder.resolve(SharedProgress.FILE),
				"{\"changed\":1798300000000,\"by\":\"app\",\"data\":{\"verplent-mining-planner-theme-desktop\":\"glass\"}}");
		SharedProgress shared = new SharedProgress(folder);
		assertEquals(1798300000000L, shared.changed());
		assertEquals("glass", shared.read().getAsJsonObject("data").get("verplent-mining-planner-theme-desktop").getAsString());
		assertTrue(shared.write(new JsonObject()) > 1798300000000L);
	}

	@Test
	void aBrokenFileCountsAsNothingSaved() throws IOException {
		Files.writeString(folder.resolve(SharedProgress.FILE), "{\"changed\":");
		assertEquals(0, new SharedProgress(folder).changed());
	}
}
