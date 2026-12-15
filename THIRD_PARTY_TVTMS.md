# TVTMS verse map, as bundled with ChurchPresenter

Bibles do not all number their verses alike. A Synodal-numbered Bible prints Acts 19:40 for the words
an English Bible numbers 19:40-41, and 2 Corinthians 13:13 for the English 13:14. To show the same
words side by side, ChurchPresenter ships a verse map built from **TVTMS** (Translators
Versification Traditions with Methodology for Standardisation).

The data is by **Tyndale House, Cambridge and STEPBible.org**, and is used under the
[Creative Commons Attribution 4.0 International](https://creativecommons.org/licenses/by/4.0/)
licence (CC BY 4.0), which is compatible with ChurchPresenter's own GNU GPL v3.

Source: [STEPBible.github.io/STEPBible-Data](https://STEPBible.github.io/STEPBible-Data), the
`Versification` folder.

## What is included

- `bible/src/main/resources/versification/tvtms-kjv.txt`, written by
  [`bible/tools/build_versification_map.py`](bible/tools/build_versification_map.py) from STEPBible-Data at
  commit `5de0a47f35f0fc13dfe1430d104e5db8a4285f9c` (the script checks the file's SHA-256).

## Changes made

The data is **cut and converted**: only the 66 books a `.spb` Bible holds and only rows about whole
verses are kept; each verse is written in KJV numbering (which `.spb` verse codes follow) instead of
TVTMS's Standard numbering; verses that map to themselves are left out; and everything is stored in
ChurchPresenter's own one-line-per-rule format, described in the script.
