package eggthief.client;

import eggthief.EggThiefMod;
import eggthief.Job;
import eggthief.Worker;
import java.util.Arrays;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

public class WorkerRenderer extends MobRenderer<Worker, HatchlingRenderer.State, HatchlingModel> {
	private static final Identifier[] TEXTURES = Arrays.stream(Job.values())
			.map(j -> EggThiefMod.id("textures/entity/worker_" + j.getSerializedName() + ".png")).toArray(Identifier[]::new);

	public WorkerRenderer(EntityRendererProvider.Context context) {
		super(context, new HatchlingModel(context.bakeLayer(HatchlingModel.LAYER)), 0.4F);
	}

	@Override
	public HatchlingRenderer.State createRenderState() {
		return new HatchlingRenderer.State();
	}

	@Override
	public void extractRenderState(Worker worker, HatchlingRenderer.State state, float partialTick) {
		super.extractRenderState(worker, state, partialTick);
		state.shell = worker.job().ordinal();
	}

	@Override
	public Identifier getTextureLocation(HatchlingRenderer.State state) {
		return TEXTURES[state.shell];
	}
}
