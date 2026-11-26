package name.pepegit.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

import net.minecraft.client.gui.screens.Screen;

/** Optional ModMenu integration: opens the calendar settings from the Mods screen. */
public class PepeGitModMenu implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return ActivitySettingsScreen::new;
	}
}
