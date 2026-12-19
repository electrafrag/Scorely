# Scorely

A SofaScore-style multi-sport app for Android (football, basketball, volleyball, Formula 1, MotoGP), built with Kotlin and Jetpack Compose.

## What is new in 0.3

- Instagram-style layout: story-circle sport selector and an icon-only bottom bar
- Animated colour-drifting background (Apple Music style); tap 🎨 to pick a palette or dial in a custom hue
- Odds tab on every match (decimal odds, implied chances) when the free feed has them, plus 1 / X / 2 chips in the list
- Lineups drawn on a pitch (confirmed XI from the feed when published; predicted lineups in demo mode)
- News tab with headlines that open in the browser

## Features

- Live scores grouped by league, with day navigation and Live / Following filters
- Match page with **Live**, **Events**, **Shots**, **Stats** and **Lineups** tabs
- **Live pitch**: a small field showing which team is attacking, throw-ins, corners, free kicks, penalties and goals, with the ball position animated
- **Shot map**: every shot on a half pitch (dot size = xG). Tap a shot, or tap a goal in the Events tab, to see where it was taken from and where the ball ended up in the goal
- League tables
- Follow teams and get goal / full-time notifications (checked every ~15 minutes in the background)

## Run it

1. Open the project in Android Studio (Ladybug or newer) and run on a device or emulator, **or** push to GitHub and download the APK from the **Build APK** workflow run (Actions tab → latest run → Artifacts).
2. The app starts in **demo mode** with simulated matches, so every screen works with no setup.
3. For real matches, get a key from [API-Football](https://www.api-football.com/) and paste it in **Settings**. Check the plan limits for which seasons and request counts your plan allows.

## Data limitations

API-Football provides scores, events, stats, lineups and standings, but **not** shot coordinates or a live ball-position feed. With a real key:

- the Live pitch only appears briefly after a goal
- the Shot map shows a notice instead of shots

Demo mode has full data for both. To get them with real data, implement `SportsProvider.detail()` against a provider that offers shot-level data (for example a paid Opta/Sportradar-style feed, or StatsBomb open data for historical matches) and fill `MatchDetail.shots` and `MatchDetail.pitch`. The UI needs nothing else.

Shot coordinates in `Shot` are normalised from the shooter's point of view (see `Models.kt`).

## Structure

```
app/src/main/java/com/scorely/app/
  data/     models, DemoProvider, ApiFootballProvider, Repository, Prefs
  ui/       Scores, Match, Pitch + ShotViews (canvas drawing), Standings, Following, Settings
  notify/   notifications + WorkManager worker
```

## Notes

This is an unofficial fan project and is not affiliated with SofaScore.
