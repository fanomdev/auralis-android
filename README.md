<div align="center">

# Auralis

**Music without limits.**

A sleek, modern Android music player, open source, packed with features and designed for a seamless listening experience.

Developed and maintained by [Fanom Dev](https://github.com/fanomdev).

This started out as a fork of **Mochy Music** by [realidkroo](https://github.com/realidkroo) — the original project lives at [github.com/realidkroo/mochy-music](https://github.com/realidkroo/mochy-music).

<p>
<a href="https://github.com/fanomdev/auralis-android/releases"><img src="https://shieldcn.dev/github/downloads/fanomdev/auralis-android.svg?mode=dark&radius=999&font=geist&split=true&height=28&fontSize=13&labelColor=1e1e2e&labelTextColor=ffffff&color=313244&valueColor=ffffff&logoColor=fab387" alt="Downloads"></a>
<a href="https://github.com/fanomdev/auralis-android/stargazers"><img src="https://shieldcn.dev/github/stars/fanomdev/auralis-android.svg?mode=dark&radius=999&font=geist&split=true&height=28&fontSize=13&labelColor=1e1e2e&labelTextColor=ffffff&color=313244&valueColor=ffffff&logoColor=f9e2af" alt="Stars"></a>
<a href="https://github.com/fanomdev/auralis-android/network/members"><img src="https://shieldcn.dev/github/forks/fanomdev/auralis-android.svg?mode=dark&radius=999&font=geist&split=true&height=28&fontSize=13&labelColor=1e1e2e&labelTextColor=ffffff&color=313244&valueColor=ffffff&logoColor=89b4fa" alt="Forks"></a>
<a href="https://github.com/fanomdev/auralis-android/releases"><img src="https://shieldcn.dev/badge/Android-8.0%2B-313244.svg?mode=dark&radius=999&font=geist&split=true&height=28&fontSize=13&labelColor=1e1e2e&labelTextColor=ffffff&color=313244&valueColor=ffffff&logo=android&logoColor=94e2d5" alt="Android 8.0+"></a>
<a href="https://github.com/fanomdev/auralis-android/releases/latest"><img src="https://shieldcn.dev/github/release/fanomdev/auralis-android.svg?mode=dark&radius=999&font=geist&split=true&height=28&fontSize=13&labelColor=1e1e2e&labelTextColor=ffffff&color=313244&valueColor=ffffff&logoColor=cba6f7" alt="Release"></a>
</p>

</div>

> [!WARNING]
> Auralis is still in beta, expect some bugs! Reporting them helps a lot.

Auralis is open source under **GPL-3.0**. See [AURALIS-CHANGES.md](AURALIS-CHANGES.md) for what changed.

---

## Hhhh-how to install? :3

1. On your phone, open the [latest release](https://github.com/fanomdev/auralis-android/releases/latest).
2. Download the `.apk` that matches your phone. If you are not sure, pick **arm64**, that is almost every phone from the last 8 years. The **universal** one works everywhere but is bigger.
3. Open the downloaded file. Android will ask you to allow installs from your browser or file manager, say yes (you can turn it off again after).
4. Open Auralis. It walks you through a username, importing (you can skip it) and a blur check. No account needed to start listening.

Updating works the same way: install the new apk over the old one and your library stays. Auralis also tells you inside the app when there is a new one.

| Build | Use it when |
|---|---|
| **arm64** | Almost every phone. Pick this one. |
| **Universal** | You are not sure, or you use an emulator. Bigger. |
| **F-Droid flavor** | You want no self-update permission and no Play Services. |

> [!TIP]
> Only download Auralis from the releases page of this repo. A random mediafire or telegram link could be a modified app, and then your logins would not be safe, pls avoid those.

> [!NOTE]
> Auralis supports Android 8.0 and newer. Android 7 works unofficially.

---

## Some Prview

Screenshots shipped with the project:

| | | |
|---|---|---|
| ![Player](fastlane/metadata/android/en-US/images/phoneScreenshots/2.png) | ![Home](fastlane/metadata/android/en-US/images/phoneScreenshots/3.png) | ![Library](fastlane/metadata/android/en-US/images/phoneScreenshots/4.png) |
| ![Search](fastlane/metadata/android/en-US/images/phoneScreenshots/5.png) | ![Lyrics](fastlane/metadata/android/en-US/images/phoneScreenshots/6.png) | ![Queue](fastlane/metadata/android/en-US/images/phoneScreenshots/7.png) |

---

# FAQ

**Q: Is it safe to log in? (read this before signing in)**

A: You never have to log in to use this thing btw. Search, play, lyrics and downloads work without an account. Signing in is only for syncing your YouTube Music library, importing playlists from Spotify / Apple Music / Tidal, and Discord status.

**How the sign-in works**
- Auralis opens the real login page of the service (for example accounts.google.com or open.spotify.com) inside the app. You type your password into **their** page, not into an Auralis form.
- After you log in, the app keeps the session token or cookie that the service gives out, so you stay signed in. Your password is not what gets saved.
- That session stays on your phone, in the app's private storage. Auralis has no account system of its own and does not run a server that collects logins.
- The tokens are meant to be used only to talk to the service you signed in to (for example Spotify's own site to read your playlists).
- The app is open source under GPL-3.0 so you do not have to take my word for it, you can always read exactly what it does with them :)

**Q: Pls add liquid glass**

A: It is possible as a module. See the module docs in [modules/README.md](modules/README.md).

**Q: Monochrome/flac stream doesnt work**

A: The server is down, it's on their side, not ours. Use other available sources.

**Q: App too laggy, how to fix?**

A: Turning blur off, or setting it to low, helps a lot.

**Q: Animation is too slow, can you speed it up?**

A: You can speed it up on the customise page.

**Q: Can I add less spacing for the player?**

A: You can customise it yourself.

**Q: Official Desktop app?**

A: Later.

**Q: Can I contribute?**

A: Ofc! See [Contributing](#contributing).

**Q: I hate this app, I dont want to use it**

A: Nobody is forcing you to use this.

---

## How to build it yourself

You only need this if you want to change the code. If you just want to use the app, use the install steps above.

### What you need

- A Mac, Linux or Windows computer with a screen
- [Android Studio](https://developer.android.com/studio) (latest stable). It brings JDK 21 and the Android SDK with it
- Android SDK 36/37 and NDK `27.0.12077973`. Android Studio offers to download both the first time you open the project
- About 10 GB free disk space, the first build downloads a lottt
- A phone with USB debugging on, or an emulator

### Steps

```bash
git clone https://github.com/fanomdev/auralis-android.git
cd auralis-android
```

1. Open the folder in Android Studio once and let it finish syncing. This also creates `local.properties` with your SDK path.
2. Build and install on your connected phone:
   ```bash
   ./build.sh --debug -i
   ```
   First build takes a while, the next ones are much faster.
3. Or build the apk only and install it by hand. The apk lands in `apk-generated/`:
   ```bash
   ./build.sh --debug
   adb install -r apk-generated/*-debug.apk
   ```

Handy options (see `./build.sh --help` for all of them):

| Command | What it does |
|---|---|
| `./build.sh --debug -i` | Debug build, installs and opens it on your phone |
| `./build.sh --release -cc` | Release build for arm64 and universal |
| `./build.sh -fd --release` | F-Droid flavor, without the self-update permission |
| `./build.sh -n 4 --release -cc` | A nightly build (`<version>.4`) |
| `./build.sh -k` | Stops stuck Gradle builds |

Use **debug** while you are playing around, it builds much much faster. A debug build installs next to the real app, so it will not touch your normal install, but it is also a bit slower to run. Judge smoothness on a release build.

### Optional keys

Auralis builds fine without these, only the matching feature is switched off. Put them in `local.properties` (it is never committed):

```properties
LASTFM_API_KEY=...
LASTFM_SECRET=...
DISCORD_CLIENT_ID=...
DROPBOX_APP_KEY=...
ONEDRIVE_CLIENT_ID=...
```

Never commit your keys. Libre.fm works without any key.

### Check your change

```bash
./gradlew :app:compileArm64FossDebugKotlin   # does it compile?
./gradlew testDebugUnitTest                  # unit tests
```

### If the build fails

- `Unresolved reference` or Hilt errors that make no sense: delete the `build/` folders and `.gradle/` and build again.
- Stuck or weird Gradle: `./build.sh -k`, then try again.
- Wrong Java: make sure Gradle uses JDK 21 (Android Studio → Settings → Build Tools → Gradle → Gradle JDK).
- Still stuck? Open an [issue](https://github.com/fanomdev/auralis-android/issues) with the error text.

---

## Contributing

Want to send a fix? Read [CONTRIBUTING](.github/CONTRIBUTING.md) first. The short version:

1. Fork, make a short branch, keep one fix or feature per pull request.
2. Match the code around you, and guard newer Android APIs with `SDK_INT` (Auralis supports Android 8+).
3. Don't trade a feature or animation for speed. Show before/after screenshots for UI changes.
4. Test it on a device, then open the pull request.

> [!NOTE]
> AI written code is fine, blind AI slop is not. Read it, run it and understand it before you send it.

Found a bug? Report it on [issues](https://github.com/fanomdev/auralis-android/issues) with your Auralis version, Android version, device, and what happened. Logs (`adb logcat`) and a screenshot help a lot.

---

## Disclaimer

Auralis is an independent project made for personal and educational use. It is provided as is, without warranty of any kind.

- Auralis is fully open source and created purely for educational and personal use. We don't sell this software or monetize it.
- We deeply respect the hard work of artists, musicians and content creators. Please support the creators you listen to.
- It is **not affiliated with, endorsed by, or sponsored by** YouTube, YouTube Music, Google, Spotify, Apple, Last.fm, Shazam, Discord or any other service it can connect to. All names, logos and brands belong to their respective owners.
- Auralis does not host, store or distribute any music. Everything is fetched from third-party services when you ask for it, and those services can change or stop working at any time.
- You are responsible for how you use the app, including the terms of service of the accounts and services you connect and the copyright laws where you live.
- Importing from other services (Spotify, etc.) uses your own account. Don't share your login data or tokens with anyone.

---

## Forking Auralis

Forks are welcome, that is what open source is for! Just one ask:

- **Keep it free.** Auralis is not monetized and never will be. Please don't put features behind a paywall. A donation page is fine.

<!-- mochy-credit -->
This project grew out of Mochy Music, created by realidkroo at https://github.com/realidkroo/mochy-music. Please keep that original credit and the upstream notices when you fork.
<!-- mochy-credit -->

---

## These incredible projects made Auralis possible! check them out too :3

- **Mochy Music** by [realidkroo](https://github.com/realidkroo) ([Original repository](https://github.com/realidkroo/mochy-music)) -- The upstream app Auralis was originally forked from.
- **ViviMusic** by [vivizzz007](https://github.com/vivizzz007) ([Their repo](https://github.com/vivizzz007/vivi-music)) -- For the base app.
- **Metrolist** by [Mostafa Alagamy](https://github.com/mostafaalagamy) ([Repository](https://github.com/mostafaalagamy/Metrolist)) -- For the base framework.
- **SimpMusic** by [maxrave-dev](https://github.com/maxrave-dev) ([Repository](https://github.com/maxrave-dev/SimpMusic)) -- For the lyrics API provider.
- **Archivetune** by [Rukamori](https://github.com/rukamori) ([Repository](https://github.com/rukamori/ArchiveTune)) -- For design and architectural inspiration.
- **RiMusic / InnerTube** by [fast4x](https://github.com/fast4x) ([Repository](https://github.com/fast4x/RiMusic)) -- For YouTube Music InnerTube API service wrapper.
- **LRCLib** by [tranxuanthang](https://github.com/tranxuanthang) ([Repository](https://github.com/tranxuanthang/lrclib) / [Website](https://lrclib.net/)) -- For synchronized LRC lyrics provider integration.
- **Monochrome Music** by [monochrome-music](https://github.com/monochrome-music) ([Repository](https://github.com/monochrome-music/monochrome)) -- Flac streams.
- **Auto Eq** ([Web](https://autoeq.app)) -- The equalizer database
- **lrc.red** ([Web](https://lrc.red)) -- Word-timed lyrics for millions of songs, free for everyone
- **InnertubeX** by [nyxiereal](https://github.com/nyxiereal) ([Repository](https://github.com/metrolistGroup/innertubex)) -- The YouTube stream extraction library

---

## Open source APIs Auralis talks to!!

- **LyricsPlus** by [Ibra Al Tabian](https://github.com/ibratabian17) ([repos](https://github.com/ibratabian17/LyricsPlus))
- **Better Lyrics API** by [Boidushya](https://github.com/boidushya) ([repos](https://github.com/better-lyrics/api))
- **LRCLIB** by [tranxuanthang](https://github.com/tranxuanthang) ([repos](https://github.com/tranxuanthang/lrclib) / [Website](https://lrclib.net/))
- **SimpMusic Lyrics** by [maxrave-dev](https://github.com/maxrave-dev) ([repos](https://github.com/maxrave-dev/SimpMusic))
- **Unison Lyrics** ([repos](https://github.com/better-lyrics/unison))

---

## Star History

<a href="https://www.star-history.com/?repos=fanomdev%2Fauralis-android&type=date&legend=top-left">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=fanomdev/auralis-android&type=date&theme=dark&legend=top-left" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=fanomdev/auralis-android&type=date&legend=top-left" />
    <img alt="Star History Chart" src="https://api.star-history.com/chart?repos=fanomdev/auralis-android&type=date&legend=top-left" />
  </picture>
</a>

<div align="center">
  <sub>Star the repo if you find it useful.</sub>
</div>
