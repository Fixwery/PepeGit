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

/**
 * Stores one row per day: how many diamond ore the player broke on pepeland.
 * The file lives next to the other client settings: config/pepegit/activity.txt
 */
public final class ActivityTracker {
	private static final Map<LocalDate, Integer> ORE_BY_DAY = new ConcurrentHashMap<>();
	private static final Set<LocalDate> VISITED_DAYS = ConcurrentHashMap.newKeySet();
	private static Path saveFile;
	private static long lastLoadedTime = -1L;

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
		save();
	}

	public static void addDiamondOre() {
		ensureInitialized();
		LocalDate today = LocalDate.now();
		VISITED_DAYS.add(today);
		ORE_BY_DAY.merge(today, 1, Integer::sum);
		save();
	}

	public static int ore(LocalDate day) {
		return ORE_BY_DAY.getOrDefault(day, 0);
	}

	public static boolean visited(LocalDate day) {
		return VISITED_DAYS.contains(day);
	}

	/** 0 = empty, 1 = visited, 2-4 = more and more diamond ore. */
	public static int level(LocalDate day) {
		if (!visited(day)) {
			return 0;
		}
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
					int count = Integer.parseInt(trimmed.substring(separator + 1).trim());
					VISITED_DAYS.add(day);
					ORE_BY_DAY.put(day, Math.max(0, count));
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

	private static synchronized void save() {
		if (saveFile == null) {
			return;
		}
		try {
			Files.createDirectories(saveFile.getParent());
			List<String> lines = new ArrayList<>();
			lines.add("# yyyy-MM-dd=number of diamond ore mined on pepeland");
			ORE_BY_DAY.keySet().stream().sorted().forEach(day -> lines.add(day + "=" + ore(day)));
			Files.write(saveFile, lines, StandardCharsets.UTF_8);
			lastLoadedTime = Files.getLastModifiedTime(saveFile).toMillis();
		} catch (IOException e) {
			PepeGit.LOGGER.warn("Could not save PepeGit activity file", e);
		}
	}
}
