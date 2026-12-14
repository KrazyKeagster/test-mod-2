package com.example.sbtracker;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the SkyBlock sidebar and tracks purse changes over a session.
 * This only reads what the game already shows on screen; it never sends anything to the server.
 */
public final class PurseTracker {
	private static final Pattern PURSE = Pattern.compile("(?:Purse|Piggy):\\s*([\\d,]+)");

	private long startPurse = -1;
	private long lastPurse = -1;
	private long earned = 0;   // sum of all positive purse changes
	private long spent = 0;    // sum of all negative purse changes
	private long startMillis = 0;

	public void reset() {
		startPurse = -1;
		lastPurse = -1;
		earned = 0;
		spent = 0;
		startMillis = 0;
	}

	public boolean onHypixel(Minecraft mc) {
		ServerData server = mc.getCurrentServer();
		return server != null && server.ip != null && server.ip.toLowerCase().contains("hypixel.net");
	}

	public void tick(Minecraft mc) {
		if (mc.level == null || !onHypixel(mc)) {
			return;
		}
		long purse = readPurse(mc.level.getScoreboard());
		if (purse < 0) {
			return;
		}
		if (startPurse < 0) {
			startPurse = purse;
			lastPurse = purse;
			startMillis = System.currentTimeMillis();
			return;
		}
		long delta = purse - lastPurse;
		if (delta > 0) {
			earned += delta;
		} else if (delta < 0) {
			spent += -delta;
		}
		lastPurse = purse;
	}

	private static long readPurse(Scoreboard scoreboard) {
		Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
		if (objective == null) {
			return -1;
		}
		for (PlayerScoreEntry entry : scoreboard.listPlayerScores(objective)) {
			String owner = entry.owner();
			PlayerTeam team = scoreboard.getPlayersTeam(owner);
			String line = PlayerTeam.formatNameForTeam(team, Component.literal(owner)).getString();
			Matcher m = PURSE.matcher(line);
			if (m.find()) {
				try {
					return Long.parseLong(m.group(1).replace(",", ""));
				} catch (NumberFormatException ignored) {
					return -1;
				}
			}
		}
		return -1;
	}

	public boolean hasData() {
		return startPurse >= 0;
	}

	public long purse() {
		return lastPurse;
	}

	public long earned() {
		return earned;
	}

	public long spent() {
		return spent;
	}

	public long net() {
		return lastPurse - startPurse;
	}

	public long elapsedSeconds() {
		return startMillis == 0 ? 0 : (System.currentTimeMillis() - startMillis) / 1000;
	}

	/** Net coins per hour for this session (earned minus spent). */
	public long netPerHour() {
		long secs = elapsedSeconds();
		return secs < 10 ? 0 : net() * 3600 / secs;
	}
}
