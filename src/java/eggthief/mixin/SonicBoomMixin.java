package eggthief.mixin;

import eggthief.Trait;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.warden.SonicBoom;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SonicBoom.class)
public class SonicBoomMixin {
	@Inject(method = "checkExtraStartConditions(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/monster/warden/Warden;)Z", at = @At("HEAD"), cancellable = true)
	private void eggthief$cannotBoom(ServerLevel level, Warden warden, CallbackInfoReturnable<Boolean> result) {
		if (Trait.SONIC.stolenFrom(warden)) {
			result.setReturnValue(false);
		}
	}
}
