package eggthief.mixin;

import eggthief.Trait;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.EnderMan;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnderMan.class)
public class EnderManMixin {
	@Inject(method = "teleport(DDD)Z", at = @At("HEAD"), cancellable = true)
	private void eggthief$cannotBlink(double x, double y, double z, CallbackInfoReturnable<Boolean> result) {
		if (Trait.BLINK.stolenFrom((Entity) (Object) this)) {
			result.setReturnValue(false);
		}
	}
}
