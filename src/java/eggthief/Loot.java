package eggthief;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;

/** What an egg is holding. fullAt is the game time of its last theft, or -1 while it still has room. */
public record Loot(List<Trait> traits, long fullAt) {
	public static final int MAX = 3;
	public static final Loot EMPTY = new Loot(List.of(), -1);
	public static final Codec<Loot> CODEC = RecordCodecBuilder.create(i -> i.group(
			Trait.CODEC.listOf().fieldOf("traits").forGetter(Loot::traits),
			Codec.LONG.fieldOf("full_at").forGetter(Loot::fullAt)).apply(i, Loot::new));

	public boolean full() {
		return traits.size() >= MAX;
	}

	public Loot with(Trait trait, long time) {
		List<Trait> list = new ArrayList<>(traits);
		list.add(trait);
		return new Loot(List.copyOf(list), list.size() >= MAX ? time : -1);
	}
}
