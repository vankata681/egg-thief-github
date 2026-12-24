package eggthief;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

public class ThievingEggItem extends Item {
	/** How long a full egg behaves before it starts on you, and the gap between each thing it takes. */
	public static final int PATIENCE = 1200;

	public ThievingEggItem(Properties properties) {
		super(properties);
	}

	private static Loot loot(ItemStack stack) {
		return stack.getOrDefault(EggThiefMod.LOOT, Loot.EMPTY);
	}

	/** Right-click a mob: steal from it. */
	@Override
	public InteractionResult interactLivingEntity(ItemStack ignored, Player player, LivingEntity target, InteractionHand hand) {
		if (!(target instanceof Mob mob) || mob instanceof Hatchling) {
			return InteractionResult.PASS;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		ItemStack stack = player.getItemInHand(hand); // in creative the argument is only a copy
		Loot loot = loot(stack);
		Trait trait = Trait.of(mob.getType());
		String problem = trait == null ? "It has nothing worth stealing."
				: trait.stolenFrom(mob) ? "Already robbed."
				: loot.full() ? "The egg is full. Sneak + right-click the ground to hatch it!"
				: loot.traits().contains(trait) ? "The egg already has a " + trait.title + "."
				: null;
		if (problem != null) {
			player.sendOverlayMessage(Component.literal(problem));
			return InteractionResult.FAIL;
		}

		Victims.rob(mob, trait);
		Loot next = loot.with(trait, level.getGameTime());
		stack.set(EggThiefMod.LOOT, next);
		if (next.full()) {
			stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		}
		level.sendParticles(ParticleTypes.WITCH, mob.getX(), mob.getY(0.6), mob.getZ(), 25, 0.4, 0.5, 0.4, 0);
		level.playSound(null, mob.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8F, 1.7F);
		player.sendOverlayMessage(Component.literal("Stole its " + trait.title + "! (" + next.traits().size() + "/" + Loot.MAX + ")").withStyle(ChatFormatting.LIGHT_PURPLE));
		return InteractionResult.SUCCESS;
	}

	/** Sneak + right-click a block: hatch. */
	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		if (player == null || !context.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}
		if (!(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		Loot loot = loot(context.getItemInHand());
		if (loot.traits().isEmpty()) {
			player.sendOverlayMessage(Component.literal("It's empty. Let it steal something first."));
			return InteractionResult.FAIL;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		Hatchling hatchling = EggThiefMod.HATCHLING.create(level, EntitySpawnReason.TRIGGERED);
		if (hatchling == null) {
			return InteractionResult.FAIL;
		}
		hatchling.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot() + 180, 0);
		hatchling.tame(player);
		hatchling.hatchWith(loot.traits());
		level.addFreshEntity(hatchling);
		level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 20, 0.3, 0.3, 0.3, 0.05);
		level.playSound(null, pos, SoundEvents.TURTLE_EGG_HATCH, SoundSource.PLAYERS, 1.0F, 0.8F);
		context.getItemInHand().shrink(1);
		return InteractionResult.SUCCESS;
	}

	/** Keep a full egg too long and it robs whoever is carrying it. */
	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity holder, EquipmentSlot slot) {
		Loot loot = loot(stack);
		if (!loot.full() || !(holder instanceof Player player) || level.getGameTime() % 20 != 0) {
			return;
		}
		long stage = (level.getGameTime() - loot.fullAt()) / PATIENCE;
		if (stage >= 1) {
			take(player, MobEffects.SLOWNESS, "legs");
		}
		if (stage >= 2) {
			take(player, MobEffects.WEAKNESS, "strength");
		}
		if (stage >= 3) {
			take(player, MobEffects.DARKNESS, "eyes");
		}
	}

	private static void take(Player player, Holder<MobEffect> effect, String what) {
		if (!player.hasEffect(effect)) {
			player.sendSystemMessage(Component.literal("The egg got bored and stole your " + what + ". Hatch it!").withStyle(ChatFormatting.RED));
		}
		player.addEffect(new MobEffectInstance(effect, 60, 1, false, false, true));
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Loot loot = loot(stack);
		for (Trait trait : loot.traits()) {
			lines.accept(Component.literal(trait.title + ": ").withStyle(ChatFormatting.LIGHT_PURPLE).append(Component.literal(trait.power).withStyle(ChatFormatting.GRAY)));
		}
		if (!loot.full()) {
			lines.accept(Component.literal("Right-click a mob to steal what makes it special").withStyle(ChatFormatting.GRAY));
		}
		if (!loot.traits().isEmpty()) {
			lines.accept(Component.literal("Sneak + right-click the ground to hatch").withStyle(ChatFormatting.GOLD));
		}
		if (loot.full()) {
			lines.accept(Component.literal("Don't carry it for long...").withStyle(ChatFormatting.RED));
		}
	}
}
