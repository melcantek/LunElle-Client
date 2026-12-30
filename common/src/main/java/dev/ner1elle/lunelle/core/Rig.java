package dev.ner1elle.lunelle.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A cosmetic: hierarchical parts and ribbons plus looping animation channels.
 * Coordinates are pixels, origin at the neck, +x player's right, +y up, +z behind.
 */
public final class Rig {
	public interface Sink {
		/** Corners are top-left, top-right, bottom-right, bottom-left seen from outside; uv in texture pixels. */
		void quad(float[][] corners, float u0, float v0, float u1, float v1, boolean glow, float alpha);
	}

	static final class Rot { String axis; float angle; float[] origin; }
	static final class Cube { float[] from, to, uv; float[][] faceUv; String faces; boolean glow; Rot rot, roll; }
	static final class Part { String name, parent; float[] pivot; List<Cube> cubes; }
	static final class Ribbon { String name; float[] anchor, width, uv; float length, rest_x, rest_z; int segments; }
	public static final class Particles { public int interval_ticks; public float[][] points; }
	static final class Model { String attach; int texture_size; List<Part> parts; List<Ribbon> ribbons; Particles particles; }
	static final class Channel { String channel, axis, type; float amp, phase; int cycles; }
	static final class Wave { float amp, phase, spread; int cycles; }
	static final class RibbonAnim { Wave wave_x, wave_z, twist; float walk_lift; }
	static final class Animation { int loop_ticks; Map<String, List<Channel>> parts; Map<String, RibbonAnim> ribbons; }

	private static final String FACE_KEYS = "nsewud";
	private static final int[][][] FACES = {
		{{1,1,0},{0,1,0},{0,0,0},{1,0,0}}, {{0,1,1},{1,1,1},{1,0,1},{0,0,1}}, {{1,1,1},{1,1,0},{1,0,0},{1,0,1}},
		{{0,1,0},{0,1,1},{0,0,1},{0,0,0}}, {{0,1,0},{1,1,0},{1,1,1},{0,1,1}}, {{0,0,1},{1,0,1},{1,0,0},{0,0,0}}};
	private static final Map<String, Rig> CACHE = new HashMap<>();

	private final Model model;
	private final Animation animation;

	private Rig(Model model, Animation animation) {
		this.model = model;
		this.animation = animation;
	}

	/** Cached; returns null (and logs once) when an asset is missing. */
	public static Rig get(String id) {
		if (!CACHE.containsKey(id)) {
			Model m = Catalog.json("cosmetics/" + id + ".json", Model.class);
			Animation a = Catalog.json("animations/" + id + ".json", Animation.class);
			CACHE.put(id, m == null || a == null ? null : new Rig(m, a));
		}
		return CACHE.get(id);
	}

	public boolean attachedToHead() {
		return "head".equals(model.attach);
	}

	public int textureSize() {
		return model.texture_size;
	}

	public Particles particles() {
		return model.particles;
	}

	/** Loop position 0..1 for a time in ticks, honouring speed, on/off and animation quality. */
	public float time(float ticks, State.Settings s) {
		if (!s.animations) return 0;
		float scaled = ticks * s.speed;
		float step = s.quality == 0 ? 2.0F : s.quality == 1 ? 0.5F : 0;
		if (step > 0) scaled = (float) Math.floor(scaled / step) * step;
		float t = (scaled % animation.loop_ticks) / animation.loop_ticks;
		return t < 0 ? t + 1 : t;
	}

	private static float value(Channel c, float t) {
		double phase = 2 * Math.PI * c.cycles * t + c.phase;
		return switch (c.type) {
			case "spin" -> 360.0F * c.cycles * t + c.phase;
			case "blink" -> (t * c.cycles + c.phase) % 1.0F < 0.018F ? 1.0F : 0.0F;
			case "flick" -> c.amp * (float) Math.pow(Math.max(0, Math.sin(phase)), 24);
			default -> c.amp * (float) Math.sin(phase);
		};
	}

	public void emit(float t, float walk, Sink sink) {
		Map<String, Mat> matrices = new HashMap<>();
		for (Part part : model.parts) {   // parents are listed before their children
			float[] pos = new float[3], rot = new float[3];
			float scale = 1, alpha = 1;
			List<Channel> channels = animation.parts.get(part.name);
			if (channels != null) {
				for (Channel c : channels) {
					float v = value(c, t);
					int axis = c.axis == null ? 0 : "xyz".indexOf(c.axis.charAt(0));
					switch (c.channel) {
						case "pos" -> pos[Math.max(0, axis)] += v;
						case "rot" -> rot[Math.max(0, axis)] += v;
						case "scale" -> scale += v;
						default -> alpha = 1 - c.amp + v;
					}
				}
			}
			float[] p = part.pivot;
			Mat base = part.parent == null ? new Mat() : new Mat(matrices.get(part.parent));
			base.translate(p[0] + pos[0], p[1] + pos[1], p[2] + pos[2])
				.rotate('z', rot[2]).rotate('y', rot[1]).rotate('x', rot[0])
				.scale(scale).translate(-p[0], -p[1], -p[2]);
			matrices.put(part.name, base);
			if (alpha < 0.01F) continue;
			for (Cube cube : part.cubes) {
				Mat m = base;
				if (cube.rot != null || cube.roll != null) {
					m = new Mat(base);
					around(m, cube.rot);
					around(m, cube.roll);
				}
				for (int f = 0; f < 6; f++) {
					if (cube.faces.indexOf(FACE_KEYS.charAt(f)) < 0) continue;
					float[][] corners = new float[4][];
					for (int k = 0; k < 4; k++) {
						int[] s = FACES[f][k];
						corners[k] = m.apply(s[0] == 0 ? cube.from[0] : cube.to[0], s[1] == 0 ? cube.from[1] : cube.to[1],
							s[2] == 0 ? cube.from[2] : cube.to[2]);
					}
					float[] uv = cube.faceUv != null ? cube.faceUv[f] : cube.uv;
					sink.quad(corners, uv[0], uv[1], uv[2], uv[3], cube.glow, alpha);
				}
			}
		}
		if (model.ribbons != null) {
			for (Ribbon r : model.ribbons) ribbon(r, t, walk, sink);
		}
	}

	private static void around(Mat m, Rot r) {
		if (r == null) return;
		m.translate(r.origin[0], r.origin[1], r.origin[2]).rotate(r.axis.charAt(0), r.angle)
			.translate(-r.origin[0], -r.origin[1], -r.origin[2]);
	}

	private static float wave(Wave w, float t, int joint) {
		return w.amp * (float) Math.sin(2 * Math.PI * w.cycles * t + w.phase - joint * w.spread);
	}

	/** One deforming strip: neighbouring segments share an edge, so cloth has no gaps. */
	private void ribbon(Ribbon r, float t, float walk, Sink sink) {
		RibbonAnim a = animation.ribbons.get(r.name);
		if (a == null) return;
		int n = r.segments;
		float step = r.length / n;
		Mat joint = new Mat().translate(r.anchor[0], r.anchor[1], r.anchor[2]);
		float[][][] edges = new float[n + 1][2][];
		for (int k = 0; k <= n; k++) {
			float f = (float) k / n;
			float width = f < 0.5F ? r.width[0] + (r.width[1] - r.width[0]) * f * 2
				: r.width[1] + (r.width[2] - r.width[1]) * (f - 0.5F) * 2;
			edges[k][0] = joint.apply(-width / 2, 0, 0);
			edges[k][1] = joint.apply(width / 2, 0, 0);
			float rx = (k == 0 ? -(r.rest_x + a.walk_lift * walk) : r.rest_x * 0.55F / n) + wave(a.wave_x, t, k) * (0.25F + f);
			float rz = (k == 0 ? r.rest_z : -r.rest_z * 0.5F / n) + wave(a.wave_z, t, k) * (0.2F + f * 0.8F);
			joint.rotate('z', rz).rotate('x', rx).rotate('y', wave(a.twist, t, k) * f).translate(0, -step, 0);
		}
		for (int k = 0; k < n; k++) {
			float v0 = r.uv[1] + (r.uv[3] - r.uv[1]) * k / n, v1 = r.uv[1] + (r.uv[3] - r.uv[1]) * (k + 1) / n;
			sink.quad(new float[][] {edges[k][0], edges[k][1], edges[k + 1][1], edges[k + 1][0]}, r.uv[0], v0, r.uv[2], v1, false, 1);
		}
	}
}
