package dev.ner1elle.lunelle.platform;

import dev.ner1elle.lunelle.core.State;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Text prompt for renaming a preset. */
final class NameScreen extends Screen {
	private final Screen parent;
	private final State.Preset preset;
	private EditBox box;

	NameScreen(Screen parent, State.Preset preset) {
		super(Component.literal("Rename preset"));
		this.parent = parent;
		this.preset = preset;
	}

	@Override
	protected void init() {
		box = new EditBox(font, width / 2 - 90, height / 2 - 22, 180, 20, Component.literal("Preset name"));
		box.setMaxLength(24);
		box.setValue(preset.name);
		addRenderableWidget(box);
		setInitialFocus(box);
		addRenderableWidget(Button.builder(Component.literal("Simpan"), button -> {
			LunElleClient.state.renamePreset(preset, box.getValue());
			onClose();
		}).bounds(width / 2 - 90, height / 2 + 4, 88, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Batal"), button -> onClose())
			.bounds(width / 2 + 2, height / 2 + 4, 88, 20).build());
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}
}
