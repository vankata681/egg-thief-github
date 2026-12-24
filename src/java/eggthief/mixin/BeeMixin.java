package eggthief.mixin;

import eggthief.Trait;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.bee.Bee;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Bee.class)
public class BeeMixin {
	@Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
	private void eggthief$cannotSting(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> result) {
		if (Trait.STING.stolenFrom((Entity) (Object) this)) {
			result.setReturnValue(false);
		}
	}
}
