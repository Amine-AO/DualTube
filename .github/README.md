# DualTube

YouTube on the TV with two subtitle lines, for learning a language while you watch.

![English subtitles with the Spanish translation above them](screenshots/subtitles.jpg)

<sub>The video picture doesn't show up in TV screen captures, so the background is black.</sub>

## Why I made this

YouTube is full of language the way people really speak it: documentaries, news, street
interviews, someone explaining their job. The trouble is that subtitles only give you one
language at a time. With subtitles in the language you're learning, you lose the thread as
soon as a few words are new. With subtitles in your own, you just read and stop listening.

I wanted both on screen: the line as it was said, and under or over it what it means. I also
wanted to hear a sentence again with one press of the remote, without hunting around a
progress bar.

SmartTube already did the hard part of being a great YouTube app for TVs, so I built on top
of it.

## What it does

- **Two subtitle lines.** The video's own language and a translation into the one you choose.
  It works with whatever language the video is in.
- **The remote follows the sentences.** While the player controls are hidden:

  | Key | What happens |
  | --- | --- |
  | Left | Hear the current line again (press again for the one before) |
  | Right | Skip to the next line |
  | Up | Swap what is shown to test yourself: with both lines it hides the translation, press again to peek |
  | OK / Down | Open the player controls |

- **Original audio.** No surprise dubbing: you hear the real voices unless you pick another track.

The settings are all in one place, **Settings → Captions**:

- the video's tracks, or Off;
- **Translation**: when to translate and into which language;
- **Show**: both lines, the original only, or the translation only (the original line
  comes back by itself whenever a video has no translation, so you're never left with a
  blank screen);
- **More**: text size, which line goes on top, the arrow keys, "Subtitle details" and
  SmartTube's own caption style.

"When to translate" is how you keep the request limit away: *Only when ready-made* (the
default) never waits, *Always* asks YouTube and then Google when there's no ready-made
track, and *Off* shows the original line only. On a video with no ready-made track, the
**Translate this video now** row asks for it once.

## A new look

I redesigned the screens to look and feel like the official YouTube app on TV:

- **Home:** large rounded video cards, a clear white outline on the selected one, a side menu
  that opens with labels, and your account, voice search and search bar at the top.
- **Player:** title in the top corner, a cleaner progress bar, one row of buttons (channel,
  description, subscribe, previous, play, next, like, comments, save, captions, settings) and
  suggested videos underneath.
- **Side panels:** the video shrinks to one side while settings, captions, the description,
  comments or the channel open next to it.
- **Search:** an on-screen keyboard with several layouts, suggestions as you type, and
  results that fill the screen.
- **Accounts:** a full-screen "who's watching" picker, with a guest option.

![The player with its controls and both subtitle lines](screenshots/player.jpg)

![The settings panel open beside the video](screenshots/panel.jpg)

## Good to know

- Translations are free and need no account or key. They come from, in this order: a
  human-made track, the ready-made track YouTube makes for auto-dubbed videos (it's there
  at once), and, if "When to translate" is *Always* or you ask for it, YouTube's own
  translation and Google's web translator as a backup.
- YouTube's own translation is sometimes refused for minutes. After a few seconds the
  original line shows alone and Google's translation fills in; if YouTube's arrives later
  it takes over. Either is saved on the TV for 30 days.
- Under Captions, "Subtitle details" lists what was tried for the current video and what
  came back, which helps when a translation is slow or missing.
- This is a personal project, tested on one TV (Android 12). It may well behave differently
  on yours.

## Limitations, and the trouble with translations

Getting the second line is the hard part of this project, and it isn't fully solved. Here
is what I ran into, so you know what to expect.

- **YouTube turns translation requests down.** Asking YouTube to translate a video's
  subtitles on the TV often gets "too many requests" (HTTP 429) for minutes at a time.
  SmartTube's own player gets the same answer. The same request from a desktop browser
  goes through, and I haven't found out why. Sending the token YouTube's player makes
  didn't change it, so I took that out again.
- **Videos with YouTube's auto-dub are the happy case.** For those, YouTube already has a
  ready-made track per language, and it loads at once and isn't turned down. That's why
  such videos feel instant. Many large channels have auto-dubs by now, but not all.
- **Everything else leans on Google's free web translator.** DualTube asks it after a few
  seconds if YouTube still says no. It's an unofficial, unlisted service: it can refuse
  too, change or disappear without notice, and its wording differs from YouTube's.
- **Pairing a dub with the original isn't perfect.** A dub is timed to the dubbed voice,
  so its lines drift and break in other places than the original's. DualTube pairs the two
  sentence by sentence, in order, only where their times overlap. On the video I checked in
  20 languages, about two thirds of sentences pair one to one and the rest pair as two
  to one. Every sentence with a number matched its translation. Short, fast back-and-forth
  talk can still end up a line off for a few seconds. I stopped at "good enough to learn
  from"; it won't be perfect in every language.
- **Not covered:** live streams, and videos with no captions at all.
- **Tested on one TV** (Android 12, 32-bit) and mostly a couple of videos. Reports of how
  it does elsewhere are welcome.

If a translation is slow or missing, Captions → "Subtitle details" lists what was tried for
the current video and what came back.

## SmartTube, and please support it

DualTube is a fork of **[SmartTube](https://github.com/yuliskov/SmartTube)** by
[yuliskov](https://github.com/yuliskov). Playing videos, signing in, SponsorBlock, the
settings and nearly everything else you'll use here is their work and the work of the
SmartTube contributors. I added a thin layer on top.

If DualTube is useful to you, **please donate to SmartTube**, not to me:

- [Patreon](https://www.patreon.com/smarttube)
- [Ko-fi](https://ko-fi.com/smarttube)
- [PayPal and other options](https://github.com/yuliskov/SmartTube#donation)

If you don't need dual subtitles, use the original:
[github.com/yuliskov/SmartTube](https://github.com/yuliskov/SmartTube). And please don't
report DualTube problems to them. If something is broken here, it's most likely my doing.

## Build it yourself

You need JDK 17 and the Android SDK.

```sh
git clone <this repository> DualTube
cd DualTube
git submodule update --init
./gradlew assembleStdualRelease
```

To sign the APK, put a `keystore.properties` file in the project folder (keep it private):

```properties
storeFile=/path/to/your.jks
storePassword=...
keyAlias=...
keyPassword=...
```

The APKs end up in `smarttubetv/build/outputs/apk/stdual/release/`. Install one with
`adb install -r <apk>`. DualTube uses its own app id (`app.dualtube`), so it sits next to
SmartTube instead of replacing it.

## License

[MIT](../LICENSE), the same as SmartTube. DualTube is not affiliated with SmartTube,
YouTube or Google.
