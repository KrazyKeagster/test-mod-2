package com.example.sbtracker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Tiny JSON config stored at config/sbtracker.json. */
public final class HudConfig {
	public enum Corner {
		TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT;

		public Corner next() {
			Corner[] all = values();
			return all[(ordinal() + 1) % all.length];
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("sbtracker.json");

	public static final boolean SKYBLOCKER_LOADED = FabricLoader.getInstance().isModLoaded("skyblocker");

	public Corner corner;
	public int margin = 6;
	public boolean visible = true;

	// Mining event timer settings.
	public boolean eventTimerEnabled = true;
	/** Estimated gap between mining events. A community guide says about 20 minutes, but it varies by server; adjust to what you see. */
	public int eventIntervalSeconds = 1200;
	/** Alert this many seconds before the estimated next event. */
	public int warnSeconds = 60;
	public boolean soundAlert = true;

	/** An extra event you define yourself, e.g. a Crystal Hollows event, matched by words in its chat message. */
	public static final class CustomEvent {
		public String name;
		/** Case-insensitive words/phrases; the event is detected when a system chat line contains any of them. */
		public List<String> keywords = new ArrayList<>();
	}

	/**
	 * Extra events to detect. Example entry in config/sbtracker.json:
	 * {"name": "My Event", "keywords": ["text from the chat message"]}
	 */
	public List<CustomEvent> customEvents = new ArrayList<>();

	/**
	 * First run: when Skyblocker is installed, start in the bottom-right corner so the
	 * tracker stays clear of Skyblocker's top-left/top-center widgets. Otherwise use top-left.
	 */
	private static Corner defaultCorner() {
		return SKYBLOCKER_LOADED ? Corner.BOTTOM_RIGHT : Corner.TOP_LEFT;
	}

	public static HudConfig load() {
		if (Files.exists(FILE)) {
			try (Reader reader = Files.newBufferedReader(FILE)) {
				HudConfig cfg = GSON.fromJson(reader, HudConfig.class);
				if (cfg != null) {
					if (cfg.corner == null) {
						cfg.corner = defaultCorner();
					}
					if (cfg.eventIntervalSeconds < 30) {
						cfg.eventIntervalSeconds = 1200;
					}
					if (cfg.warnSeconds < 0) {
						cfg.warnSeconds = 60;
					}
					if (cfg.customEvents == null) {
						cfg.customEvents = new ArrayList<>();
					}
					return cfg;
				}
			} catch (IOException | RuntimeException ignored) {
				// fall through to defaults on a missing or broken file
			}
		}
		HudConfig cfg = new HudConfig();
		cfg.corner = defaultCorner();
		cfg.save();
		return cfg;
	}

	public void save() {
		try (Writer writer = Files.newBufferedWriter(FILE)) {
			GSON.toJson(this, writer);
		} catch (IOException ignored) {
			// config is a convenience; never crash the game over it
		}
	}
}
