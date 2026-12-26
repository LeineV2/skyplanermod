package io.github.verplent.skyblockplanner;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** The pinned recipes, kept in the config folder. */
public final class Pins {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private record Saved(List<String> pins) {
	}

	private final Path file;
	private final List<String> names = new ArrayList<>();

	public Pins(Path file) throws IOException {
		this.file = file;
		if (!Files.exists(file)) return;
		try {
			Saved saved = GSON.fromJson(Files.readString(file), Saved.class);
			if (saved != null && saved.pins != null) saved.pins.stream().filter(Objects::nonNull).distinct().forEach(names::add);
		} catch (JsonParseException e) {
			// Keep the broken file, so that the next save does not wipe it.
			Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
		}
	}

	public List<String> names() {
		return List.copyOf(names);
	}

	public boolean has(String name) {
		return names.contains(name);
	}

	public void toggle(String name) throws IOException {
		if (!names.remove(name)) names.add(name);
		Files.createDirectories(file.toAbsolutePath().getParent());
		Path next = file.resolveSibling(file.getFileName() + ".new");
		Files.writeString(next, GSON.toJson(new Saved(names)));
		Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
	}
}
