package name.pepegit.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import name.pepegit.client.ActivityCalendarRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;

@Mixin({ TitleScreen.class, PauseScreen.class })
public class ActivityScreenMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void drawActivityCalendar(GuiGraphicsExtractor extractor, int mouseX, int mouseY, float delta,
			CallbackInfo ci) {
		ActivityCalendarRenderer.render((net.minecraft.client.gui.screens.Screen) (Object) this,
				extractor, mouseX, mouseY);
	}
}
