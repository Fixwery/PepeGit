package name.pepegit.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** In-game settings panel with editable numeric values for the activity calendars. */
public class ActivitySettingsScreen extends Screen {
	private static final int PANEL_WIDTH = 360;
	private static final int PANEL_HEIGHT = 244;
	private static final int FIELD_WIDTH = 150;

	private final Screen parent;
	private int panelX;
	private int panelY;
	private int rowY;

	public ActivitySettingsScreen(Screen parent) {
		super(Component.literal("PepeGit settings"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.panelX = this.width / 2 - PANEL_WIDTH / 2;
		this.panelY = this.height / 2 - PANEL_HEIGHT / 2;
		this.rowY = this.panelY + 30;
		int fieldX = this.panelX + PANEL_WIDTH - FIELD_WIDTH - 16;

		addNumberField(fieldX, rowY, "Cell size", ActivityConfig.cellSize, 2, 16,
				value -> ActivityConfig.cellSize = value);
		addNumberField(fieldX, rowY + 24, "Corners", ActivityConfig.cornerRadius, 0, 12,
				value -> ActivityConfig.cornerRadius = value);
		addNumberField(fieldX, rowY + 48, "Opacity %", ActivityConfig.opacity, 15, 100,
				value -> ActivityConfig.opacity = value);

		Button modeButton = Button.builder(Component.literal("Mode: " + ActivityConfig.mode.label), button -> {
			ActivityConfig.ActivityMode mode = ActivityConfig.cycleMode();
			button.setMessage(Component.literal("Mode: " + mode.label));
		}).pos(fieldX, rowY + 72).size(FIELD_WIDTH, 18).build();
		addRenderableWidget(modeButton);

		addToggle(fieldX, rowY + 96, "Main menu", () -> ActivityConfig.showInMenu,
				value -> ActivityConfig.showInMenu = value);
		addToggle(fieldX, rowY + 120, "Pause menu", () -> ActivityConfig.showInPause,
				value -> ActivityConfig.showInPause = value);
		addToggle(fieldX, rowY + 144, "Today outline", () -> ActivityConfig.outlineToday,
				value -> ActivityConfig.outlineToday = value);

		addRenderableWidget(Button.builder(Component.literal("Reset"), button -> {
			ActivityConfig.reset();
			rebuildWidgets();
		}).pos(this.panelX + 16, this.panelY + PANEL_HEIGHT - 28).size(100, 20).build());

		addRenderableWidget(Button.builder(Component.literal("Done"),
				button -> Minecraft.getInstance().gui.setScreen(this.parent))
				.pos(this.panelX + PANEL_WIDTH - 116, this.panelY + PANEL_HEIGHT - 28).size(100, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float delta) {
		roundRect(extractor, this.panelX, this.panelY, PANEL_WIDTH, PANEL_HEIGHT,
				ActivityConfig.cornerRadius, 0xE030363D);
		roundRect(extractor, this.panelX + 1, this.panelY + 1, PANEL_WIDTH - 2, PANEL_HEIGHT - 2,
				Math.max(0, ActivityConfig.cornerRadius - 1), 0xEC11161D);
		extractor.centeredText(this.font, Component.literal("PepeGit settings"),
				this.width / 2, this.panelY + 9, ActivityConfig.ACCENT_A);

		int labelX = this.panelX + 16;
		String[] labels = { "Cell size", "Corners", "Opacity %" };
		for (int i = 0; i < labels.length; i++) {
			extractor.text(this.font, labels[i], labelX, this.rowY + 5 + i * 24, 0xFFB9C1CB);
		}
		extractor.text(this.font, "Color mode", labelX, this.rowY + 77, 0xFFB9C1CB);
		String[] toggles = { "Main menu", "Pause menu", "Today outline" };
		for (int i = 0; i < toggles.length; i++) {
			extractor.text(this.font, toggles[i], labelX, this.rowY + 101 + i * 24, 0xFFB9C1CB);
		}
		extractor.text(this.font, "Drag to move, corner to resize, M to switch mode.",
				labelX, this.panelY + PANEL_HEIGHT - 46, 0xFF8B949E);
		super.extractRenderState(extractor, mouseX, mouseY, delta);
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(this.parent);
	}

	private void addNumberField(int x, int y, String label, int initial, int min, int max,
			ValueSetter setter) {
		EditBox field = new EditBox(this.font, x, y, FIELD_WIDTH, 18, Component.literal(label));
		field.setValue(Integer.toString(initial));
		field.setMaxLength(6);
		field.setResponder(text -> {
			int value = parseNumber(text, initial, min, max);
			setter.accept(value);
			ActivityConfig.save();
		});
		addRenderableWidget(field);
	}

	private void addToggle(int x, int y, String name, BooleanSupplier getter, BooleanConsumer setter) {
		Button button = Button.builder(Component.literal(onOff(getter.get())), clicked -> {
			boolean value = !getter.get();
			setter.accept(value);
			clicked.setMessage(Component.literal(onOff(value)));
			ActivityConfig.save();
		}).pos(x, y).size(FIELD_WIDTH, 18).build();
		addRenderableWidget(button);
	}

	private static String onOff(boolean value) {
		return value ? "ON" : "OFF";
	}

	private static int parseNumber(String text, int fallback, int min, int max) {
		try {
			return Math.max(min, Math.min(max, Integer.parseInt(text.trim())));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static void roundRect(GuiGraphicsExtractor extractor, int x, int y, int width, int height,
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

	private interface BooleanSupplier {
		boolean get();
	}

	private interface BooleanConsumer {
		void accept(boolean value);
	}

	private interface ValueSetter {
		void accept(int value);
	}
}
