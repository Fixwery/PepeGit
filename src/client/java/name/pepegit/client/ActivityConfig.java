package name.pepegit.client;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import name.pepegit.PepeGit;

/** Client-side settings for the activity calendars. */
public final class ActivityConfig {
	/** What makes a day green in the calendar. */
	public enum ActivityMode {
		ORE("Diamond ore"),
		TIME("Time"),
		BLOCKS("Blocks"),
		COMBINED("Combined");

		public final String label;

		ActivityMode(String label) {
			this.label = label;
		}

		public ActivityMode next() {
			ActivityMode[] values = values();
			return values[(ordinal() + 1) % values.length];
		}
	}

	/** Fixed level colors: empty, visit, 1-3 ore, 4-9 ore, 10+ ore. */
	public static final int[] LEVEL_COLORS = {
		0xFF161B22,
		0xFF1D3B35,
		0xFF2C6B5B,
		0xFF449172,
		0xFF00FFD6
	};
	/** Fixed accent used for the title gradient and the resize handle. */
	public static final int ACCENT_A = 0xFF00FFD6;
	public static final int ACCENT_B = 0xFF449172;

	public static ActivityMode mode = ActivityMode.ORE;
	public static int cellSize = 8;
	public static int cornerRadius = 6;
	public static int offsetX = 8;
	public static int offsetY = 8;
	public static int opacity = 72;
	public static boolean showInMenu = true;
	public static boolean showInPause = true;
	public static boolean outlineToday = true;

	private static Path saveFile;

	private ActivityConfig() {
	}

	public static synchronized void init(File gameDirectory) {
		if (saveFile != null || gameDirectory == null) {
			return;
		}
		saveFile = gameDirectory.toPath().resolve("config").resolve("pepegit").resolve("settings.txt");
		load();
	}

	public static void save() {
		if (saveFile == null) {
			return;
		}
		Map<String, String> values = new LinkedHashMap<>();
		values.put("mode", mode.name());
		values.put("cellSize", Integer.toString(cellSize));
		values.put("cornerRadius", Integer.toString(cornerRadius));
		values.put("offsetX", Integer.toString(offsetX));
		values.put("offsetY", Integer.toString(offsetY));
		values.put("opacity", Integer.toString(opacity));
		values.put("showInMenu", Boolean.toString(showInMenu));
		values.put("showInPause", Boolean.toString(showInPause));
		values.put("outlineToday", Boolean.toString(outlineToday));
		try {
			Files.createDirectories(saveFile.getParent());
			StringBuilder text = new StringBuilder("# PepeGit calendar settings\n");
			values.forEach((key, value) -> text.append(key).append('=').append(value).append('\n'));
			Files.writeString(saveFile, text.toString(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			PepeGit.LOGGER.warn("Could not save PepeGit settings", e);
		}
	}

	public static synchronized void reset() {
		mode = ActivityMode.ORE;
		cellSize = 8;
		cornerRadius = 6;
		offsetX = 8;
		offsetY = 8;
		opacity = 72;
		showInMenu = true;
		showInPause = true;
		outlineToday = true;
		save();
	}

	public static synchronized ActivityMode cycleMode() {
		mode = mode.next();
		save();
		return mode;
	}

	private static void load() {
		if (saveFile == null || !Files.exists(saveFile)) {
			return;
		}
		try {
			for (String line : Files.readAllLines(saveFile, StandardCharsets.UTF_8)) {
				String trimmed = line.trim();
				if (trimmed.isEmpty() || trimmed.startsWith("#")) {
					continue;
				}
				int separator = trimmed.indexOf('=');
				if (separator < 0) {
					continue;
				}
				String key = trimmed.substring(0, separator).trim();
				String value = trimmed.substring(separator + 1).trim();
				switch (key) {
					case "mode" -> {
						try {
							mode = ActivityMode.valueOf(value.toUpperCase(java.util.Locale.ROOT));
						} catch (IllegalArgumentException ignored) {
							// Keep the current mode for an unknown value.
						}
					}
					case "cellSize" -> cellSize = parseInt(value, cellSize, 2, 16);
					case "cornerRadius" -> cornerRadius = parseInt(value, cornerRadius, 0, 12);
					case "offsetX" -> offsetX = parseInt(value, offsetX, 0, 4096);
					case "offsetY" -> offsetY = parseInt(value, offsetY, 0, 4096);
					case "opacity" -> opacity = parseInt(value, opacity, 15, 100);
					case "showInMenu" -> showInMenu = Boolean.parseBoolean(value);
					case "showInPause" -> showInPause = Boolean.parseBoolean(value);
					case "outlineToday" -> outlineToday = Boolean.parseBoolean(value);
					default -> {
					}
				}
			}
		} catch (IOException e) {
			PepeGit.LOGGER.warn("Could not read PepeGit settings", e);
		}
	}

	private static int parseInt(String value, int fallback, int min, int max) {
		try {
			return Math.max(min, Math.min(max, Integer.parseInt(value)));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
