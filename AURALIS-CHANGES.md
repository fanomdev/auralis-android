# Changes made for Auralis

Auralis is a rebranded, modified build of an existing GPL-3.0 music player codebase,
maintained by Fanom Dev (github.com/fanomdev).

## Changed

- **8.5.9:** First-download folder choice. The first download asks once whether to keep the normal location or also copy finished songs into a folder you pick; the download starts right away either way.
- **8.5.7:** AI features — SandBase-backed infinite radio and optional DJ voice (bring-your-own key, sealed on device), Unhear, taste genome export/import, time-travel queue and a hearing-test EQ; README credits Mochy Music by realidkroo alongside ViviMusic and Metrolist.
- **8.5.6:** More launcher shortcuts (Resume, Play liked, Play last), a one-tap Play liked widget, Smart playlists (rule-built live playlists over your library), and AI DJ (natural-language picks from your own songs; keyless on-device matching or an OpenRouter key).
- **8.5.5:** Listen Together guest queue (QR, browser-only guests), Wear OS companion app and now-playing tile, and an optional self-hosted LibreTranslate engine for lyrics.
- **8.5.4:** Listen Together — one paired phone hosts what it is playing and the others follow the same song at the same second over the LAN; Google Drive backup into the hidden app data folder, with a bring-your-own OAuth client setup when the build ships without one.
- App label, About screen and strings in all bundled locales: new brand name Auralis,
  tagline "Music without limits."
- Launcher, splash and monochrome marks redrawn as an "A" glyph; legacy launcher
  PNGs regenerated; `LaunchIntro.kt` face path updated to keep the launch morph exact.
- Dedicated Developer section in About with clickable GitHub, YouTube, X and Instagram
  links for Fanom Dev.
- `applicationId` changed to `music.fanom.auralis`, so Auralis installs as its own app.
- Updater target changed to `fanomdev/auralis-android`.
- README, README_ES, Roadmap, docs, fastlane store metadata and GitHub metadata
  rebranded; no fabricated downloads, stars, contributors or release assets.
- Gradle mirror that failed in this environment (Aliyun) removed; Google Maven,
  Maven Central and JitPack remain.

## Deliberately unchanged (compatibility and fidelity)

- Kotlin package namespace `com.mochyy.mochymusic` (class names, and the manifest
  component and launcher-alias names it produces), version code/name, signing setup.
- Database name/schema/migrations (`mochy.db`, v47), deep links, widget and Car
  service names, module protocol identifiers (`mochy_settings`, `mochyymodule`,
  `X-Mochy-Auth`, `_mochylink._tcp`, `appassets.mochy.local`, `mochy-transfer`,
  `mochy-backup://`). Renaming these would break restores, paired devices and
  third-party modules.
- All navigation routes, player styles, queue/lyrics implementations, audio effects,
  settings structure and animation specs (spring/tween values, stagger, easing).
- GPL-3.0 LICENSE and all bundled third-party notices.

No new developers or contributors are claimed.
