# One Drop (Bir Damla)

A tilt-controlled Android story game by Maximasoft. A raindrop slides down seven windows of a rainy city to find its twin, Pip, and the two reach the sea together.

- Java and Canvas rendering, with no game engine. All music and sound is synthesized on the device (`audio/`).
- 7 windows × 5 panes (story panes, a harder challenge pane and a timed "rain party" bonus in each), a prologue, chapter intros, a reunion and a finale cutscene.
- Story voices: cutscenes are read aloud by the phone's text-to-speech engine, with separate voices for the narrator and the characters (`audio/Narrator.java`).
- Relax mode, "Today's rain" (a daily maze plus Open-Meteo weather) and photo mode.
- 14 languages, generated from `tools/strings.py`.
- Google AdMob (banner, capped interstitial, rewarded skip) with UMP consent.

## Build

```
./gradlew assembleDebug testDebugUnitTest
./gradlew bundleRelease -PADMOB_APP_ID=... -PADMOB_BANNER=... -PADMOB_INTERSTITIAL=... -PADMOB_REWARDED=...
```

The release build uses the real AdMob IDs of the "One Drop" app; `-PADMOB_*` properties override them. Signing reads `keystore.properties` and the upload keystore (both git-ignored).

Debug builds export the inner activities so that a level can be opened directly:
`adb shell am start -n com.maximasoft.onedrop/.GameActivity --ei chapter 4 --ei pane 1` (pane 3 is the bonus, `Levels.get` maps slots to panes)

## Layout

- `engine/`: levels (ASCII maps), physics, hazards
- `render/`: scenes, facades, the drop, the game renderer
- `audio/`: synthesizer and mixer
- `ui/`: game, cutscene and about views
- `docs/privacy.html`: privacy policy (GitHub Pages)
- `store/`: Play listing text and art (`tools/make_store_art.py`)
