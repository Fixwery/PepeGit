package name.pepegit.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import name.pepegit.client.ActivityTracker;
import name.pepegit.client.Pepeland;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(MultiPlayerGameMode.class)
public class DiamondOreTrackingMixin {
	@Inject(method = "destroyBlock", at = @At("HEAD"))
	private void trackDiamondOre(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (!Pepeland.isConnected()) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		ClientLevel level = client.level;
		if (level == null) {
			return;
		}
		BlockState state = level.getBlockState(pos);
		if (state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)) {
			ActivityTracker.addDiamondOre();
		}
	}
}
