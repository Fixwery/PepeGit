package name.pepegit.client;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import name.pepegit.PepeGit;
import name.pepegit.client.ActivityConfig.ActivityMode;

/**
 * Stores one row per day: diamond ore mined, blocks broken and seconds spent on pepeland.
 * The file lives next to the other client settings: config/pepegit/activity.txt
 */
public final class ActivityTracker {
	private static final Map<LocalDate, Integer> ORE_BY_DAY = new ConcurrentHashMap<>();
	private static final Map<LocalDate, Integer> BLOCKS_BY_DAY = new ConcurrentHashMap<>();
	private static final Map<LocalDate, Integer> SECONDS_BY_DAY = new ConcurrentHashMap<>();
	private static final Set<LocalDate> VISITED_DAYS = ConcurrentHashMap.newKeySet();
	private static Path saveFile;
	private static long lastLoadedTime = -1L;
	private static long pendingNanos;
	private static long unsavedSeconds;

	private ActivityTracker() {
	}

	public static synchronized void init(File gameDirectory) {
		if (saveFile != null || gameDirectory == null) {
			return;
		}
		saveFile = gameDirectory.toPath().resolve("config").resolve("pepegit").resolve("activity.txt");
		reload();
	}

	/** Re-reads activity.txt when it was changed (e.g. edited by the player). */
	public static synchronized void sync(File gameDirectory) {
		if (saveFile == null) {
			init(gameDirectory);
			return;
		}
		try {
			if (!Files.exists(saveFile)) {
				return;
			}
			long modified = Files.getLastModifiedTime(saveFile).toMillis();
			if (modified != lastLoadedTime) {
				reload();
			}
		} catch (IOException e) {
			PepeGit.LOGGER.warn("Could not check PepeGit activity file", e);
		}
	}

	public static void markVisit() {
		ensureInitialized();
		LocalDate today = LocalDate.now();
		VISITED_DAYS.add(today);
		// Keep a zero-count row so a visit-only day survives a restart/update.
		ORE_BY_DAY.putIfAbsent(today, 0);
		BLOCKS_BY_DAY.putIfAbsent(today, 0);
		SECONDS_BY_DAY.putIfAbsent(today, 0);
		save();
	}

	/** Records a block broken on pepeland; diamond ore is also counted separately. */
	public static void recordBlockBreak(boolean diamondOre) {
		ensureInitialized();
		LocalDate today = LocalDate.now();
		VISITED_DAYS.add(today);
		BLOCKS_BY_DAY.merge(today, 1, Integer::sum);
		if (diamondOre) {
			ORE_BY_DAY.merge(today, 1, Integer::sum);
		}
		save();
	}

	/** Accumulates time spent on pepeland. Saving happens once every few seconds. */
	public static synchronized void addPlaytime(long nanos) {
		if (nanos <= 0L) {
			return;
		}
		pendingNanos += nanos;
		long seconds = pendingNanos / 1_000_000_000L;
		if (seconds <= 0L) {
			return;
		}
		pendingNanos -= seconds * 1_000_000_000L;
		ensureInitialized();
		LocalDate today = LocalDate.now();
		VISITED_DAYS.add(today);
		SECONDS_BY_DAY.merge(today, (int) Math.min(seconds, Integer.MAX_VALUE), Integer::sum);
		unsavedSeconds += seconds;
		if (unsavedSeconds >= 5L) {
			flush();
		}
	}

	/** Writes any accumulated playtime immediately (on disconnect, for example). */
	public static synchronized void flush() {
		if (saveFile == null) {
			return;
		}
		pendingNanos = 0L;
		unsavedSeconds = 0L;
		save();
	}

	public static int ore(LocalDate day) {
		return ORE_BY_DAY.getOrDefault(day, 0);
	}

	public static int blocks(LocalDate day) {
		return BLOCKS_BY_DAY.getOrDefault(day, 0);
	}

	public static int seconds(LocalDate day) {
		return SECONDS_BY_DAY.getOrDefault(day, 0);
	}

	public static boolean visited(LocalDate day) {
		return VISITED_DAYS.contains(day);
	}

	/** Greenness level 0-4 for the selected mode. */
	public static int level(LocalDate day, ActivityMode mode) {
		if (!visited(day)) {
			return 0;
		}
		return switch (mode) {
			case ORE -> oreLevel(day);
			case TIME -> timeLevel(day);
			case BLOCKS -> blocksLevel(day);
			case COMBINED -> combinedLevel(day);
		};
	}

	private static int oreLevel(LocalDate day) {
		int ore = ore(day);
		if (ore <= 0) {
			return 1;
		}
		if (ore < 4) {
			return 2;
		}
		if (ore < 10) {
			return 3;
		}
		return 4;
	}

	private static int timeLevel(LocalDate day) {
		long minutes = seconds(day) / 60L;
		if (minutes <= 0) {
			return 1;
		}
		if (minutes < 15) {
			return 2;
		}
		if (minutes < 60) {
			return 3;
		}
		return 4;
	}

	private static int blocksLevel(LocalDate day) {
		int blocks = blocks(day);
		if (blocks <= 0) {
			return 1;
		}
		if (blocks < 20) {
			return 2;
		}
		if (blocks < 60) {
			return 3;
		}
		return 4;
	}

	private static int combinedLevel(LocalDate day) {
		double score = seconds(day) / 60.0 + blocks(day);
		if (score <= 0.0) {
			return 1;
		}
		if (score < 15.0) {
			return 2;
		}
		if (score < 60.0) {
			return 3;
		}
		return 4;
	}

	/** Short tooltip text for the selected mode. */
	public static String describe(LocalDate day, ActivityMode mode) {
		if (!visited(day)) {
			return "No activity";
		}
		int ore = ore(day);
		int blocks = blocks(day);
		int seconds = seconds(day);
		return switch (mode) {
			case ORE -> "pepeland visit, " + ore + " diamond ore";
			case TIME -> "pepeland visit, " + formatDuration(seconds) + " on server";
			case BLOCKS -> "pepeland visit, " + blocks + " blocks broken";
			case COMBINED -> "pepeland visit, " + formatDuration(seconds)
					+ ", " + blocks + " blocks (" + ore + " diamond ore)";
		};
	}

	private static String formatDuration(int seconds) {
		int minutes = seconds / 60;
		int hours = minutes / 60;
		if (hours > 0) {
			return hours + "h " + (minutes % 60) + "m";
		}
		return minutes + "m " + (seconds % 60) + "s";
	}

	private static void ensureInitialized() {
		if (saveFile == null) {
			init(new File("."));
		}
	}

	private static void reload() {
		if (saveFile == null || !Files.exists(saveFile)) {
			return;
		}
		ORE_BY_DAY.clear();
		BLOCKS_BY_DAY.clear();
		SECONDS_BY_DAY.clear();
		VISITED_DAYS.clear();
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
				try {
					LocalDate day = LocalDate.parse(trimmed.substring(0, separator).trim());
					String[] values = trimmed.substring(separator + 1).trim().split(",", -1);
					int ore = parseCount(values[0]);
					// Old files only stored ore; each ore block is also a broken block.
					int blocks = values.length > 1 ? parseCount(values[1]) : ore;
					int seconds = values.length > 2 ? parseCount(values[2]) : 0;
					VISITED_DAYS.add(day);
					ORE_BY_DAY.put(day, ore);
					BLOCKS_BY_DAY.put(day, blocks);
					SECONDS_BY_DAY.put(day, seconds);
				} catch (RuntimeException ignored) {
					// Skip a broken line instead of losing the whole calendar.
				}
			}
		} catch (IOException e) {
			PepeGit.LOGGER.warn("Could not read PepeGit activity file", e);
		}
		try {
			lastLoadedTime = Files.getLastModifiedTime(saveFile).toMillis();
		} catch (IOException ignored) {
		}
	}

	private static int parseCount(String text) {
		return Math.max(0, Integer.parseInt(text.trim()));
	}

	private static synchronized void save() {
		if (saveFile == null) {
			return;
		}
		try {
			Files.createDirectories(saveFile.getParent());
			List<String> lines = new ArrayList<>();
			lines.add("# yyyy-MM-dd=diamond ore,blocks broken,seconds on pepeland");
			VISITED_DAYS.stream().sorted().forEach(day -> lines.add(day + "="
					+ ore(day) + "," + blocks(day) + "," + seconds(day)));
			Files.write(saveFile, lines, StandardCharsets.UTF_8);
			lastLoadedTime = Files.getLastModifiedTime(saveFile).toMillis();
		} catch (IOException e) {
			PepeGit.LOGGER.warn("Could not save PepeGit activity file", e);
		}
	}
}
