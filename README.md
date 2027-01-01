# DMG Dashboard

Android app for monitoring, analysing and summarising the monthly social media performance of
**Dedy Irvan (Paman Dedy)** and **Anya (MalaikaGallery)** on YouTube, Instagram and TikTok.
Built for sideloading on the Samsung Galaxy Z Fold8 (Wide). The layout adapts to the folded cover screen and the unfolded inner screen.

Aplikasi Android untuk memantau, menganalisis, dan merangkum performa media sosial bulanan
**Dedy Irvan (Paman Dedy)** dan **Anya (MalaikaGallery)** di YouTube, Instagram, dan TikTok.

---

## How it works / Cara kerja

```
Google Drive (Campaign Tracker YYYYMM, Content Ideas)
        │  read by
        ▼
Apps Script engine  (backend/Code.gs, runs in the PUJAKARYA Google account)
  • every Friday 17:00 WIB + max 2 manual refreshes/day (shared by all phones)
  • numbers computed in code; Gemini writes the text (ID + EN) and matches ideas
  • serves JSON, protected by an access code
        │
        ▼
Android app (this repo)  →  caches the latest data, works offline, self-updates from GitHub Releases
```

- **Numbers are never written by AI.** Counts, totals, averages and Top/Bottom 3 are calculated by the engine from the sheets.
  Gemini only writes the key summary, the "what it is / why / tip" notes, and the matching of ideas to published posts.
- **Stories** are counted but have no metrics. They show "-" and have no link.
- **Blank, "-" or N/A metrics** stay "-". They are never counted as 0. Posts whose metrics the team hasn't filled in yet are marked *pending*.
- **Top 3 / Bottom 3 per platform — Organic posts only.** "Works" = ER within −0.75 points of (or above) the platform's organic average, ranked by high views + engagement.
  "Kurang works" = ER within +0.75 points of (or below) the average, ranked by low views + engagement. Paid Boost posts are never featured.
  YouTube has no share/save data, so it's only compared with YouTube.
- **Content Ideas** come straight from the sheets (no AI, syncs in seconds). In each idea tab's **Status** column write
  `Published` / `Adapted` / `Rejected` (or `Dipublikasi` / `Disesuaikan` / `Ditolak`). Blank or anything else = Pending.
  Also read as Published: `Disetujui` and `Sudah Tayang` in Dedy's sheets, and `Completed / Validated` in Anya's sheets.
  Paste the post link(s) in **Hasil Pertimbangan / Link Tayang** (or **Strategic Rationale** in Anya's sheets): they become "View post" buttons, and the published month is looked up in the trackers.
  Links in any other column (**Reference Link**, angle, production notes...) show as **References** on the idea card, whatever its status. They must be pasted as full `https://` links; a picture placed inside a cell can't be read.
- **Changing idea status from the app**: on the Ideas tab pick a status (and optionally paste the post link) on any number of ideas, then tap **Save to sheets**. The engine writes it into every sheet that lists that idea, in that sheet's language (Disesuaikan/Ditolak/Diusulkan or Adapted/Rejected/Pending; published ideas get `Sudah Tayang` in Dedy's sheets and `Completed / Validated` in Anya's), creating the Status column if missing. The Google account that owns the Apps Script needs **edit** access to the Content Ideas files.
- **Idea status sync with the Campaign Tracker** (engine 1.8.0): at every update, an open idea whose own post link is in a tracker is marked published in its sheet.
  For open ideas without a link, Gemini looks for posts about the same subject. These likely matches wait in the Android app (count on the Ideas tab, reminder on Home):
  confirm, reject or choose another post, then **Save to sheets** writes the status and the links. Nothing is written before that, and a rejected match is not suggested again.
  Matches are not part of the data the client website loads. They are kept in the existing `ideas_locs.json`, so no new file is created. The first update after installing 1.8.0 compares every open idea and takes longer.
  To undo a published mark, set the idea back to Pending in the app; in the sheet, also remove the post link.
- **Anya's Progress Timeline** (engine 1.9.0): at every update the engine also fills in the sheet `Progress Timeline - Anya MalaikaGallery` (found by name; override with the script property `TIMELINE_SHEET_ID`).
  A row gets `Status Produksi` = Published and `Link Live Post` when the idea with the same title is published in Content Ideas, or after someone answers **Ya** next to a suggested post
  (columns **Saran Tayang** / **Cocok?**, added after the last column; **Tidak** drops the suggestion). Titles that are open ideas in Content Ideas are confirmed in the app instead.
  **Tanggal Tayang** and **Cek Jadwal** compare the real publish date with the plan. Rows already Published keep their status and link. Nothing from this sheet goes to the app or the website.
- **Organic vs Paid Boost**: posts with `METRIC STATUS` = `PAID BOOST` are counted separately everywhere (views, engagement, ER), next to the holistic total.
- **ER** = total engagement ÷ total views, the same formula as the trackers' Executive Recap. The average ER per post is only the yardstick for the top and underperforming posts.
- The **Ideation Pool** is skipped on purpose, because it duplicates the Campaign Trackers.

### Sheet conventions the engine relies on
- The engine looks for the Drive folders **`Campaign Tracker - DMG Dashboard`** and **`Content Ideas - DMG Dashboard`** by name
  (or the script properties `TRACKER_FOLDER_ID` / `IDEAS_FOLDER_ID`). Keep those folder names, or set the properties if you rename them.
- File name contains `Campaign Tracker YYYYMM` (e.g. `Campaign Tracker 202612 - Paman Dedy x Malaika Gallery - PUJAKARYA`) inside the Campaign Tracker folder.
- The tracker tab has a header row with `POST DATE` and `CHANNEL`. Other columns are matched by name, so column order can change between months.
- `CHANNEL` contains the platform and creator, e.g. `Instagram Paman Dedy`, `YouTube Anya`, `TikTok Anya`.
  For appearances on someone else's channel, write `Partner Channel (Paman Dedy)`. Without a name, the row is listed but not counted.
- `METRIC STATUS` = `ORGANIC` or `PAID BOOST`.
- Content Ideas file name contains the creator and the month, e.g. `Content Ideas February 2027 - Paman Dedy`. New files are read at the next update.
- Files must be Google Sheets directly in their folder (not in a subfolder). The Update Log names files that were skipped because of their name, format or tabs.
- Content Ideas files: one idea tab per creator (e.g. `Dedy - Content Ideas`, `Anya - Content Ideas`, `Dedy - 100 Content Ideas`).
  Tabs named `Copy of …`, KPI, monitor, summary or archive tabs are ignored.

---

## 1. Engine setup (once) / Setup engine (sekali)

1. Open <https://script.google.com> with the PUJAKARYA Google account that owns the Drive folders → **New project**. Name it `DMG Dashboard Engine`.
2. Replace the content of `Code.gs` with [`backend/Code.gs`](backend/Code.gs).
3. Left sidebar **Services (+)** → **Google Sheets API** → **Add**. (Recommended: reads the big trackers faster. Without it the engine falls back to SpreadsheetApp.)
   Alternative: **Project Settings** → tick *Show "appsscript.json" manifest file in editor* and paste [`backend/appsscript.json`](backend/appsscript.json).
4. **Project Settings → Script Properties → Add script property**
   `GEMINI_API_KEY` = your key from <https://aistudio.google.com/apikey>.
   Optional: `GEMINI_MODEL` = a specific model ID. If you leave it out, the newest Flash model available to the key is picked automatically.
5. In the editor choose the function **`setup`** → **Run** → allow the permissions.
   The log shows the **ACCESS CODE** (e.g. `DMG-7K3P9Q`). The first full build starts right away and continues in the background (≈10–20 minutes on the free tier).
6. **Deploy → New deployment → Web app**: *Execute as* **Me**, *Who has access* **Anyone** → **Deploy** → copy the **Web app URL** (ends with `/exec`).
7. (Optional, recommended) GitHub repo → **Settings → Secrets and variables → Actions → Variables → New variable**
   `ENGINE_URL` = the web app URL. New APKs then only ask for the access code.

### Updating the engine code
1. Replace `Code.gs` in the Apps Script editor with the latest [`backend/Code.gs`](backend/Code.gs) → **Save**.
2. **Deploy → Manage deployments → ✏️ Edit → Version: New version → Deploy** (the URL stays the same).
3. Run **`resumeNow`** once (it finishes a stuck job or starts a normal update).

Useful editor functions: `resumeNow`, `showAccessCode`, `rotateAccessCode` (phones must enter the new code), `rebuildAll` (re-read every month and re-ask Gemini).

> **Free tier note.** The Gemini free tier is enough for this app. Google may use free-tier prompts and responses to improve its products, and human reviewers may read them.
> If that matters for these clients, enable billing on the key. No code change is needed.

## 2. Release the APK / Rilis APK

1. Repo → **Settings → Secrets and variables → Actions → New repository secret**
   `SIGNING_PASSPHRASE` = a long passphrase you make up (20+ characters). **Keep it.** Every future release must use the same one.
   The first release creates the signing key and commits it **encrypted** with this passphrase (`signing/release.jks.enc`).
2. **Actions → Release APK → Run workflow** → version `1.0.0` (next time `1.0.1`, `1.1.0`, …).
3. The signed APK appears under **Releases** as `DMG-Dashboard-vX.Y.Z.apk`.

## 3. Install on the Galaxy Z Fold8 / Instal

1. Open the latest release on the phone → download the APK → allow *Install unknown apps* for your browser → install.
2. Open **DMG Dashboard** → enter the access code (and the engine URL if it wasn't baked in).
3. Updates: **Settings → App updates → Check for updates**. The app downloads the new APK and opens the installer. Data and settings are kept.

## 4. Client website (GitHub Pages) / Website klien

The `web/` folder is a website version of the app for the clients (same look, same engine). It shows the current month's
performance, the creator details, a comparison of any 2 months, and lets the client pick a decision for every content idea:
**Disetujui / Approved, Disesuaikan / Adjusted, Ditunda / On hold, Ditolak / Rejected**, with an optional note.
Decisions are written to the idea sheets in new columns **Keputusan Klien, Catatan Klien, Waktu Keputusan**
(or *Client Decision, Client Note, Decided At* in English sheets). The team's own `Status` column is never touched.

**Published content by type** (app and website): the Posts tab counts posts by content type, lifetime, per year or per month, and
lists them 25 per page, sorted by date, ER, views, likes, comments, saves, shares & reposts or engagement. Home shows the totals.
Engine 1.5.0 prepares one small file per year for this. With an older engine the same screen loads the month files instead.

**Repeated ideas**: an idea listed again in a later month counts in that month too, with that month's own status (engine 1.5.0).

**Posts** (app and website): search published posts by words in the description, filter Organic / Paid Boost, and tag a post.
Tapping *Paid Boost avg ER* opens that creator's paid posts. Tags are written to `METRIC STATUS` in the Campaign Tracker and
the month's numbers are recalculated right away (AI notes follow at the next update). Needs engine 1.4.0 or newer.

**Ideas search** (app and website): finds ideas by words in the title, category, format, angle, note or YouTube Shop Tag / Gear.

1. Update the engine: paste the new [`backend/Code.gs`](backend/Code.gs) into Apps Script →
   **Deploy → Manage deployments → Edit (pencil) → Version: New version → Deploy**. The web app URL stays the same.
2. Repo → **Settings → Pages → Build and deployment → Source: GitHub Actions** (once).
3. Make sure the repository variable `ENGINE_URL` is set (section 1, step 7). It is written into the site's `config.js`.
4. **Actions → Deploy website → Run workflow** (it also runs on every push to `main` that changes `web/`).
   The site is at `https://<owner>.github.io/DMG-Dashboard/`.
5. Give the client the link plus the access code. They enter the code once per browser.
   A link can also carry it: `https://<owner>.github.io/DMG-Dashboard/#code=DMG-XXXXXX` (the code is removed from the address bar after opening).
   Anyone with the code can see the data and send decisions, so share it only with the client. `rotateAccessCode` changes it for everyone (app included).

---

## Development

- Android: Kotlin + Jetpack Compose (Material 3), minSdk 29, targetSdk 35, no Google sign-in needed on phones.
  Adaptive layout: bottom bar + single column when folded, navigation rail + two panes aligned to the hinge when unfolded.
- `./gradlew assembleDebug` to build locally. CI (`Build check`) compiles every push and runs the engine tests:
  `node backend/test/engine.test.js` (parsing, ranking, idea rules) and `node backend/test/engine.e2e.test.js` (full job run with simulated Drive/Sheets/Gemini).
- Engine API (GET, all need `code=`): `action=index | month&ym=YYYYMM | library&year=YYYY | ideas | log | status | refresh`.

PUJAKARYA · Paman Dedy × Malaika Gallery
