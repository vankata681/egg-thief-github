package eggthief;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** An egg with a job. It only breaks natural blocks, and only where its owner put it to work. */
public class Worker extends TamableAnimal {
	private static final EntityDataAccessor<Integer> JOB = SynchedEntityData.defineId(Worker.class, EntityDataSerializers.INT);
	private static final TagKey<Block> DIGS = TagKey.create(Registries.BLOCK, EggThiefMod.id("miner_digs"));
	private static final int CHEST_RANGE = 3;
	/** Ticks of getting nowhere before a worker takes a shortcut. */
	private static final int PATIENCE = 60;
	private static final int BIGGEST_TREE = 300;

	private record Tree(int level, Block sapling) {
	}

	private static final Map<Block, Tree> TREES = Map.ofEntries(
			Map.entry(Blocks.OAK_LOG, new Tree(1, Blocks.OAK_SAPLING)), Map.entry(Blocks.BIRCH_LOG, new Tree(1, Blocks.BIRCH_SAPLING)),
			Map.entry(Blocks.SPRUCE_LOG, new Tree(2, Blocks.SPRUCE_SAPLING)), Map.entry(Blocks.JUNGLE_LOG, new Tree(2, Blocks.JUNGLE_SAPLING)),
			Map.entry(Blocks.ACACIA_LOG, new Tree(3, Blocks.ACACIA_SAPLING)), Map.entry(Blocks.CHERRY_LOG, new Tree(3, Blocks.CHERRY_SAPLING)),
			Map.entry(Blocks.MANGROVE_LOG, new Tree(3, Blocks.MANGROVE_PROPAGULE)), Map.entry(Blocks.DARK_OAK_LOG, new Tree(4, Blocks.DARK_OAK_SAPLING)),
			Map.entry(Blocks.PALE_OAK_LOG, new Tree(4, Blocks.PALE_OAK_SAPLING)), Map.entry(Blocks.CRIMSON_STEM, new Tree(5, Blocks.CRIMSON_FUNGUS)),
			Map.entry(Blocks.WARPED_STEM, new Tree(5, Blocks.WARPED_FUNGUS)));

	private final SimpleContainer belly = new SimpleContainer(27);
	private int broken;
	private boolean working;
	private BlockPos home = BlockPos.ZERO;
	private Direction facing = Direction.NORTH;
	/** How far the miner's tunnel has got. */
	private int slice;

	// Worked out again after a reload.
	private final Deque<BlockPos> todo = new ArrayDeque<>();
	private BlockPos stand = BlockPos.ZERO;
	private BlockPos target;
	private BlockState targetState;
	private int busy;
	private int stuck;
	private int rest;

	public Worker(EntityType<? extends Worker> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.FOLLOW_RANGE, 32);
	}

	public void hatchAs(Job job, int blocksBroken) {
		entityData.set(JOB, job.ordinal());
		broken = blocksBroken;
		rename();
	}

	public Job job() {
		return Job.values()[entityData.get(JOB)];
	}

	public int skillLevel() {
		return job().level(broken);
	}

	public int broken() {
		return broken;
	}

	public boolean isWorking() {
		return working;
	}

	public Container belly() {
		return belly;
	}

	/** Leaves a name tag's name alone. */
	private void rename() {
		if (getCustomName() == null || getCustomName().getString().startsWith(job().title + " Lv ")) {
			setCustomName(Component.literal(job().title + " Lv " + skillLevel()));
		}
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new FloatGoal(this));
		goalSelector.addGoal(2, new FollowOwnerGoal(this, 1.1, 5, 2) {
			@Override
			public boolean canUse() {
				return !working && super.canUse();
			}

			@Override
			public boolean canContinueToUse() {
				return !working && super.canContinueToUse();
			}
		});
		goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 6));
	}

	public void startWork(BlockPos where, Direction way) {
		working = true;
		home = where.immutable();
		facing = way;
		slice = 0;
		stand = home;
		rest = 10;
		todo.clear();
		drop();
		navigation.stop();
	}

	private void stopWork(String why) {
		working = false;
		drop();
		todo.clear();
		if (why != null) {
			tell(Component.literal(getName().getString() + ": " + why).withStyle(ChatFormatting.YELLOW));
		}
	}

	private void tell(Component message) {
		if (getOwner() instanceof ServerPlayer owner) {
			owner.sendSystemMessage(message);
		}
	}

	/** Forgets the block it was working on. */
	private void drop() {
		if (target != null) {
			level().destroyBlockProgress(getId(), target, -1);
		}
		target = null;
		busy = 0;
		stuck = 0;
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(level() instanceof ServerLevel level) || !isAlive() || !working || !level.isLoaded(home)) {
			return;
		}
		if (job() == Job.FARMER && skillLevel() >= 5 && tickCount % 10 == 0) {
			int range = range();
			BlockPos pos = home.offset(random.nextInt(range * 2 + 1) - range, random.nextInt(3) - 1, random.nextInt(range * 2 + 1) - range);
			BlockState state = level.getBlockState(pos);
			if (state.getBlock() instanceof CropBlock crop && !crop.isMaxAge(state)) {
				state.randomTick(level, pos, random);
			}
		}
		if (rest > 0) {
			rest--;
			return;
		}
		if (target == null) {
			target = switch (job()) {
				case MINER -> nextInTunnel(level);
				case FARMER -> nextCrop(level);
				case LUMBERJACK -> nextLog(level);
			};
			if (target == null) {
				rest = job() == Job.MINER ? 10 : 60;
				return;
			}
			targetState = level.getBlockState(target);
		}
		if (level.getBlockState(target) != targetState) {
			drop();
			return;
		}
		double dx = getX() - stand.getX() - 0.5;
		double dz = getZ() - stand.getZ() - 0.5;
		if ((dx * dx + dz * dz > 6 || Math.abs(getY() - stand.getY()) > 3) && stuck < PATIENCE) {
			if (stuck++ % 10 == 0) {
				navigation.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 1.2);
			}
			if (stuck == PATIENCE && job() == Job.MINER) {
				teleportTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5); // the tunnel behind it is always clear
			}
			return;
		}
		getLookControl().setLookAt(Vec3.atCenterOf(target));
		int needed = Math.max(5, 30 - 4 * skillLevel());
		if (++busy < needed) {
			level.destroyBlockProgress(getId(), target, busy * 10 / needed);
			return;
		}
		BlockPos done = target;
		drop();
		finish(level, done, targetState);
	}

	private int range() {
		return job() == Job.FARMER ? 4 + skillLevel() : 6 + skillLevel();
	}

	private ItemStack tool(ServerLevel level) {
		int skill = skillLevel();
		Item[] kinds = job() == Job.MINER ? new Item[] {Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE}
				: job() == Job.FARMER ? new Item[] {Items.WOODEN_HOE} : new Item[] {Items.WOODEN_AXE};
		ItemStack tool = new ItemStack(kinds[Math.min(skill, kinds.length) - 1]);
		if (skill > 4 && job() != Job.LUMBERJACK) {
			tool.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), skill - 4);
		}
		return tool;
	}

	// ---- Miner: a tunnel three wide and three high, plus any ore showing in its walls.

	private BlockPos nextInTunnel(ServerLevel level) {
		ItemStack tool = tool(level);
		while (!todo.isEmpty()) {
			BlockPos ore = todo.poll();
			if (level.getBlockState(ore).is(ConventionalBlockTags.ORES) && canDig(level, ore, tool) && ore.distSqr(stand) <= 36) {
				return ore;
			}
		}
		int length = 32 + 16 * skillLevel();
		for (int looked = 0; looked < 8; looked++) {
			if (slice >= length) {
				stopWork("My tunnel is finished! It's " + length + " blocks long.");
				return null;
			}
			BlockPos middle = home.relative(facing, slice + 1);
			if (!level.isLoaded(middle.relative(facing, 2))) {
				return null;
			}
			BlockPos next = null;
			boolean wet = false;
			for (int side : new int[] {0, -1, 1}) {
				BlockPos column = middle.relative(facing.getClockWise(), side);
				for (int up = 2; up >= 0; up--) {
					if (canDig(level, column.above(up), tool)) {
						return column.above(up);
					}
				}
				wet |= touchesFluid(level, column) || touchesFluid(level, column.above());
				if (next == null && isClear(level, column) && isClear(level, column.above())) {
					next = column;
				}
			}
			if (next == null) {
				stopWork(wet ? "There's water or lava ahead, so I stopped." : "Something I can't break is in the way.");
				return null;
			}
			BlockPos floor = next.below();
			if (!isClear(level, floor) && level.getFluidState(floor).isEmpty() || level.getBlockState(floor).canBeReplaced()
					&& level.setBlockAndUpdate(floor, Blocks.COBBLESTONE.defaultBlockState())) {
				stand = next;
				slice++;
			} else {
				stopWork("I can't cross this safely.");
				return null;
			}
		}
		return null;
	}

	private static boolean isClear(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
	}

	private static boolean touchesFluid(ServerLevel level, BlockPos pos) {
		for (Direction side : Direction.values()) {
			if (!level.getFluidState(pos.relative(side)).isEmpty()) {
				return true;
			}
		}
		return !level.getFluidState(pos).isEmpty();
	}

	private static boolean canDig(ServerLevel level, BlockPos pos, ItemStack tool) {
		BlockState state = level.getBlockState(pos);
		return (state.is(DIGS) || state.is(ConventionalBlockTags.ORES)) && (!state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state))
				&& !touchesFluid(level, pos);
	}

	// ---- Farmer

	private BlockPos nextCrop(ServerLevel level) {
		int range = range();
		BlockPos best = null;
		for (BlockPos pos : BlockPos.betweenClosed(home.offset(-range, -2, -range), home.offset(range, 2, range))) {
			if ((best == null || pos.distSqr(blockPosition()) < best.distSqr(blockPosition())) && level.isLoaded(pos) && isRipe(level, pos)) {
				best = pos.immutable();
			}
		}
		if (best != null) {
			stand = best;
		}
		return best;
	}

	private boolean isRipe(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		int skill = skillLevel();
		if (state.is(Blocks.CARROTS) || state.is(Blocks.POTATOES)) {
			return skill >= 2 && ((CropBlock) state.getBlock()).isMaxAge(state);
		}
		if (state.getBlock() instanceof CropBlock crop) {
			return crop.isMaxAge(state);
		}
		if (state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN)) { // only ones still on their stem, not a decoration
			return skill >= 3 && Direction.Plane.HORIZONTAL.stream().anyMatch(side -> {
				BlockState stem = level.getBlockState(pos.relative(side));
				return stem.getBlock() instanceof AttachedStemBlock && stem.getValue(AttachedStemBlock.FACING) == side.getOpposite();
			});
		}
		if (state.is(Blocks.SUGAR_CANE)) { // from the top down, leaving the bottom piece to grow
			return skill >= 3 && level.getBlockState(pos.below()).is(Blocks.SUGAR_CANE) && !level.getBlockState(pos.above()).is(Blocks.SUGAR_CANE);
		}
		return state.is(Blocks.NETHER_WART) && skill >= 4 && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE;
	}

	// ---- Lumberjack

	private BlockPos nextLog(ServerLevel level) {
		while (!todo.isEmpty()) {
			BlockPos log = todo.poll();
			if (TREES.containsKey(level.getBlockState(log).getBlock())) {
				return log;
			}
		}
		int range = range();
		List<BlockPos> trunks = new ArrayList<>();
		for (BlockPos pos : BlockPos.betweenClosed(home.offset(-range, -4, -range), home.offset(range, 4, range))) {
			if (level.isLoaded(pos)) {
				Block block = level.getBlockState(pos).getBlock();
				Tree tree = TREES.get(block);
				if (tree != null && tree.level <= skillLevel() && !level.getBlockState(pos.below()).is(block)) {
					trunks.add(pos.immutable());
				}
			}
		}
		trunks.sort(Comparator.comparingDouble(pos -> pos.distSqr(blockPosition())));
		for (BlockPos trunk : trunks) {
			List<BlockPos> logs = tree(level, trunk);
			if (!logs.isEmpty()) {
				logs.sort((a, b) -> b.getY() - a.getY());
				todo.addAll(logs);
				stand = trunk;
				return todo.poll();
			}
		}
		return null;
	}

	/** Every joined log, or nothing if it has no natural leaves: log cabins are not trees. */
	private static List<BlockPos> tree(ServerLevel level, BlockPos trunk) {
		Block log = level.getBlockState(trunk).getBlock();
		List<BlockPos> logs = new ArrayList<>(List.of(trunk));
		Set<BlockPos> seen = new HashSet<>(logs);
		int leaves = 0;
		for (int i = 0; i < logs.size() && logs.size() < BIGGEST_TREE; i++) {
			BlockPos at = logs.get(i);
			for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
				if (!level.isLoaded(near) || Math.abs(near.getX() - trunk.getX()) > 8 || Math.abs(near.getZ() - trunk.getZ()) > 8 || seen.contains(near)) {
					continue;
				}
				BlockPos pos = near.immutable();
				seen.add(pos);
				BlockState state = level.getBlockState(pos);
				if (state.is(log)) {
					logs.add(pos);
				} else if (state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT) || state.is(BlockTags.WART_BLOCKS)) {
					leaves++;
				}
			}
		}
		return leaves >= 5 ? logs : List.of();
	}

	// ---- After a block breaks

	private void finish(ServerLevel level, BlockPos pos, BlockState state) {
		List<ItemStack> drops = new ArrayList<>(Block.getDrops(state, level, pos, level.getBlockEntity(pos), this, tool(level)));
		level.destroyBlock(pos, false, this);
		BlockState replant = null;
		if (state.getBlock() instanceof CropBlock crop) {
			replant = crop.getStateForAge(0);
			paySeed(drops, state.getBlock().asItem());
		} else if (state.is(Blocks.NETHER_WART)) {
			replant = state.setValue(NetherWartBlock.AGE, 0);
			paySeed(drops, Items.NETHER_WART);
		} else if (job() == Job.LUMBERJACK) {
			replant = TREES.get(state.getBlock()).sapling.defaultBlockState();
		} else if (job() == Job.MINER) {
			for (Direction side : Direction.values()) {
				if (level.getBlockState(pos.relative(side)).is(ConventionalBlockTags.ORES)) {
					todo.addFirst(pos.relative(side));
				}
			}
		}
		if (replant != null && level.getBlockState(pos).isAir() && replant.canSurvive(level, pos)) {
			level.setBlockAndUpdate(pos, replant);
		}

		boolean full = false;
		for (ItemStack stack : drops) {
			ItemStack left = belly.addItem(stack);
			if (!left.isEmpty()) {
				spawnAtLocation(level, left);
				full = true;
			}
		}
		emptyIntoChests(level);
		learn(level);
		if (full && !belly.isEmpty() && working) {
			stopWork("I'm full! Sneak + right-click me to take everything, or put a chest where I start.");
		}
	}

	/** One seed from the harvest goes back in the ground. */
	private static void paySeed(List<ItemStack> drops, Item seed) {
		for (ItemStack stack : drops) {
			if (stack.is(seed)) {
				stack.shrink(1);
				break;
			}
		}
		drops.removeIf(ItemStack::isEmpty);
	}

	private void emptyIntoChests(ServerLevel level) {
		for (BlockPos pos : BlockPos.betweenClosed(home.offset(-CHEST_RANGE, -1, -CHEST_RANGE), home.offset(CHEST_RANGE, 2, CHEST_RANGE))) {
			Block block = level.getBlockState(pos).getBlock();
			if (belly.isEmpty() || !(block instanceof ChestBlock || block instanceof BarrelBlock)) {
				continue;
			}
			Container chest = HopperBlockEntity.getContainerAt(level, pos);
			if (chest != null) {
				for (int i = 0; i < belly.getContainerSize(); i++) {
					if (!belly.getItem(i).isEmpty()) {
						belly.setItem(i, HopperBlockEntity.addItem(null, chest, belly.getItem(i), null));
					}
				}
			}
		}
	}

	private void learn(ServerLevel level) {
		int before = skillLevel();
		broken++;
		int now = skillLevel();
		if (now > before) {
			rename();
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(0.6), getZ(), 25, 0.5, 0.5, 0.5, 0);
			playSound(SoundEvents.PLAYER_LEVELUP, 1, 1.2F);
			tell(Component.literal("Your " + job().title + " reached level " + now + "! It learned: " + job().skill(now) + ".").withStyle(ChatFormatting.GREEN));
		}
	}

	/** Sneaking takes its items, food heals it, anything else starts or stops work. */
	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!isOwnedBy(player) || hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}
		if (level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		ItemStack held = player.getItemInHand(hand);
		String progress = job().progress(broken);
		if (player.isSecondaryUseActive()) {
			player.sendOverlayMessage(Component.literal(belly.isEmpty() ? "It isn't carrying anything. " + progress : "Took everything it was carrying. " + progress));
			for (ItemStack stack : belly.removeAllItems()) {
				if (!player.getInventory().add(stack)) {
					player.drop(stack, false);
				}
			}
			playSound(SoundEvents.ITEM_PICKUP, 0.6F, 1);
		} else if (held.has(DataComponents.FOOD) && getHealth() < getMaxHealth()) {
			heal(8);
			held.consume(1, player);
			playSound(SoundEvents.GENERIC_EAT.value(), 1, 1.3F);
		} else if (working) {
			stopWork(null);
			player.sendOverlayMessage(Component.literal("Following you. " + progress));
		} else {
			startWork(player.blockPosition(), player.getDirection());
			player.sendOverlayMessage(Component.literal("Working here. " + progress));
		}
		return InteractionResult.SUCCESS;
	}

	/** Its egg comes back with everything it learned. */
	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level() instanceof ServerLevel level) {
			drop();
			ItemStack egg = new ItemStack(EggThiefMod.WORKER_EGGS.get(job()));
			egg.set(EggThiefMod.WORK, broken);
			spawnAtLocation(level, egg);
			belly.removeAllItems().forEach(stack -> spawnAtLocation(level, stack));
		}
	}

	@Override
	public boolean fireImmune() {
		return true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(JOB, 0);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.store("job", Job.CODEC, job());
		output.putInt("broken", broken);
		output.putBoolean("working", working);
		output.store("home", BlockPos.CODEC, home);
		output.store("facing", Direction.CODEC, facing);
		output.putInt("slice", slice);
		belly.storeAsItemList(output.list("belly", ItemStack.CODEC));
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		entityData.set(JOB, input.read("job", Job.CODEC).orElse(Job.MINER).ordinal());
		broken = input.getIntOr("broken", 0);
		working = input.getBooleanOr("working", false);
		home = input.read("home", BlockPos.CODEC).orElse(blockPosition());
		facing = input.read("facing", Direction.CODEC).orElse(Direction.NORTH);
		slice = input.getIntOr("slice", 0);
		stand = slice > 0 ? home.relative(facing, slice) : home;
		belly.fromItemList(input.listOrEmpty("belly", ItemStack.CODEC));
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
