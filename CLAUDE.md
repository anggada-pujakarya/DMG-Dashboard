# DMG Dashboard: rules for anyone (or any AI) changing this repo

- **Purpose.** Monthly social media performance of Dedy Irvan (Paman Dedy) and Anya (MalaikaGallery) on YouTube, Instagram and TikTok.
  `backend/Code.gs` (Apps Script engine) reads Google Sheets and serves JSON to the Android app (`app/`) and the client website (`web/`).
- **$0 to run.** Sheets, Apps Script, Gemini free tier, GitHub Actions, Releases and Pages only.
  Don't add anything that needs a card, a paid tier or a new account.
- **Checks.** Run these before pushing (CI runs the engine tests and `assembleRelease`; there are no Android unit tests):
  - `node backend/test/engine.test.js`
  - `node backend/test/engine.e2e.test.js`
  - `node --check web/app.js`
  - `./gradlew assembleDebug` (JDK 17)
- **App and website match.** A change to one goes in the other. Status rules live only in `Code.gs`, gadget rules only in `web/gadgets.json`.
  The website is plain HTML/CSS/JS with no build step; pass Sheet text through `esc()`.
- **Fold8.** Check folded (bottom bar, one column) and unfolded (navigation rail, two panes). Use `TwoPane` so nothing sits on the crease.
  Show all text in full, never cut or shortened (`FitText`, `TextLink`, `Modifier.tapArea`). Keep screens uncluttered.
- **ID/EN.** Every user-facing string has both, Indonesian first: `tr("Ringkasan", "Summary")` in Kotlin and JS.
  Indonesian is the default. Format numbers and dates with `Fmt`.
- **Releases.** Each part ships separately:
  - Website: merging `web/` changes to `main` publishes it.
  - App: Actions → **Release APK** → a version higher than the last. Phones update from GitHub Releases. Show previews of new screens to the owner first.
  - Engine: bump `ENGINE_VERSION`; the owner pastes `Code.gs` into Apps Script and deploys a **new version** of the existing deployment.
    Merging doesn't update it, so the app and website must still work with the older engine.

## Never change

- `signing/release.jks.enc`, `SIGNING_PASSPHRASE`, the `applicationId` or `GITHUB_REPO`: installed apps would stop updating.
- Numbers come from code, never AI. Gemini only writes text and matches ideas.
- Organic and Paid Boost stay separate; Paid Boost never enters Top/Bottom 3.
- Client decisions go in their own columns, never the team's **Status** column. Don't edit the Sheets to fit the code.
- The limit of 2 manual refreshes a day, shared by everyone.
- This repo is public: no access codes, API keys, folder IDs or engine URL. They live in Script Properties, GitHub secrets and variables.
