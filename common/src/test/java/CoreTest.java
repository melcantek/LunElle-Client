import dev.ner1elle.lunelle.core.*;
import dev.ner1elle.lunelle.core.ui.*;
import dev.ner1elle.lunelle.core.ui.Menu;
import java.nio.file.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/** Runs without Minecraft: assets, state, animation, follow spring and the menu (with screenshots). */
public class CoreTest {
	static int checks;

	static void check(boolean ok, String what) {
		checks++;
		if (!ok) throw new AssertionError(what);
	}

	/** Draws the shared menu into an image. The character is a placeholder: the real one is drawn by the game. */
	static final class ImageGfx implements Gfx {
		final BufferedImage image;
		final Graphics2D g;

		ImageGfx(int w, int h) {
			image = new BufferedImage(w * 3, h * 3, BufferedImage.TYPE_INT_ARGB);
			g = image.createGraphics();
			g.scale(3, 3);
			g.setColor(new Color(70, 90, 120));
			g.fillRect(0, 0, w, h);
			g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 8));
		}

		public void fill(int x0, int y0, int x1, int y1, int argb) {
			g.setColor(new Color(argb, true));
			g.fillRect(x0, y0, x1 - x0, y1 - y0);
		}

		public void text(String text, int x, int y, int argb) {
			g.setColor(new Color(argb, true));
			g.drawString(text, x, y + 7);
		}

		public int textWidth(String text) {
			return g.getFontMetrics().stringWidth(text);
		}

		public void player(int x0, int y0, int x1, int y1, float size, float yaw, float pitch) {
			int cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
			int u = Math.max(1, Math.round(size / 16));
			g.setColor(new Color(150, 150, 170, 120));
			g.fillRect(cx - 4 * u, cy - 16 * u, 8 * u, 8 * u);
			g.fillRect(cx - 8 * u, cy - 8 * u, 16 * u, 12 * u);
			g.fillRect(cx - 4 * u, cy + 4 * u, 8 * u, 12 * u);
			g.setColor(Color.WHITE);
			g.drawString("[player]", cx - 20, cy);
		}
	}

	public static void main(String[] args) throws Exception {
		Catalog catalog = Catalog.load();
		check(catalog.cosmetics.size() >= 30, "cosmetic count");
		check(catalog.tools.size() == 6, "tool categories");
		for (var e : catalog.tools.entrySet()) {
			check(e.getValue().size() == 5, "five designs in " + e.getKey());
			for (var t : e.getValue()) {
				for (int f = 0; f < t.frames; f++) {
					String p = e.getKey() + "/" + t.id + (f > 0 ? "_f" + f : "");
					check(Catalog.open("items/" + p + ".json") != null && Catalog.open("models/item/" + p + ".json") != null, "model " + p);
				}
				check(Catalog.open("textures/item/" + e.getKey() + "/" + t.id + ".png") != null, "tool texture " + t.id);
			}
		}
		for (var c : catalog.cosmetics) {
			Rig rig = Rig.get(c.id);
			check(rig != null, "rig " + c.id);
			check(Catalog.open("textures/cosmetic/" + c.id + ".png") != null, "texture " + c.id);
			int[] quads = {0};
			for (float t : new float[] {0, 0.33F, 0.999F}) {
				rig.emit(t, 0.5F, (p, u0, v0, u1, v1, glow, alpha) -> {
					quads[0]++;
					for (float[] v : p) {
						for (float n : v) check(Float.isFinite(n) && Math.abs(n) < 80, "vertex range " + c.id);
					}
				});
			}
			check(quads[0] > 0, "empty model " + c.id);
		}

		Path config = Files.createTempDirectory("lunelle").resolve("lunelle.json");
		State state = new State(catalog, config);
		var crown = catalog.cosmetic("celestial_requiem");
		var other = catalog.cosmetic("azure_divinity");
		state.toggle(crown);
		state.toggle(other);
		check(!state.isEquipped(crown) && state.isEquipped(other), "one cosmetic per slot");
		state.selectTool("swords", "nocturne");
		check("swords/nocturne".equals(state.toolModel("iron_sword", 0)), "sword swap");
		check(state.toolModel("iron_pickaxe", 0) == null, "categories independent");
		check(state.toolModel("apple", 0) == null, "other items untouched");
		var preset = state.createPreset(true);
		state.renamePreset(preset, "Malam");
		state.clearCosmetics();
		state.resetTools();
		state.applyPreset(preset);
		State again = new State(catalog, config);
		check(again.isEquipped(other) && "nocturne".equals(again.tool("swords")), "persisted");
		check("Malam".equals(again.presets().get(0).name), "preset name persisted");
		again.deletePreset(again.presets().get(0));
		check(again.presets().isEmpty(), "preset deleted");
		Files.writeString(config, "{ broken");
		check(new State(catalog, config).equipped().isEmpty(), "corrupt config tolerated");

		Follow follow = new Follow();
		follow.update(0, 0, 0, 0, 0.016, 20);
		double max = 0;
		for (int i = 0; i < 600; i++) {
			follow.update(5, 0, 0, 90, 1.0 / 60, 20);
			max = Math.max(max, follow.x);
		}
		check(Math.abs(follow.x - 5) < 0.01 && max < 5.001, "spring arrives without overshoot");

		// menu: render, click through every tab, and write screenshots
		File shots = new File(args.length > 0 ? args[0] : "build/screenshots");
		shots.mkdirs();
		state = new State(catalog, config);
		state.toggle(crown);
		ModelPreview preview = new ModelPreview(path -> {
			try (var in = Catalog.open(path)) {
				BufferedImage i = ImageIO.read(in);
				return i.getRGB(0, 0, 256, 256, null, 0, 256);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
		for (int[] size : new int[][] {{427, 240}, {320, 240}, {640, 360}}) {
			Menu menu = new Menu(catalog, state, preview, 0);
			menu.render(new ImageGfx(size[0], size[1]), size[0], size[1], -1, -1, 100);
			for (int tab = 0; tab < Menu.TABS.length; tab++) {
				ImageGfx g = new ImageGfx(size[0], size[1]);
				menu.render(g, size[0], size[1], -1, -1, 5000);
				int x = Menu.tabBounds(size[0], tab)[0] + 3;
				menu.press(x, 10);
				menu.release();
				g = new ImageGfx(size[0], size[1]);
				menu.render(g, size[0], size[1], tab == 0 ? 20 : -1, tab == 0 ? 90 : -1, 5000);
				if (tab == 0) {
					g = new ImageGfx(size[0], size[1]);
					menu.render(g, size[0], size[1], 20, 90, 5000);
				}
				ImageIO.write(g.image, "png", new File(shots, size[0] + "_" + Menu.TABS[tab] + ".png"));
			}
		}
		System.out.println("OK: " + checks + " checks, " + catalog.cosmetics.size() + " cosmetics");
	}
}
