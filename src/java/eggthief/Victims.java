package eggthief;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.item.ItemStack;

/** Makes robbed mobs live without the thing they lost. */
public final class Victims {
	/** Robbed mobs that need reminding every tick. */
	private static final Set<Mob> TRACKED = new HashSet<>();
	private static final List<Trait> REMINDED = List.of(Trait.BOOM, Trait.WOOL, Trait.FEATHER, Trait.WEB, Trait.RAM);

	private Victims() {
	}

	public static void rob(Mob mob, Trait trait) {
		mob.addTag(trait.tag());
		if (mob.getCustomName() == null) {
			mob.setCustomName(Component.literal(mob.getType().getDescription().getString() + ", minus its " + trait.title.toLowerCase(java.util.Locale.ROOT)));
		}
		switch (trait) {
			case BOW -> mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
			case BITE -> mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
			case FLAME -> mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(0);
			case HOP -> mob.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(0);
			case MIGHT -> {
				mob.getAttribute(Attributes.SCALE).setBaseValue(0.35);
				mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
			}
			case SNOUT -> mob.setSilent(true);
			default -> { } // MILK: EggThiefMod, REMINDED: tick(), the rest: mixins
		}
		if (trait == Trait.FLAME) {
			mob.setTarget(null);
		}
		track(mob);
	}

	public static void track(Entity entity) {
		if (entity instanceof Mob mob && REMINDED.stream().anyMatch(trait -> trait.stolenFrom(mob))) {
			TRACKED.add(mob);
		}
	}

	public static void forget(Entity entity) {
		TRACKED.remove(entity);
	}

	public static void tick() {
		for (Mob mob : TRACKED) {
			if (mob instanceof Creeper creeper) {
				creeper.setSwellDir(-1);
			} else if (mob instanceof Sheep sheep) {
				if (!sheep.isSheared()) {
					sheep.setSheared(true); // grass doesn't help any more
				}
			} else if (mob instanceof Spider spider) {
				spider.setClimbing(false);
			} else if (mob instanceof Goat goat) {
				goat.getBrain().setMemory(MemoryModuleType.RAM_COOLDOWN_TICKS, 100);
			} else if (!mob.onGround() && !mob.isInWater()) {
				mob.setDeltaMovement(mob.getDeltaMovement().add(0, -0.12, 0)); // a chicken that drops like a brick
			}
		}
	}
}
