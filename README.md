# AnyDrop

**AnyDrop** is an Android media downloader for videos, audio, and images from
platforms like YouTube, TikTok, Instagram, Facebook, X, Reddit, and more. It's
built on [yt-dlp](https://github.com/yt-dlp/yt-dlp) with a calm, modern UI.

> Created and maintained by **M7MDSH**. © 2026. Licensed under **GPL-3.0**. **v2.6.0**

## What it looks like

| **Paste a link** | **Follow your downloads** | **Keep them in your library** | **Watch them** |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/deck.png" width="200" alt="Paste a link"> | <img src="docs/screenshots/downloads.png" width="200" alt="Follow your downloads"> | <img src="docs/screenshots/library.png" width="200" alt="Keep them in your library"> | <img src="docs/screenshots/player.png" width="200" alt="Watch them"> |

| **Browse any site, save its videos** | **Share a link, save it to a collection** | **Listen in the background** | **Make it yours** |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/browser.png" width="200" alt="Browse any site, save its videos"> | <img src="docs/screenshots/share.png" width="200" alt="Share a link, save it to a collection"> | <img src="docs/screenshots/audio.png" width="200" alt="Listen in the background"> | <img src="docs/screenshots/settings.png" width="200" alt="Make it yours"> |

<sub>The screenshots show Blender's open movies (CC BY, Blender Foundation and Blender Studio).</sub>

---

## Features

- **A new look** (v2.0) — a calmer, modern design: Geist type, graphite surfaces with one
  tangerine accent, pill buttons and a new icon, in light and dark.
- **Download videos** in any available quality (picks video + audio and merges them). The
  title and cover show up first while the qualities load, and every quality shows its size.
- **Only a part** — save just a stretch of a video (from 1:05 to 2:10, say) instead of all of it.
- **No login needed** for public posts — Instagram reels, posts and carousels (and any
  site yt-dlp can't handle) are read straight from the web page, like a browser would.
- **Audio-only** extraction (.m4a) at selectable bitrates. Songs are saved with their title,
  artist and cover picture, so music apps show them properly.
- **Audio language** (Settings, off by default) — videos with several voices (YouTube's
  other languages and automatic dubbing) let you pick which one to save, with the video or alone.
- **Subtitles** (Settings, off by default) — save a video's subtitles (the creator's own or
  the site's automatic ones) next to it; the player shows them, with a CC button to turn them off.
- **Images** — single photos and photo posts, TikTok photo posts with their sound included.
- **Whole posts** — share a carousel that mixes photos and videos and AnyDrop fetches
  every item, shows them in a grid (videos marked ▶) and downloads the ones you pick,
  or all of them in one tap.
- **This video or the whole page** — a link can fetch just its video, or everything on
  its page: the page's own video in every quality, the other clips it plays and the
  videos it links to (like the suggestions under a player), to pick from.
- **Paste many links at once** — a note or message with several links becomes a list:
  each link downloads as its own video, or as its sound only.
- **Playlists** — a YouTube playlist or mix lists all its videos (up to 200) with
  covers and lengths; pick some or download them all, as **video or audio only**
  (.m4a). Opening one video of a playlist offers the whole list in one tap.
- **Search YouTube** — type words instead of a link on the Deck and AnyDrop lists YouTube's
  top 20 results, picked like a playlist: some or all, as video or sound only.
- **Torrents** — open a magnet link or a .torrent file, pick the files you want and
  download them; AnyDrop shares pieces only while downloading and stops when it's done.
  Download only what you have the right to download.
- **Cover, length and quality for every video** — videos read off a page are checked
  for their real length and resolution and get a cover frame, so the real video stands
  out from ads and previews.
- **Download tracker** — follow each download's real progress, speed and time left,
  with PAUSE / RESUME / RETRY / OPEN (and PAUSE ALL / RESUME ALL). The list stays after
  the app is closed, and an interrupted download carries on where it stopped. A failed
  one has **COPY ERROR DETAILS** for bug reports. When the connection drops, a download waits
  and carries on by itself; the download notification has **Pause** and **Cancel** buttons;
  a download that won't fit on the phone says so before it starts.
- **Download settings** — **Wi-Fi only** (downloads wait for Wi-Fi, or use mobile data for
  one) and **how many downloads run at once** (the rest wait their turn).
- **Share to download** — share a link from any app into AnyDrop; a compact bottom
  sheet fetches the formats, you pick quality/images (a photo shows big before you save it)
  and hit **Download**, and it downloads in the background without leaving the app you were in. Pick a
  **collection** in the sheet (or make a new one there) and the file is added to it when it's done. Or turn on **Download
  shared links right away** and a shared video is saved in your Maximum quality, no questions.
- **Built-in browser** — browse any site and download the videos it plays. The start
  page is yours: add, edit, reorder or remove sites. Desktop mode is remembered per
  site and fits desktop pages to the screen; TikTok opens as its desktop site so its
  feed scrolls without the app. Tap the address bar to open a link you just copied or
  a page from your **history** (by day, removable, kept on the device only). A site's own
  full-screen button fills the screen with its video (a wide one turns the screen), and
  Back returns to the page where you left it.
- **Tabs and tab groups** — open as many pages as you like and switch between them from a
  grid that shows each page, as in Chrome or Brave, or by swiping the address bar sideways:
  the page slides away as the next tab comes in (swipe down to see them all). Hold a link to
  open it in a new tab or in a group; groups have a name and a colour and can be edited, ungrouped or closed at
  once. A tab in a group shows the group's bar under the address bar, with an X on each tab and
  one for the whole group; the bar goes up out of the way while you use the page (a small arrow
  brings it back). Swipe a tab or a group off the grid to close it. Closed something by
  mistake? **Undo** stays on screen for 5 seconds. Tabs and groups come back after the app is closed.
- **AnyDrop as your browser** — pick AnyDrop as the phone's default browser (or from
  "Open with") and web links open in a new AnyDrop tab. Sharing a link offers two AnyDrops:
  **AnyDrop** looks up the video and its qualities, **AnyDrop Browser** (the globe) opens
  the link in the browser.
- **Translate pages** — on a page in another language the browser offers to translate it
  into yours, or into a language you pick on the offer; **Show original** brings it back.
  Remembered per site, and also in the browser menu. The translation is done by Google
  Translate, so the page's text is sent to Google; a few sites don't allow it.
- **Ad blocker** — the browser blocks ads and pop-ups, YouTube's video ads included, without
  changing the page, so most "turn off your ad blocker" checks don't notice. It also stops
  **pop-under redirects**: a tap that suddenly sends the page to another site (not the link
  you tapped) is refused, and **Open** lets it through if you wanted it (or drag the message
  away). On by default; turn it off in Settings, or for one site from the browser menu.
- **Library** — browse all device videos & images, **search** (title, creator, site,
  file name — Arabic spelling variants included), filter (All / Videos / Images), sort
  by date or length, multi-select delete, and a per-item menu (Share / Add to collection /
  **Rename** / Delete / Info). Files other apps made ask for Android's permission first.
  **AnyDrop only** shows just what you downloaded with AnyDrop; each card shows the quality
  and size.
- **Edit video and Compress** — from a video's ⋮ menu in the Library: **Edit video** cuts it,
  turns it, crops it (square, 9:16, 16:9 or 4:5, from the middle) or turns its sound off, with
  a preview; **Compress** makes a copy under a size you pick (10, 16, 25, 50 or 100 MB; only
  sizes smaller than the video are offered). Both save a new copy and keep the original.
- **Save sound** — a video's ⋮ menu in the Library turns its sound into a song in Audio,
  with no new download.
- **WhatsApp statuses** — statuses you've watched in WhatsApp (or WhatsApp Business) show up
  under **Statuses** on the Deck and save to your Library with one tap. Pick WhatsApp's folder
  once; AnyDrop only reads it. Statuses belong to the people who posted them, so save and share
  them with their permission.
- **Favorites & collections** — tap ♡ on any photo or video (in the library or the
  player) to keep it in **Favorites**, and make your own collections (e.g. "Family"):
  select items, tap the folder button, and the collection shows only what you added.
  While watching a video, **⋮ → Add to collection** does the same without leaving the
  player. Rename or delete a collection with a long-press — the files themselves stay put.
  Removed a favorite by mistake? **Undo** stays on screen for 5 seconds.
- **Audio tab** — plays device audio in the background with a media notification, one
  song after another (also with the screen off), with shuffle, repeat, an **Up next**
  list and a **sleep timer** (15–60 minutes or the end of the song). **Search** songs,
  artists and albums, sort by date, name, artist or length, browse by **Artists** and
  **Albums**, and make your own **playlists**. The playing song shows a Pause button, a
  now-playing bar opens its player, and the player shows the song's cover. Next and previous
  follow the list you picked the song from. Tapping the music notification brings you back to
  the player. Rename or delete songs from their menu.
- **Built-in player** — videos play full screen; tap the video to show or hide the controls; a smooth seek bar
  with live frame preview while you drag, stacking double-tap seek, gestures (volume,
  brightness), playback speed, PiP shaped like the video, aspect-ratio toggle, resume
  where you left off, **share the video or the link it came from**, a ♡ favorite button,
  swipe left/right between items, a **Listen** button that keeps playing a video's sound
  with the screen off, and a zoomable image viewer.
- **Movie mode** — one tap on the 🎬 icon in the player: swiping left/right moves through
  the video instead of switching videos, previous/next disappear, and Back leaves the
  player. It stays on until you turn it off.
- **Default player** — AnyDrop appears in "Open with" for videos, photos and songs, and can
  be set as the phone's player for files from any app ("Always"); those files can be deleted
  from the player too (Android asks first when another app made them).
- **Update notifications** — AnyDrop checks this repo's releases (no account, no paid
  service) and tells you when a new version is out, then downloads and installs it in one tap.
  Said "later" or "skip"? **Settings → Updates** keeps an **Update** button until you
  install it, and a **Check for updates** button once you're on the latest version.
- **Download engine updates** — yt-dlp updates itself daily, and **Settings → Download engine**
  shows its version and looks for a newer one on demand. **Settings → Storage** shows how much
  space your downloads take.
- **English & Arabic**, with a **dark ↔ light** theme, both switchable from Settings.
- **Optional login (cookies)** — only for private content: sign in inside the app, and
  disconnect or remove a site's session any time.
- Works on newer phones with 16 KB memory pages, ffmpeg included.
- Downloads are saved to your device and exported to the public gallery (Movies /
  Pictures / Music → `AnyDrop/`) so other apps (WhatsApp, Google Photos) can see them.

## Requirements

- Android 8.0 (API 26) or newer.
- **arm64-v8a** device (virtually all modern phones). An `armeabi-v7a` build is also produced for older devices.

## Install

Grab the latest APK from the [Releases](../../releases) page and install the
**`app-arm64-v8a-release.apk`** on your phone (you may need to allow "install from
unknown sources").

> Not on the Play Store — general-purpose downloaders violate Play policy, so
> AnyDrop is distributed as a direct APK.

## Build from source

1. Install **Android Studio** (bundled JDK 17/21).
2. Clone this repo and open it in Android Studio.
3. Let Gradle sync, then **Build → Generate Signed Bundle / APK** (or run
   `./gradlew assembleRelease`).

> If building from the command line, ensure `JAVA_HOME` points at a 64-bit JDK 17+,
> e.g. Android Studio's bundled JBR:
> `C:\Program Files\Android\Android Studio\jbr`

## Notes & disclaimer

- **For personal use.** Respect the terms of service of the platforms you download
  from and the copyright of content creators. Don't redistribute copyrighted media.
- AnyDrop stores any login cookies **locally on your device only** — nothing is uploaded.
- Some sites that use TLS-fingerprint blocking (browser impersonation) are not
  supported, due to a limitation of the underlying Android yt-dlp library.

## License

GPL-3.0 — see [LICENSE](LICENSE). AnyDrop links yt-dlp (GPL-3.0) and bundles FFmpeg,
so the combined work is distributed under GPL-3.0. See [NOTICE.md](NOTICE.md) for
third-party attributions.
