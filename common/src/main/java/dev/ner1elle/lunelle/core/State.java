package dev.ner1elle.lunelle.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Saved appearance, presets and settings. Every change is written immediately. */
public final class State {
	public static final class Settings {
		public boolean animations = true, particles = true, cosmetics = true, cinematic = true;
		public float speed = 1.0F;
		public int quality = 2;          // 0 low, 1 medium, 2 high (animation update rate)
		public int uiScale = 1;          // 0 compact, 1 normal, 2 large
		public int background = 0;       // 0 dim, 1 gradient, 2 clear
		public int previewQuality = 1;   // tool preview resolution: 0 low, 1 high
		public boolean familiarsFirstPerson = false;
	}

	public static final class Preset {
		public String name;
		public Map<String, String> cosmetics = new LinkedHashMap<>();
		public Map<String, String> tools = new LinkedHashMap<>();
		public boolean includesTools;
	}

	private static final class Data {
		Map<String, String> cosmetics = new LinkedHashMap<>();   // slot -> cosmetic id
		Map<String, String> tools = new LinkedHashMap<>();       // tool category -> design id
		List<Preset> presets = new ArrayList<>();
		Settings settings = new Settings();
	}

	public static final int MAX_PRESETS = 8;

	private final Catalog catalog;
	private final Path file;
	private Data data = new Data();

	public State(Catalog catalog, Path file) {
		this.catalog = catalog;
		this.file = file;
		load();
	}

	private void load() {
		if (!Files.exists(file)) return;
		try {
			Data loaded = new Gson().fromJson(Files.readString(file, StandardCharsets.UTF_8), Data.class);
			if (loaded == null) return;
			if (loaded.cosmetics == null) loaded.cosmetics = new LinkedHashMap<>();
			if (loaded.tools == null) loaded.tools = new LinkedHashMap<>();
			if (loaded.presets == null) loaded.presets = new ArrayList<>();
			if (loaded.settings == null) loaded.settings = new Settings();
			data = loaded;
		} catch (IOException | RuntimeException e) {
			System.err.println("[LunElle] Config unreadable, keeping a .bak copy: " + e);
			try {
				Files.move(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException ignored) {
				// nothing else to do
			}
		}
	}

	public void save() {
		try {
			Files.createDirectories(file.toAbsolutePath().getParent());
			Path temp = file.resolveSibling(file.getFileName() + ".tmp");
			Files.writeString(temp, new GsonBuilder().setPrettyPrinting().create().toJson(data), StandardCharsets.UTF_8);
			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			System.err.println("[LunElle] Could not save: " + e);
		}
	}

	public Settings settings() {
		return data.settings;
	}

	public void resetSettings() {
		data.settings = new Settings();
		save();
	}

	/** Equipped cosmetics whose ids still exist. */
	public List<Catalog.Cosmetic> equipped() {
		List<Catalog.Cosmetic> list = new ArrayList<>();
		for (String id : data.cosmetics.values()) {
			Catalog.Cosmetic c = catalog.cosmetic(id);
			if (c != null) list.add(c);
		}
		return list;
	}

	public boolean isEquipped(Catalog.Cosmetic c) {
		return c.id.equals(data.cosmetics.get(c.slot));
	}

	/** One cosmetic per slot; clicking the worn one takes it off. */
	public void toggle(Catalog.Cosmetic c) {
		if (isEquipped(c)) data.cosmetics.remove(c.slot);
		else data.cosmetics.put(c.slot, c.id);
		save();
	}

	public void clearCosmetics() {
		data.cosmetics.clear();
		save();
	}

	public String tool(String category) {
		return data.tools.get(category);
	}

	public void selectTool(String category, String id) {
		if (id == null) data.tools.remove(category);
		else data.tools.put(category, id);
		save();
	}

	public void resetTools() {
		data.tools.clear();
		save();
	}

	public List<Preset> presets() {
		return data.presets;
	}

	public Preset createPreset(boolean includesTools) {
		if (data.presets.size() >= MAX_PRESETS) return null;
		Preset p = new Preset();
		int n = data.presets.size() + 1;
		while (nameTaken("Preset " + n)) n++;
		p.name = "Preset " + n;
		p.includesTools = includesTools;
		p.cosmetics.putAll(data.cosmetics);
		if (includesTools) p.tools.putAll(data.tools);
		data.presets.add(p);
		save();
		return p;
	}

	private boolean nameTaken(String name) {
		for (Preset p : data.presets) {
			if (name.equals(p.name)) return true;
		}
		return false;
	}

	public void renamePreset(Preset p, String name) {
		if (name == null || name.isBlank()) return;
		p.name = name.strip().substring(0, Math.min(24, name.strip().length()));
		save();
	}

	public void deletePreset(Preset p) {
		data.presets.remove(p);
		save();
	}

	public void applyPreset(Preset p) {
		data.cosmetics = new LinkedHashMap<>(p.cosmetics);
		if (p.includesTools) data.tools = new LinkedHashMap<>(p.tools);
		save();
	}

	/** Model path for an item such as "iron_sword", or null to keep it vanilla. */
	public String toolModel(String itemPath, long millis) {
		for (int i = 0; i < Catalog.TOOL_CATEGORIES.length; i++) {
			if (!itemPath.endsWith(Catalog.TOOL_SUFFIXES[i])) continue;
			String category = Catalog.TOOL_CATEGORIES[i];
			String id = data.tools.get(category);
			Catalog.Tool tool = id == null ? null : catalog.tool(category, id);
			if (tool == null) return null;
			long frame = tool.frames > 1 && data.settings.animations
				? (long) (millis / 100 * (double) data.settings.speed) % tool.frames : 0;
			return category + "/" + tool.id + (frame > 0 ? "_f" + frame : "");
		}
		return null;
	}
}
