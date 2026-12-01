package bonefulany.mixin;

import bonefulany.BoneRecipes;
import bonefulany.Bonefulany;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import turniplabs.halplibe.event.defs.CommonEvents;
import turniplabs.halplibe.event.impl.SortedSingleEvent;

import java.util.function.Consumer;

@Mixin(value = SortedSingleEvent.class, remap = false)
public class HalpEventMixin {
	@Inject(method = "emit", at = @At("RETURN"))
	private void bone_late(Consumer<?> c, CallbackInfo ci) {
		if ((Object) this != CommonEvents.AFTER_GAME_START) return;
		try {
			BoneRecipes.late();
			if (FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT) bonefulany.client.BoneArt.restitch_if_stale();
		} catch (Throwable t) {
			Bonefulany.LOGGER.warn("late bone pass blew up, late mods might keep sticks", t);
		}
	}
}
