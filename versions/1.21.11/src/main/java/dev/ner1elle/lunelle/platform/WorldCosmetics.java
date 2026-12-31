package dev.ner1elle.lunelle.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.ner1elle.lunelle.core.Catalog;
import dev.ner1elle.lunelle.core.Follow;
import dev.ner1elle.lunelle.core.Rig;
import dev.ner1elle.lunelle.core.State;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/** Familiars (their own follow motion in world space) and the sparkle particles. */
final class WorldCosmetics {
	private static final double PIXEL = 0.9375 / 16.0;
	private static final long START = System.nanoTime();
	private static final Map<String, Follow> MOTION = new HashMap<>();
	private static final Map<String, Follow.Config> CONFIG = new HashMap<>();
	private static ClientLevel lastLevel;
	private static long lastNanos;

	static void init() {
		WorldRenderEvents.BEFORE_TRANSLUCENT.register(WorldCosmetics::render);
	}

	private static Follow.Config config(String id) {
		return CONFIG.computeIfAbsent(id, key -> Follow.Config.load(
			FabricLoader.getInstance().getConfigDir().resolve("lunelle_familiars"), key));
	}

	private static void render(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		ClientLevel level = mc.level;
		State.Settings settings = LunElleClient.state.settings();
		if (player == null || level == null || context.consumers() == null) return;
		if (level != lastLevel) {
			lastLevel = level;
			MOTION.clear();
		}
		long now = System.nanoTime();
		double dt = mc.isPaused() ? 0 : (now - lastNanos) / 1.0e9;
		lastNanos = now;
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		Vec3 camera = context.worldState().cameraRenderState.pos;

		for (Catalog.Cosmetic cosmetic : LunElleClient.state.equipped()) {
			if (!cosmetic.familiar) continue;
			Follow.Config cfg = config(cosmetic.id);
			Rig rig = Rig.get(cosmetic.id);
			if (cfg == null || rig == null) continue;

			Vec3 base = player.getPosition(partial);
			float bodyYaw = player.yBodyRotO + Follow.wrap(player.yBodyRot - player.yBodyRotO) * partial;
			double yaw = Math.toRadians(bodyYaw), right = cfg.right * cfg.distance, back = cfg.back * cfg.distance;
			Follow motion = MOTION.computeIfAbsent(cosmetic.id, key -> new Follow());
			motion.update(base.x - Math.cos(yaw) * right + Math.sin(yaw) * back, base.y + cfg.up - (player.isCrouching() ? 0.25 : 0),
				base.z - Math.sin(yaw) * right - Math.cos(yaw) * back, bodyYaw, dt, cfg.stiffness);

			boolean hidden = !settings.cosmetics || player.isInvisible()
				|| mc.options.getCameraType().isFirstPerson() && !settings.familiarsFirstPerson;
			if (hidden) continue;

			double seconds = (now - START) / 1.0e9;
			BlockPos at = BlockPos.containing(motion.x, motion.y, motion.z);
			int light = (level.getBrightness(LightLayer.BLOCK, at) << 4) | (level.getBrightness(LightLayer.SKY, at) << 20);
			double heading = Math.toRadians(motion.yaw);
			float roll = clamp((float) (-Math.cos(heading) * motion.vx - Math.sin(heading) * motion.vz) * 7, 28);
			float pitch = clamp((float) (-Math.sin(heading) * motion.vx + Math.cos(heading) * motion.vz) * 4, 20);

			PoseStack pose = context.matrices();
			pose.pushPose();
			pose.translate(motion.x - camera.x, motion.y + Math.sin(seconds * 2.1) * cfg.bob - camera.y, motion.z - camera.z);
			pose.mulPose(Axis.YP.rotationDegrees(180 - motion.yaw));
			pose.mulPose(Axis.ZP.rotationDegrees(-roll));
			pose.mulPose(Axis.XP.rotationDegrees(-pitch));
			pose.scale(cfg.scale / 16, cfg.scale / 16, cfg.scale / 16);
			VertexConsumer consumer = context.consumers().getBuffer(RenderTypes.entityTranslucent(
				Identifier.fromNamespaceAndPath("lunelle", "textures/cosmetic/" + cosmetic.id + ".png")));
			rig.emit(rig.time((float) (seconds * 20), settings), 0, new VertexSink(pose.last(), consumer, light, rig.textureSize()));
			pose.popPose();
		}
	}

	static void particles(Minecraft mc) {
		State.Settings settings = LunElleClient.state.settings();
		LocalPlayer player = mc.player;
		if (player == null || mc.level == null || mc.isPaused() || player.isInvisible() || !settings.particles || !settings.cosmetics) return;
		if (mc.options.getCameraType().isFirstPerson()) return;
		long time = mc.level.getGameTime();
		for (Catalog.Cosmetic cosmetic : LunElleClient.state.equipped()) {
			Rig rig = Rig.get(cosmetic.id);
			Rig.Particles p = rig == null ? null : rig.particles();
			if (p == null || p.points == null || p.points.length == 0 || p.interval_ticks <= 0) continue;
			if (time % p.interval_ticks != 0) continue;
			float[] point = p.points[mc.level.random.nextInt(p.points.length)];
			if (point == null || point.length < 3) continue;
			double unit = PIXEL, x = player.getX(), y = player.getY() + 24 * PIXEL, z = player.getZ();
			double yaw = Math.toRadians(player.yBodyRot);
			if (cosmetic.familiar) {
				Follow motion = MOTION.get(cosmetic.id);
				Follow.Config cfg = config(cosmetic.id);
				if (motion == null || cfg == null) continue;
				unit = cfg.scale / 16.0;
				x = motion.x;
				y = motion.y;
				z = motion.z;
				yaw = Math.toRadians(motion.yaw);
			}
			double px = point[0] * unit, py = point[1] * unit, pz = point[2] * unit;
			mc.level.addParticle(ParticleTypes.END_ROD, x - Math.cos(yaw) * px + Math.sin(yaw) * pz, y + py,
				z - Math.sin(yaw) * px - Math.cos(yaw) * pz, 0, 0.003, 0);
		}
	}

	private static float clamp(float v, float limit) {
		return Math.max(-limit, Math.min(limit, v));
	}
}
