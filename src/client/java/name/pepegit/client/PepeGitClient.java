package name.pepegit.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.block.Blocks;

public class PepeGitClient implements ClientModInitializer {
	private static long lastTickNanos;

	@Override
	public void onInitializeClient() {
		Pepeland.registerEvents();
		registerTracking();
		registerScreenInput();
	}

	private static void registerTracking() {
		// Time spent in a world while connected to pepeland.
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!Pepeland.isConnected() || client.level == null || client.player == null) {
				lastTickNanos = 0L;
				return;
			}
			long now = System.nanoTime();
			if (lastTickNanos != 0L) {
				// Cap huge jumps (suspended laptop, debugging) at two seconds.
				ActivityTracker.addPlaytime(Math.min(now - lastTickNanos, 2_000_000_000L));
			}
			lastTickNanos = now;
		});

		// Every block broken on pepeland, with diamond ore also counted separately.
		ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> {
			if (!Pepeland.isConnected()) {
				return;
			}
			boolean diamond = state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE);
			ActivityTracker.recordBlockBreak(diamond);
		});
	}

	private static void registerScreenInput() {
		ScreenEvents.BEFORE_INIT.register((client, screen, width, height) -> {
			// Clicks on the calendar belong to the calendar, not to the menu underneath it.
			ScreenMouseEvents.allowMouseClick(screen).register((source, event) ->
					event.button() != InputConstants.MOUSE_BUTTON_LEFT
							|| !ActivityCalendarRenderer.blocksClick(source, event.x(), event.y()));

			// M cycles color modes while the calendar is visible.
			ScreenKeyboardEvents.afterKeyPress(screen).register((source, event) -> {
				if ((source instanceof TitleScreen || source instanceof PauseScreen)
						&& event.input() == InputConstants.KEY_M) {
					ActivityConfig.cycleMode();
				}
			});
		});
	}
}
