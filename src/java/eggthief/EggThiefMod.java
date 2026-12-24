package eggthief;

import com.mojang.serialization.Codec;
import java.util.EnumMap;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;

public class EggThiefMod implements ModInitializer {
	public static final String ID = "eggthief";

	private static final ResourceKey<Item> EGG_KEY = ResourceKey.create(Registries.ITEM, id("thieving_egg"));
	private static final ResourceKey<EntityType<?>> HATCHLING_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("hatchling"));

	public static final DataComponentType<Loot> LOOT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("loot"),
			new DataComponentType.Builder<Loot>().persistent(Loot.CODEC).networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(Loot.CODEC)).build());

	public static final Item EGG = Registry.register(BuiltInRegistries.ITEM, EGG_KEY,
			new ThievingEggItem(new Item.Properties().setId(EGG_KEY).stacksTo(1).rarity(Rarity.RARE)));

	public static final EntityType<Hatchling> HATCHLING = Registry.register(BuiltInRegistries.ENTITY_TYPE, HATCHLING_KEY,
			EntityType.Builder.of(Hatchling::new, MobCategory.CREATURE).sized(0.7F, 1.0F).clientTrackingRange(10).build(HATCHLING_KEY));

	/** How many blocks the worker in this egg has broken. */
	public static final DataComponentType<Integer> WORK = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id("work"),
			new DataComponentType.Builder<Integer>().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

	public static final Map<Job, Item> WORKER_EGGS = new EnumMap<>(Job.class);

	private static final ResourceKey<EntityType<?>> WORKER_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("worker"));
	public static final EntityType<Worker> WORKER = Registry.register(BuiltInRegistries.ENTITY_TYPE, WORKER_KEY,
			EntityType.Builder.of(Worker::new, MobCategory.CREATURE).sized(0.7F, 1.0F).clientTrackingRange(10).build(WORKER_KEY));

	static {
		for (Job job : Job.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(job.getSerializedName() + "_egg"));
			WORKER_EGGS.put(job, Registry.register(BuiltInRegistries.ITEM, key,
					new WorkerEggItem(job, new Item.Properties().setId(key).stacksTo(1).rarity(Rarity.UNCOMMON))));
		}
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(ID, path);
	}

	@Override
	public void onInitialize() {
		FabricDefaultAttributeRegistry.register(HATCHLING, Hatchling.attributes());
		FabricDefaultAttributeRegistry.register(WORKER, Worker.attributes());

		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> Victims.track(entity));
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> Victims.forget(entity));
		ServerTickEvents.END_SERVER_TICK.register(server -> Victims.tick());
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (!level.isClientSide() && !player.isSpectator() && player.getItemInHand(hand).is(Items.BUCKET) && Trait.MILK.stolenFrom(entity)) {
				player.sendOverlayMessage(Component.literal("Nothing comes out. You know what you did."));
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});

		CreativeModeTabEvents.modifyOutputEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("tools_and_utilities")))
				.register(output -> {
					output.accept(EGG);
					WORKER_EGGS.values().forEach(output::accept);
				});
	}
}
