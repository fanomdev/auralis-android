# Changes made for Auralis

Auralis is a faithful, branding-focused fork of Mochy Music 8.5.2 (GPL-3.0),
maintained by Fanom Dev (github.com/fanomdev).

## Changed

- App label,About screen, strings in all bundled locales: Mochy → Auralis,
  tagline "Music without limits."
- Launcher, splash and monochrome marks redrawn as an "A" glyph; legacy launcher
  PNGs regenerated; `LaunchIntro.kt` face path updated to keep the launch morph exact.
- Dedicated Developer section in About with clickable GitHub, YouTube, X and Instagram
  links for Fanom Dev, plus a visible "Forked from Mochy Music by realidkroo" credit.
- Updater target changed to `fanomdev/auralis-android`; download name `auralis.apk`
  (legacy `mochy.apk` still accepted by the verifier).
- README, README_ES, Roadmap, docs site, fastlane store metadata and GitHub metadata
  rebranded; no fabricated downloads, stars, contributors or release assets.
- NOTICE/CREDITS added; source headers of the Application class and app build script
  carry the required upstream attribution.
- Gradle mirror that failed in this environment (Aliyun) removed; Google Maven,
  Maven Central and JitPack remain.

## Deliberately unchanged (compatibility and fidelity)

- `applicationId` / package `com.mochyy.mochymusic`, version code/name, signing setup.
- Database name/schema/migrations (`mochy.db`, v47), deep links, widget and Car
  service names, module protocol identifiers (`mochy_settings`, `mochyymodule`,
  `X-Mochy-Auth`, `_mochylink._tcp`, `appassets.mochy.local`, `mochy-transfer`,
  `mochy-backup://`). Renaming these would break existing installs, restores,
  paired devices and third-party modules.
- All navigation routes, player styles, queue/lyrics implementations, audio effects,
  settings structure and animation specs (spring/tween values, stagger, easing).
- GPL-3.0 LICENSE and all bundled third-party notices.

No new developers or contributors are claimed. Upstream and third-party credits remain.
