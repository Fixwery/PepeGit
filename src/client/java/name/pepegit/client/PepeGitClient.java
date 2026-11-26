package name.pepegit.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;

public class PepeGitClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		Pepeland.registerEvents();

		// Clicks on the calendar belong to the calendar, not to the menu underneath it.
		ScreenEvents.BEFORE_INIT.register((client, screen, width, height) -> {
			ScreenMouseEvents.allowMouseClick(screen).register((source, event) ->
					event.button() != 0 || !ActivityCalendarRenderer.blocksClick(source, event.x(), event.y()));
		});
	}
}
