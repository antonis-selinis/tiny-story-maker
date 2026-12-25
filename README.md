# Tiny Story Maker

Makes short vertical videos in the "tiny character" style: a small cutout on a plain background, with text that fades in word by word. No AI and no server. Everything runs on your own device.

![Preview](docs/preview.jpg)

## What it does

- Lines of text in Greek or English, with a time for each
- Pictures that appear with the line you choose, placed by dragging
- Removes plain backgrounds (a flood fill from the edges)
- A built-in tune, your own music, or no sound
- Exports a 1080 × 1920 MP4 at 30 frames a second

## How it is built

| Folder | What it is |
| --- | --- |
| `web/` | The app itself: one HTML page, a font file and the MP4 writer |
| `android/` | A small Java app that shows the page in a WebView, saves to Movies/Tiny Story and shares |
| `desktop/` | A small Go program that shows the page in its own Edge or Chrome window |

Frames are drawn on a canvas, encoded with the browser's WebCodecs and written to MP4 with [mp4-muxer](https://github.com/Vanilagy/mp4-muxer).

## Build

**Windows** (Go 1.22 or later), from the main folder:

```
go build -trimpath -ldflags "-s -w -H windowsgui" -o TinyStoryMaker.exe ./desktop
```

**Android** (Android 10 or later): open `android/` in Android Studio, or run `./gradlew assembleDebug` there. For a signed release, add `android/keystore.properties` with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`, then run `./gradlew assembleRelease`.

**Web:** open `web/` through any local web server.

## Other people's work

mp4-muxer is under the MIT licence and the M PLUS Rounded 1c font is under the SIL Open Font License. Both texts are in `licenses/`.
