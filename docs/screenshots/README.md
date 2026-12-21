# Screenshots

Images referenced from the README and documentation. All screenshots in this directory are generated from the project's own landing page; no private feed, Direct messages, or account content is published.

| File | Provenance | Refresh |
| --- | --- | --- |
| `landing-en.png` | Full-page 1440px capture of `site/index.html?lang=en` served locally | Serve `python3 -m http.server -d site 8899`, scroll through the page so all reveals are visible, then capture the full page with headless Chromium |
| `landing-ru.png` | Full-page 1440px capture of `site/index.html?lang=ru` | Same capture with `?lang=ru` |

The README references both screenshots from the Screenshots section. If the landing page layout changes, recapture this image and run the site tests so broken links and missing assets are caught.
