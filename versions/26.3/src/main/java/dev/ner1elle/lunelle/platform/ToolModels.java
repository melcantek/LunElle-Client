package dev.ner1elle.lunelle.platform;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Swaps only the drawn model of the local player's own tools; the item itself is never changed. */
public final class ToolModels {
	public static Identifier resolve(ItemStack stack, Identifier original) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (LunElleClient.state == null || player == null || stack.isEmpty()) return original;
		Identifier item = BuiltInRegistries.ITEM.getKey(stack.getItem());
		if (!item.equals(original)) return original;   // a server or data pack chose this model on purpose
		String path = LunElleClient.state.toolModel(item.getPath(), System.currentTimeMillis());
		if (path == null || !owns(player, stack)) return original;
		return Identifier.fromNamespaceAndPath("lunelle", path);
	}

	private static boolean owns(LocalPlayer player, ItemStack stack) {
		if (player.getMainHandItem() == stack || player.getOffhandItem() == stack) return true;
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i) == stack) return true;
		}
		return false;
	}
}
