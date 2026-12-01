# Nuvio Enhanced (IMDb build)

My iOS build of [Luqman's Nuvio Enhanced](https://github.com/luqmanfadlli/NuvioMobile-Enhanced), which is itself a fork of [NuvioMedia/NuvioMobile](https://github.com/NuvioMedia/NuvioMobile). It follows his releases and adds a few things on top.

For Android, support and everything else, use [the original fork](https://github.com/luqmanfadlli/NuvioMobile-Enhanced). This build isn't affiliated with the Nuvio team or Luqman, so please don't report its issues to them.

## What's different

### Ratings

- Episode ratings come from IMDb's own daily data. No API key or account needed.
- Episodes show the IMDb rating only. If IMDb hasn't rated an episode yet, nothing is shown instead of a TMDB score.
- The IMDb logo is drawn at its real width, like the official app.
- The OMDb key setting is gone, since it isn't needed.

### Speed

- Titles open without waiting for TMDB once you've opened them before, and their details start loading the moment you tap.
- While a title loads you see its backdrop where the page puts it, in the page's colours, so nothing jumps when it appears.
- On Wi-Fi, the titles on screen and the Home rows below are prepared before you get to them.
- Smoothness mode swaps the live glass blur for a lighter look. It turns itself on in Low Power Mode, with Reduce Transparency, or when the phone gets warm.
- Posters squish slightly when pressed, and pictures fade in faster.

### Data and size

- On mobile data the app only loads what you open. Preparing ahead waits for Wi-Fi.
- The download is 69 MB instead of 83 MB. It leaves out a 16 MB subtitle font that iOS already has.

### Streams

- When the quality is about the same, English-only files are picked over dual-language ones like EN/IT.

### Settings

Under Settings > Layout > Performance:

- **Smoothness mode**: the lighter look, for smoother scrolling.
- **Turn on automatically**: in Low Power Mode, with Reduce Transparency, or when warm.
- **On mobile data, only essentials**: no preparing ahead off Wi-Fi.

## Now in the original fork

These started here and Luqman has since added them to his app:

- Sort, Filters and "Play best for this device" on the Streams page
- No blurred strip at the top of pages
- Only the floating pill for the tab bar, without the band behind it

## Screenshots

<table>
  <tr>
    <td align="center">Ratings, before</td>
    <td align="center">Ratings, after</td>
  </tr>
  <tr>
    <td><img src="docs/fork-screenshots/tmdb-episode-ratings-before.jpg" width="260" alt="Episode ratings with IMDb and TMDB"></td>
    <td><img src="docs/fork-screenshots/imdb-episode-ratings.jpg" width="260" alt="Episode ratings with IMDb only"></td>
  </tr>
  <tr>
    <td align="center">Top of the page, before</td>
    <td align="center">Top of the page, after</td>
  </tr>
  <tr>
    <td><img src="docs/fork-screenshots/top-blur-before.jpg" width="260" alt="Blurred strip across the top"></td>
    <td><img src="docs/fork-screenshots/top-blur-after.jpg" width="260" alt="Artwork sharp up to the top"></td>
  </tr>
  <tr>
    <td align="center">Streams</td>
    <td align="center">Filters</td>
  </tr>
  <tr>
    <td><img src="docs/fork-screenshots/streams-list.jpg" width="260" alt="Streams list"></td>
    <td><img src="docs/fork-screenshots/streams-filters.jpg" width="260" alt="Stream filters"></td>
  </tr>
</table>

## Install

Add this source to Feather, AltStore or SideStore and install **Nuvio Enhanced (IMDb)**:

```
https://raw.githubusercontent.com/lalith14/NuvioMobile-Enhanced/feather-source/source.json
```

The source also lists Nuvio TEST, which is only for trying fixes.

You can also grab the IPA from [Releases](https://github.com/lalith14/NuvioMobile-Enhanced/releases/latest). It's unsigned, so sign it with the same certificate as your current Nuvio and install over it to keep your data.
