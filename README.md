# SkyBlock Progress Tracker: Skyblocker companion (Fabric, Minecraft 26.3)

A separate client-side add-on that runs next to [Skyblocker](https://modrinth.com/mod/skyblocker-liap).
It shows your purse, coins earned/spent this session, net gain and coins per hour, plus a mining
event timer, in one small panel. It only reads the scoreboard sidebar and system chat the game
already shows. It does not send packets, click, move, or automate anything. Always double-check
Hypixel's current mod rules.

## Mining event timer

- Watches system chat for Goblin Raid, Better Together, Gone with the Wind, 2x Powder,
  Raffle and Mithril Gourmand (keyword match, player/party/guild chat lines are ignored).
- When one is seen it records the start and shows `Last: <event> m:ss ago` and
  `Next (est): m:ss`.
- Shortly before the estimate it flashes a warning in the panel and plays a sound once.
- **It is an estimate, not a schedule.** The only source I found said major mining events
  repeat roughly every 20 minutes but vary by server. The default interval is 1200 seconds;
  change `eventIntervalSeconds` in `config/sbtracker.json` to what you actually observe.
- The exact chat wording is not guaranteed, so if an event is missed, press `;` when it
  starts to re-sync the timer.
- I did not add a Mithril Powder cooldown timer: I couldn't verify such a cooldown exists,
  so I didn't invent one.

### Crystal Hollows and other events (custom events)

I could not find a reliable list of Crystal Hollows events or their chat messages, so none are
hardcoded. The built-in 2x Powder match also covers "2x Gemstone Powder" wording. For anything
else, add it yourself in `config/sbtracker.json` using the exact words from the chat message
you see in game (case does not matter):

```json
"customEvents": [
  { "name": "My Crystal Hollows Event", "keywords": ["words from the chat message"] }
]
```

Restart the game after editing. Pick keywords specific to the announcement line, not words
that also appear in messages during the event, or the timer may re-sync at the wrong time.
All events share one timer, so the countdown follows whichever event was seen last.

Config keys: `eventTimerEnabled`, `eventIntervalSeconds`, `warnSeconds`, `soundAlert`,
`customEvents`, plus `corner`, `margin`, `visible`.

## How it fits with Skyblocker

- It does not touch or depend on Skyblocker's code. It only checks whether the `skyblocker` mod is loaded.
- First run with Skyblocker installed: the panel starts in the **bottom-right** corner, clear of
  Skyblocker's widgets and Fancy Tab HUD. Without Skyblocker it starts **top-left**.
- Skyblocker lets you place its own widgets freely, so if anything overlaps, press `'` to cycle
  the tracker through the four corners (saved to `config/sbtracker.json`).
- The Hypixel sidebar sits on the right side of the screen, so at a large GUI scale the
  bottom-right panel can touch it. Try another corner or a smaller GUI scale if so.

## Build

1. Install JDK 25 (26.x requires it).
2. Check https://fabricmc.net/develop/ and update `gradle.properties` if a newer loader,
   Loom or Fabric API exists for 26.3.
3. Gradle 9.7.1 is set in `gradle/wrapper/gradle-wrapper.properties`. The wrapper scripts
   are not included: run `gradle wrapper --gradle-version 9.7.1` once, or copy
   `gradlew`, `gradlew.bat` and `gradle/wrapper/gradle-wrapper.jar` from the Fabric example mod.
4. Run `./gradlew build`. The jar is in `build/libs/` (use the one without `-sources`).
5. Put the jar in your `mods` folder next to Fabric API and Skyblocker.

If an import fails to resolve, let your IDE auto-import it: the Fabric docs don't print imports.

## Controls (changeable in Options > Controls)

- `]` toggle the HUD
- `\` reset the session (purse stats and event timer)
- `'` move the HUD to the next corner
- `;` mark a mining event as just started
