package com.example.sbtracker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Watches system chat for mining event announcements and keeps an estimated countdown to the next one.
 *
 * Honest limits: the exact chat wording and schedule are not guaranteed, so detection is keyword based
 * and the countdown is an estimate (last start + configurable interval). If detection misses an event,
 * press the "mark event" key when one starts to re-sync the timer. This only reads chat the game already
 * shows; it never sends anything.
 */
public final class MiningEventTracker {
	public enum MiningEvent {
		GOBLIN_RAID("Goblin Raid", "goblin raid"),
		BETTER_TOGETHER("Better Together", "better together"),
		GONE_WITH_THE_WIND("Gone with the Wind", "gone with the wind"),
		DOUBLE_POWDER("2x Powder", "2x mithril powder", "2x gemstone powder", "2x powder",
				"double powder", "double gemstone powder"),
		RAFFLE("Raffle", "raffle"),
		MITHRIL_GOURMAND("Mithril Gourmand", "mithril gourmand");

		public final String label;
		private final String[] keywords;

		MiningEvent(String label, String... keywords) {
			this.label = label;
			this.keywords = keywords;
		}

		boolean matches(String lowerText) {
			for (String k : keywords) {
				if (lowerText.contains(k)) {
					return true;
				}
			}
			return false;
		}
	}

	/** Ignore repeat matches this soon after an event start: in-event messages often repeat the event name. */
	private static final long DEDUPE_MS = 180_000;

	/** Player or party/guild chat lines, which we must not treat as event announcements. */
	private static final Pattern PLAYER_CHAT = Pattern.compile(
			"^(?:(?:Guild|Party|Co-op|Officer) >|From |To |\\[[^\\]]+\\]\\s*)*\\s*\\w{1,16}:\\s.*");

	private long lastStartMs = -1;
	private String lastLabel = "";
	private boolean warned = false;

	public void reset() {
		lastStartMs = -1;
		lastLabel = "";
		warned = false;
	}

	/** Called for each system chat message (not the actionbar). */
	public void onChat(String plainText, HudConfig cfg) {
		if (plainText == null || plainText.isBlank() || PLAYER_CHAT.matcher(plainText.trim()).matches()) {
			return;
		}
		long now = System.currentTimeMillis();
		if (lastStartMs >= 0 && now - lastStartMs < DEDUPE_MS) {
			return;
		}
		String lower = plainText.toLowerCase(Locale.ROOT);
		for (MiningEvent event : MiningEvent.values()) {
			if (event.matches(lower)) {
				start(event.label, now);
				return;
			}
		}
		// User-defined events (for example ones seen in the Crystal Hollows).
		if (cfg != null && cfg.customEvents != null) {
			for (HudConfig.CustomEvent custom : cfg.customEvents) {
				if (custom == null || custom.name == null || custom.keywords == null) {
					continue;
				}
				for (String keyword : custom.keywords) {
					if (keyword != null && !keyword.isBlank()
							&& lower.contains(keyword.toLowerCase(Locale.ROOT).trim())) {
						start(custom.name, now);
						return;
					}
				}
			}
		}
	}

	/** Manual re-sync, bound to a key, for when chat detection missed the event. */
	public void markNow() {
		start("Event", System.currentTimeMillis());
	}

	private void start(String label, long nowMs) {
		lastStartMs = nowMs;
		lastLabel = label;
		warned = false;
	}

	public boolean hasEvent() {
		return lastStartMs >= 0;
	}

	public String lastLabel() {
		return lastLabel;
	}

	public long secondsSinceLast() {
		return lastStartMs < 0 ? -1 : (System.currentTimeMillis() - lastStartMs) / 1000;
	}

	/** Estimated seconds until the next event, cycling forward if the estimate has passed. -1 if unknown. */
	public long secondsUntilNext(HudConfig cfg) {
		long since = secondsSinceLast();
		if (since < 0) {
			return -1;
		}
		long interval = Math.max(30, cfg.eventIntervalSeconds);
		return interval - (since % interval);
	}

	public boolean alertActive(HudConfig cfg) {
		long until = secondsUntilNext(cfg);
		return until >= 0 && until <= cfg.warnSeconds;
	}

	/** Plays the warning sound once per cycle when the estimate gets within the warning window. */
	public void tick(Minecraft mc, HudConfig cfg) {
		if (!cfg.eventTimerEnabled || lastStartMs < 0) {
			return;
		}
		long until = secondsUntilNext(cfg);
		if (until <= cfg.warnSeconds && !warned) {
			warned = true;
			if (cfg.soundAlert) {
				mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f));
			}
		} else if (until > cfg.warnSeconds + 5) {
			warned = false;
		}
	}
}
