# Grimoire

Android reader for manga and webtoons (and, later, regular books), built on *sources* the way
[Mihon](https://mihon.app) is: each source is a website the app knows how to read, added and
configured in the app. First source: **Poseidon Scans** (French scanlation site).

Part of the personal suite (Synchrotron · Griffonote · Ecoutify · Météorite · Cerbère): same look,
same self-update, same Proton Drive sync through Synchrotron.

## Features

- **Three shelves kept apart**: Mangas, Webtoons (manhwas and manhuas) and Livres (EPUB), picked
  at the top of Bibliothèque and Explorer. A bottom bar goes to Bibliothèque, Explorer and Paramètres.
- **Bibliothèque**: the series of the shelf, filtered En cours / Non lus / Toutes / Terminées, with
  unread counts and a reading bar. Offline, only what is downloaded can be opened; the rest is greyed out.
- **Explorer** (search and discovery in one screen): a title field, order pills (Populaires,
  ranked; Nouveaux chapitres; Ajouts récents; A → Z; Plus longs) and a Filtres panel: several
  genres, number of chapters and, for webtoons, the origin (manhwa, manhua). Filters in force stay
  shown, each with ✕. Cards carry a + to add the series to the library. Poseidon's whole catalogue
  (about 800 series) is loaded once and kept on the phone for 12 hours, so filters apply at once.
  Under Livres: open an EPUB, or look the typed title up on the book websites set up in Sources.
- **Sources › Ajouter**: a manga/webtoon source, or a book website: type its address and
  Détecter finds its search (OpenSearch), or paste the results page of a search for "grimoire".
  Web pages (login, book sites) use the device's own browser identity, so anti-robot checks pass.
- **Historique** (in Paramètres): last chapters read, by day.
- **Lecteur**: vertical scroll (webtoons) or pages (manga, optional right-to-left), zoom, keeps the
  page, marks a chapter read when its last page is reached. In Défilement, **Paramètres › Taille des pages**:
  Auto (manga pages, up to 2.5 times as tall as wide, fit the screen; long webtoon strips take the
  width), Largeur de l'écran, or Écran entier. The setting is for mangas; webtoons start in Auto.
  Tapping the page shows the menu, where the size can be changed for the series being read
  (remembered on the device). Text sources get a text reader.
- Manual marking: one chapter, a selection, everything up to a chapter, or the whole series.
- Offline downloads (Wi-Fi only by default), stored in the app's private storage: never synced.
- **Books (EPUB)**: open an EPUB from a file manager, a browser download or a shared link, or
  with « + ». The file goes to `Documents/Grimoire/books`, named after the book ("Titre -
  Auteur.epub"), and is synced with the library; a file opened from elsewhere can be moved there
  (the original is deleted) or copied. A downloaded book also keeps its link and page. The book is
  identified by its ISBN; title, authors, summary, language and cover come from the BnF catalogue
  and Open Library rather than from the file. When they do not find it (or find another book),
  the ISBN can be typed on the book's page at any time, and every device then uses it. Reader in
  pages or scroll, light / dark / paper colours, table of contents, text size; position and "read"
  are synced.
- **In-app browser** (web searches, download pages, logins): windows a site opens (a login with
  Google, a "connect" popup) open above the page and close when the site is done.

## Liseuse (Boox Color, e-ink)

On an Onyx Boox (detected automatically) or with **Paramètres › Liseuse › Mode liseuse**:

- Contrasted light theme (black ink on white, dark saturated accent, no pale tints), always light;
  no ripples, fades or crossfades, and no spinning wheels: "Chargement…" instead.
- Pages turn at once: in Pages mode a swipe or a tap on a side jumps to the page (the pager does not
  slide); in Défilement a tap on the top or bottom third moves on: webtoon pages by page (the next
  page's top at the top of the screen, a taller page by whole screens, nothing of the previous
  screen left), text and books by a screen.
  The middle of the screen still opens the menu.
- Physical buttons: page up / down keys and arrows always turn pages in the readers; the volume
  keys too, unless turned off in Paramètres. At the end card, "next" opens the next chapter.
- Full refresh against ghosting: the screen flashes black for an instant every N page turns
  (6 by default, 0 never).
- Images more saturated and contrasted for a colour (Kaleido) screen, optional.
- Book reader: "Auto" colours are pure black on white on e-ink; the menu button is opaque.

Tip: in the Boox's own app optimisation for Grimoire, a "Normal" or "Balanced" refresh mode
suits reading; "Fast" (A2) is better for scrolling the library.

## Data

`Documents/Grimoire/` — add this folder in Synchrotron to sync it with Proton Drive:

| File | Content |
|---|---|
| `sources.json` | configured sources (type, name, address, options) |
| `library.json` | series in the library |
| `progress.json` | per series or book: chapters read, last position, reader mode |
| `books/` | the EPUB files, one per book, named after it |
| `.syncignore` | created by the app; keeps temporary files out of the sync |

Every write is atomic; an unreadable file is reported and never overwritten. While Synchrotron
syncs (on each opening), changes wait in memory and are applied on top of what it brought.

Private (never synced): series cache, downloaded chapters, online descriptions of books and
their extracted covers, image cache, site cookies.

## Sources

Built in (`source/Catalog`); adding a new *kind* of source means an app update, but any number
of configured instances can exist (another address if the site moves, options, login).
Poseidon Scans needs no account; premium chapters need a premium login, done in a WebView from
the source's settings. Protocol details: [docs/SPECS.md](docs/SPECS.md).

## Windows app

`windows/`: the same app for the computer (Python, PySide6 with Qt WebEngine, one `Grimoire.exe`),
with the same features and the same files. Pick the Grimoire folder that the Proton Drive client
syncs (`Documents/Grimoire` on the phone): library, progress, sources and web searches are shared;
the file is re-read whenever Proton brings another device's version, and EPUBs are in its `books`
folder. Downloads and caches stay in `%LOCALAPPDATA%\Grimoire`. EPUBs open with "Ouvrir avec", by
drag and drop or with « + » (moved or copied into the folder); a second launch hands its file to the
open window. Self-update from the same `latest`
release (the `.exe` asset). Tests: `cd windows && python -m pytest tests -q`.

## Build & release

CI only (`.github/workflows/build-apk.yml`): tests, signed APK, Windows exe, rolling `latest`
release carrying both. Signing
key and secrets: [docs/RELEASE.md](docs/RELEASE.md). Install:
<https://github.com/Miitos/Grimoire/releases/download/latest/grimoire.apk> (Android),
<https://github.com/Miitos/Grimoire/releases/download/latest/Grimoire.exe> (Windows)
