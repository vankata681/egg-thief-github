package eggthief.mixin;

import eggthief.Trait;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractCubeMob.class)
public class CubeMobMixin {
	@Inject(method = "remove", at = @At("HEAD"))
	private void eggthief$cannotSplit(Entity.RemovalReason reason, CallbackInfo info) {
		AbstractCubeMob self = (AbstractCubeMob) (Object) this;
		if (!self.level().isClientSide() && self.isDeadOrDying() && Trait.SPLIT.stolenFrom(self)) {
			self.setSize(1, false); // the smallest size leaves nothing behind
		}
	}
}
