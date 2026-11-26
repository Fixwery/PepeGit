package name.pepegit.client;

import java.time.LocalDate;
import java.time.Month;
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;

import org.lwjgl.sdl.SDLMouse;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** GitHub-like activity calendar, drawn on menu screens and movable with the mouse. */
public final class ActivityCalendarRenderer {
	private static final int[] YEARS = { 2026, 2027 };
	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
	private static final int HANDLE_SIZE = 12;
	private static final Identifier LOGO = Identifier.fromNamespaceAndPath("pepegit", "textures/ppl_logo.png");
	// The source image is 1024x1024, but the visible logo occupies y=113..910.
	private static final float LOGO_U = 0f;
	private static final float LOGO_V = 113f;
	private static final int LOGO_UW = 1024;
	private static final int LOGO_VH = 798;
	private static final int LOGO_TEX_SIZE = 1024;

	private static boolean lastLeftPressed;
	private static boolean dragging;
	private static boolean resizing;
	private static Object dragScreen;
	private static double dragX;
	private static double dragY;
	private static int dragOffsetX;
	private static int dragOffsetY;
	private static int dragCellSize;

	private ActivityCalendarRenderer() {
	}

	public static Bounds bounds(Screen screen) {
		Minecraft client = Minecraft.getInstance();
		ActivityConfig.init(client.gameDirectory);
		ActivityTracker.sync(client.gameDirectory);
		return computeBounds(screen);
	}

	private static Bounds computeBounds(Screen screen) {
		if (!(screen instanceof TitleScreen) && !(screen instanceof PauseScreen)) {
			return null;
		}
		if ((screen instanceof TitleScreen && !ActivityConfig.showInMenu)
				|| (screen instanceof PauseScreen && !ActivityConfig.showInPause)) {
			return null;
		}
		int cell = effectiveCell(screen.width, ActivityConfig.cellSize);
		int step = cell + 1;
		int labelWidth = 22;
		int padding = 9;
		int panelWidth = panelWidth(cell);
		int yearBlockHeight = 12 + 7 * step + 6;
		int legendHeight = cell + 4;
		int panelHeight = panelHeight(cell);
		if (panelWidth > screen.width - 16 || panelHeight > screen.height - 16) {
			return null;
		}
		int x = clamp(screen.width - panelWidth - ActivityConfig.offsetX, 8, screen.width - panelWidth - 8);
		int y = clamp(screen.height - panelHeight - ActivityConfig.offsetY, 8, screen.height - panelHeight - 8);
		return new Bounds(x, y, panelWidth, panelHeight, cell, step, labelWidth, padding,
				yearBlockHeight, legendHeight);
	}

	public static void render(Screen screen, GuiGraphicsExtractor extractor, int mouseX, int mouseY) {
		Bounds b = bounds(screen);
		if (b == null) {
			resetDrag();
			return;
		}

		handleMouse(screen, b, mouseX, mouseY);
		Bounds updated = computeBounds(screen);
		if (updated == null) {
			resetDrag();
			return;
		}
		b = updated;

		int[] colors = ActivityConfig.LEVEL_COLORS;
		int border = withAlpha(0x30363D, 0xE0);
		roundedRect(extractor, b.x, b.y, b.width, b.height, ActivityConfig.cornerRadius, border);
		roundedRect(extractor, b.x + 1, b.y + 1, b.width - 2, b.height - 2,
				Math.max(0, ActivityConfig.cornerRadius - 1), withAlpha(0x11161D, ActivityConfig.opacity * 255 / 100));

		int gridX = b.x + b.padding + b.labelWidth;
		LocalDate hoveredDay = null;
		int firstYearY = b.y + b.padding + 18;

		Font font = screen.getFont();
		int iconHeight = font.lineHeight + 1;
		int iconWidth = Math.round(iconHeight * (LOGO_UW / (float) LOGO_VH));
		int iconX = b.x + b.padding;
		int iconY = b.y + b.padding;
		extractor.blit(RenderPipelines.GUI_TEXTURED, LOGO, iconX, iconY,
				LOGO_U, LOGO_V, iconWidth, iconHeight, LOGO_UW, LOGO_VH, LOGO_TEX_SIZE, LOGO_TEX_SIZE, -1);
		int titleX = iconX + iconWidth + 3;
		drawGradientText(screen, extractor, "PepeGit", titleX, b.y + b.padding);
		extractor.text(screen.getFont(), "· " + ActivityConfig.mode.label,
				titleX + font.width("PepeGit") + 4, b.y + b.padding, 0xFF8B949E);

		for (int i = 0; i < YEARS.length; i++) {
			int year = YEARS[i];
			int yearY = firstYearY + i * (b.yearBlockHeight + 4);
			int gridY = yearY + 12;

			extractor.text(screen.getFont(), Integer.toString(year), b.x + b.padding, yearY, 0xFF8B949E);
			drawWeekdayLabels(screen, extractor, b.x + b.padding, gridY, b.step);
			drawMonthLabels(screen, extractor, gridX, yearY, year, b.step);

			LocalDate firstDay = LocalDate.of(year, 1, 1);
			int offset = firstDay.getDayOfWeek().getValue() - 1;
			int daysInYear = Year.isLeap(year) ? 366 : 365;
			for (int dayIndex = 0; dayIndex < daysInYear; dayIndex++) {
				LocalDate day = firstDay.plusDays(dayIndex);
				int position = dayIndex + offset;
				int column = position / 7;
				if (column >= 53) {
					continue;
				}
				int row = position % 7;
				int x = gridX + column * b.step;
				int y = gridY + row * b.step;

				extractor.fill(x, y, x + b.cell, y + b.cell,
						colors[ActivityTracker.level(day, ActivityConfig.mode)]);
				if (ActivityConfig.outlineToday && day.equals(LocalDate.now())) {
					// outline() takes x, y, width, height - not x2/y2.
					extractor.outline(x - 1, y - 1, b.cell + 2, b.cell + 2, 0xFFFFFFFF);
				}
				if (mouseX >= x && mouseX < x + b.cell && mouseY >= y && mouseY < y + b.cell) {
					hoveredDay = day;
				}
			}
		}

		int legendY = b.y + b.height - b.padding - b.legendHeight + 2;
		extractor.text(screen.getFont(), "Less", b.x + b.padding, legendY, 0xFF8B949E);
		for (int level = 0; level < colors.length; level++) {
			int x = b.x + b.padding + 32 + level * b.step;
			extractor.fill(x, legendY, x + b.cell, legendY + b.cell, colors[level]);
		}
		extractor.text(screen.getFont(), "More", b.x + b.padding + 32 + 5 * b.step + 3, legendY, 0xFF8B949E);

		boolean handleHovered = isResizeHandle(b, mouseX, mouseY);
		drawResizeHandle(extractor, b, handleHovered);

		if (hoveredDay != null) {
			extractor.setTooltipForNextFrame(
					Component.literal(hoveredDay.format(DATE_FORMAT) + " - "
							+ ActivityTracker.describe(hoveredDay, ActivityConfig.mode)), mouseX, mouseY);
		} else if (handleHovered || resizing) {
			extractor.setTooltipForNextFrame(Component.literal("Drag corner to resize"), mouseX, mouseY);
		} else if (isInside(b, mouseX, mouseY) && (dragging || lastLeftPressed)) {
			extractor.setTooltipForNextFrame(Component.literal("Drag to move · M switches mode"), mouseX, mouseY);
		}
	}

	/** True when a click should not reach the underlying menu buttons. */
	public static boolean blocksClick(Screen screen, double mouseX, double mouseY) {
		Bounds b = bounds(screen);
		return b != null && isInside(b, mouseX, mouseY);
	}

	private static void handleMouse(Screen screen, Bounds b, double mouseX, double mouseY) {
		boolean left = (SDLMouse.SDL_GetMouseState(null, null) & SDLMouse.SDL_BUTTON_LMASK) != 0;

		if (dragScreen != null && dragScreen != screen) {
			resetDrag();
		}

		if (left && !lastLeftPressed) {
			if (isResizeHandle(b, mouseX, mouseY)) {
				resizing = true;
			} else if (isInside(b, mouseX, mouseY)) {
				dragging = true;
			}
			if (dragging || resizing) {
				dragScreen = screen;
				dragX = mouseX;
				dragY = mouseY;
				dragOffsetX = ActivityConfig.offsetX;
				dragOffsetY = ActivityConfig.offsetY;
				dragCellSize = ActivityConfig.cellSize;
			}
		} else if (left && (dragging || resizing)) {
			double dx = mouseX - dragX;
			double dy = mouseY - dragY;
			if (dragging) {
				ActivityConfig.offsetX = clamp(dragOffsetX - (int) Math.round(dx), 8,
						Math.max(8, screen.width - b.width - 8));
				ActivityConfig.offsetY = clamp(dragOffsetY - (int) Math.round(dy), 8,
						Math.max(8, screen.height - b.height - 8));
			} else {
				int cell = clamp(dragCellSize + (int) Math.round(dx / 53.0), 2,
						effectiveCell(screen.width, 16));
				ActivityConfig.cellSize = cell;
				// Keep the dragged bottom-right corner under the cursor.
				ActivityConfig.offsetX = clamp(dragOffsetX - (int) Math.round(dx), 8,
						Math.max(8, screen.width - panelWidth(cell) - 8));
				ActivityConfig.offsetY = clamp(dragOffsetY - (int) Math.round(dy), 8,
						Math.max(8, screen.height - panelHeight(cell) - 8));
			}
		} else if (!left && lastLeftPressed && (dragging || resizing)) {
			ActivityConfig.save();
			resetDrag();
		}

		if (!left) {
			resetDrag();
		}
		lastLeftPressed = left;
	}

	private static void resetDrag() {
		dragging = false;
		resizing = false;
		dragScreen = null;
	}

	private static boolean isInside(Bounds b, double x, double y) {
		return x >= b.x && x <= b.x + b.width && y >= b.y && y <= b.y + b.height;
	}

	private static boolean isResizeHandle(Bounds b, double x, double y) {
		return x >= b.x + b.width - HANDLE_SIZE && x <= b.x + b.width
				&& y >= b.y + b.height - HANDLE_SIZE && y <= b.y + b.height;
	}

	private static void drawResizeHandle(GuiGraphicsExtractor extractor, Bounds b, boolean hovered) {
		int hx = b.x + b.width - HANDLE_SIZE - 2;
		int hy = b.y + b.height - HANDLE_SIZE - 2;
		int color = hovered || resizing ? ActivityConfig.ACCENT_A : withAlpha(0x8B949E, 0xC0);
		for (int i = 0; i < 5; i++) {
			int length = i + 1;
			extractor.fill(hx + 10 - length, hy + 10 - i, hx + 10, hy + 11 - i, color);
		}
	}

	/** Draws "PepeGit" one character at a time with a smoothly animated gradient. */
	private static void drawGradientText(Screen screen, GuiGraphicsExtractor extractor, String text, int x, int y) {
		Font font = screen.getFont();
		long time = System.currentTimeMillis();
		int cursor = x;
		for (int i = 0; i < text.length(); i++) {
			String character = text.substring(i, i + 1);
			float wave = (float) (0.5 + 0.5 * Math.sin(time * 0.003 - i * 0.55));
			extractor.text(font, character, cursor, y, mix(ActivityConfig.ACCENT_A, ActivityConfig.ACCENT_B, wave));
			cursor += font.width(character);
		}
	}

	private static int mix(int from, int to, float t) {
		int r = (int) (((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
		int g = (int) (((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
		int b = (int) ((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private static int effectiveCell(int screenWidth, int preferred) {
		return Math.max(2, Math.min(preferred, (screenWidth - 64) / 53 - 1));
	}

	private static int panelWidth(int cell) {
		return 22 + 53 * (cell + 1) + 18;
	}

	private static int panelHeight(int cell) {
		return 94 + 15 * cell;
	}

	private static int withAlpha(int rgb, int alpha) {
		return (alpha << 24) | (rgb & 0xFFFFFF);
	}

	private static void roundedRect(GuiGraphicsExtractor extractor, int x, int y, int width, int height,
			int radius, int color) {
		int r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
		if (r == 0) {
			extractor.fill(x, y, x + width, y + height, color);
			return;
		}
		for (int row = 0; row < height; row++) {
			int inset = 0;
			if (row < r) {
				int dy = r - row;
				inset = r - (int) Math.sqrt(r * r - dy * dy);
			} else if (row >= height - r) {
				int dy = row - (height - r) + 1;
				inset = r - (int) Math.sqrt(r * r - dy * dy);
			}
			extractor.fill(x + inset, y + row, x + width - inset, y + row + 1, color);
		}
	}

	private static void drawWeekdayLabels(Screen screen, GuiGraphicsExtractor extractor, int x, int gridY,
			int step) {
		extractor.text(screen.getFont(), "M", x, gridY, 0xFF8B949E);
		extractor.text(screen.getFont(), "W", x, gridY + 2 * step, 0xFF8B949E);
		extractor.text(screen.getFont(), "F", x, gridY + 4 * step, 0xFF8B949E);
	}

	private static void drawMonthLabels(Screen screen, GuiGraphicsExtractor extractor, int gridX, int labelY,
			int year, int step) {
		int offset = LocalDate.of(year, 1, 1).getDayOfWeek().getValue() - 1;
		int lastColumn = -3;
		for (int month = 1; month <= 12; month++) {
			LocalDate first = LocalDate.of(year, month, 1);
			int column = (first.getDayOfYear() - 1 + offset) / 7;
			if (column - lastColumn >= 3) {
				String name = Month.of(month).getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
				extractor.text(screen.getFont(), name, gridX + column * step, labelY, 0xFF8B949E);
				lastColumn = column;
			}
		}
	}

	public static final class Bounds {
		public final int x;
		public final int y;
		public final int width;
		public final int height;
		public final int cell;
		public final int step;
		public final int labelWidth;
		public final int padding;
		public final int yearBlockHeight;
		public final int legendHeight;

		private Bounds(int x, int y, int width, int height, int cell, int step, int labelWidth, int padding,
				int yearBlockHeight, int legendHeight) {
			this.x = x;
			this.y = y;
			this.width = width;
			this.height = height;
			this.cell = cell;
			this.step = step;
			this.labelWidth = labelWidth;
			this.padding = padding;
			this.yearBlockHeight = yearBlockHeight;
			this.legendHeight = legendHeight;
		}
	}
}
