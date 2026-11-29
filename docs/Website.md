# Website maintenance

The `gh-pages` branch serves the BTrace project website. `index.html` and all runtime assets are checked in, so GitHub Pages serves the branch root as static files. The `.nojekyll` marker disables Jekyll processing; hosting does not require Node.js, Ruby or a custom deployment workflow. Blog posts belong on the personal `jbachorik.github.io` site and are not included here.

## Edit and build

Use Node.js 18 or newer:

```bash
npm ci
npm run build
```

- `site/landing.html` contains the page markup, adapted from the supplied Landing v2 design. Its `sc-for`, `sc-if` and `{{ expression }}` syntax is compiled during the build; it is not shipped as an in-browser template engine.
- `site/landing.js` contains page content, example data and interactive control state.
- `site/release.json` names the release the page shows: `{ "version": "3.0.0-RC1", "isRc": true }`. Neither `site/landing.html` nor `site/landing.js` writes a release version down; the header badge, the status line, the install commands, the release link and the install button are derived from this file. The build fails if `version` is not `x.y.z` or `x.y.z-RCn`, or if `isRc` disagrees with it.
- `assets/design.css` and `assets/landing.css` contain the supplied design styles. `assets/site.css` contains responsive layout and accessibility adjustments.
- `assets/site.js` connects controls to the rendered page. The locally vendored `morphdom.js` preserves inputs and GIF playback during updates; its MIT license is beside it.
- `icon/` and `media/` contain the supplied icons and recordings. Demo images load on demand.

Rebuild after changing a source file or `site/release.json`. Commit the generated `index.html`, `assets/render.js`, `assets/landing-page.js` and `assets/hover.css` with the source changes. These assets require no React, Babel or script CDN to render the page. Fonts use Google Fonts with local system fallbacks.

## Analytics

The page reports to [GoatCounter](https://btrace.goatcounter.com/), the same account and setup as the organization site (`btraceio/btraceio.github.io`): the `<head>` template in `tools/build-site.mjs` loads `gc.zgo.at/count.js` with `data-goatcounter="https://btrace.goatcounter.com/count"`, which counts page views without cookies, and `assets/track.js` (hand-maintained, a copy of the organization site's) sends an event `click: <host><path>` for each click on a link that leaves the page. Both are optional at runtime: if `count.js` is blocked, nothing is reported and the page works unchanged.

## Preview

Serve the branch root with any static server:

```bash
python3 -m http.server 8000
```

Open `http://localhost:8000/`. This serves the same checked-in files that GitHub Pages publishes.

The landing page uses relative asset paths so it works under `/btrace/` and at a domain root. In GitHub Pages settings, publish from the `gh-pages` branch and the `/ (root)` folder. Rebuild and include the generated files whenever the page source changes.

## Verify changes

Rebuild and inspect desktop and phone layouts. Check the plugin and installation tabs, audience routes, tutorial filters, command presets, editable matcher, probe locations, duration slider, field toggles, clipboard controls, doctor examples and all seven demo images. The command output is simulated; the builder does not connect to a JVM.

Check that `@entry` disables duration and return values and that `@error` disables return values. Confirm there is no horizontal page overflow at narrow widths, keyboard focus is visible, reduced-motion preferences are honored, and installation/documentation content is available with JavaScript disabled. Clipboard feedback must report success only after the browser accepts the copy operation.

## Release version

The Release workflow on `develop` (`.github/workflows/release.yml`, job `update-site`) runs after every published release and candidate:

```bash
node tools/set-release.mjs <version>   # writes site/release.json; isRc follows from the version
npm ci
npm run build
```

It then commits `site/release.json` and the generated files to `gh-pages`. `set-release.mjs` leaves the file alone when it already names that release or a newer one (`3.0.0-RC1` < `3.0.0-RC2` < `3.0.0` < `3.0.1-RC1`), so a patch release of an older line does not move the site backwards; `--force` overrides that. Run the same commands to set the version by hand.

What the release changes on the page: the version in the header, the status line (`release candidate` or `released`), the install commands, the release link and the install button. With `isRc` true the page also says that the version is a candidate, that SDKMAN! still installs 2.2.6, that the Gradle plugins arrive with the final release, and that the agent plugin is pre-release; the SDKMAN! tab is labelled `Stable 2.2.6 (SDKMAN!)`. With `isRc` false those sentences are replaced by one naming the current release, and the tab is labelled `SDKMAN!`. The candidate sentences are written for 3.0 (`sc-if value="{{ release.isRc }}"` in `site/landing.html`): edit them before the first candidate of a later release. The page title, the meta description and all other prose are not derived from the release.
