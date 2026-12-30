package dev.ner1elle.lunelle.core;

import com.google.gson.Gson;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything that can be selected, read from assets/lunelle/catalog.json. */
public final class Catalog {
	public static final class Cosmetic {
		public String id, name, category, slot, theme, description;
		public boolean familiar;
	}

	public static final class Tool {
		public String id, name, description;
		public int frames;
	}

	public static final String[] TOOL_CATEGORIES = {"swords", "pickaxes", "axes", "shovels", "hoes", "spears"};
	public static final String[] TOOL_SUFFIXES = {"_sword", "_pickaxe", "_axe", "_shovel", "_hoe", "_spear"};

	public List<Cosmetic> cosmetics = new ArrayList<>();
	public Map<String, List<Tool>> tools = new LinkedHashMap<>();

	public static InputStream open(String path) {
		return Catalog.class.getResourceAsStream("/assets/lunelle/" + path);
	}

	public static <T> T json(String path, Class<T> type) {
		try (InputStream in = open(path)) {
			if (in == null) return null;
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				return new Gson().fromJson(reader, type);
			}
		} catch (Exception e) {
			System.err.println("[LunElle] Cannot read " + path + ": " + e);
			return null;
		}
	}

	public static Catalog load() {
		Catalog catalog = json("catalog.json", Catalog.class);
		return catalog != null ? catalog : new Catalog();
	}

	public Cosmetic cosmetic(String id) {
		for (Cosmetic c : cosmetics) {
			if (c.id.equals(id)) return c;
		}
		return null;
	}

	public Tool tool(String category, String id) {
		for (Tool t : tools.getOrDefault(category, List.of())) {
			if (t.id.equals(id)) return t;
		}
		return null;
	}
}
