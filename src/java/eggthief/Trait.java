package eggthief;

import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/** The thing that makes a mob that mob. The egg can take it; the mob never gets it back. */
public enum Trait implements StringRepresentable {
	BOOM("Boom", "blows up on enemies and survives", "creeper"),
	BOW("Bow", "shoots arrows", "skeleton stray bogged"),
	BLINK("Blink", "teleports to its target", "enderman"),
	FEATHER("Feather", "catches you when you fall", "chicken"),
	WOOL("Wool", "cushions you with extra hearts", "sheep"),
	MILK("Milk", "cures your bad effects", "cow mooshroom"),
	BITE("Bite", "hits much harder", "zombie husk drowned"),
	FLAME("Flame", "burns enemies, fireproofs you", "blaze"),
	HOP("Hop", "makes you jump higher", "rabbit"),
	SNOUT("Snout", "digs up treasure every minute", "pig"),
	MIGHT("Might", "big and very tough", "iron_golem"),
	WEB("Web", "ties enemies up so they crawl", "spider cave_spider"),
	SPLIT("Split", "splits into two small ones when it dies", "slime magma_cube"),
	BREW("Brew", "heals you when you're hurt", "witch"),
	SONIC("Sonic", "blasts enemies through walls", "warden"),
	STING("Sting", "venom that even works on zombies", "bee"),
	RAM("Ram", "sends enemies flying", "goat");

	public static final Codec<Trait> CODEC = StringRepresentable.fromEnum(Trait::values);

	public final String title;
	public final String power;
	private final List<String> victims;

	Trait(String title, String power, String victims) {
		this.title = title;
		this.power = power;
		this.victims = List.of(victims.split(" "));
	}

	/** The trait this kind of mob has, or null if it has nothing worth stealing. */
	public static Trait of(EntityType<?> type) {
		var id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
		for (Trait trait : values()) {
			if (id.getNamespace().equals("minecraft") && trait.victims.contains(id.getPath())) {
				return trait;
			}
		}
		return null;
	}

	public boolean stolenFrom(Entity entity) {
		return entity.entityTags().contains(tag());
	}

	public String tag() {
		return "eggthief.no_" + getSerializedName();
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}
}
