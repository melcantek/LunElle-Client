package dev.ner1elle.lunelle.core.ui;

/** Everything the menu needs from a Minecraft version. */
public interface Gfx {
	void fill(int x0, int y0, int x1, int y1, int argb);

	void text(String text, int x, int y, int argb);

	int textWidth(String text);

	/** Draws the local player, live, inside the box. Angles are in degrees. */
	void player(int x0, int y0, int x1, int y1, float size, float yaw, float pitch);
}
