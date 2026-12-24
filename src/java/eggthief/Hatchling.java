package eggthief;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** An egg on legs that uses everything the egg stole to look after its owner. */
public class Hatchling extends TamableAnimal {
	private static final EntityDataAccessor<Integer> SHELL = SynchedEntityData.defineId(Hatchling.class, EntityDataSerializers.INT);
	private static final double CARE_RANGE = 24;
	private static final Item[] TREASURE = {Items.RAW_IRON, Items.RAW_IRON, Items.RAW_GOLD, Items.COAL, Items.REDSTONE,
			Items.CARROT, Items.POTATO, Items.LAPIS_LAZULI, Items.EMERALD, Items.DIAMOND};

	private static final double SMALL = 0.6;

	private List<Trait> traits = List.of();

	public Hatchling(EntityType<? extends Hatchling> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.ATTACK_DAMAGE, 3)
				.add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.FOLLOW_RANGE, 24);
	}

	public void hatchWith(List<Trait> stolen) {
		setTraits(stolen);
		if (has(Trait.BITE)) {
			getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(9);
		}
		if (has(Trait.MIGHT)) {
			getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
			getAttribute(Attributes.SCALE).setBaseValue(1.7);
		}
		setHealth(getMaxHealth());
		setCustomName(Component.literal(stolen.stream().map(t -> t.title).collect(Collectors.joining("-")) + " Thing"));
	}

	/** Two half-strength copies take over. They are too small to split again. */
	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!(level() instanceof ServerLevel level) || !has(Trait.SPLIT) || getAttributeBaseValue(Attributes.SCALE) < 1) {
			return;
		}
		for (int side = -1; side <= 1; side += 2) {
			Hatchling half = EggThiefMod.HATCHLING.create(level, EntitySpawnReason.TRIGGERED);
			if (half == null) {
				return;
			}
			half.snapTo(getX() + side * 0.3, getY(), getZ(), getYRot(), 0);
			half.setTame(true, false);
			half.setOwnerReference(getOwnerReference());
			half.hatchWith(traits);
			half.getAttribute(Attributes.MAX_HEALTH).setBaseValue(getAttributeBaseValue(Attributes.MAX_HEALTH) / 2);
			half.getAttribute(Attributes.SCALE).setBaseValue(SMALL);
			half.setHealth(half.getMaxHealth());
			half.setCustomName(Component.literal("Small " + half.getCustomName().getString()));
			level.addFreshEntity(half);
		}
		playSound(SoundEvents.SLIME_SQUISH, 1, 1);
	}

	private void setTraits(List<Trait> stolen) {
		traits = List.copyOf(stolen);
		entityData.set(SHELL, stolen.isEmpty() ? 0 : stolen.getFirst().ordinal());
	}

	public List<Trait> traits() {
		return traits;
	}

	public boolean has(Trait trait) {
		return traits.contains(trait);
	}

	/** Which trait colours the shell. */
	public int shell() {
		return entityData.get(SHELL);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new FloatGoal(this));
		goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
		goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.2, true));
		goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.1, 5, 2));
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8));
		goalSelector.addGoal(6, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
		targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
		targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false,
				(target, level) -> !(target instanceof NeutralMob) && !isOrderedToSit()));
	}

	@Override
	public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
		return !(target instanceof TamableAnimal pet && pet.isOwnedBy(owner));
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (level() instanceof ServerLevel level && isAlive()) {
			LivingEntity target = getTarget();
			if (target != null && target.isAlive()) {
				fight(level, target);
			}
			if (getOwner() instanceof LivingEntity owner && owner.isAlive() && owner.level() == level && distanceToSqr(owner) < CARE_RANGE * CARE_RANGE) {
				careFor(owner);
			}
			if (has(Trait.SNOUT) && tickCount % 1200 == 0) {
				spawnAtLocation(level, new ItemStack(TREASURE[random.nextInt(TREASURE.length)]));
				playSound(SoundEvents.ITEM_PICKUP, 1, 0.6F);
			}
		}
	}

	private void fight(ServerLevel level, LivingEntity target) {
		double distance = distanceTo(target);
		if (has(Trait.BLINK) && tickCount % 40 == 0 && distance > 5) {
			randomTeleport(target.getX() + random.nextInt(3) - 1, target.getY(), target.getZ() + random.nextInt(3) - 1, true);
			playSound(SoundEvents.ENDERMAN_TELEPORT, 0.7F, 1.5F);
		}
		if (has(Trait.BOW) && tickCount % 30 == 0 && distance > 3 && hasLineOfSight(target)) {
			Arrow arrow = new Arrow(level, this, new ItemStack(Items.ARROW), null);
			double dx = target.getX() - getX();
			double dz = target.getZ() - getZ();
			arrow.shoot(dx, target.getY(0.33) - arrow.getY() + Math.sqrt(dx * dx + dz * dz) * 0.2, dz, 1.6F, 2);
			arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
			level.addFreshEntity(arrow);
			playSound(SoundEvents.SKELETON_SHOOT, 1, 1.4F);
		}
		if (has(Trait.WEB) && tickCount % 40 == 0 && distance < 10 && hasLineOfSight(target)) {
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 3), this);
			level.sendParticles(ParticleTypes.ITEM_COBWEB, target.getX(), target.getY(0.5), target.getZ(), 15, 0.3, 0.5, 0.3, 0.05);
			playSound(SoundEvents.COBWEB_PLACE, 1, 1.2F);
		}
		if (has(Trait.SONIC) && tickCount % 100 == 0 && distance < 14) {
			Vec3 from = getEyePosition();
			Vec3 way = target.getEyePosition().subtract(from);
			for (int i = 1; i <= Math.ceil(way.length()); i++) {
				Vec3 at = from.add(way.normalize().scale(i));
				level.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			}
			playSound(SoundEvents.WARDEN_SONIC_BOOM, 1.5F, 1.4F);
			target.hurtServer(level, damageSources().sonicBoom(this), 10);
		}
		if (has(Trait.BOOM) && tickCount % 80 == 0 && distance < 4) {
			// Only monsters are hurt: no craters, and the owner and their animals are safe.
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(0.5), getZ(), 1, 0, 0, 0, 0);
			playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 1.3F);
			for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4), e -> e == target || e instanceof Monster)) {
				victim.hurtServer(level, damageSources().mobAttack(this), 14);
			}
		}
	}

	private void careFor(LivingEntity owner) {
		if (has(Trait.FEATHER) && owner.fallDistance > 2.5) {
			owner.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, true, false, true));
		}
		if (tickCount % 20 != 0) {
			return;
		}
		if (has(Trait.MILK)) {
			for (MobEffectInstance effect : new ArrayList<>(owner.getActiveEffects())) {
				if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
					owner.removeEffect(effect.getEffect());
				}
			}
		}
		if (has(Trait.BREW) && tickCount % 100 == 0 && owner.getHealth() < owner.getMaxHealth()) {
			owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1, true, true, true));
			playSound(SoundEvents.WITCH_DRINK, 1, 1.4F);
		}
		if (has(Trait.WOOL) && !owner.hasEffect(MobEffects.ABSORPTION)) {
			owner.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 1, true, false, true));
		}
		if (has(Trait.FLAME)) {
			owner.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false, true));
		}
		if (has(Trait.HOP)) {
			owner.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 100, 1, true, false, true));
		}
	}

	/** Fire can't hurt something that stole a blaze's flame. */
	@Override
	public boolean fireImmune() {
		return super.fireImmune() || traits != null && has(Trait.FLAME); // null while the superclass constructor runs
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit && has(Trait.FLAME)) {
			target.igniteForSeconds(5);
		}
		if (hit && has(Trait.STING) && target instanceof LivingEntity victim) {
			victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1), this); // poison does nothing to zombies
		}
		if (hit && has(Trait.RAM)) {
			Vec3 away = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ()).normalize();
			target.setDeltaMovement(away.x * 1.1, 0.5, away.z * 1.1);
		}
		return hit;
	}

	/** Food heals it; anything else tells it to sit or follow. */
	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!isOwnedBy(player) || hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (!level().isClientSide()) {
			ItemStack stack = player.getItemInHand(hand);
			if (stack.has(DataComponents.FOOD) && getHealth() < getMaxHealth()) {
				heal(8);
				stack.consume(1, player);
				playSound(SoundEvents.GENERIC_EAT.value(), 1, 1.3F);
			} else {
				setOrderedToSit(!isOrderedToSit());
				navigation.stop();
				setTarget(null);
				player.sendOverlayMessage(Component.literal(isOrderedToSit() ? "Staying here" : "Following you"));
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SHELL, 0);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.store("traits", Trait.CODEC.listOf(), traits);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setTraits(input.read("traits", Trait.CODEC.listOf()).orElse(List.of()));
	}

	@Override
	public boolean isFood(ItemStack stack) {
		return false; // no breeding
	}

	@Override
	public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
		return null;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.TURTLE_EGG_CRACK;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.TURTLE_EGG_CRACK;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.TURTLE_EGG_BREAK;
	}
}
