package dev.ner1elle.lunelle.platform;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.ner1elle.lunelle.core.Catalog;
import dev.ner1elle.lunelle.core.ui.Gfx;
import dev.ner1elle.lunelle.core.ui.Menu;
import dev.ner1elle.lunelle.core.ui.ModelPreview;
import java.io.InputStream;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Thin Minecraft 26.3 shell around the shared menu. */
public final class MenuScreen extends Screen implements Gfx {
	private static final ModelPreview PREVIEW = new ModelPreview(MenuScreen::pixels);
	private final Menu menu = new Menu(LunElleClient.catalog, LunElleClient.state, PREVIEW, System.currentTimeMillis());
	private GuiGraphicsExtractor graphics;

	public MenuScreen() {
		super(Component.literal("LunElle Customizer"));
	}

	private static int[] pixels(String path) {
		int[] out = new int[256 * 256];
		try (InputStream in = Catalog.open(path); NativeImage image = NativeImage.read(in)) {
			for (int y = 0; y < 256; y++) {
				for (int x = 0; x < 256; x++) out[y * 256 + x] = image.getPixel(x, y);
			}
		} catch (Exception e) {
			Arrays.fill(out, 0xFFFF00FF);
		}
		return out;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
		// the menu paints its own background so the chosen style applies
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
		super.extractRenderState(g, mouseX, mouseY, partial);
		graphics = g;
		menu.move(mouseX, mouseY);
		menu.render(this, width, height, mouseX, mouseY, System.currentTimeMillis());
		if (menu.closeRequest) onClose();
		if (menu.renameRequest != null) {
			NameScreen next = new NameScreen(this, menu.renameRequest);
			menu.renameRequest = null;
			minecraft.gui.setScreen(next);
		}
	}

	@Override
	public void fill(int x0, int y0, int x1, int y1, int argb) {
		graphics.fill(x0, y0, x1, y1, argb);
	}

	@Override
	public void text(String text, int x, int y, int argb) {
		graphics.text(font, text, x, y, argb);
	}

	@Override
	public int textWidth(String text) {
		return font.width(text);
	}

	@Override
	public void player(int x0, int y0, int x1, int y1, float size, float yaw, float pitch) {
		LocalPlayer player = minecraft.player;
		if (player == null || x1 - x0 < 8) return;
		var renderer = minecraft.getEntityRenderDispatcher().getRenderer(player);
		EntityRenderState state = renderer.createRenderState(player, 1.0F);
		state.lightCoords = 0xF000F0;
		if (state instanceof LivingEntityRenderState living) {
			living.bodyRot = 180 + yaw;
			living.yRot = 0;
			living.xRot = 0;
			living.boundingBoxWidth /= living.scale;
			living.boundingBoxHeight /= living.scale;
			living.scale = 1;
		}
		Quaternionf tilt = new Quaternionf().rotateX((float) Math.toRadians(pitch));
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(tilt);
		graphics.entity(state, size, new Vector3f(0, state.boundingBoxHeight / 2 + 0.0625F, 0),
			rotation, tilt, x0, y0, x1, y1);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			menu.press(event.x(), event.y());
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		menu.release();
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		menu.scroll(vertical);
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
