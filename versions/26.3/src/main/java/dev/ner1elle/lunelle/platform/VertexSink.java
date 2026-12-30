package dev.ner1elle.lunelle.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ner1elle.lunelle.core.Rig;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Writes the quads of a rig into a vertex buffer. Glowing quads are drawn full bright. */
record VertexSink(PoseStack.Pose pose, VertexConsumer consumer, int light, float size) implements Rig.Sink {
	private static final int FULL_BRIGHT = 0xF000F0;

	@Override
	public void quad(float[][] c, float u0, float v0, float u1, float v1, boolean glow, float alpha) {
		float ax = c[3][0] - c[0][0], ay = c[3][1] - c[0][1], az = c[3][2] - c[0][2];
		float bx = c[1][0] - c[0][0], by = c[1][1] - c[0][1], bz = c[1][2] - c[0][2];
		float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
		float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
		if (length < 1.0E-6F) return;
		nx /= length;
		ny /= length;
		nz /= length;
		int a = Math.max(0, Math.min(255, Math.round(alpha * 255)));
		// counter-clockwise: top-left, bottom-left, bottom-right, top-right
		vertex(c[0], u0, v0, nx, ny, nz, glow, a);
		vertex(c[3], u0, v1, nx, ny, nz, glow, a);
		vertex(c[2], u1, v1, nx, ny, nz, glow, a);
		vertex(c[1], u1, v0, nx, ny, nz, glow, a);
	}

	private void vertex(float[] p, float u, float v, float nx, float ny, float nz, boolean glow, int a) {
		consumer.addVertex(pose, p[0], p[1], p[2])
			.setColor(255, 255, 255, a)
			.setUv(u / size, v / size)
			.setOverlay(OverlayTexture.NO_OVERLAY)
			.setLight(glow ? FULL_BRIGHT : light)
			.setNormal(pose, nx, ny, nz);
	}
}
