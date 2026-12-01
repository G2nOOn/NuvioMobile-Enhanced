# Nuvio Enhanced (IMDb build)

A personal iOS fork of [luqmanfadlli/NuvioMobile-Enhanced](https://github.com/luqmanfadlli/NuvioMobile-Enhanced), itself an unofficial fork of [NuvioMedia/NuvioMobile](https://github.com/NuvioMedia/NuvioMobile).

Everything not listed below is the same as the original fork. For its features, Android builds and support, go there.

> Not affiliated with the Nuvio team or Luqman. Please don't report issues from this build to them.

---

## What's different

### ⭐ Ratings
- **Real IMDb episode ratings**, from IMDb's free daily data. No API key or account needed.
- **IMDb only.** No TMDB badge, and unrated episodes show nothing instead of a TMDB score.
- **Wide IMDb logo** (2:1), like the official app.
- **No OMDb setting.** Ratings just work.

### ⚡ Speed
- **Titles open faster.** No waiting for TMDB on titles you've opened before, and the details start loading as soon as you tap.
- **No black loading screen.** While a title loads, its backdrop is already in place, in the page's own colours, so nothing jumps when the page appears.
- **Ready before you tap.** On Wi-Fi, the titles on screen and the Home rows below are prepared ahead.
- **Smoothness mode.** A lighter glass look for smoother scrolling. It turns on by itself in Low Power Mode, with Reduce Transparency, or when the phone gets warm.
- **Press squish** on posters and cards, and pictures fade in twice as fast.

### 📶 Data and size
- **On mobile data, only essentials.** Only what you open is loaded; the "prepare ahead" extras wait for Wi-Fi.
- **Smaller download:** 69 MB instead of 83 MB. A 16 MB subtitle font iOS already has is left out.

### 🎬 Streams
- **English-only first.** When quality is about the same, English-only files beat dual-language ones (like EN/IT).

### ⚙️ Settings
Settings > Layout > Performance:

| Switch | What it does |
| --- | --- |
| Smoothness mode | Lighter glass for smoother scrolling |
| Turn on automatically | Low Power Mode, Reduce Transparency or a warm phone |
| On mobile data, only essentials | Skip loading ahead when not on Wi-Fi |

---

## Shared with the original fork

These started here and are now part of Luqman's app:

- **Sort, Filters and "Play best for this device"** on the Streams page, with picks sized for your screen
- **No blurred strip** at the top of pages
- **Just the floating pill** for the tab bar, without the blurred band behind it

---

## Screenshots

<table>
  <tr>
    <th>Ratings before</th>
    <th>Ratings after</th>
  </tr>
  <tr>
    <td><img src="docs/fork-screenshots/tmdb-episode-ratings-before.jpg" width="260" alt="Before: IMDb and TMDB ratings"></td>
    <td><img src="docs/fork-screenshots/imdb-episode-ratings.jpg" width="260" alt="After: IMDb rating only, wide logo"></td>
  </tr>
  <tr>
    <th>Top of the page before</th>
    <th>Top of the page after</th>
  </tr>
  <tr>
    <td><img src="docs/fork-screenshots/top-blur-before.jpg" width="260" alt="Before: blurred strip across the top"></td>
    <td><img src="docs/fork-screenshots/top-blur-after.jpg" width="260" alt="After: artwork sharp up to the top"></td>
  </tr>
  <tr>
    <th>Streams</th>
    <th>Filters</th>
  </tr>
  <tr>
    <td><img src="docs/fork-screenshots/streams-list.jpg" width="260" alt="Streams list with Play best for this device"></td>
    <td><img src="docs/fork-screenshots/streams-filters.jpg" width="260" alt="Filters"></td>
  </tr>
</table>

---

## Install

Add this source in Feather, AltStore or SideStore:

```
https://raw.githubusercontent.com/lalith14/NuvioMobile-Enhanced/feather-source/source.json
```

Install **Nuvio Enhanced (IMDb)**. *Nuvio TEST* in the same source is only for trying fixes; you don't need it.

Or download the IPA from [Releases](https://github.com/lalith14/NuvioMobile-Enhanced/releases/latest). It's unsigned: sign it with the same certificate as your installed Nuvio and install over it to keep your data.
