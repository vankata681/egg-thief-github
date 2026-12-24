package eggthief;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** What a worker egg does for a living, and what it learns at each level. */
public enum Job implements StringRepresentable {
	MINER("Miner", "digs a tunnel the way you're looking", "stone and coal", "iron, copper and lapis", "gold, redstone, diamond and emerald", "ancient debris",
			"Fortune I", "Fortune II", "Fortune III"),
	FARMER("Farmer", "harvests and replants around where you stand", "wheat and beetroot", "carrots and potatoes", "melons, pumpkins and sugar cane", "nether wart",
			"Fortune I, and crops grow faster", "Fortune II", "Fortune III"),
	LUMBERJACK("Lumberjack", "chops trees and replants them around where you stand", "oak and birch", "spruce and jungle", "acacia, cherry and mangrove", "dark oak and pale oak",
			"crimson and warped", "faster chopping", "even faster chopping");

	public static final Codec<Job> CODEC = StringRepresentable.fromEnum(Job::values);
	public static final int PER_LEVEL = 500;

	public final String title;
	public final String work;
	private final String[] skills;

	Job(String title, String work, String... skills) {
		this.title = title;
		this.work = work;
		this.skills = skills;
	}

	public int level(int broken) {
		return Math.min(1 + broken / PER_LEVEL, skills.length);
	}

	/** What reaching a level teaches, or null past the last one. */
	public String skill(int level) {
		return level <= skills.length ? skills[level - 1] : null;
	}

	/** Such as "Level 2 (40/500)". */
	public String progress(int broken) {
		int level = level(broken);
		return "Level " + level + (level == skills.length ? " (max)" : " (" + broken % PER_LEVEL + "/" + PER_LEVEL + ")");
	}

	@Override
	public String getSerializedName() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}
}
