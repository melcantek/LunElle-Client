package dev.ner1elle.lunelle.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.ner1elle.lunelle.platform.ToolModels;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemModelResolver.class)
public class ItemModelResolverMixin {
	@WrapOperation(
		method = "appendItemLayers",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"),
		require = 0)
	private Object lunelle$swapModel(ItemStack stack, DataComponentType<?> type, Operation<Object> original) {
		Object value = original.call(stack, type);
		if (type == DataComponents.ITEM_MODEL && value instanceof Identifier id) return ToolModels.resolve(stack, id);
		return value;
	}
}
