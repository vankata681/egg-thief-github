package eggthief.mixin;

import eggthief.Trait;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Witch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Witch.class)
public class WitchMixin {
	@Inject(method = "performRangedAttack", at = @At("HEAD"), cancellable = true)
	private void eggthief$cannotThrow(LivingEntity target, float power, CallbackInfo info) {
		if (Trait.BREW.stolenFrom((Entity) (Object) this)) {
			info.cancel();
		}
	}
}
