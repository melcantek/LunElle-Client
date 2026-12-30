package dev.ner1elle.lunelle.core.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.ner1elle.lunelle.core.Catalog;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Small software renderer for the menu: reads the same model JSON the game uses, z-buffers it on the CPU
 * and draws it as horizontal colour runs through Gfx.fill.
 */
public final class ModelPreview {
	private static final int W = 112, H = 128;
	private static final String[] NAMES = {"north", "south", "east", "west", "up", "down"};
	private static final int[][][] CORNERS = {
		{{1,1,0},{0,1,0},{0,0,0},{1,0,0}}, {{0,1,1},{1,1,1},{1,0,1},{0,0,1}}, {{1,1,1},{1,1,0},{1,0,0},{1,0,1}},
		{{0,1,0},{0,1,1},{0,0,1},{0,0,0}}, {{0,1,0},{1,1,0},{1,1,1},{0,1,1}}, {{0,0,1},{1,0,1},{1,0,0},{0,0,0}}};

	private record Face(float[][] corners, float[] uv, boolean glow) {
	}

	private static final class Mesh {
		final List<Face> faces = new ArrayList<>();
		float cx, cy, height;
	}

	private final Map<String, Mesh> meshes = new HashMap<>();
	private final Map<String, int[]> textures = new HashMap<>();
	/** Reads a 256x256 texture as ARGB pixels; provided by the platform. */
	private final Function<String, int[]> loader;

	public ModelPreview(Function<String, int[]> loader) {
		this.loader = loader;
	}

	private final int[] color = new int[W * H];
	private final float[] depth = new float[W * H];

	private static InputStream open(String path) throws IOException {
		InputStream in = Catalog.open(path);
		if (in == null) throw new IOException("Missing " + path);
		return in;
	}

	private int[] texture(String key) {
		return textures.computeIfAbsent(key, k -> loader.apply("textures/item/" + k + ".png"));
	}

	private Mesh mesh(String key) {
		return meshes.computeIfAbsent(key, k -> {
			Mesh mesh = new Mesh();
			try (InputStreamReader reader = new InputStreamReader(open("models/item/" + k + ".json"), StandardCharsets.UTF_8)) {
				JsonObject model = JsonParser.parseReader(reader).getAsJsonObject();
				float minX = 99, maxX = -99, minY = 99, maxY = -99;
				for (JsonElement entry : model.getAsJsonArray("elements")) {
					JsonObject e = entry.getAsJsonObject();
					float[] from = floats(e.getAsJsonArray("from")), to = floats(e.getAsJsonArray("to"));
					minX = Math.min(minX, from[0]);
					maxX = Math.max(maxX, to[0]);
					minY = Math.min(minY, from[1]);
					maxY = Math.max(maxY, to[1]);
					boolean rotated = e.has("rotation");
					for (int f = 0; f < 6; f++) {
						float[][] corners = new float[4][3];
						for (int c = 0; c < 4; c++) {
							for (int a = 0; a < 3; a++) corners[c][a] = CORNERS[f][c][a] == 0 ? from[a] : to[a];
							if (rotated) {   // the only element rotation used is 45 degrees around z
								float mx = (from[0] + to[0]) / 2, my = (from[1] + to[1]) / 2;
								float x = corners[c][0] - mx, y = corners[c][1] - my, s = 0.70710677F;
								corners[c][0] = mx + x * s - y * s;
								corners[c][1] = my + x * s + y * s;
							}
						}
						float[] uv = floats(e.getAsJsonObject("faces").getAsJsonObject(NAMES[f]).getAsJsonArray("uv"));
						mesh.faces.add(new Face(corners, uv, e.has("light_emission")));
					}
				}
				mesh.cx = (minX + maxX) / 2;
				mesh.cy = (minY + maxY) / 2;
				mesh.height = Math.max(22, maxY - minY);
			} catch (IOException e) {
				System.err.println("[LunElle] Preview failed: " + e);
			}
			return mesh;
		});
	}

	private static float[] floats(JsonArray array) {
		float[] out = new float[array.size()];
		for (int i = 0; i < out.length; i++) out[i] = array.get(i).getAsFloat();
		return out;
	}

	void draw(Gfx g, String category, Catalog.Tool skin, int left, int top, int step, float yaw, float pitch, boolean animate, long now) {
		float zoom = 1;
		String base = category + "/" + skin.id;
		long frame = animate && skin.frames > 1 ? (now / 100) % skin.frames : 0;
		Mesh mesh = mesh(frame > 0 ? base + "_f" + frame : base);
		int[] tex = texture(base);
		Arrays.fill(color, 0);
		Arrays.fill(depth, Float.MAX_VALUE);

		float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw), cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
		float roll = (float) Math.toRadians(-32), cr = (float) Math.cos(roll), sr = (float) Math.sin(roll);
		float scale = H * 0.98F / mesh.height * zoom;
		float[][] p = new float[4][3];
		for (Face face : mesh.faces) {
			for (int i = 0; i < 4; i++) {
				float x = face.corners[i][0] - mesh.cx, y = face.corners[i][1] - mesh.cy, z = face.corners[i][2] - 8;
				float x1 = x * cy + z * sy, z1 = -x * sy + z * cy;        // turn around the handle
				float x2 = x1 * cr - y * sr, y2 = x1 * sr + y * cr;       // lean the tool
				float y3 = y2 * cp - z1 * sp, z3 = y2 * sp + z1 * cp;     // look from above or below
				p[i][0] = W / 2.0F + x2 * scale;
				p[i][1] = H / 2.0F - y3 * scale;
				p[i][2] = -z3;
			}
			float ax = p[1][0] - p[0][0], ay = p[1][1] - p[0][1], az = p[1][2] - p[0][2];
			float bx = p[3][0] - p[0][0], by = p[3][1] - p[0][1], bz = p[3][2] - p[0][2];
			float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
			float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
			if (length < 1.0E-4F) continue;
			float shade = face.glow ? 1.08F : 0.62F + 0.45F * Math.abs(nz / length) + 0.1F * Math.abs(ny / length);
			float u0 = face.uv[0] * 16, v0 = face.uv[1] * 16, u1 = face.uv[2] * 16, v1 = face.uv[3] * 16;
			triangle(p[0], p[1], p[2], u0, v0, u1, v0, u1, v1, tex, shade);
			triangle(p[0], p[2], p[3], u0, v0, u1, v1, u0, v1, tex, shade);
		}
		// low quality samples every second pixel, which draws far fewer rectangles
		for (int y = 0; y < H; y += step) {
			int x = 0;
			while (x < W) {
				int c = color[y * W + x], end = x + step;
				while (end < W && color[y * W + end] == c) end += step;
				if (c != 0) g.fill(left + x, top + y, left + Math.min(W, end), top + Math.min(H, y + step), c);
				x = end;
			}
		}
	}

	private void triangle(float[] a, float[] b, float[] c, float ua, float va, float ub, float vb, float uc, float vc,
			int[] tex, float shade) {
		float den = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1]);
		if (Math.abs(den) < 1.0E-5F) return;
		int minX = Math.max(0, (int) Math.min(a[0], Math.min(b[0], c[0])));
		int maxX = Math.min(W - 1, (int) Math.ceil(Math.max(a[0], Math.max(b[0], c[0]))));
		int minY = Math.max(0, (int) Math.min(a[1], Math.min(b[1], c[1])));
		int maxY = Math.min(H - 1, (int) Math.ceil(Math.max(a[1], Math.max(b[1], c[1]))));
		for (int y = minY; y <= maxY; y++) {
			for (int x = minX; x <= maxX; x++) {
				float px = x + 0.5F, py = y + 0.5F;
				float w0 = ((b[1] - c[1]) * (px - c[0]) + (c[0] - b[0]) * (py - c[1])) / den;
				float w1 = ((c[1] - a[1]) * (px - c[0]) + (a[0] - c[0]) * (py - c[1])) / den;
				float w2 = 1 - w0 - w1;
				if (w0 < -1.0E-4F || w1 < -1.0E-4F || w2 < -1.0E-4F) continue;
				float z = w0 * a[2] + w1 * b[2] + w2 * c[2];
				int i = y * W + x;
				if (z >= depth[i]) continue;
				int u = Math.max(0, Math.min(255, (int) (w0 * ua + w1 * ub + w2 * uc)));
				int v = Math.max(0, Math.min(255, (int) (w0 * va + w1 * vb + w2 * vc)));
				int argb = tex[v * 256 + u];
				if ((argb >>> 24) < 20) continue;
				depth[i] = z;
				// colours are slightly quantised so neighbouring pixels merge into runs
				int r = Math.min(255, (int) (((argb >> 16) & 255) * shade)) & 0xF8;
				int gr = Math.min(255, (int) (((argb >> 8) & 255) * shade)) & 0xF8;
				int bl = Math.min(255, (int) ((argb & 255) * shade)) & 0xF8;
				color[i] = 0xFF000000 | r << 16 | gr << 8 | bl;
			}
		}
	}
}
