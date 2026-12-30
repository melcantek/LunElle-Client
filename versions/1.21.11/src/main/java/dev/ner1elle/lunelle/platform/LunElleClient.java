package dev.ner1elle.lunelle.platform;

import com.mojang.blaze3d.platform.InputConstants;
import dev.ner1elle.lunelle.core.Catalog;
import dev.ner1elle.lunelle.core.State;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import org.lwjgl.glfw.GLFW;

public final class LunElleClient implements ClientModInitializer {
	public static Catalog catalog;
	public static State state;
	private static boolean openRequested;

	@Override
	public void onInitializeClient() {
		catalog = Catalog.load();
		state = new State(catalog, FabricLoader.getInstance().getConfigDir().resolve("lunelle.json"));

		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new CosmeticLayer(avatar));
		});
		WorldCosmetics.init();

		KeyMapping key = KeyBindingHelper.registerKeyBinding(
			new KeyMapping("key.lunelle.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, KeyMapping.Category.MISC));
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
			dispatcher.register(ClientCommandManager.literal("lunelle").executes(context -> {
				openRequested = true;   // opened next tick, once the chat screen is gone
				return 1;
			})));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (key.consumeClick()) openRequested = true;
			if (openRequested && mc.screen == null && mc.player != null) {
				openRequested = false;
				mc.setScreen(new MenuScreen());
			}
			WorldCosmetics.particles(mc);
		});
	}
}
