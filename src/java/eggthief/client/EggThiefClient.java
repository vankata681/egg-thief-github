package eggthief.client;

import eggthief.EggThiefMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

public class EggThiefClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ModelLayerRegistry.registerModelLayer(HatchlingModel.LAYER, HatchlingModel::create);
		EntityRendererRegistry.register(EggThiefMod.HATCHLING, HatchlingRenderer::new);
		EntityRendererRegistry.register(EggThiefMod.WORKER, WorkerRenderer::new);
	}
}
