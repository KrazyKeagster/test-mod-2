package com.example.sbtracker;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SbTrackerClient implements ClientModInitializer {
	private static final String MOD_ID = "sbtracker";
	private static final PurseTracker TRACKER = new PurseTracker();
	private static final MiningEventTracker EVENTS = new MiningEventTracker();
	private static HudConfig config;

	private static KeyMapping toggleKey;
	private static KeyMapping resetKey;
	private static KeyMapping cornerKey;
	private static KeyMapping markEventKey;

	// Panel look: dark translucent background with a gold title, similar to other SkyBlock HUD panels.
	private static final int BG = 0x90101010;
	private static final int BORDER = 0xFF3A3A3A;
	private static final int PAD = 4;

	/** One HUD row: text plus its colour. */
	private record Row(String text, int color) {
	}

	@Override
	public void onInitializeClient() {
		config = HudConfig.load();

		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath(MOD_ID, "main"));

		toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.sbtracker.toggle", InputConstants.Type.KEYBOARD, InputConstants.KEY_RBRACKET, category));
		resetKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.sbtracker.reset", InputConstants.Type.KEYBOARD, InputConstants.KEY_BACKSLASH, category));
		cornerKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.sbtracker.corner", InputConstants.Type.KEYBOARD, InputConstants.KEY_APOSTROPHE, category));
		markEventKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.sbtracker.mark_event", InputConstants.Type.KEYBOARD, InputConstants.KEY_SEMICOLON, category));

		// Mining event detection from system chat (the actionbar overlay is ignored).
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay && config.eventTimerEnabled && TRACKER.onHypixel(Minecraft.getInstance())) {
				EVENTS.onChat(message.getString(), config);
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (toggleKey.consumeClick()) {
				config.visible = !config.visible;
				config.save();
			}
			while (resetKey.consumeClick()) {
				TRACKER.reset();
				EVENTS.reset();
			}
			while (cornerKey.consumeClick()) {
				config.corner = config.corner.next();
				config.save();
			}
			while (markEventKey.consumeClick()) {
				EVENTS.markNow();
			}
			TRACKER.tick(mc);
			if (TRACKER.onHypixel(mc)) {
				EVENTS.tick(mc, config);
			}
		});

		// Drawn after the chat layer so it sits above vanilla HUD pieces but stays a plain overlay.
		HudElementRegistry.attachElementAfter(
				VanillaHudElements.CHAT,
				Identifier.fromNamespaceAndPath(MOD_ID, "hud"),
				SbTrackerClient::extract);
	}

	private static List<Row> buildRows() {
		List<Row> rows = new ArrayList<>();
		if (!TRACKER.hasData()) {
			rows.add(new Row("Waiting for purse on sidebar...", 0xFFAAAAAA));
		} else {
			rows.add(new Row("Purse: " + fmt(TRACKER.purse()), 0xFFFFFFFF));
			rows.add(new Row("Earned: +" + fmt(TRACKER.earned()), 0xFF55FF55));
			rows.add(new Row("Spent: -" + fmt(TRACKER.spent()), 0xFFFF5555));
			rows.add(new Row("Net: " + signed(TRACKER.net()), TRACKER.net() >= 0 ? 0xFF55FF55 : 0xFFFF5555));
			rows.add(new Row("Coins/hr: " + fmt(TRACKER.netPerHour()), 0xFF55FFFF));
			rows.add(new Row("Time: " + time(TRACKER.elapsedSeconds()), 0xFFAAAAAA));
		}

		if (config.eventTimerEnabled) {
			rows.add(new Row("Mining Events", 0xFFFFAA00));
			if (!EVENTS.hasEvent()) {
				rows.add(new Row("None seen yet (press ; to sync)", 0xFFAAAAAA));
			} else {
				rows.add(new Row("Last: " + EVENTS.lastLabel() + " " + mmss(EVENTS.secondsSinceLast()) + " ago",
						0xFFFFFFFF));
				rows.add(new Row("Next (est): " + mmss(EVENTS.secondsUntilNext(config)), 0xFF55FFFF));
				if (EVENTS.alertActive(config)) {
					boolean on = (System.currentTimeMillis() / 500) % 2 == 0;
					rows.add(new Row("!! Event starting soon !!", on ? 0xFFFF5555 : 0xFFFFAA00));
				}
			}
		}
		return rows;
	}

	private static void extract(GuiGraphicsExtractor graphics, DeltaTracker tickCounter) {
		Minecraft mc = Minecraft.getInstance();
		if (!config.visible || mc.gui.hud.isHidden() || mc.level == null || !TRACKER.onHypixel(mc)) {
			return;
		}

		Font font = mc.font;
		String title = "SkyBlock Tracker";
		List<Row> rows = buildRows();

		int lineH = font.lineHeight + 2;
		int textW = font.width(title);
		for (Row r : rows) {
			textW = Math.max(textW, font.width(r.text()));
		}
		int boxW = textW + PAD * 2;
		int boxH = lineH * (rows.size() + 1) + PAD * 2 - 2;

		int screenW = mc.getWindow().getGuiScaledWidth();
		int screenH = mc.getWindow().getGuiScaledHeight();
		int m = config.margin;

		int x = switch (config.corner) {
			case TOP_LEFT, BOTTOM_LEFT -> m;
			case TOP_RIGHT, BOTTOM_RIGHT -> screenW - boxW - m;
		};
		int y = switch (config.corner) {
			case TOP_LEFT, TOP_RIGHT -> m;
			case BOTTOM_LEFT, BOTTOM_RIGHT -> screenH - boxH - m;
		};

		// Border, then background.
		graphics.fill(x - 1, y - 1, x + boxW + 1, y + boxH + 1, BORDER);
		graphics.fill(x, y, x + boxW, y + boxH, BG);

		int tx = x + PAD;
		int ty = y + PAD;
		graphics.text(font, title, tx, ty, 0xFFFFAA00, true);
		ty += lineH;
		for (Row r : rows) {
			graphics.text(font, r.text(), tx, ty, r.color(), true);
			ty += lineH;
		}
	}

	private static String fmt(long n) {
		double abs = Math.abs((double) n);
		String sign = n < 0 ? "-" : "";
		if (abs >= 1_000_000_000) return sign + String.format(Locale.ROOT, "%.2fB", abs / 1_000_000_000);
		if (abs >= 1_000_000) return sign + String.format(Locale.ROOT, "%.2fM", abs / 1_000_000);
		if (abs >= 10_000) return sign + String.format(Locale.ROOT, "%.1fK", abs / 1_000);
		return String.format(Locale.ROOT, "%,d", n);
	}

	private static String signed(long n) {
		return (n >= 0 ? "+" : "") + fmt(n);
	}

	private static String time(long secs) {
		return String.format(Locale.ROOT, "%d:%02d:%02d", secs / 3600, (secs / 60) % 60, secs % 60);
	}

	private static String mmss(long secs) {
		if (secs < 0) {
			return "--:--";
		}
		return String.format(Locale.ROOT, "%d:%02d", secs / 60, secs % 60);
	}
}
