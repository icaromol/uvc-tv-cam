# uvc-tv-cam landing page

Static landing page for the project. Plain HTML, CSS and a little JavaScript:
no framework, no build step, no dependencies.

## Files

| File | What |
|---|---|
| `index.html` | The page |
| `styles.css` | Styles, light and dark theme |
| `assets/banner.svg` | Banner used in the hero |
| `assets/brand/` | Official UVC TV Cam logos (PNG) |
| `assets/tv-screen.svg` | The three states of the TV screen |
| `og.png` | Social preview image (1200x630) |
| `favicon.svg` | Icon |
| `vercel.json` | Vercel settings: clean URLs and cache headers |
| `robots.txt` | Allow all crawlers |

## Preview locally

Any static file server works:

```
python3 -m http.server 8000 --directory site
```

Then open <http://localhost:8000>. Check the light and dark theme and the
narrow (mobile) width.

## Publish on Vercel (free plan)

No build step and no environment variables. Use either method:

**Drag and drop:** open <https://vercel.com/new>, choose the "Deploy" tab for a
local folder, and drag the `site` folder. The project name sets the free
`*.vercel.app` address.

**CLI:** from the repository root:

```
npx vercel --cwd site
```

The first run asks you to log in and to link a project. Accept the defaults:
framework "Other", no build command, output directory `site` (the CLI detects
the current folder). Later runs use `npx vercel --prod --cwd site`.

## Live site

Published at <https://uvc-tv-cam.vercel.app> (Vercel Hobby plan, project
`uvc-tv-cam`). `og:url`, `og:image` and `twitter:image` already point to that
address, so social previews work without changes.

## Rules

- No analytics, cookies or third-party scripts.
- No private data: use `<tv-ip>` for addresses.
- No AI attribution in the page, comments or commit messages.
