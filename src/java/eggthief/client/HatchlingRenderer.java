package eggthief.client;

import eggthief.EggThiefMod;
import eggthief.Hatchling;
import eggthief.Trait;
import java.util.Arrays;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

public class HatchlingRenderer extends MobRenderer<Hatchling, HatchlingRenderer.State, HatchlingModel> {
	private static final Identifier[] TEXTURES = Arrays.stream(Trait.values())
			.map(t -> EggThiefMod.id("textures/entity/hatchling_" + t.getSerializedName() + ".png")).toArray(Identifier[]::new);

	public HatchlingRenderer(EntityRendererProvider.Context context) {
		super(context, new HatchlingModel(context.bakeLayer(HatchlingModel.LAYER)), 0.4F);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(Hatchling hatchling, State state, float partialTick) {
		super.extractRenderState(hatchling, state, partialTick);
		state.shell = hatchling.shell();
		state.sitting = hatchling.isInSittingPose();
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return TEXTURES[state.shell];
	}

	public static class State extends LivingEntityRenderState {
		int shell;
		boolean sitting;
	}
}
