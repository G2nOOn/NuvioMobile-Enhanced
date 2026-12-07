# Nuvio Enhanced (IMDb build)

My iPhone build of [Luqman's Nuvio Enhanced](https://github.com/luqmanfadlli/NuvioMobile-Enhanced), which is a fork of [NuvioMedia/NuvioMobile](https://github.com/NuvioMedia/NuvioMobile). It follows his releases and adds a few things on top.

This build isn't affiliated with the Nuvio team or Luqman, so please don't report its issues to them. For Android and support, use [the original fork](https://github.com/luqmanfadlli/NuvioMobile-Enhanced).

## Install

1. Open Feather, AltStore or SideStore.
2. Add this source:

   ```
   https://raw.githubusercontent.com/lalith14/NuvioMobile-Enhanced/feather-source/source.json
   ```

3. Install **Nuvio Enhanced (IMDb)**.

To update, install it again over the old one. Your settings and history stay.

The source also has **Nuvio TEST**. It's only for trying fixes and installs next to the normal app.

Prefer the IPA? Get it from [Releases](https://github.com/lalith14/NuvioMobile-Enhanced/releases/latest). It's unsigned, so sign it with the same certificate as your current Nuvio and install over it. Each release lists what changed.

## What's different

### Home made for you

- Rows picked from what you watch: **Because you watched**, **Picked for you**, and genre rows in the order you like them.
- **New episodes** of shows you're watching, at the top.
- **Top 10 movies today** and **Top 10 series today**, with a red TOP ribbon.
- Your **streaming services** as app icons. Tap one for its own page: trending, originals, new, top rated, hidden gems and more.
- Long-press any poster and pick **Not interested** to hide it.
- Rows come from TMDB and refresh once a day, the first time you open the app.

### Discover

In the Search tab, before you type:

- Browse all of TMDB in an endless poster grid.
- Sort by popular, top rated, newest, most voted, box office, hidden gems and more.
- Filters for type, genre, release year, rating, original language, country of origin and themes, and hide what you've watched.
- Results change as you tap, with a tag for each filter so you can remove it in one tap.

### Seek bar previews

- Drag the bar and a picture of that moment shows above your finger, like Netflix.
- Slide your finger up while dragging to open a filmstrip of the scenes around it (5 pictures sideways, 3 upright).
- While you drag, the play buttons and the title fade away so the picture is clear.
- On Wi-Fi the pictures are made in the background while you watch: the whole bar is covered in seconds, with close-ups around where you watch or drag.
- Pictures come straight from TorBox (not through Torrentio or Comet every time) and are made on the phone's video chip, so they're quick and light on the battery.
- Fewer are made at once for 4K and HDR, it slows down when the phone is warm, and it pauses in Low Power Mode or below 20% battery.
- Pictures are kept on the phone as long as the app remembers the link, so going back to something is instant.

### Ratings

- Episode ratings come from IMDb, with no key or account needed.
- If IMDb hasn't rated an episode yet, nothing is shown.
- The IMDb logo shows at its real size.

### Faster and smoother

- Titles you've opened before open straight away.
- The poster you tap flies into the title page and back.
- The title page shows the poster full size and sharp, fading into the page's own colour.
- On Wi-Fi, what's on screen is prepared before you tap it.
- **Smoothness mode** swaps the glass blur for a lighter look.
- The app is 69 MB instead of 83 MB (it leaves out a font iOS already has).

### Data

- Full quality everywhere by default. Turn on **Save data on mobile data** to load lighter pictures only while on mobile data.
- Seek-bar pictures stay off on mobile data unless you turn them on.
- Home Wi-Fi always counts as Wi-Fi, even when iOS calls it "expensive". Low Data Mode still counts as mobile data.

### Streams

- When quality is about the same, English-only files are picked over dual-language ones like EN/IT.

## Settings

Everything this build adds is in one place: **Settings > Enhanced**.

- **For You Home:** turn it on or off, plus pages for **Rows** (on or off, and their order), **Your taste** (shows that shape your picks, and Not interested) and **Streaming services** (country, which services show, and their order).
- **Speed and data:** Smoothness mode, Save data on mobile data, Seek-bar previews on mobile data, Detailed seek-bar logs, and Clear seek-bar pictures.

**Debug Logs** keeps the last 10,000 lines and **Copy** copies all of them.

## Now in the original fork

These started here, and Luqman has since added them to his app:

- Sort, Filters and "Play best for this device" on the Streams page
- No blurred strip at the top of pages
- Only the floating pill for the tab bar, without the band behind it

## Credits

- [Luqman's Nuvio Enhanced](https://github.com/luqmanfadlli/NuvioMobile-Enhanced) and [Nuvio](https://github.com/NuvioMedia/NuvioMobile), which this is built on.
- Discover and its filters are based on [VyseTV](https://vysetv.cc/) (GPL-3.0).
- Titles, ratings and pictures from [TMDB](https://www.themoviedb.org) and [IMDb](https://www.imdb.com).
