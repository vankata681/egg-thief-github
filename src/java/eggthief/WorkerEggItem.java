package eggthief;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

public class WorkerEggItem extends Item {
	private final Job job;

	public WorkerEggItem(Job job, Properties properties) {
		super(properties);
		this.job = job;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || !context.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		if (!(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		Worker worker = EggThiefMod.WORKER.create(level, EntitySpawnReason.TRIGGERED);
		if (worker == null) {
			return InteractionResult.FAIL;
		}
		worker.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot() + 180, 0);
		worker.tame(player);
		worker.hatchAs(job, context.getItemInHand().getOrDefault(EggThiefMod.WORK, 0));
		level.addFreshEntity(worker);
		level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.05);
		level.playSound(null, pos, SoundEvents.TURTLE_EGG_HATCH, SoundSource.PLAYERS, 1.0F, 0.8F);
		player.sendOverlayMessage(Component.literal("Right-click it to start work. It " + job.work + "."));
		context.getItemInHand().shrink(1);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		int broken = stack.getOrDefault(EggThiefMod.WORK, 0);
		lines.accept(Component.literal(job.progress(broken)).withStyle(ChatFormatting.GREEN));
		for (int level = 1; level <= job.level(broken); level++) {
			lines.accept(Component.literal("Knows: " + job.skill(level)).withStyle(ChatFormatting.GRAY));
		}
		lines.accept(Component.literal("Sneak + right-click the ground to hatch").withStyle(ChatFormatting.GOLD));
	}
}
