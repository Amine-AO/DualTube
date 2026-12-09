# DualTube

A personal YouTube app for Android TV, built for language learning. It is a fork of
[SmartTube](https://github.com/yuliskov/SmartTube) and installs beside it as `app.dualtube`.

## What it adds

**Dual subtitles**
- Two lines at once: the video's own language and a translation into a language you pick.
- The translation comes from a human-made track if there is one, otherwise from YouTube's
  translation, with Google's web translator as a backup.
- YouTube often refuses translation requests for a while. The original line shows at once,
  and the translation appears when it arrives, which can take a minute or two.
- Downloaded subtitles are kept for 30 days, so a video only has to wait once.

**Remote control while the player controls are hidden**

| Key | Action |
| --- | --- |
| Left | Replay the current line, press again for the previous one |
| Right | Jump to the next line |
| Up | Hide or show the translation |
| OK / Down | Open the player controls |

**Settings** (Captions → Dual subtitles): on/off, translation language, video language,
text size, which line is on top, and whether the arrows control lines.

**Other changes**
- Videos play in their original audio unless you choose another track.
- Home, player, side panels, search and account picker look close to the official YouTube TV app.

## Build

Needs JDK 17 and the Android SDK. The APK is built for 32-bit ARM TVs, among others.

```sh
git clone --recurse-submodules <this repository> DualTube
cd DualTube
git switch -c dualtube
git remote add upstream https://github.com/yuliskov/SmartTube.git
./gradlew assembleStdualRelease
```

To sign the APK, create `keystore.properties` in the project root (never commit it):

```properties
storeFile=/path/to/your.jks
storePassword=...
keyAlias=...
keyPassword=...
```

The APKs are in `smarttubetv/build/outputs/apk/stdual/release/`. Install with
`adb install -r <apk>`.

## Taking SmartTube updates

```sh
dualtube/update.sh          # newest SmartTube release
dualtube/update.sh 32.93    # a particular release
```

It merges the release, runs the tests and builds the APK. It does not touch the TV.

## Where the code is

- `common/src/main/java/net/umnia/dualtube/`: subtitles
- `smarttubetv/src/main/java/net/umnia/dualtube/`: screens
- `smarttubetv/src/stdual/` and `common/src/stdual/`: looks and app settings
- Edits to SmartTube's own files are marked `// DUALTUBE`

## Credits

Built on [SmartTube](https://github.com/yuliskov/SmartTube) by yuliskov, under the
[MIT License](../LICENSE). DualTube is not affiliated with SmartTube, YouTube or Google.
