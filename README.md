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

Prefer the IPA? Get it from [Releases](https://github.com/lalith14/NuvioMobile-Enhanced/releases/latest). It's unsigned, so sign it with the same certificate as your current Nuvio and install over it.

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
- Sort by popular, top rated, newest, box office, hidden gems and more.
- Filters for genre, year, rating, language, runtime, country, themes, studios, cast and crew, age rating, series status and more.
- Results change as you tap, with a tag for each filter so you can remove it in one tap.
- Switch to **Your addons** for Nuvio's normal Discover.

### Ratings

- Episode ratings come from IMDb, with no key or account needed.
- If IMDb hasn't rated an episode yet, nothing is shown.
- The IMDb logo shows at its real size.

### Faster and smoother

- Titles you've opened before open straight away.
- Posters glide into the title page and back.
- Title pages show the poster on a soft blurred background while they load.
- On Wi-Fi, what's on screen is prepared before you tap it.
- **Smoothness mode** swaps the glass blur for a lighter look.
- The app is 69 MB instead of 83 MB (it leaves out a font iOS already has).

### Data

- On mobile data, the app only loads what you open, if you turn that on.

### Streams

- When quality is about the same, English-only files are picked over dual-language ones like EN/IT.

## Settings

Everything this build adds is in one place: **Settings > Enhanced**.

- **Speed:** Smoothness mode, and loading only essentials on mobile data.
- **Home:** turn the For You Home on or off, and pick language rows.
- **Rows:** turn rows on or off and change their order, or let your taste order them.
- **Shows that shape your picks** and **Not interested:** undo either one.
- **Streaming services:** country (Global, USA or India), and which services show, in what order.

## Now in the original fork

These started here, and Luqman has since added them to his app:

- Sort, Filters and "Play best for this device" on the Streams page
- No blurred strip at the top of pages
- Only the floating pill for the tab bar, without the band behind it

## Screenshots

<table>
  <tr>
    <td align="center">Home</td>
    <td align="center">Top 10 movies and series</td>
  </tr>
  <tr>
    <td><img src="docs/fork-screenshots/home-hero.jpg" width="260" alt="Home with the big picture at the top and Continue Watching"></td>
    <td><img src="docs/fork-screenshots/home-top10.jpg" width="260" alt="Top 10 rows with red TOP ribbons"></td>
  </tr>
  <tr>
    <td align="center">Picked from what you watch</td>
    <td align="center">Your streaming services</td>
  </tr>
  <tr>
    <td><img src="docs/fork-screenshots/home-for-you.jpg" width="260" alt="Because you watched and Picked for you rows"></td>
    <td><img src="docs/fork-screenshots/home-services.jpg" width="260" alt="Streaming services row with app icons"></td>
  </tr>
  <tr>
    <td align="center">A service's own page</td>
    <td align="center">Poster glide</td>
  </tr>
  <tr>
    <td><img src="docs/fork-screenshots/service-page.jpg" width="260" alt="Netflix page with trending and originals"></td>
    <td><img src="docs/fork-screenshots/poster-glide.gif" width="260" alt="A poster gliding into its page and back"></td>
  </tr>
  <tr>
    <td align="center">Title page while it loads</td>
    <td align="center">Title page</td>
  </tr>
  <tr>
    <td><img src="docs/fork-screenshots/details-loading.jpg" width="260" alt="Poster on a blurred background while the page loads"></td>
    <td><img src="docs/fork-screenshots/details-page.jpg" width="260" alt="Title page with the poster on a blurred background"></td>
  </tr>
  <tr>
    <td align="center">Settings &gt; Enhanced</td>
    <td align="center">Episode ratings from IMDb</td>
  </tr>
  <tr>
    <td><img src="docs/fork-screenshots/settings-enhanced.jpg" width="260" alt="Settings with the Enhanced row at the top"></td>
    <td><img src="docs/fork-screenshots/imdb-episode-ratings.jpg" width="260" alt="Episode ratings with IMDb only"></td>
  </tr>
</table>

## Credits

- [Luqman's Nuvio Enhanced](https://github.com/luqmanfadlli/NuvioMobile-Enhanced) and [Nuvio](https://github.com/NuvioMedia/NuvioMobile), which this is built on.
- Discover and its filters are based on [VyseTV](https://vysetv.cc/) (GPL-3.0).
- Titles, ratings and pictures from [TMDB](https://www.themoviedb.org) and [IMDb](https://www.imdb.com).
