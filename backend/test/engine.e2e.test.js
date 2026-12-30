// End-to-end run of backend/Code.gs with in-memory stand-ins for Apps Script services.
// Exercises setup(), the job runner (incl. continuation), Gemini handling and every doGet action.
// Run: node backend/test/engine.e2e.test.js
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const assert = require('assert');

const SHEET_MIME = 'application/vnd.google-apps.spreadsheet';
const H18 = ['POST DATE', 'CHANNEL', 'PROFILE LINK', 'CURRENT FOLLOWERS/SUBSCRIBERS', 'POST TYPE', 'POST LINK', 'SCREENSHOT (PROOF OF PUBLICATION)', 'CONTENT DESCRIPTION', 'COLLAB POST WITH\n(INSTAGRAM/TIKTOK)', 'METRIC STATUS', 'METRIC\nTOTAL VIEWS', 'METRIC\nTOTAL LIKES', 'METRIC\nTOTAL COMMENTS', 'METRIC\nTOTAL REPOST & SHARES', 'METRIC\nTOTAL SAVES', 'ENGAGEMENT RATE', 'SENTIMENT/FEEDBACK', 'KESIMPULAN'];
function r(date, ch, type, link, desc, status, v, l, c, s, sv) { return [date, ch, 'https://x/' + ch.replace(/ /g, ''), '10,000', type, link || '', '', desc, '', status || '', v, l, c, s, sv]; }

const r2 = month => r(`1 ${month} 2026`, 'Instagram Anya', 'STORY', '', 'Inserted story', 'ORGANIC');

function trackerValues(month) {
  const rows = [['', '', '', '', '', '', '', '', '', '', '0'], H18];
  let n = 0;
  for (let d = 1; d <= 20; d++) {
    const date = `${d} ${month} 2026`;
    const v = 1000 * d + (d % 3) * 777;
    rows.push(r(date, 'YouTube Paman Dedy', d % 4 ? 'SHORT VIDEO' : 'LONG VIDEO', `https://youtu.be/d${d}`, `Dedy video ${d}`, 'ORGANIC', v, Math.round(v * (0.01 + (d % 5) / 100)), d * 3, '-', '-'));
    rows.push(r(date, 'TikTok Paman Dedy', 'SHORT VIDEO', `https://vt.tiktok.com/d${d}/`, `Dedy video ${d}`, 'ORGANIC', v * 2, Math.round(v * 0.05), d, d % 7, d % 4));
    rows.push(r(date, 'Instagram Paman Dedy', 'STORY', '', `Dedy story ${d}`, 'ORGANIC'));
    rows.push(r(date, 'Instagram Anya', d % 2 ? 'SHORT VIDEO' : 'CAROUSEL', `https://www.instagram.com/reel/a${d}/`, `Anya art ${d}`, d === 7 ? 'PAID BOOST' : 'ORGANIC', 300 + d * 40, 30 + (d % 6) * 9, d, 2, 3));
    rows.push(r(date, 'YouTube Anya', 'SHORT VIDEO', `https://youtube.com/shorts/a${d}`, `Anya art ${d}`, 'ORGANIC', d > 17 ? '' : 100 + d * 13, d > 17 ? '' : 8 + d, d > 17 ? '' : 1, '-', '-'));
    n += 5;
  }
  rows.push(r(`21 ${month} 2026`, 'Partner Channel', 'LIVE SESSION', 'https://vt.tiktok.com/p/', 'Guest live', ''));
  return rows;
}

const ideaHeader = ['No.', 'Rubrik / Series', 'Judul / Working Title', 'Format', 'Basis / Turunan', 'Angle / Hook', 'Catatan Produksi', 'Status', 'Hasil Pertimbangan'];
const files = {
  trk11: { id: 'trk11', name: 'Campaign Tracker 202611 - Paman Dedy x Malaika Gallery - PUJAKARYA', parent: 'TRK', tabs: { 'Executive Recap': [['x']], 'Campaign Tracker - November 2026': trackerValues('Nov') } },
  trk12: { id: 'trk12', name: 'Campaign Tracker 202612 - Paman Dedy x Malaika Gallery - PUJAKARYA', parent: 'TRK', tabs: { 'Campaign Tracker - Desember 2026': trackerValues('Dec').map((row, i) => (i < 2 ? row : row.slice(0, 10))) } },
  trk09: { id: 'trk09', name: 'Campaign Tracker 202609 - Paman Dedy x Malaika Gallery - PUJAKARYA', parent: 'TRK', tabs: { 'Campaign Tracker - September 2026 1': trackerValues('Sep').map((row, i) => (i < 2 ? row : row.slice(0, 10))), 'Campaign Tracker - September 2026': trackerValues('Sep') } },
  ideaD: { id: 'ideaD', name: 'Content Ideas November 2026 - Paman Dedy', parent: 'IDEAS', tabs: { 'Dedy - Content Ideas': [ideaHeader, ['1', 'Bedah', 'Dedy video 3 versi lengkap', 'Long-form', '', 'angle', '', 'Diusulkan', ''], ['2', 'Bedah', 'Ide belum jalan', 'Short', '', 'angle', '', 'Diusulkan', ''], ['3', 'Bedah', 'Sudah tayang', 'Short', '', 'angle', '', 'Tervalidasi', 'Tervalidasi (Akurat Sesuai): Dieksekusi 5 Nov'], ['4', 'Bedah', 'Ditandai Published dengan link', 'Short', '', '', '', 'Published', 'Tayang https://youtu.be/d5?si=xyz']] } },
  ideaA: { id: 'ideaA', name: 'Content Ideas November 2026 - Anya Malaika Gallery', parent: 'IDEAS', tabs: { 'Dedy - Content Ideas': [ideaHeader, ['1', 'x', 'SHOULD BE IGNORED', '', '', '', '', '', '']], 'Anya - Content Ideas': [['No.', 'Rubric / Series', 'Title / Working Title', 'Format', 'Status', 'Hasil Pertimbangan (Evaluation Result)'], ['1', 'Art', 'Anya art tutorial', 'Shorts', 'Proposed', ''], ['2', 'Art', 'Rejected idea', 'Shorts', 'Ditolak', '']] } },
  pool: { id: 'pool', name: 'Ideation Pool - Anya MalaikaGallery', parent: 'IDEAS', tabs: { 'Ideas': [ideaHeader, ['1', 'x', 'POOL SHOULD BE SKIPPED', '', '', '', '', '', '']] } },
};
Object.values(files).forEach(f => { f.mime = SHEET_MIME; f.updated = new Date('2026-12-05T10:00:00Z'); f.created = new Date('2026-11-01T00:00:00Z'); });

// ---------- service stand-ins ----------
const propsMap = {};
const PropertiesService = { getScriptProperties: () => ({
  getProperty: k => (k in propsMap ? propsMap[k] : null),
  setProperty: (k, v) => { if (String(v).length > 9000) throw new Error('Property too large: ' + k + ' ' + String(v).length); propsMap[k] = String(v); },
  deleteProperty: k => { delete propsMap[k]; },
}) };
let lockedBy = null; // one holder at a time, like the real script lock
const LockService = { getScriptLock: () => { const me = {}; return { tryLock: () => { if (lockedBy && lockedBy !== me) return false; lockedBy = me; return true; }, releaseLock: () => { if (lockedBy === me) lockedBy = null; } }; } };
let duringGemini = null; // what somebody else does while Gemini is answering
let triggers = [];
function builder(fn) {
  const t = { fn };
  const b = { timeBased: () => b, after: ms => { t.after = ms; return b; }, onWeekDay: d => { t.day = d; return b; }, atHour: h => { t.hour = h; return b; }, nearMinute: () => b, inTimezone: z => { t.tz = z; return b; }, everyWeeks: () => b,
    create: () => { const tr = { getHandlerFunction: () => fn, meta: t }; triggers.push(tr); return tr; } };
  return b;
}
const ScriptApp = { newTrigger: builder, getProjectTriggers: () => triggers.slice(), deleteTrigger: t => { triggers = triggers.filter(x => x !== t); }, WeekDay: { FRIDAY: 'FRIDAY' } };

const dataFiles = {};
function blobFile(name, content) {
  const f = { name, content, getId: () => 'data-' + name, getName: () => name, getBlob: () => ({ getDataAsString: () => f.content }), setContent: s => { f.content = s; } };
  return f;
}
const dataFolder = {
  getId: () => 'DATA',
  getFilesByName: name => { const list = dataFiles[name] ? [dataFiles[name]] : []; let i = 0; return { hasNext: () => i < list.length, next: () => list[i++] }; },
  createFile: (name, content) => { dataFiles[name] = blobFile(name, content); return dataFiles[name]; },
};
function driveFile(f) { return { getId: () => f.id, getName: () => f.name, getMimeType: () => f.mime, getLastUpdated: () => f.updated, getDateCreated: () => f.created }; }
const FOLDERS = { 'Campaign Tracker - DMG Dashboard': 'TRK', 'Content Ideas - DMG Dashboard': 'IDEAS' };
const DriveApp = {
  createFolder: () => dataFolder,
  getFilesByName: name => { const list = Object.values(files).filter(f => f.name === name).map(f => ({ ...driveFile(f), isTrashed: () => false })); let i = 0; return { hasNext: () => i < list.length, next: () => list[i++] }; },
  getFoldersByName: name => { const id = FOLDERS[name]; let done = !id; return { hasNext: () => !done, next: () => { done = true; return { getId: () => id }; } }; },
  getFolderById: id => {
    if (id === 'DATA') return dataFolder;
    if (id !== 'TRK' && id !== 'IDEAS') throw new Error('unknown folder ' + id);
    const list = Object.values(files).filter(f => f.parent === id).map(driveFile);
    return { getName: () => id, getFiles: () => { let i = 0; return { hasNext: () => i < list.length, next: () => list[i++] }; } };
  },
};
const Sheets = { Spreadsheets: {
  get: id => ({ sheets: Object.keys(files[id].tabs).map(t => ({ properties: { title: t, sheetType: 'GRID', gridProperties: { rowCount: 300, columnCount: 18 } } })) }),
  Values: { batchGet: (id, opts) => ({ valueRanges: opts.ranges.map(rg => ({ range: rg, values: files[id].tabs[rg.slice(1, -1).replace(/''/g, "'")] })) }) },
} };

let geminiCalls = 0;
let failNextGemini = 0;
const suggestPrompts = [];
const shortLinks = {};
const UrlFetchApp = { fetch: (url, opts) => {
  if (/tiktok\.com/.test(url)) return { getHeaders: () => ({ Location: shortLinks[url] || '' }) };
  const ok = body => ({ getResponseCode: () => 200, getContentText: () => JSON.stringify(body) });
  if (/\/models\?/.test(url)) return ok({ models: [
    { name: 'models/gemini-3.8-flash', supportedGenerationMethods: ['generateContent'] },
    { name: 'models/gemini-3.5-flash-lite', supportedGenerationMethods: ['generateContent'] },
    { name: 'models/gemini-2.5-flash', supportedGenerationMethods: ['generateContent'] },
  ] });
  geminiCalls++;
  assert.strictEqual(lockedBy, null, 'nobody is locked out while Gemini answers');
  if (duringGemini) { const f = duringGemini; duringGemini = null; f(JSON.parse(opts.payload).contents[0].parts[0].text); }
  if (failNextGemini > 0) { failNextGemini--; return { getResponseCode: () => 503, getContentText: () => 'overloaded' }; }
  const req = JSON.parse(opts.payload);
  assert.ok(req.generationConfig.responseSchema, 'schema sent');
  const prompt = req.contents[0].parts[0].text;
  const bi = (t) => ({ id: 'ID ' + t, en: 'EN ' + t });
  let out;
  if (prompt.indexOf('PUBLISHED POSTS (JSON):') >= 0) {
    const lines = prompt.split('\n');
    const list = h => JSON.parse(lines[lines.indexOf(h) + 1]);
    suggestPrompts.push({ ideas: list('IDEAS (JSON):'), posts: list('PUBLISHED POSTS (JSON):') });
    const { ideas, posts } = suggestPrompts[suggestPrompts.length - 1];
    out = { matches: ideas.map(it => ({ ideaId: it.ideaId, postIds: posts.filter(x => (it.title + ' ').toLowerCase().includes(x.description.toLowerCase() + ' ')).map(x => x.id).concat('Gmadeup') })).filter(m => m.postIds.length > 1) };
  } else if (prompt.indexOf('IDEAS (JSON):') >= 0) {
    const lines = prompt.split('\n');
    const ideas = JSON.parse(lines[lines.indexOf('IDEAS (JSON):') + 1]);
    const groups = JSON.parse(lines[lines.findIndex(l => l.startsWith('PUBLISHED ITEMS')) + 1]);
    out = { matches: ideas.map(it => {
      const g = groups.find(x => it.title.toLowerCase().indexOf(x.description.toLowerCase()) >= 0);
      return g ? { ideaId: it.ideaId, status: 'ADAPTED', matchedGroupIds: [g.id], note: bi('matched') } : { ideaId: it.ideaId, status: 'PENDING', matchedGroupIds: [], note: bi('pending') };
    }) };
  } else {
    const data = JSON.parse(prompt.slice(prompt.indexOf('DATA (JSON):') + 'DATA (JSON):'.length + 1));
    const posts = data.creator.topPosts.concat(data.creator.bottomPosts);
    out = { creatorSummary: bi('summary ' + data.creator.key), insights: posts.map(p => ({ postId: p.postId, what: bi('what'), why: bi('why'), tip: bi('tip') })) };
    if (data.bothCreatorsForHomeSummary) out.homeSummary = bi('home');
  }
  return ok({ candidates: [{ content: { parts: [{ text: JSON.stringify(out) }] } }] });
} };
function sheetObj(rows) {
  const width = () => Math.max(0, ...rows.map(r => r.length));
  return {
    getLastColumn: () => width(),
    getLastRow: () => rows.length,
    getMaxColumns: () => width(), // like the real sheets, no free column on the right
    insertColumnsAfter: (after, n) => rows.forEach(row => { while (row.length < after + n) row.push(''); }),
    getRange: (r, c, nr = 1, nc = 1) => ({
      setNumberFormat() { return this; },
      getValues: () => Array.from({ length: nr }, (_, i) => Array.from({ length: nc }, (_, j) => ((rows[r - 1 + i] || [])[c - 1 + j]) ?? '')),
      getDisplayValues() { return this.getValues().map(row => row.map(v => String(v))); },
      getDisplayValue: () => String(((rows[r - 1] || [])[c - 1]) ?? ''),
      setValue: v => { while (rows.length < r) rows.push([]); const row = rows[r - 1]; while (row.length < c) row.push(''); row[c - 1] = v; },
    }),
  };
}
const SpreadsheetApp = { openById: id => ({ getSheets: () => Object.values(files[id].tabs).map(sheetObj), getSheetByName: t => (files[id].tabs[t] ? sheetObj(files[id].tabs[t]) : null) }), flush: () => {} };
const ContentService = { createTextOutput: s => ({ content: s, setMimeType() { return this; } }), MimeType: { JSON: 'json' } };
const logs = [];
const ctx = {
  console, SpreadsheetApp, PropertiesService, LockService, ScriptApp, DriveApp, Sheets, UrlFetchApp, ContentService, Logger: { log: m => logs.push(String(m)) },
  Utilities: { sleep: () => {} }, MimeType: { GOOGLE_SHEETS: SHEET_MIME },
};
vm.createContext(ctx);
vm.runInContext(fs.readFileSync(path.join(__dirname, '..', 'Code.gs'), 'utf8'), ctx);
ctx.CONFIG.GEMINI_MIN_INTERVAL_MS = 0;

const get = (params) => JSON.parse(ctx.doGet({ parameter: params }).content);
let passed = 0;
function test(name, fn) { try { fn(); passed++; console.log('ok  -', name); } catch (e) { console.error('FAIL-', name, '\n', e); process.exitCode = 1; } }

// ---------- run ----------
propsMap.GEMINI_API_KEY = 'test-key';
// Force several continuations: tiny time budget makes each execution do one step.
const realBudget = ctx.CONFIG.TIME_BUDGET_MS;
ctx.CONFIG.TIME_BUDGET_MS = -1;
ctx.setup();
let guard = 0;
let indexBeforeIdeasDone = false;
let watchdogSeen = false;
const realRunStep = ctx.runStep_;
ctx.runStep_ = function (job, step, start) {
  if (triggers.some(t => t.getHandlerFunction() === 'runJob' && t.meta.after === ctx.CONFIG.WATCHDOG_MS)) watchdogSeen = true;
  if (step === 'ideas' && dataFiles['index.json'] && JSON.parse(dataFiles['index.json'].content).months.length === 3) indexBeforeIdeasDone = true;
  return realRunStep(job, step, start);
};
while (propsMap.JOB && guard++ < 60) {
  assert.ok(triggers.some(t => t.getHandlerFunction() === 'runJob'), 'continuation trigger scheduled');
  ctx.CONFIG.TIME_BUDGET_MS = guard > 40 ? realBudget : -1;
  ctx.runJob();
}

test('setup: access code, weekly Friday 17:00 WIB trigger, job finished via continuations', () => {
  assert.ok(/^DMG-[A-Z2-9]{6}$/.test(propsMap.ACCESS_CODE));
  const weekly = triggers.find(t => t.getHandlerFunction() === 'scheduledRun');
  assert.ok(weekly && weekly.meta.day === 'FRIDAY' && weekly.meta.hour === 17 && weekly.meta.tz === 'Asia/Jakarta');
  assert.ok(!propsMap.JOB, 'job cleared');
  assert.ok(!triggers.some(t => t.getHandlerFunction() === 'runJob'), 'continuation triggers cleaned up');
  assert.ok(guard > 3, 'ran across several executions');
});

const code = () => propsMap.ACCESS_CODE;

test('index is published before the ideas step finishes; watchdog armed during work', () => {
  assert.ok(indexBeforeIdeasDone, 'months visible in the app while ideas are still matching');
  assert.ok(watchdogSeen, 'a 7-minute watchdog trigger exists while a step runs');
});

test('idea window = proposed month + 2', () => {
  assert.strictEqual(ctx.addMonths_('202611', 2), '202701');
  const g = [{ creator: 'DEDY', ym: '202609' }, { creator: 'DEDY', ym: '202611' }, { creator: 'DEDY', ym: '202701' }, { creator: 'DEDY', ym: '202702' }, { creator: 'ANYA', ym: '202611' }];
  assert.strictEqual(ctx.ideaWindowGroups_(g, 'DEDY', '202611').length, 2);
});

test('gemini_ refuses to start a call that could overrun the time budget', () => {
  let err = null;
  try { ctx.gemini_('x', {}, Date.now() + 1000); } catch (e) { err = e; }
  assert.ok(err && err.isBudget);
});

test('folders found by name and remembered in Script Properties', () => {
  assert.strictEqual(propsMap.TRACKER_FOLDER_ID, 'TRK');
  assert.strictEqual(propsMap.IDEAS_FOLDER_ID, 'IDEAS');
  assert.ok(get({ action: 'index', code: propsMap.ACCESS_CODE }).folders.trackers.endsWith('/TRK'));
});

test('doGet: unauthorized without code, ping works', () => {
  assert.strictEqual(get({ action: 'index', code: 'WRONG' }).error, 'UNAUTHORIZED');
  assert.strictEqual(get({ action: 'ping' }).ok, true);
});

test('index lists months newest first with live quota/status', () => {
  const idx = get({ action: 'index', code: code().toLowerCase() });
  assert.strictEqual(idx.ok, true);
  assert.deepStrictEqual(idx.months.map(m => m.ym), ['202612', '202611', '202609']);
  assert.strictEqual(idx.quota.remaining, 2);
  assert.strictEqual(idx.job, null);
  assert.strictEqual(idx.lastRun.trigger, 'SETUP');
  assert.ok(idx.aiEnabled);
  assert.strictEqual(idx.model, 'gemini-3.8-flash');
  const dec = idx.months.find(m => m.ym === '202612');
  assert.strictEqual(dec.measured, 0);
  assert.ok(dec.pending > 0, 'December metrics pending');
});

test('month: AI text applied, rankings present, Sep picks real tab, partner unassigned', () => {
  const m = get({ action: 'month', ym: '202611', code: code() });
  assert.strictEqual(m.ok, true);
  assert.strictEqual(m.summary.id, 'ID home');
  const dedy = m.creators.find(c => c.key === 'DEDY');
  assert.strictEqual(dedy.summary.en, 'EN summary DEDY');
  const yt = dedy.rankings.find(x => x.platform === 'YT');
  assert.strictEqual(yt.top.length, 3);
  assert.strictEqual(yt.bottom.length, 3);
  assert.strictEqual(yt.gap, 0.75);
  assert.ok(m.insights.length >= 6);
  const anyaIg = m.creators.find(c => c.key === 'ANYA').rankings.find(x => x.platform === 'IG');
  const paidPost = m.posts.find(p => p.paid);
  assert.ok(paidPost && !anyaIg.top.includes(paidPost.id) && !anyaIg.bottom.includes(paidPost.id), 'paid boost never featured');
  assert.strictEqual(m.unassigned.length, 1);
  assert.ok(m.posts.every(p => !Object.keys(p).some(k => k.startsWith('_'))));
  const anyaYt = m.creators.find(c => c.key === 'ANYA').metrics.byPlatform.find(b => b.platform === 'YT').metrics;
  assert.strictEqual(anyaYt.pending, 3);
  assert.strictEqual(anyaYt.shares, null);
  const sep = get({ action: 'month', ym: '202609', code: code() });
  assert.ok(sep.totals.measured > 0, 'September used the real tab, not the stale copy');
  assert.strictEqual(get({ action: 'month', ym: '202001', code: code() }).error, 'NOT_FOUND');
  assert.strictEqual(get({ action: 'month', ym: 'abc', code: code() }).error, 'BAD_MONTH');
});

test('ideas: pool skipped, foreign tabs skipped, sheet status respected, never auto-reject', () => {
  const r = get({ action: 'ideas', code: code() });
  const titles = r.ideas.map(i => i.title);
  assert.ok(!titles.includes('SHOULD BE IGNORED'));
  assert.ok(!titles.includes('POOL SHOULD BE SKIPPED'));
  const byTitle = t => r.ideas.find(i => i.title === t);
  assert.strictEqual(byTitle('Dedy video 3 versi lengkap').status, 'PENDING', 'no AI guessing any more');
  const pub = byTitle('Ditandai Published dengan link');
  assert.strictEqual(pub.status, 'PUBLISHED');
  assert.strictEqual(pub.links[0].platform, 'YT');
  assert.strictEqual(pub.executedYm, '202609', 'month found by looking the link up in the trackers');
  assert.strictEqual(byTitle('Ide belum jalan').status, 'PENDING');
  assert.strictEqual(byTitle('Sudah tayang').status, 'PUBLISHED');
  assert.strictEqual(byTitle('Rejected idea').status, 'REJECTED');
  assert.strictEqual(byTitle('Anya art tutorial').creator, 'ANYA');
  assert.strictEqual(byTitle('Ide belum jalan').proposedYm, '202611');
});

test('setIdeas (POST): writes every copy in the sheet language, adds link, updates ideas.json', () => {
  files.ideaD2 = { id: 'ideaD2', name: 'Content Ideas November 2026 - Paman Dedy (100)', parent: 'IDEAS', mime: SHEET_MIME, updated: new Date(), created: new Date(),
    tabs: { 'Dedy - 100 Content Ideas': [['BANK'], [], ['No.', 'Rubrik / Series', 'Judul / Working Title', 'Format'], ['1', 'Bedah', 'Ide belum jalan', 'Short']] } };
  ctx.CONFIG.TIME_BUDGET_MS = 3.5 * 60 * 1000;
  ctx.resumeNow();
  const post = body => JSON.parse(ctx.doPost({ postData: { contents: JSON.stringify(body) } }).content);
  const ideas = get({ action: 'ideas', code: propsMap.ACCESS_CODE }).ideas;
  const pending = ideas.find(i => i.title === 'Ide belum jalan');
  const anya = ideas.find(i => i.title === 'Anya art tutorial');
  assert.strictEqual(post({ code: 'nope', action: 'setIdeas', changes: [] }).error, 'UNAUTHORIZED');
  const r = post({ code: propsMap.ACCESS_CODE, action: 'setIdeas', changes: [
    { id: pending.id, status: 'PUBLISHED', link: 'https://youtu.be/d9' },
    { id: anya.id, status: 'ADAPTED' },
    { id: 'Ixxxx', status: 'PUBLISHED' },
  ] });
  assert.strictEqual(r.updated, 2);
  assert.strictEqual(r.rows, 3, 'both November copies of the Dedy idea, plus the Anya row');
  assert.strictEqual(r.failed.length, 1);
  const novTab = files.ideaD.tabs['Dedy - Content Ideas'];
  const row = novTab.find(x => x[2] === 'Ide belum jalan');
  assert.strictEqual(row[7], 'Sudah Tayang', "published uses the word of Dedy's Status dropdown");
  assert.ok(String(row[8]).includes('https://youtu.be/d9'));
  const decTab = files.ideaD2.tabs['Dedy - 100 Content Ideas'];
  assert.strictEqual(decTab[2][4], 'Status', 'missing Status column created');
  assert.strictEqual(decTab[3][4], 'Sudah Tayang');
  assert.strictEqual(decTab[2][5], 'Link Tayang');
  const anyaRow = files.ideaA.tabs['Anya - Content Ideas'].find(x => x[2] === 'Anya art tutorial');
  assert.strictEqual(anyaRow[4], 'Adapted', 'English sheet gets English word');
  const after = get({ action: 'ideas', code: propsMap.ACCESS_CODE }).ideas.find(i => i.id === pending.id);
  assert.strictEqual(after.status, 'PUBLISHED');
  assert.strictEqual(after.links[0].url, 'https://youtu.be/d9');
  assert.strictEqual(get({ action: 'log', code: propsMap.ACCESS_CODE }).entries[0].trigger, 'IDEAS');
  // the next normal run reads the sheets back and agrees
  files.ideaD.updated = new Date();
  ctx.resumeNow();
  const again = get({ action: 'ideas', code: propsMap.ACCESS_CODE }).ideas.find(i => i.id === pending.id);
  assert.strictEqual(again.status, 'PUBLISHED');
});

test('setDecisions (POST): client decision columns added in the sheet language, kept apart from Status, survive a rebuild', () => {
  const post = body => JSON.parse(ctx.doPost({ postData: { contents: JSON.stringify(body) } }).content);
  const ideas = get({ action: 'ideas', code: propsMap.ACCESS_CODE }).ideas;
  const dedy = ideas.find(i => i.title === 'Ide belum jalan');
  const anya = ideas.find(i => i.title === 'Anya art tutorial');
  assert.strictEqual(post({ code: 'nope', action: 'setDecisions', changes: [] }).error, 'UNAUTHORIZED');
  const r = post({ code: propsMap.ACCESS_CODE, action: 'setDecisions', changes: [
    { id: dedy.id, decision: 'ON_HOLD', note: 'Tunggu momen Lebaran' },
    { id: anya.id, decision: 'APPROVED' },
    { id: anya.id, decision: 'MAYBE' },
  ] });
  assert.strictEqual(r.updated, 2);
  assert.strictEqual(r.failed.length, 1);
  assert.strictEqual(r.failed[0].error, 'BAD_DECISION');
  const novTab = files.ideaD.tabs['Dedy - Content Ideas'];
  const hdr = novTab.find(x => x.includes('Keputusan Klien'));
  assert.ok(hdr, 'Indonesian decision header added');
  const c = hdr.indexOf('Keputusan Klien');
  assert.strictEqual(hdr[c + 1], 'Catatan Klien');
  assert.strictEqual(hdr[c + 2], 'Waktu Keputusan');
  const row = novTab.find(x => x[2] === 'Ide belum jalan');
  assert.strictEqual(row[c], 'Ditunda');
  assert.strictEqual(row[c + 1], 'Tunggu momen Lebaran');
  assert.strictEqual(row[7], 'Sudah Tayang', 'team Status column untouched');
  const aTab = files.ideaA.tabs['Anya - Content Ideas'];
  const ah = aTab.find(x => x.includes('Client Decision'));
  assert.ok(ah, 'English decision header added');
  assert.strictEqual(aTab.find(x => x[2] === 'Anya art tutorial')[ah.indexOf('Client Decision')], 'Approved');
  let after = get({ action: 'ideas', code: propsMap.ACCESS_CODE }).ideas.find(i => i.id === dedy.id);
  assert.strictEqual(after.decision.status, 'ON_HOLD');
  assert.strictEqual(after.decision.note, 'Tunggu momen Lebaran');
  assert.strictEqual(after.status, 'PUBLISHED');
  assert.strictEqual(get({ action: 'log', code: propsMap.ACCESS_CODE }).entries[0].trigger, 'CLIENT');
  files.ideaD.updated = new Date(); files.ideaA.updated = new Date();
  ctx.resumeNow();
  after = get({ action: 'ideas', code: propsMap.ACCESS_CODE }).ideas.find(i => i.id === dedy.id);
  assert.strictEqual(after.decision.status, 'ON_HOLD', 'read back from the sheet on the next run');
  // clearing
  post({ code: propsMap.ACCESS_CODE, action: 'setDecisions', changes: [{ id: dedy.id, decision: 'NONE' }] });
  assert.strictEqual(get({ action: 'ideas', code: propsMap.ACCESS_CODE }).ideas.find(i => i.id === dedy.id).decision, null);
});

test('an idea repeated in a later month is counted, tagged and written there only', () => {
  files.ideaD3 = { id: 'ideaD3', name: 'Content Ideas January 2027 - Paman Dedy', parent: 'IDEAS', mime: SHEET_MIME, updated: new Date(), created: new Date(),
    tabs: { 'Dedy - Content Ideas': [['No.', 'Judul', 'Status'], ['1', 'Ide belum jalan', 'Diusulkan'], ['2', 'Ide baru Januari', 'Diusulkan']] } };
  const ideas = () => get({ action: 'ideas', code: propsMap.ACCESS_CODE }).ideas;
  const before = ideas();
  ctx.resumeNow();
  assert.strictEqual(ideas().filter(i => i.proposedYm === '202701').length, 2);
  assert.strictEqual(ideas().length, before.length + 2);
  before.forEach(b => assert.ok(ideas().some(i => i.id === b.id && i.proposedYm === b.proposedYm && i.status === b.status), 'earlier months unchanged: ' + b.title));
  const jan = ideas().find(i => i.title === 'Ide belum jalan' && i.proposedYm === '202701');
  assert.strictEqual(jan.status, 'PENDING');
  const novRow = JSON.stringify(files.ideaD.tabs['Dedy - Content Ideas']);
  const res = JSON.parse(ctx.doPost({ postData: { contents: JSON.stringify({ code: propsMap.ACCESS_CODE, action: 'setIdeas', changes: [{ id: jan.id, status: 'REJECTED' }] }) } }).content);
  assert.strictEqual(res.rows, 1);
  assert.strictEqual(files.ideaD3.tabs['Dedy - Content Ideas'][1][2], 'Ditolak');
  assert.strictEqual(JSON.stringify(files.ideaD.tabs['Dedy - Content Ideas']), novRow, 'November sheet untouched');
  delete files.ideaD3;
  ctx.resumeNow();
  dataFiles['log.json'].content = JSON.stringify({ entries: JSON.parse(dataFiles['log.json'].content).entries.filter(e => e.trigger !== 'IDEAS') });
});

test('setPostTags (POST): writes METRIC STATUS, recalculates the month, survives moved rows', () => {
  const post = body => JSON.parse(ctx.doPost({ postData: { contents: JSON.stringify(body) } }).content);
  const month = () => get({ action: 'month', ym: '202611', code: code() });
  const tag = (p, status) => ({ id: p.id, status, creator: p.creator, platform: p.platform, type: p.type, date: p.date, link: p.link, desc: p.desc });
  const tab = files.trk11.tabs['Campaign Tracker - November 2026'];
  const before = month();
  const paidOf = m => m.creators.find(c => c.key === 'DEDY').metrics.total.paidBoost;
  const p1 = before.posts.find(p => p.link === 'https://youtu.be/d5');
  const wasPaid = before.posts.find(p => p.paid);
  const story = before.posts.find(p => p.type === 'STORY' && p.desc === 'Dedy story 4');
  assert.strictEqual(paidOf(before).contents, 0);
  assert.strictEqual(post({ code: 'nope', action: 'setPostTags', changes: [tag(p1, 'PAID')] }).error, 'UNAUTHORIZED');

  let r = post({ code: code(), action: 'setPostTags', source: 'WEB', changes: [
    tag(p1, 'PAID'), tag(wasPaid, 'ORGANIC'), tag(story, 'PAID'), tag(p1, 'MAYBE'), { ...tag(p1, 'PAID'), id: '202001-5' }, { ...tag(p1, 'PAID'), link: 'https://youtu.be/gone' },
  ] });
  assert.strictEqual(r.updated, 3);
  assert.deepStrictEqual(r.failed.map(f => f.error), ['BAD_STATUS', 'TRACKER_NOT_FOUND', 'POST_NOT_FOUND']);
  assert.deepStrictEqual(r.months, ['202611']);
  const cell = link => tab.find(x => x[5] === link)[9];
  assert.strictEqual(cell(p1.link), 'PAID BOOST', 'exact dropdown word');
  assert.strictEqual(cell(wasPaid.link), 'ORGANIC');
  assert.strictEqual(tab.find(x => x[7] === 'Dedy story 4')[9], 'PAID BOOST');
  assert.strictEqual(tab.filter(x => x[9] === 'PAID BOOST').length, 2, 'no other row touched');

  const after = month();
  assert.ok(after.posts.find(p => p.id === p1.id).paid);
  assert.strictEqual(paidOf(after).contents, 1);
  assert.strictEqual(paidOf(after).avgEr, p1.er);
  assert.strictEqual(after.totals.views, before.totals.views, 'totals do not change');
  assert.ok(!after.creators.some(c => c.rankings.some(k => k.top.concat(k.bottom).includes(p1.id))), 'paid leaves the rankings');
  assert.strictEqual(after.summary.id, 'ID home', 'AI text kept');
  const ref = get({ action: 'index', code: code() }).months.find(m => m.ym === '202611');
  assert.ok(ref.updatedAt === r.at && after.generatedAt >= ref.updatedAt, 'other devices reload the month');
  const log = get({ action: 'log', code: code() }).entries[0];
  assert.strictEqual(log.trigger, 'TAGS');
  assert.strictEqual(log.status, 'PARTIAL');

  // the team inserts a row above: the old id now points at a different post
  tab.splice(2, 0, r2('Nov'));
  r = post({ code: code(), action: 'setPostTags', source: 'APP', changes: [tag(p1, 'ORGANIC')] });
  assert.strictEqual(r.updated, 1);
  assert.strictEqual(cell(p1.link), 'ORGANIC');
  assert.strictEqual(tab.filter(x => x[9] === 'PAID BOOST').length, 1);
  const moved = month();
  moved.insights.forEach(x => assert.strictEqual(moved.posts.find(p => p.id === x.postId).link, after.posts.find(p => p.id === x.postId).link, 'no AI note on the wrong post'));
  tab.splice(2, 1);
  post({ code: code(), action: 'setPostTags', changes: [tag(story, 'ORGANIC'), tag(wasPaid, 'PAID')] });
  files.trk11.updated = new Date('2026-12-05T12:00:00Z');
  ctx.resumeNow();
  assert.strictEqual(month().posts.filter(p => p.paid).length, 1, 'read back from the sheet on the next run');
  dataFiles['log.json'].content = JSON.stringify({ entries: JSON.parse(dataFiles['log.json'].content).entries.filter(e => e.trigger !== 'TAGS') });
});

test('library: yearly file and counts by type match the months, and follow tags and sheet changes', () => {
  const index = () => get({ action: 'index', code: code() });
  const lib = () => get({ action: 'library', year: '2026', code: code() });
  const monthPosts = () => ['202609', '202611', '202612'].flatMap(ym => get({ action: 'month', ym, code: code() }).posts);
  const y = index().library.years[0];
  assert.strictEqual(index().library.firstYm, '202609');
  assert.strictEqual(index().library.years.length, 1);
  assert.strictEqual(lib().updatedAt, y.updatedAt);
  assert.deepStrictEqual(lib().posts.map(p => p.id).sort(), monthPosts().map(p => p.id).sort());
  const count = (k, t) => monthPosts().filter(p => p.creator === k && p.type === t).length;
  ['DEDY', 'ANYA'].forEach(k => ['SHORT_VIDEO', 'LONG_VIDEO', 'CAROUSEL', 'STORY'].forEach(t => assert.strictEqual(y.counts[k][t] || 0, count(k, t), k + ' ' + t)));
  const full = monthPosts().find(p => p.link === 'https://youtu.be/d5');
  const slim = lib().posts.find(p => p.id === full.id);
  ['date', 'creator', 'platform', 'type', 'link', 'desc', 'views', 'likes', 'eng', 'er'].forEach(k => assert.strictEqual(slim[k], full[k], k));
  assert.ok(!Object.values(lib().posts[0]).includes(null), 'empty fields left out');
  assert.strictEqual(get({ action: 'library', year: '2020', code: code() }).error, 'NOT_FOUND');
  assert.strictEqual(get({ action: 'library', year: 'x', code: code() }).error, 'BAD_YEAR');
  assert.strictEqual(get({ action: 'library', year: '2026', code: 'nope' }).error, 'UNAUTHORIZED');

  // nothing changed: the yearly file is not rewritten
  dataFiles['library_2026.json'].content = dataFiles['library_2026.json'].content.replace('{', '{"kept":1,');
  const job = { trackers: JSON.parse(JSON.stringify(ctx.trackerFilesByYm_())) };
  ctx.stepIndex_(job);
  assert.strictEqual(lib().kept, 1);
  // a tag shows up in the yearly file right away
  const tag = status => JSON.parse(ctx.doPost({ postData: { contents: JSON.stringify({ code: code(), action: 'setPostTags', changes: [{ ...full, status }] }) } }).content);
  const r = tag('PAID');
  assert.strictEqual(lib().posts.find(p => p.id === full.id).paid, true);
  assert.strictEqual(index().library.years[0].updatedAt, r.at);
  assert.strictEqual(lib().updatedAt, r.at);
  assert.strictEqual(lib().posts.length, monthPosts().length);
  tag('ORGANIC');
  assert.strictEqual(lib().posts.find(p => p.id === full.id).paid, undefined);
  // a changed tracker rebuilds it
  files.trk11.updated = new Date('2026-12-05T13:00:00Z');
  ctx.resumeNow();
  assert.strictEqual(lib().kept, undefined);
  dataFiles['log.json'].content = JSON.stringify({ entries: JSON.parse(dataFiles['log.json'].content).entries.filter(e => e.trigger !== 'TAGS') });
});

test('log entry written with bilingual summary', () => {
  const log = get({ action: 'log', code: code() });
  const first = log.entries[log.entries.length - 1];
  log.entries = [first];
  assert.strictEqual(log.entries[0].status, 'SUCCESS');
  assert.ok(/Berhasil\. Memindai 3 Campaign Tracker/.test(log.entries[0].summary.id), log.entries[0].summary.id);
  assert.ok(/Success\. Scanned 3 Campaign Trackers/.test(log.entries[0].summary.en));
});

test('manual refresh: quota 2/day, rejects while running, unchanged months reuse AI cache', () => {
  ctx.CONFIG.TIME_BUDGET_MS = realBudget;
  const before = geminiCalls;
  let res = get({ action: 'refresh', code: code() });
  assert.strictEqual(res.accepted, true);
  assert.strictEqual(res.quota.remaining, 1);
  const again = get({ action: 'refresh', code: code() });
  assert.strictEqual(again.accepted, false);
  assert.strictEqual(again.reason, 'RUNNING');
  assert.strictEqual(again.quota.remaining, 1, 'rejected request does not consume quota');
  ctx.runJob();
  assert.ok(!propsMap.JOB);
  assert.strictEqual(geminiCalls, before, 'nothing changed -> no Gemini calls');
  res = get({ action: 'refresh', code: code() });
  assert.strictEqual(res.accepted, true);
  ctx.runJob();
  res = get({ action: 'refresh', code: code() });
  assert.strictEqual(res.accepted, false);
  assert.strictEqual(res.reason, 'QUOTA');
  assert.strictEqual(get({ action: 'status', code: code() }).quota.remaining, 0);
});

test('changed tracker re-runs only that month; Gemini 503 falls back to next model', () => {
  files.trk12.updated = new Date('2026-12-06T10:00:00Z');
  files.trk12.tabs['Campaign Tracker - Desember 2026'][3][10] = '5,000';
  files.trk12.tabs['Campaign Tracker - Desember 2026'][3][11] = '250';
  const before = geminiCalls;
  failNextGemini = 2;
  ctx.scheduledRun();
  assert.ok(!propsMap.JOB);
  const log = get({ action: 'log', code: code() });
  assert.strictEqual(log.entries[0].trigger, 'AUTO');
  assert.ok(/Desember 2026/.test(log.entries[0].summary.id));
  assert.ok(geminiCalls - before >= 2 && geminiCalls - before <= 6, 'only December re-analysed (+retries): ' + (geminiCalls - before));
  const dec = get({ action: 'month', ym: '202612', code: code() });
  assert.strictEqual(dec.totals.measured, 1);
});

// ---------- idea status sync with the trackers ----------
const postTo = body => JSON.parse(ctx.doPost({ postData: { contents: JSON.stringify({ code: code(), ...body }) } }).content);
const matches = () => get({ action: 'matches', code: code() }).matches;
const ideaBy = (title, ym) => get({ action: 'ideas', code: code() }).ideas.find(i => i.title === title && (!ym || i.proposedYm === ym));
const runNow = () => { ctx.CONFIG.TIME_BUDGET_MS = realBudget; ctx.resumeNow(); };
const lastLog = () => get({ action: 'log', code: code() }).entries[0];
function addIdeas(id, name, tab, rows) {
  files[id] = { id, name, parent: 'IDEAS', mime: SHEET_MIME, updated: new Date(), created: new Date('2027-02-01T00:00:00Z'), tabs: { [tab]: rows } };
  return files[id].tabs[tab];
}

test('matches: likely posts wait for the app, never in the ideas the website reads, and no new Drive file', () => {
  assert.deepStrictEqual(Object.keys(dataFiles).sort(), ['ai_202609.json', 'ai_202611.json', 'ai_202612.json', 'ideas.json', 'ideas_locs.json', 'index.json', 'library_2026.json', 'log.json', 'month_202609.json', 'month_202611.json', 'month_202612.json', 'posts_202609.json', 'posts_202611.json', 'posts_202612.json', 'state.json']);
  const m = matches().find(x => x.title === 'Dedy video 3 versi lengkap');
  assert.strictEqual(m.posts.length, 3, 'one per month; the made up post id is ignored');
  assert.deepStrictEqual(m.posts[0].links.map(l => l.platform), ['YT', 'TT']);
  assert.ok(!matches().some(x => x.title === 'Sudah tayang' || x.title === 'Rejected idea'), 'only open ideas');
  const raw = JSON.stringify(get({ action: 'ideas', code: code() }));
  assert.ok(!raw.includes('Dedy video 3"') && !raw.includes('_sync'));
  assert.strictEqual(files.ideaD.tabs['Dedy - Content Ideas'][1][7], 'Diusulkan', 'nothing written before the answer');
  assert.strictEqual(get({ action: 'matches', code: 'nope' }).error, 'UNAUTHORIZED');
  assert.strictEqual(JSON.parse(ctx.doPost({ postData: { contents: JSON.stringify({ code: 'nope', action: 'setMatches', changes: [] }) } }).content).error, 'UNAUTHORIZED');
});

test('an idea meets each post once; a new month and a new idea file are picked up by name', () => {
  suggestPrompts.length = 0;
  runNow();
  assert.strictEqual(suggestPrompts.length, 0, 'nothing new, nothing asked');
  const feb = addIdeas('ideaFeb', 'Content Ideas February 2027 - Paman Dedy', 'Dedy - Content Ideas', [ideaHeader,
    ['1', 'x', 'Resep Februari dibahas', 'Short', '', '', '', 'Diusulkan', ''],
    ['2', 'x', 'Tayang lewat link', 'Short', '', '', '', 'Diusulkan', 'https://www.youtube.com/watch?v=febB&t=3s'],
    ['3', 'x', 'Tidak lanjut', 'Short', '', '', '', 'Tidak Dilanjutkan', 'https://youtu.be/febB'],
    ['4', 'x', 'Link orang lain', 'Short', '', '', '', 'Diusulkan', 'https://www.youtube.com/watch?v=FEBb']]);
  files.trkFeb = { id: 'trkFeb', name: 'Campaign Tracker 202702 - Paman Dedy x Malaika Gallery - PUJAKARYA', parent: 'TRK', mime: SHEET_MIME, updated: new Date('2027-02-10T00:00:00Z'), created: new Date(),
    tabs: { 'Campaign Tracker - Februari 2027': [['x'], H18, r('3 Feb 2027', 'YouTube Paman Dedy', 'SHORT VIDEO', 'https://youtu.be/febA', 'Resep Februari', 'ORGANIC', 100, 5, 1, '-', '-'), r('4 Feb 2027', 'YouTube Paman Dedy', 'SHORT VIDEO', 'https://youtu.be/febB', 'Lainnya', 'ORGANIC', 100, 5, 1, '-', '-')] } };
  files.odd = { id: 'odd', name: 'Tracker Maret', parent: 'TRK', mime: SHEET_MIME, updated: new Date(), created: new Date(), tabs: {} };
  files.excel = { id: 'excel', name: 'Content Ideas March 2027 - Paman Dedy.xlsx', parent: 'IDEAS', mime: 'application/vnd.ms-excel', updated: new Date(), created: new Date(), tabs: {} };
  runNow();
  assert.ok(get({ action: 'index', code: code() }).months.some(m => m.ym === '202702'));
  assert.strictEqual(feb[2][7], 'Sudah Tayang', 'same link, other spelling');
  assert.strictEqual(ideaBy('Tayang lewat link').status, 'PUBLISHED');
  assert.strictEqual(ideaBy('Tayang lewat link').executedYm, '202702');
  assert.strictEqual(feb[3][7], 'Tidak Dilanjutkan', 'the team closed this one');
  assert.strictEqual(feb[4][7], 'Diusulkan', 'video ids are case sensitive');
  assert.deepStrictEqual(matches().find(x => x.title === 'Resep Februari dibahas').posts.map(p => p.links[0].url), ['https://youtu.be/febA']);
  const old = suggestPrompts.filter(p => p.ideas.some(i => i.title === 'Dedy video 3 versi lengkap'));
  assert.deepStrictEqual(old.flatMap(p => p.posts.map(x => x.description)).sort(), ['Lainnya', 'Resep Februari'], 'old ideas only meet the new posts');
  const text = lastLog().summary.id;
  assert.ok(text.includes('1 ide ditandai tayang') && /kecocokan ide menunggu konfirmasi/.test(text), text);
  assert.ok(text.includes('"Tracker Maret" (dilewati, nama') && text.includes('.xlsx" (dilewati, bukan Google Sheets)'), text);
  delete files.odd; delete files.excel;
});

test('setMatches (POST): confirm, reject and choose another post', () => {
  const feb = files.ideaFeb.tabs['Dedy - Content Ideas'];
  const nov = files.ideaD.tabs['Dedy - Content Ideas'];
  const feb1 = ideaBy('Resep Februari dibahas');
  const d3 = matches().find(x => x.title === 'Dedy video 3 versi lengkap');
  // confirm one of the suggested posts: status, every platform's link and the month
  let res = postTo({ action: 'setMatches', changes: [{ id: d3.id, published: true, links: [d3.posts[1].links[0].url] }, { id: 'Ixxx', published: true, links: [] }] });
  assert.deepStrictEqual([res.confirmed, res.rejected, res.rows, res.failed.length], [1, 0, 1, 1]);
  assert.strictEqual(nov[1][7], 'Sudah Tayang');
  d3.posts[1].links.forEach(l => assert.ok(nov[1][8].includes(l.url)));
  assert.strictEqual(ideaBy(d3.title).status, 'PUBLISHED');
  assert.ok(ideaBy(d3.title).links.length >= 2);
  assert.ok(!matches().some(x => x.id === d3.id));
  assert.strictEqual(lastLog().trigger, 'IDEAS');
  // reject: gone from the list, sheet untouched, never offered again
  res = postTo({ action: 'setMatches', changes: [{ id: feb1.id, published: false, links: ['https://youtu.be/febA'] }] });
  assert.strictEqual(res.rejected, 1);
  assert.strictEqual(feb[1][7], 'Diusulkan');
  feb[1][5] = 'angle baru';
  const locs = JSON.parse(dataFiles['ideas_locs.json'].content); locs._sync.checked[feb1.id] = 0; dataFiles['ideas_locs.json'].content = JSON.stringify(locs);
  runNow();
  assert.ok(!matches().some(x => x.id === feb1.id), 'rejected for good');
  // adjust: another post than the suggested one; unknown posts are refused
  assert.strictEqual(postTo({ action: 'setMatches', changes: [{ id: feb1.id, published: true, links: ['https://youtu.be/none'] }] }).failed[0].error, 'POST_NOT_FOUND');
  res = postTo({ action: 'setMatches', changes: [{ id: feb1.id, published: true, links: ['https://youtu.be/febB'] }] });
  assert.strictEqual(res.confirmed, 1);
  assert.strictEqual(feb[1][7], 'Sudah Tayang');
  assert.strictEqual(feb[1][8], 'https://youtu.be/febB');
  runNow();
  assert.strictEqual(ideaBy('Resep Februari dibahas').status, 'PUBLISHED', 'read back from the sheet');
  // taken back in the app: the link left in the sheet does not publish it again
  postTo({ action: 'setIdeas', changes: [{ id: feb1.id, status: 'PENDING' }] });
  runNow();
  assert.strictEqual(ideaBy('Resep Februari dibahas').status, 'PENDING');
});

test('matches: Gemini out of quota keeps the run going and tries again next time', () => {
  addIdeas('ideaMar', 'Content Ideas March 2027 - Anya Malaika Gallery', 'Anya - Content Ideas', [['No.', 'Title / Working Title', 'Status', ''], ['1', 'Anya art 4 in detail', 'Proposed', '']]);
  failNextGemini = 99;
  runNow();
  assert.strictEqual(lastLog().status, 'PARTIAL');
  assert.ok(ideaBy('Anya art 4 in detail'));
  failNextGemini = 0;
  runNow();
  assert.strictEqual(lastLog().status, 'SUCCESS');
  const m = matches().find(x => x.title === 'Anya art 4 in detail');
  postTo({ action: 'setMatches', changes: [{ id: m.id, published: true, links: m.posts[0].links.map(l => l.url) }] });
  const tab = files.ideaMar.tabs['Anya - Content Ideas'];
  assert.strictEqual(tab[1][2], 'Completed / Validated');
  assert.ok(tab[1][3].includes(m.posts[0].links[0].url), "Anya's column without a header keeps the links");
  assert.strictEqual(tab[0].length, 4, 'no column added');
  delete files.ideaMar; delete files.ideaFeb; delete files.trkFeb;
  runNow();
});

test('saving while the engine is comparing: goes through, and the update neither loses nor repeats it', () => {
  const tab = addIdeas('ideaBusy', 'Content Ideas January 2027 - Anya Malaika Gallery', 'Anya - Content Ideas', [['No.', 'Title / Working Title', 'Status', 'Post Link'],
    ['1', 'Anya art 5 busy one', 'Proposed', ''], ['2', 'Anya art 6 busy two', 'Proposed', ''], ['3', 'Anya art 7 busy three', 'Proposed', '']]);
  runNow();
  const m = t => matches().find(x => x.title === t);
  const [one, two] = [m('Anya art 5 busy one'), m('Anya art 6 busy two')];
  addIdeas('ideaBusy2', 'Content Ideas February 2027 - Anya Malaika Gallery', 'Anya - Content Ideas', [['No.', 'Title / Working Title', 'Status'], ['1', 'Anya art 8 newcomer', 'Proposed']]);
  let seen = null;
  duringGemini = () => {
    assert.strictEqual(ctx.runJob(), false, 'no second update next to the first');
    seen = postTo({ action: 'setMatches', changes: [{ id: one.id, published: true, links: [one.posts[0].links[0].url] }, { id: two.id, published: false, links: two.posts.flatMap(p => p.links.map(l => l.url)) }] });
  };
  runNow();
  assert.deepStrictEqual([seen.confirmed, seen.rejected], [1, 1]);
  assert.strictEqual(tab[1][2], 'Completed / Validated');
  assert.strictEqual(ideaBy('Anya art 5 busy one').status, 'PUBLISHED');
  assert.ok(!m('Anya art 5 busy one') && !m('Anya art 6 busy two'), 'answers kept');
  assert.ok(m('Anya art 7 busy three') && m('Anya art 8 newcomer'), 'and so is what the engine found');
  assert.ok(!propsMap.JOB && !propsMap.RUN_UNTIL && lockedBy === null);

  // tags saved while Gemini writes about that month
  const post = get({ action: 'month', ym: '202611', code: code() }).posts.find(p => p.link === 'https://youtu.be/d6');
  files.trk11.tabs['Campaign Tracker - November 2026'].find(x => x[5] === 'https://youtu.be/d7')[11] = 999;
  files.trk11.updated = new Date('2026-12-22T00:00:00Z');
  duringGemini = () => { assert.strictEqual(postTo({ action: 'setPostTags', changes: [{ ...post, status: 'PAID' }] }).updated, 1); };
  runNow();
  assert.ok(propsMap.JOB, 'reads that month again in the next execution');
  ctx.runJob();
  assert.ok(!propsMap.JOB);
  const after = get({ action: 'month', ym: '202611', code: code() });
  assert.strictEqual(after.posts.find(p => p.id === post.id).paid, true);
  assert.strictEqual(after.posts.find(p => p.link === 'https://youtu.be/d7').likes, 999);
  postTo({ action: 'setPostTags', changes: [{ ...post, status: 'ORGANIC' }] });

  // an execution that was killed: the watchdog takes over once its time is up
  propsMap.JOB = JSON.stringify({ id: '1', trigger: 'MANUAL', startedAtMs: Date.now(), steps: ['scan'], stepIndex: 0, notes: [], errors: [], aiCalls: 0, stats: {} });
  propsMap.RUN_UNTIL = String(Date.now() + 1000);
  ctx.resumeNow();
  assert.ok(propsMap.JOB && /sedang berjalan/.test(logs[logs.length - 1]));
  propsMap.RUN_UNTIL = String(Date.now() - 1);
  ctx.runJob();
  assert.ok(!propsMap.JOB);

  // new script saved in the middle of a first run: goes on where that run was
  const doc = JSON.parse(dataFiles['ideas_locs.json'].content);
  doc._sync.checked[ideaBy('Anya art 7 busy three').id] = 0;
  dataFiles['ideas_locs.json'].content = JSON.stringify(doc);
  propsMap.JOB = JSON.stringify({ id: '2', trigger: 'MANUAL', startedAtMs: Date.now(), steps: ['scan', 'index', 'ideas', 'index', 'suggest', 'timeline'], stepIndex: 4, notes: [], errors: [], aiCalls: 3, stats: {} });
  suggestPrompts.length = 0;
  ctx.runJob();
  assert.ok(!propsMap.JOB);
  assert.deepStrictEqual([...new Set(suggestPrompts.flatMap(p => p.ideas.map(i => i.title)))], ['Anya art 7 busy three']);
  delete files.ideaBusy; delete files.ideaBusy2;
  runNow();
});

test("Progress Timeline: fills Anya's own sheet from published posts, asks in the sheet, checks the dates", () => {
  const ttId = iso => String(BigInt(Date.parse(iso) / 1000) << 32n);
  const head = ['Week', 'Publish Date', 'Day & Time', 'Content Format', 'Working Title / Topik Konten', 'Hook & Catatan Eksekusi', 'Setor Done?', 'Status Produksi', 'Link Live Post', 'Calendar Event ID'];
  const row = (date, fmt, title, status, link) => ['W', date, '', fmt, title, 'hook', 'FALSE', status, link || '', 'cal'];
  const tab = [['', 'Total'], [], [], head,
    row('01 Dec 2026', 'Short Video', 'Old one', 'Published', 'https://www.instagram.com/p/a2/?x=1'),       // tracker: 2 Dec (and 2 Nov, 2 Sep share the link)
    row('05 Dec 2026', 'Short Video', 'Long TikTok link', 'Published', 'https://www.tiktok.com/@x/video/' + ttId('2026-12-05T10:00:00Z')),
    row('07 Dec 2026', 'Long Video YT', 'Short TikTok link', 'Published', 'https://vt.tiktok.com/zz/'),
    row('08 Dec 2026', 'Short Video', 'Also in ideas', 'Ideation'),
    row('09 Dec 2026', 'Short Video', 'Anya art 9 only here', 'Approved'),
    row('31 Dec 2099', 'Long Video YT', 'Anya art 12 far away', 'Ideation'),
    row('', 'Short Video', 'Anya art 9 only here', 'Ideation'),
    row('', '', '', ''),
    row('', 'Short Video', 'Pasted by hand', 'In Progress', 'https://youtube.com/shorts/tl14'),
  ];
  shortLinks['https://vt.tiktok.com/zz/'] = 'https://www.tiktok.com/@x/video/' + ttId('2026-12-06T20:00:00Z') + '?a=1'; // 7 Dec in Jakarta
  files.timeline = { id: 'timeline', name: 'Progress Timeline - Anya MalaikaGallery', parent: 'ELSEWHERE', mime: SHEET_MIME, updated: new Date(), created: new Date(), tabs: { Chart: [['x']], 'Weekly Schedule & Setor': tab } };
  const dec = (d, desc, id) => [r(`${d} Dec 2026`, 'Instagram Anya', 'SHORT VIDEO', `https://www.instagram.com/reel/${id}/`, desc, 'ORGANIC', 100, 5, 1, 1, 1), r(`${d} Dec 2026`, 'YouTube Anya', 'SHORT VIDEO', `https://youtube.com/shorts/${id}`, desc, 'ORGANIC', 100, 5, 1, '-', '-')];
  const keep = files.trk12.tabs;
  files.trk12.tabs = { 'Campaign Tracker - Desember 2026': [['x'], H18, ...dec(2, 'Old', 'a2'), ...dec(8, 'Idea post', 'tl8'), ...dec(11, 'Anya art 9', 'tl9'), ...dec(13, 'Anya art 9', 'tl13'), ...dec(14, 'Pasted', 'tl14'), ...dec(12, 'Anya art 12', 'tl12')] };
  files.trk12.updated = new Date('2026-12-20T00:00:00Z');
  addIdeas('ideaTl', 'Content Ideas December 2026 - Anya Malaika Gallery', 'Anya - Content Ideas', [['No.', 'Title / Working Title', 'Status', 'Post Link'], ['1', 'Also in ideas', 'Proposed', ''], ['2', 'Anya art 2 open idea', 'Proposed', '']]);
  const C = { status: 7, link: 8, actual: 10, check: 11, suggest: 12, answer: 13 };
  const before = JSON.stringify([get({ action: 'index', code: code() }).folders]);
  suggestPrompts.length = 0;
  runNow();
  assert.strictEqual(lastLog().status, 'SUCCESS', JSON.stringify(lastLog().errors));
  assert.deepStrictEqual(tab[3].slice(9), ['Calendar Event ID', 'Tanggal Tayang', 'Cek Jadwal', 'Saran Tayang', 'Cocok?']);
  assert.deepStrictEqual([tab[4][C.actual], tab[4][C.check]], ['2026-12-02', 'Terlambat 1 hari']);
  assert.strictEqual(tab[5][C.check], 'Sesuai jadwal');
  assert.strictEqual(tab[6][C.check], 'Sesuai jadwal', 'short TikTok link opened, Jakarta date');
  assert.strictEqual(tab[4][C.link], 'https://www.instagram.com/p/a2/?x=1', 'published rows keep their link');
  assert.deepStrictEqual([tab[7][C.status], tab[7][C.suggest] || ''], ['Ideation', ''], 'an open idea is confirmed in the app, not here');
  assert.strictEqual(tab[8][C.status], 'Approved', 'nothing filled in before the answer');
  assert.ok(tab[8][C.suggest].includes('/reel/tl9/') && tab[8][C.suggest].startsWith('2026-12-11'));
  assert.ok(['Belum tayang', 'Belum tayang, lewat jadwal'].includes(tab[8][C.check]));
  assert.strictEqual(tab[9][C.check], 'Belum tayang');
  assert.ok(!tab[10][C.suggest] && !tab[10][C.check], 'undated copy left alone');
  assert.deepStrictEqual([tab[12][C.status], tab[12][C.actual], tab[12][C.check]], ['Published', '2026-12-14', 'Tanpa tanggal rencana']);
  assert.strictEqual(suggestPrompts.filter(p => p.ideas.some(i => i.title === 'Also in ideas' && /^T/.test(i.ideaId))).length, 0);
  assert.strictEqual(JSON.stringify([get({ action: 'index', code: code() }).folders]), before);
  assert.ok(!JSON.stringify([get({ action: 'ideas', code: code() }), get({ action: 'matches', code: code() }), lastLog()]).includes('only here'), 'nothing reaches the app or the website');

  // Tidak: the next best post is offered; an answer next to a suggestion of another row does nothing
  tab[8][C.answer] = 'Tidak';
  [tab[9][C.suggest], tab[9][C.answer]] = [tab[8][C.suggest], 'Ya'];
  postTo({ action: 'setIdeas', changes: [{ id: ideaBy('Also in ideas').id, status: 'PUBLISHED', link: 'https://youtube.com/shorts/tl8' }] });
  runNow();
  assert.ok(tab[8][C.suggest].includes('/reel/tl13/') && tab[8][C.answer] === '' && tab[8][C.status] === 'Approved');
  assert.ok(tab[9][C.status] === 'Ideation' && tab[9][C.suggest].includes('tl12') && tab[9][C.answer] === '');
  assert.deepStrictEqual([tab[7][C.status], tab[7][C.link], tab[7][C.check]], ['Published', 'https://www.instagram.com/reel/tl8/', 'Sesuai jadwal'], 'follows the idea');
  // Ya: status, link of the right platform, date
  tab[8][C.answer] = 'Ya'; tab[9][C.answer] = 'ya';
  runNow();
  assert.deepStrictEqual([tab[8][C.status], tab[8][C.link], tab[8][C.actual], tab[8][C.check], tab[8][C.suggest], tab[8][C.answer]], ['Published', 'https://www.instagram.com/reel/tl13/', '2026-12-13', 'Terlambat 4 hari', '', '']);
  assert.strictEqual(tab[9][C.link], 'https://youtube.com/shorts/tl12', 'long video: YouTube');
  assert.strictEqual(tab[10][C.status], 'Ideation');
  assert.ok(tab.every((x, i) => i < 4 || (x[9] === 'cal' && x[6] === 'FALSE')), 'other columns untouched');
  // nothing changed: nothing asked, nothing rewritten; a broken sheet is reported and doesn't stop the update
  const same = JSON.stringify(tab); suggestPrompts.length = 0;
  runNow();
  assert.strictEqual(JSON.stringify(tab), same);
  assert.strictEqual(suggestPrompts.length, 0);
  tab[3][8] = 'Renamed';
  runNow();
  assert.ok(lastLog().status === 'PARTIAL' && /Progress Timeline/.test(lastLog().errors[0]));
  delete files.timeline; delete files.ideaTl; delete propsMap.TIMELINE_SHEET_ID; files.trk12.tabs = keep; files.trk12.updated = new Date('2026-12-21T00:00:00Z');
  runNow();
});

test('a passing Sheets error: the step is tried again and the update still finishes', () => {
  const real = Sheets.Spreadsheets.get;
  let fails = 1;
  Sheets.Spreadsheets.get = id => { if (/^idea/.test(id) && fails-- > 0) throw new Error('The service is currently unavailable.'); return real(id); };
  ctx.scheduledRun();
  assert.ok(propsMap.JOB && triggers.some(t => t.getHandlerFunction() === 'runJob'), 'waits for another try');
  ctx.runJob();
  assert.ok(!propsMap.JOB);
  assert.strictEqual(lastLog().status, 'SUCCESS');
  // it stays broken: that step is left out, the rest is done
  fails = 99;
  ctx.scheduledRun();
  for (let i = 0; i < 3; i++) { assert.ok(propsMap.JOB); ctx.runJob(); }
  Sheets.Spreadsheets.get = real;
  assert.ok(!propsMap.JOB && lastLog().status === 'PARTIAL' && /^ideas: /.test(lastLog().errors[0]));
});

test('an update that starts while a save holds the lock runs a moment later', () => {
  const real = LockService.getScriptLock;
  LockService.getScriptLock = () => ({ tryLock: () => false, releaseLock: () => {} });
  ctx.scheduledRun();
  LockService.getScriptLock = real;
  assert.ok(propsMap.JOB && triggers.some(t => t.getHandlerFunction() === 'runJob' && t.meta.after === 60000));
  ctx.runJob();
  assert.ok(!propsMap.JOB && lastLog().trigger === 'AUTO');
});

test('Gemini overloaded for hours: the update ends and the numbers are saved', () => {
  let now = Date.now();
  const realFetch = UrlFetchApp.fetch;
  [2, 60].forEach((seconds, n) => {
    files.trk11.updated = new Date(now + 3600000 * (n + 1));
    files.trk11.tabs['Campaign Tracker - November 2026'][2][10] = 700000 + n;
    ctx.clock = () => now;
    vm.runInContext('Date.realNow = Date.realNow || Date.now; Date.now = clock', ctx);
    ctx.Utilities.sleep = ms => { now += ms; };
    UrlFetchApp.fetch = (url, opts) => {
      if (!/generateContent/.test(url)) return realFetch(url, opts);
      now += seconds * 1000;
      return { getResponseCode: () => 503, getContentText: () => 'overloaded' };
    };
    ctx.scheduledRun();
    let runs = 1;
    while (propsMap.JOB && runs < 20) { now += 60000; ctx.runJob(); runs++; }
    vm.runInContext('Date.now = Date.realNow', ctx);
    assert.ok(!propsMap.JOB && runs < 8, seconds + ' s per answer: executions ' + runs);
    assert.strictEqual(lastLog().status, 'PARTIAL');
    assert.ok(get({ action: 'month', ym: '202611', code: code() }).posts.some(p => p.views === 700000 + n));
  });
  UrlFetchApp.fetch = realFetch; ctx.Utilities.sleep = () => {};
  runNow();
  assert.strictEqual(lastLog().status, 'SUCCESS', 'the next update catches up');
});

test('changes beyond 100 in one save are reported as failed, never dropped', () => {
  const id = get({ action: 'ideas', code: code() }).ideas[0].id;
  const many = extra => Array.from({ length: 103 }, (_, i) => ({ id: i < 100 ? id : 'x' + i, ...extra }));
  [['setDecisions', { decision: 'APPROVED' }], ['setIdeas', { status: 'PENDING' }], ['setMatches', { published: false }], ['setPostTags', { status: 'PAID' }]].forEach(([action, extra]) => {
    const late = postTo({ action, changes: many(extra) }).failed.filter(f => f.error === 'TOO_MANY');
    assert.deepStrictEqual(late.map(f => f.id), ['x100', 'x101', 'x102'], action);
  });
});

test('no Gemini key: data still served, run marked PARTIAL-free and AI flag off', () => {
  delete propsMap.GEMINI_API_KEY;
  files.trk11.updated = new Date('2026-12-06T11:00:00Z');
  ctx.rebuildAll();
  const idx = get({ action: 'index', code: code() });
  assert.strictEqual(idx.aiEnabled, false);
  const m = get({ action: 'month', ym: '202611', code: code() });
  assert.ok(m.creators.length === 2 && m.totals.views > 0);
  assert.strictEqual(m.summary.id, 'ID home', 'older AI text is kept when the key is missing');
});

console.log(`\n${passed} e2e tests passed`);
