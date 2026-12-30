package dev.ner1elle.lunelle.core;

/** Minimal 3x4 affine matrix, so the animation code has no library dependency and can be unit tested. */
public final class Mat {
	private final float[] m;

	public Mat() {
		m = new float[] {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0};
	}

	public Mat(Mat other) {
		m = other.m.clone();
	}

	private Mat mul(float a, float b, float c, float d, float e, float f, float g, float h, float i, float tx, float ty, float tz) {
		for (int row = 0; row < 12; row += 4) {
			float x = m[row], y = m[row + 1], z = m[row + 2];
			m[row] = x * a + y * d + z * g;
			m[row + 1] = x * b + y * e + z * h;
			m[row + 2] = x * c + y * f + z * i;
			m[row + 3] += x * tx + y * ty + z * tz;
		}
		return this;
	}

	public Mat translate(float x, float y, float z) {
		return mul(1, 0, 0, 0, 1, 0, 0, 0, 1, x, y, z);
	}

	public Mat scale(float s) {
		return mul(s, 0, 0, 0, s, 0, 0, 0, s, 0, 0, 0);
	}

	public Mat rotate(char axis, float degrees) {
		float c = (float) Math.cos(Math.toRadians(degrees)), s = (float) Math.sin(Math.toRadians(degrees));
		if (axis == 'x') return mul(1, 0, 0, 0, c, -s, 0, s, c, 0, 0, 0);
		if (axis == 'y') return mul(c, 0, s, 0, 1, 0, -s, 0, c, 0, 0, 0);
		return mul(c, -s, 0, s, c, 0, 0, 0, 1, 0, 0, 0);
	}

	public float[] apply(float x, float y, float z) {
		return new float[] {
			m[0] * x + m[1] * y + m[2] * z + m[3],
			m[4] * x + m[5] * y + m[6] * z + m[7],
			m[8] * x + m[9] * y + m[10] * z + m[11]};
	}
}
