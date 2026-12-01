package bonefulany.mixin;

import bonefulany.client.BoneArt;
import net.minecraft.client.render.TextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = TextureManager.class, remap = false)
public class TextureManagerMixin {
	@Inject(method = "refreshTextures(Ljava/util/List;)V", at = @At("HEAD"))
	private void bone_arm(List<Throwable> errs, CallbackInfo ci) {
		BoneArt.arm();
	}

	@Inject(method = "refreshTextures(Ljava/util/List;)V", at = @At("RETURN"))
	private void bone_disarm(List<Throwable> errs, CallbackInfo ci) {
		BoneArt.disarm();
	}
}
