package dev.ner1elle.lunelle.core;

/** Critically damped spring for familiars: catches up smoothly and never overshoots. */
public final class Follow {
	public static final class Config {
		public float right, up, back, distance, stiffness, bob, scale;

		/** Bundled defaults, overridden by config/lunelle_familiars/<id>.json (written on first run). */
		public static Config load(java.nio.file.Path dir, String id) {
			Config fallback = Catalog.json("familiars/" + id + ".json", Config.class);
			if (fallback == null) return null;
			java.nio.file.Path file = dir.resolve(id + ".json");
			try {
				com.google.gson.Gson gson = new com.google.gson.GsonBuilder().setPrettyPrinting().create();
				if (java.nio.file.Files.exists(file)) {
					Config user = gson.fromJson(java.nio.file.Files.readString(file), Config.class);
					if (user != null && user.stiffness > 0 && user.scale > 0) return user;
				} else {
					java.nio.file.Files.createDirectories(dir);
					java.nio.file.Files.writeString(file, gson.toJson(fallback));
				}
			} catch (java.io.IOException | RuntimeException e) {
				System.err.println("[LunElle] Using default follow settings: " + e);
			}
			return fallback;
		}
	}

	public double x, y, z, vx, vy, vz;
	public float yaw;
	private boolean started;

	public void update(double tx, double ty, double tz, float targetYaw, double seconds, float stiffness) {
		double dx = tx - x, dy = ty - y, dz = tz - z;
		if (!started || dx * dx + dy * dy + dz * dz > 256.0) {   // only snap after a teleport
			started = true;
			x = tx;
			y = ty;
			z = tz;
			vx = vy = vz = 0;
			yaw = targetYaw;
			return;
		}
		double remaining = Math.min(0.25, seconds), damping = 2 * Math.sqrt(stiffness);
		while (remaining > 0) {
			double dt = Math.min(remaining, 1.0 / 120);
			remaining -= dt;
			vx += (stiffness * (tx - x) - damping * vx) * dt;
			vy += (stiffness * (ty - y) - damping * vy) * dt;
			vz += (stiffness * (tz - z) - damping * vz) * dt;
			x += vx * dt;
			y += vy * dt;
			z += vz * dt;
			yaw += wrap(targetYaw - yaw) * (float) (1 - Math.exp(-6 * dt));
		}
	}

	public static float wrap(float degrees) {
		float d = degrees % 360;
		if (d >= 180) d -= 360;
		if (d < -180) d += 360;
		return d;
	}
}
