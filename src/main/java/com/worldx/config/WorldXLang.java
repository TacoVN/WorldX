package com.worldx.config;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.slf4j.Logger;

/**
 * Loads WorldX localization directly from the mod JAR classpath so translations work
 * in pure Vanilla + Fabric Loader without requiring Fabric API's resource loader.
 */
public final class WorldXLang {
	private static final Logger LOGGER = LogUtils.getLogger();
	private static final Gson GSON = new Gson();
	private static final Type MAP_TYPE = new TypeToken<Map<String, String>>() {
	}.getType();

	private static final Map<String, String> EN_US = loadLang("/assets/worldx/lang/en_us.json");
	private static final Map<String, String> VI_VN = loadLang("/assets/worldx/lang/vi_vn.json");

	private WorldXLang() {
	}

	public static MutableComponent text(final String key, final Object... args) {
		return Component.literal(raw(key, args));
	}

	public static String raw(final String key, final Object... args) {
		Map<String, String> active = isVietnamese() ? VI_VN : EN_US;
		String template = active.getOrDefault(key, EN_US.getOrDefault(key, key));
		if (args.length == 0) {
			return template;
		}
		try {
			return String.format(template, args);
		} catch (Exception e) {
			return template;
		}
	}

	private static boolean isVietnamese() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft != null
			&& minecraft.options != null
			&& "vi_vn".equalsIgnoreCase(minecraft.options.languageCode);
	}

	private static Map<String, String> loadLang(final String resourcePath) {
		try (InputStream stream = WorldXLang.class.getResourceAsStream(resourcePath)) {
			if (stream == null) {
				LOGGER.warn("Missing WorldX lang resource: {}", resourcePath);
				return Collections.emptyMap();
			}
			try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				Map<String, String> parsed = GSON.fromJson(reader, MAP_TYPE);
				return parsed != null ? Map.copyOf(parsed) : Collections.emptyMap();
			}
		} catch (Exception e) {
			LOGGER.warn("Failed to load WorldX lang resource: {}", resourcePath, e);
			return Collections.emptyMap();
		}
	}
}
