package io.github.verplent.skyblockplanner;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

/**
 * The progress shared with the desktop planner, when it is installed: the file that its src-tauri/src/shared.rs keeps in
 * the app's folder. The pages keep what they save (localStorage) in it and merge what both have changed, see
 * src/js/shared-progress.js of the desktop planner.
 */
public final class SharedProgress {
	public static final String FILE = "shared-progress.json";
	/** The identifier in src-tauri/tauri.conf.json of the desktop planner, which names its folder. */
	private static final String APP = "io.github.verplent.skyblockplanner";
	private static final Gson GSON = new Gson();

	private final Path file;

	public SharedProgress(Path folder) {
		file = folder.resolve(FILE);
	}

	/** Where the desktop planner keeps its files, as Tauri chooses it, or null if it is not installed. */
	public static Path desktopFolder() {
		String test = System.getProperty("skyblock-planner.desktop"); // The game test has a folder of its own.
		if (test != null) return Path.of(test);
		String system = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String home = System.getProperty("user.home");
		Path base;
		if (system.startsWith("windows")) {
			String local = System.getenv("LOCALAPPDATA");
			if (local == null || local.isBlank()) return null;
			base = Path.of(local);
		} else if (system.startsWith("mac")) {
			base = Path.of(home, "Library", "Application Support");
		} else {
			String data = System.getenv("XDG_DATA_HOME");
			base = data != null && !data.isBlank() ? Path.of(data) : Path.of(home, ".local", "share");
		}
		Path folder = base.resolve(APP);
		return Files.isDirectory(folder) ? folder : null;
	}

	/** {changed, by, data}, or {changed: 0, data: null} while nothing has been saved. */
	public JsonObject read() {
		try {
			JsonObject saved = GSON.fromJson(Files.readString(file), JsonObject.class);
			JsonElement changed = saved == null ? null : saved.get("changed");
			if (changed != null && changed.isJsonPrimitive() && changed.getAsJsonPrimitive().isNumber()
					&& saved.get("data") != null && saved.get("data").isJsonObject()) return saved;
		} catch (IOException | JsonParseException | IllegalStateException e) {
			// Not there yet, or broken: the next save replaces it.
		}
		JsonObject nothing = new JsonObject();
		nothing.addProperty("changed", 0);
		nothing.add("data", null);
		return nothing;
	}

	public long changed() {
		return read().get("changed").getAsLong();
	}

	/** When the file was last written, to notice a save of the desktop planner without reading all of it. */
	public long modified() {
		return file.toFile().lastModified();
	}

	/**
	 * Saves what a page has merged with an earlier save.
	 *
	 * @param after the number of that save
	 * @return the number of the new save, or -1 if the file has a newer one by now
	 */
	public synchronized long writeAfter(long after, JsonObject data) throws IOException {
		return changed() == after ? write(data) : -1;
	}

	/** Returns the number of the new save. It is always higher than the last one, even if a clock is behind. */
	public synchronized long write(JsonObject data) throws IOException {
		long changed = Math.max(System.currentTimeMillis(), changed() + 1);
		JsonObject saved = new JsonObject();
		saved.addProperty("changed", changed);
		saved.addProperty("by", "game");
		saved.add("data", data);
		// A file of its own first, so that the desktop planner never reads half of it. It writes to one of its own too.
		Path next = file.resolveSibling(FILE + ".game-" + ProcessHandle.current().pid());
		Files.writeString(next, GSON.toJson(saved));
		try {
			Files.move(next, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException e) {
			Files.deleteIfExists(next);
			throw e;
		}
		return changed;
	}
}
