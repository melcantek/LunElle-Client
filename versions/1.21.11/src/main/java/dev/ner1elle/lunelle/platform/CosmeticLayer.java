package dev.ner1elle.lunelle.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ner1elle.lunelle.core.Catalog;
import dev.ner1elle.lunelle.core.Rig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Head and body cosmetics of the local player, also visible in the menu preview. */
public final class CosmeticLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	public CosmeticLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
		Minecraft mc = Minecraft.getInstance();
		if (!LunElleClient.state.settings().cosmetics || state.isInvisible || mc.player == null || state.id != mc.player.getId()) return;

		for (Catalog.Cosmetic cosmetic : LunElleClient.state.equipped()) {
			if (cosmetic.familiar) continue;
			Rig rig = Rig.get(cosmetic.id);
			if (rig == null) continue;
			float time = rig.time(state.ageInTicks, LunElleClient.state.settings());
			float walk = Math.min(1.0F, state.walkAnimationSpeed);
			Identifier texture = Identifier.fromNamespaceAndPath("lunelle", "textures/cosmetic/" + cosmetic.id + ".png");

			poseStack.pushPose();
			if (rig.attachedToHead()) getParentModel().head.translateAndRotate(poseStack);
			else getParentModel().body.translateAndRotate(poseStack);
			poseStack.scale(-1 / 16.0F, -1 / 16.0F, 1 / 16.0F);
			collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(texture),
				(pose, consumer) -> rig.emit(time, walk, new VertexSink(pose, consumer, light, rig.textureSize())));
			poseStack.popPose();
		}
	}
}
