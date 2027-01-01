// Unit tests for the pure parts of backend/Code.gs. Run: node backend/test/engine.test.js
const fs = require('fs');
const path = require('path');
const vm = require('vm');
const assert = require('assert');

const ctx = { console };
vm.createContext(ctx);
vm.runInContext(fs.readFileSync(path.join(__dirname, '..', 'Code.gs'), 'utf8'), ctx);

let passed = 0;
function test(name, fn) {
  try { fn(); passed++; console.log('ok  -', name); }
  catch (e) { console.error('FAIL-', name, '\n', e); process.exitCode = 1; }
}

// ---------- parsing primitives ----------
test('parseNum_', () => {
  const p = ctx.parseNum_;
  assert.strictEqual(p('1,800'), 1800);
  assert.strictEqual(p('18,740,500'), 18740500);
  assert.strictEqual(p('4329'), 4329);
  assert.strictEqual(p(88625), 88625);
  assert.strictEqual(p('206k'), 206000);
  assert.strictEqual(p('26,6k'), 26600);
  assert.strictEqual(p('3.7M'), 3700000);
  assert.strictEqual(p('1.2 jt'), 1200000);
  assert.strictEqual(p('1.234.567'), 1234567);
  assert.strictEqual(p('-'), null);
  assert.strictEqual(p(''), null);
  assert.strictEqual(p('N/A'), null);
  assert.strictEqual(p(null), null);
  assert.strictEqual(p('0'), 0);
});

test('parseDate_', () => {
  const d = ctx.parseDate_;
  assert.strictEqual(d('1 Nov 2026'), '2026-11-01');
  assert.strictEqual(d('2 Dec 2026'), '2026-12-02');
  assert.strictEqual(d('16 Okt 2026'), '2026-10-16');
  assert.strictEqual(d('2026-10-01'), '2026-10-01');
  assert.strictEqual(d('5/12/2026'), '2026-12-05');
  assert.strictEqual(d(46357), '2026-12-01'); // Sheets serial
  assert.strictEqual(d(''), null);
});

test('parseChannel_', () => {
  const c = ctx.parseChannel_;
  assert.deepStrictEqual(JSON.parse(JSON.stringify(c('Instagram Paman Dedy'))), { creator: 'DEDY', platform: 'IG', sub: null });
  assert.deepStrictEqual(JSON.parse(JSON.stringify(c('YouTube Anya'))), { creator: 'ANYA', platform: 'YT', sub: null });
  assert.deepStrictEqual(JSON.parse(JSON.stringify(c('TikTok Anya'))), { creator: 'ANYA', platform: 'TT', sub: null });
  assert.deepStrictEqual(JSON.parse(JSON.stringify(c('YT Malaika Gallery'))), { creator: 'ANYA', platform: 'YT', sub: null });
  assert.deepStrictEqual(JSON.parse(JSON.stringify(c('Partner Channel', 'https://www.tiktok.com/@infinixid', 'https://vt.tiktok.com/x'))), { creator: null, platform: 'PARTNER', sub: 'TT' });
  assert.deepStrictEqual(JSON.parse(JSON.stringify(c('Partner Channel (Paman Dedy)', 'https://www.tiktok.com/@infinixid', ''))), { creator: 'DEDY', platform: 'PARTNER', sub: 'TT' });
});

test('parseType_', () => {
  const t = ctx.parseType_;
  assert.strictEqual(t('STORY'), 'STORY');
  assert.strictEqual(t('SHORT VIDEO'), 'SHORT_VIDEO');
  assert.strictEqual(t('LONG VIDEO'), 'LONG_VIDEO');
  assert.strictEqual(t('CAROUSEL'), 'CAROUSEL');
  assert.strictEqual(t('LIVE SESSION'), 'LIVE');
  assert.strictEqual(t(''), 'OTHER');
});

// ---------- tracker fixture (real November rows, trimmed) ----------
const H18 = ['POST DATE', 'CHANNEL', 'PROFILE LINK', 'CURRENT FOLLOWERS/SUBSCRIBERS', 'POST TYPE', 'POST LINK', 'SCREENSHOT (PROOF OF PUBLICATION)', 'CONTENT DESCRIPTION', 'COLLAB POST WITH\n(INSTAGRAM/TIKTOK)', 'METRIC STATUS', 'METRIC\nTOTAL VIEWS', 'METRIC\nTOTAL LIKES', 'METRIC\nTOTAL COMMENTS', 'METRIC\nTOTAL REPOST & SHARES', 'METRIC\nTOTAL SAVES', 'ENGAGEMENT RATE', 'SENTIMENT/FEEDBACK', 'KESIMPULAN'];
const IGA = 'https://www.instagram.com/malaikagallery';
const IGD = 'https://www.instagram.com/dedyirvan';
function row(date, ch, prof, fol, type, link, desc, collab, status, v, l, c, s, sv) {
  return [date, ch, prof, fol, type, link, '', desc, collab || '', status || '', v, l, c, s, sv];
}
const nov = [
  ['', '', '', '', '', '', '', '', '', '', '18,740,500', '128,070', '6,499', '9,789', '9,582'],
  H18,
  row('1 Nov 2026', 'Instagram Anya', IGA, '19,500', 'STORY', '', 'Momen Comifuro', '', 'ORGANIC'),
  row('1 Nov 2026', 'Instagram Anya', IGA, '19,500', 'STORY', '', 'Momen Comifuro', '', 'ORGANIC'),
  row('1 Nov 2026', 'YouTube Anya', 'https://youtube.com/@malaika_gallery', '3,830', 'SHORT VIDEO', 'https://youtube.com/shorts/a1', 'Sketsa Nilou', '', 'ORGANIC', '1,800', '71', '6', '-', '-'),
  row('1 Nov 2026', 'TikTok Paman Dedy', 'https://www.tiktok.com/@dedy.irvan', '199,400', 'SHORT VIDEO', 'https://vt.tiktok.com/d1/', 'HP acara Apple', '', 'ORGANIC', '64,800', '3,013', '64', '27', '64'),
  row('2 Nov 2026', 'TikTok Anya', 'https://www.tiktok.com/@malaika_gallery', '21,400', 'SHORT VIDEO', 'https://vt.tiktok.com/a2/', 'Cosplay Sakamoto Days', '', 'ORGANIC', '1,181', '129', '11', '2', '11'),
  row('2 Nov 2026', 'YouTube Anya', 'https://youtube.com/@malaika_gallery', '3,830', 'SHORT VIDEO', 'https://youtube.com/shorts/a3', 'Humor menggambar', '', 'ORGANIC', '1,800', '95', '5', '-', '-'),
  row('2 Nov 2026', 'YouTube Paman Dedy', 'https://youtube.com/@dedy_irvan', '90,600', 'LONG VIDEO', 'https://youtu.be/d2', 'Industri gadget', '', 'ORGANIC', '88,625', '726', '102', '-', '-'),
  row('23 Nov 2026', 'TikTok Paman Dedy', 'https://www.tiktok.com/@dedy.irvan', '200,800', 'SHORT VIDEO', 'https://vt.tiktok.com/d3/', 'Saturasi warna', '', 'ORGANIC', '20,200', '1,718', '60', '31', '193'),
  row('23 Nov 2026', 'Instagram Paman Dedy', IGD, '211,000', 'SHORT VIDEO', 'https://www.instagram.com/reel/d4/', 'Saturasi warna', '', 'ORGANIC', '27,500', '1,631', '48', '131', '230'),
  row('24 Nov 2026', 'YouTube Paman Dedy', 'https://youtube.com/@dedy_irvan', '94,400', 'SHORT VIDEO', 'https://youtube.com/shorts/d5', 'Hotel Bandung', '', 'ORGANIC', '1,400', '32', '0', '-', '-'),
  row('24 Nov 2026', 'YouTube Paman Dedy', 'https://youtube.com/@dedy_irvan', '94,500', 'LONG VIDEO', 'https://youtu.be/d6', 'Polytron', '', 'ORGANIC', '23,015', '134', '78', '-', '-'),
  row('24 Nov 2026', 'YouTube Anya', 'https://youtube.com/@malaika_gallery', '3,970', 'LONG VIDEO', 'https://youtu.be/a4', 'Q&A seniman', '', 'ORGANIC', '117', '9', '5', '-', '-'),
  row('25 Nov 2026', 'Partner Channel', 'https://www.tiktok.com/@infinixid', '3,900,000', 'LIVE SESSION', 'https://vt.tiktok.com/p1/', 'Bintang tamu live Infinix'),
  row('25 Nov 2026', 'Instagram Paman Dedy', IGD, '211,000', 'SHORT VIDEO', 'https://www.instagram.com/reel/d7/', 'Huawei boosted', '', 'PAID BOOST', '900,000', '4,000', '100', '50', '20'),
  row('26 Nov 2026', 'YouTube Paman Dedy', 'https://youtube.com/@dedy_irvan', '94,700', 'LONG VIDEO', 'https://youtu.be/d8', 'Nanometer prosesor'),
  row('26 Nov 2026', 'Instagram Paman Dedy', IGD, '211,000', 'STORY', '', 'Story biasa'),
  ['', '', '', '', '', '', '', '', '', '', '', '', '', '', '']
];

test('tracker parse: counts, stories, pending, partner, links', () => {
  const parsed = ctx.parseTrackerValues_(nov, '202611');
  assert.ok(parsed);
  assert.strictEqual(parsed.headerRow, 1);
  assert.strictEqual(parsed.posts.length, 16);
  const stories = parsed.posts.filter(p => p.type === 'STORY');
  assert.strictEqual(stories.length, 3);
  stories.forEach(s => { assert.strictEqual(s.link, null); assert.strictEqual(s.views, null); assert.strictEqual(s.er, null); });
  const pending = parsed.posts.filter(p => p.pending);
  assert.strictEqual(pending.length, 2); // partner live + nanometer YT
  const yt = parsed.posts.find(p => p.link === 'https://youtube.com/shorts/a1');
  assert.strictEqual(yt.shares, null);
  assert.strictEqual(yt.eng, 77);
  assert.strictEqual(yt.er, 4.28); // matches sheet's ENGAGEMENT RATE column
  const tt = parsed.posts.find(p => p.link === 'https://vt.tiktok.com/d1/');
  assert.strictEqual(tt.er, 4.89);
  assert.strictEqual(parsed.sheetTotals.views, 18740500);
  const partner = parsed.posts.find(p => p.platform === 'PARTNER');
  assert.strictEqual(partner.creator, null);
  assert.strictEqual(partner.sub, 'TT');
  assert.strictEqual(parsed.posts.find(p => p.desc === 'Huawei boosted').paid, true);
});

test('month model: totals exclude stories/partner, rankings per platform disjoint', () => {
  const parsed = ctx.parseTrackerValues_(nov, '202611');
  const m = ctx.buildMonthModel_('202611', parsed.posts, { sheetUrl: 'u', fileName: 'f', sheetTotals: parsed.sheetTotals });
  assert.strictEqual(m.labelId, 'November 2026');
  assert.strictEqual(m.unassigned.length, 1);
  const dedy = m.creators.find(c => c.key === 'DEDY');
  const anya = m.creators.find(c => c.key === 'ANYA');
  assert.strictEqual(dedy.volume.total.STORY, 1);
  assert.strictEqual(anya.volume.total.STORY, 2);
  assert.strictEqual(anya.metrics.total.contents, 4);
  assert.strictEqual(anya.metrics.total.views, 1800 + 1181 + 1800 + 117);
  const anyaYt = anya.metrics.byPlatform.find(b => b.platform === 'YT').metrics;
  assert.strictEqual(anyaYt.shares, null, 'YouTube shares stay "-" (null)');
  assert.strictEqual(anyaYt.saves, null);
  const dedyYt = dedy.metrics.byPlatform.find(b => b.platform === 'YT').metrics;
  assert.strictEqual(dedyYt.contents, 4);
  assert.strictEqual(dedyYt.pending, 1);
  assert.strictEqual(dedyYt.measured, 3);
  // Rankings never overlap and only contain measurable posts of that platform
  m.creators.forEach(c => c.rankings.forEach(r => {
    const overlap = r.top.filter(id => r.bottom.includes(id));
    assert.strictEqual(overlap.length, 0);
    r.top.concat(r.bottom).forEach(id => {
      const p = m.posts.find(x => x.id === id);
      assert.strictEqual(p.platform, r.platform);
      assert.notStrictEqual(p.type, 'STORY');
      assert.ok(p.er !== null);
    });
    r.top.concat(r.bottom).forEach(id => assert.strictEqual(m.posts.find(x => x.id === id).paid, false, 'organic only'));
    r.top.forEach(id => assert.ok(m.posts.find(x => x.id === id).er >= r.avgEr - 0.75));
    r.bottom.forEach(id => assert.ok(m.posts.find(x => x.id === id).er <= r.avgEr + 0.75));
  }));
  // IG Dedy average ER uses organic posts only (paid boost excluded from benchmark)
  const igRank = dedy.rankings.find(r => r.platform === 'IG');
  const organicIg = m.posts.find(p => p.desc === 'Saturasi warna' && p.platform === 'IG');
  assert.strictEqual(igRank.avgEr, organicIg.er);
  // organic vs paid split (holistic total kept)
  const igTot = dedy.metrics.byPlatform.find(b => b.platform === 'IG').metrics;
  assert.strictEqual(igTot.paidBoost.contents, 1);
  assert.strictEqual(igTot.paidBoost.views, 900000);
  assert.strictEqual(igTot.organic.views, 27500);
  assert.strictEqual(igTot.views, 927500);
  assert.strictEqual(igTot.organic.stories, 1);
  assert.ok(igTot.paidBoost.overallEr !== null && igTot.organic.overallEr > igTot.paidBoost.overallEr);
  // public month has no internal fields
  const pub = ctx.publicMonth_(m);
  assert.ok(!Object.keys(pub.posts[0]).some(k => k.startsWith('_')));
});

test('ranking: ±0.75 gap, paid never featured, no overlap', () => {
  const mk = (id, er, views, paid) => ({ id, type: 'SHORT_VIDEO', paid: !!paid, _measurable: true, er, views, eng: views * er / 100 });
  const posts = [mk('a', 5.0, 1000), mk('b', 4.0, 5000), mk('c', 3.4, 9000), mk('d', 2.0, 200), mk('e', 3.9, 300), mk('p', 9.9, 99999, true)];
  const r = ctx.rankPlatform_(posts); // organic avg = 3.66
  assert.strictEqual(r.basis, 'ORGANIC');
  assert.strictEqual(r.poolSize, 5);
  assert.ok(!r.top.includes('p') && !r.bottom.includes('p'));
  assert.deepStrictEqual(Array.from(r.top), ['c', 'b', 'a']); // c is 0.26 below avg but within the gap, and has the most reach
  assert.deepStrictEqual(Array.from(r.bottom), ['d', 'e']);
});

test('stale duplicate tab loses to the real tab', () => {
  const stale = nov.map((r, i) => (i < 2 ? r : r.slice(0, 10)));
  const a = ctx.scoreTrackerParse_(ctx.parseTrackerValues_(nov, '202609'));
  const b = ctx.scoreTrackerParse_(ctx.parseTrackerValues_(stale, '202609'));
  assert.ok(a > b);
});

test('header drift: August layout without METRIC STATUS / ER', () => {
  const H16 = ['POST DATE', 'CHANNEL', 'PROFILE LINK', 'CURRENT FOLLOWERS/SUBSCRIBERS', 'POST TYPE', 'POST LINK', 'SCREENSHOT (PROOF OF PUBLICATION)', 'CONTENT DESCRIPTION', 'COLLAB POST WITH\n(INSTAGRAM/TIKTOK)', 'METRIC\nTOTAL VIEWS', 'METRIC\nTOTAL LIKES', 'METRIC\nTOTAL COMMENTS', 'METRIC\nTOTAL REPOST & SHARES', 'METRIC\nTOTAL SAVES', 'SENTIMENT/FEEDBACK', 'KESIMPULAN'];
  const aug = [['', '', '', '', '', '', '', '', '', '18,127,430'], H16,
    ['1 Aug 2026', 'TikTok Paman Dedy', 'https://www.tiktok.com/@dedy.irvan', '192,500', 'LONG VIDEO', 'https://vt.tiktok.com/x/', '', 'Fold8 12 masalah', '-', '120,800', '4329', '251', '207', '550', 'Poin positif...', 'Kesimpulan...']];
  const p = ctx.parseTrackerValues_(aug, '202608');
  assert.strictEqual(p.posts[0].views, 120800);
  assert.strictEqual(p.posts[0].saves, 550);
  assert.strictEqual(p.posts[0].collab, null);
  assert.strictEqual(p.posts[0].paid, false);
  assert.strictEqual(p.posts[0]._sentiment, 'Poin positif...');
});

test('per-creator AI input contains only that creator; applyMonthAi_ validates ids', () => {
  const parsed = ctx.parseTrackerValues_(nov, '202611');
  const m = ctx.buildMonthModel_('202611', parsed.posts, { sheetUrl: 'u', fileName: 'f', sheetTotals: parsed.sheetTotals });
  const dIn = ctx.buildCreatorAiInput_(m, 'DEDY', false);
  const aIn = ctx.buildCreatorAiInput_(m, 'ANYA', true);
  assert.strictEqual(dIn.creator.key, 'DEDY');
  assert.ok(!dIn.bothCreatorsForHomeSummary);
  assert.ok(aIn.bothCreatorsForHomeSummary && aIn.bothCreatorsForHomeSummary.length === 2);
  dIn.creator.topPosts.concat(dIn.creator.bottomPosts).forEach(p => assert.ok(m.posts.find(x => x.id === p.postId).creator === 'DEDY'));
  const anyId = dIn.creator.topPosts.concat(dIn.creator.bottomPosts)[0].postId;
  const bi = { id: 'x', en: 'y' };
  ctx.applyMonthAi_(m, {
    DEDY: { creatorSummary: bi, insights: [{ postId: anyId, what: bi, why: bi, tip: bi }, { postId: 'bogus', what: bi, why: bi, tip: bi }] },
    ANYA: { creatorSummary: bi, homeSummary: { id: 'home', en: 'home' }, insights: [{ postId: anyId, what: bi, why: bi, tip: bi }] },
  });
  assert.strictEqual(m.summary.id, 'home');
  assert.strictEqual(m.insights.length, 1, 'bogus ids and cross-creator ids dropped');
  assert.ok(ctx.creatorAiPrompt_(aIn, true).includes('homeSummary'));
  assert.ok(!ctx.creatorAiPrompt_(dIn, false).includes('homeSummary'));
  assert.deepStrictEqual(Array.from(ctx.creatorAiSchema_(true).required), ['creatorSummary', 'insights', 'homeSummary']);
});

test('the AI gets one ER per metrics block: total engagement / total views', () => {
  const m = ctx.aiMetrics_({ views: 1000, avgEr: 9, overallEr: 2, organic: { avgEr: 8, overallEr: 3 }, paidBoost: null });
  assert.deepStrictEqual(JSON.parse(JSON.stringify(m)), { views: 1000, erPct: 2, organic: { erPct: 3 }, paidBoost: null });
});

test('versusLastMonth compares organic views per day, never Paid Boost', () => {
  const month = (ym, generatedAt, organicViews, lastDay) => ({
    ym, labelEn: ym, generatedAt,
    posts: [{ type: 'SHORT_VIDEO', views: 1, date: `${ym.slice(0, 4)}-${ym.slice(4)}-${lastDay}` }, { type: 'SHORT_VIDEO', views: null, date: `${ym.slice(0, 4)}-${ym.slice(4)}-28` }],
    creators: [{ key: 'DEDY', metrics: { total: { views: 99999999, organic: { views: organicViews, measured: 10, avgEr: 2 } } } }]
  });
  const nov = month('202611', '2026-12-08T10:00:00+07:00', 3000000, '15');
  const dec = month('202612', '2026-12-28T10:00:00+07:00', 1000000, '20');
  assert.strictEqual(ctx.daysCovered_(nov), 30, 'a finished month counts in full');
  assert.strictEqual(ctx.daysCovered_(dec), 20, 'a running month counts up to the last measured post');
  const v = ctx.versusLastMonth_(dec, nov, 'DEDY');
  assert.strictEqual(v.direction, 'down');
  assert.strictEqual(v.viewsPerDayChangePct, 50);
  assert.strictEqual(ctx.versusLastMonth_(dec, null, 'DEDY'), null);
  assert.strictEqual(ctx.versusLastMonth_(month('202612', '2026-12-04T10:00:00+07:00', 1000, '03'), nov, 'DEDY'), null, 'too early to judge');
});

test('thinking config per model family', () => {
  assert.deepStrictEqual(JSON.parse(JSON.stringify(ctx.thinkingConfigFor_('gemini-2.5-flash'))), { thinkingBudget: 0 });
  assert.deepStrictEqual(JSON.parse(JSON.stringify(ctx.thinkingConfigFor_('gemini-3.8-flash'))), { thinkingLevel: 'low' });
  assert.strictEqual(ctx.thinkingConfigFor_('gemini-flash-latest'), null);
});

// ---------- ideas ----------
test('idea file/tab selection', () => {
  const meta = ctx.ideaFileMeta_('Content Ideas October 2026 - Anya Malaika Gallery', '202610');
  assert.deepStrictEqual(JSON.parse(JSON.stringify(meta)), { creators: ['ANYA'], ym: '202610', named: true });
  assert.strictEqual(ctx.ideaFileMeta_('Paman_Dedy_Anya_70_Content_Ideas', '202609').ym, '202609');
  assert.deepStrictEqual(Array.from(ctx.ideaFileMeta_('Paman_Dedy_Anya_70_Content_Ideas', '202609').creators), ['DEDY', 'ANYA']);
  assert.strictEqual(ctx.ideaFileMeta_('Paman_Dedy_Anya_70_Content_Ideas', '202609').named, false);
  assert.strictEqual(ctx.ideaFileMeta_('August 2026 - Paman Dedy Content Ideas', '202607').ym, '202608');
  assert.strictEqual(ctx.ideaTabEligible_('Dedy - Content Ideas', ['ANYA']), null); // Dedy tab inside Anya file
  assert.strictEqual(ctx.ideaTabEligible_('Anya - Content Ideas', ['ANYA']), 'ANYA');
  assert.strictEqual(ctx.ideaTabEligible_('Copy of Dedy - 100 Content Ideas', ['DEDY']), null);
  assert.strictEqual(ctx.ideaTabEligible_('Dedy - 100 Content Ideas', ['DEDY']), 'DEDY');
  assert.strictEqual(ctx.ideaTabEligible_('Price Range iPhone 18 Pro', ['DEDY']), null);
  assert.strictEqual(ctx.ideaTabEligible_('Idea KPI Monitor', ['DEDY']), null);
  assert.strictEqual(ctx.ideaTabEligible_('Paman Dedy Ideas', ['DEDY']), 'DEDY');
  assert.strictEqual(ctx.ideaTabEligible_('Anya - Short Videos Backlog', ['ANYA']), null);
});

test('sheet status classification (never auto-reject)', () => {
  const c = ctx.classifySheetStatus_;
  assert.strictEqual(c('Diusulkan', 'Diusulkan: Dialokasikan sebagai cadangan pipeline'), 'PENDING');
  assert.strictEqual(c('Tervalidasi', 'Tervalidasi (Akurat Sesuai): Dieksekusi 19 Okt'), 'PUBLISHED');
  assert.strictEqual(c('Tervalidasi', 'Tervalidasi (Sedikit Penyesuaian): Dieksekusi 17 Okt'), 'ADAPTED');
  assert.strictEqual(c('', 'Completely Overhauled / Reversed — Inverted in execution'), 'ADAPTED');
  assert.strictEqual(c('', 'Accurately Aligned — Validated through ...'), 'PUBLISHED');
  assert.strictEqual(c('Proposed', 'Recommended for Next Cycle — Ready for rapid execution'), 'PENDING');
  assert.strictEqual(c('Scheduled (Dec 2026)', 'High-relatability content'), 'PENDING');
  assert.strictEqual(c('Ditolak', ''), 'REJECTED');
  assert.strictEqual(c('Published', ''), 'PUBLISHED');
  assert.strictEqual(c('Adapted', 'https://youtu.be/x'), 'ADAPTED');
  assert.strictEqual(c('Diusulkan', 'Tervalidasi (Akurat Sesuai)'), 'PENDING', 'Status column wins');
  assert.strictEqual(c('', 'Tervalidasi (Akurat Sesuai): Dieksekusi 19 Okt'), 'PUBLISHED', 'legacy rows with blank Status');
  assert.deepStrictEqual(Array.from(ctx.extractUrls_('Tayang: https://youtu.be/abc?si=1, https://vt.tiktok.com/Z/')), ['https://youtu.be/abc?si=1', 'https://vt.tiktok.com/Z/']);
  assert.strictEqual(ctx.normUrl_('https://www.YouTube.com/shorts/x?si=9'), 'youtube.com/shorts/x');
});

test('creator-specific Published words: Dedy "Disetujui", Anya "Completed / Validated"', () => {
  const c = ctx.classifySheetStatus_;
  assert.strictEqual(c('Disetujui', 'https://youtu.be/x', 'DEDY'), 'PUBLISHED');
  assert.strictEqual(c('Disetujui', '', 'DEDY'), 'PUBLISHED');
  assert.strictEqual(c('Sudah Tayang', '', 'DEDY'), 'PUBLISHED');
  assert.strictEqual(c('Diusulkan', 'Tervalidasi (Akurat Sesuai)', 'DEDY'), 'PENDING');
  assert.strictEqual(c('Belum disetujui', '', 'DEDY'), 'PENDING');
  assert.strictEqual(c('Disetujui', '', 'ANYA'), 'PENDING', 'only Dedy uses this word for Published');
  assert.strictEqual(c('Completed / Validated', '', 'ANYA'), 'PUBLISHED');
  assert.strictEqual(c('Completed / Validated', '[Eval: Slightly Adjusted — Adapted into ...]', 'ANYA'), 'PUBLISHED');
  assert.strictEqual(c('Scheduled (Dec 2026)', '', 'ANYA'), 'PENDING');
  assert.strictEqual(c('Proposed', '', 'ANYA'), 'PENDING');
  assert.strictEqual(ctx.classifyDecision_('Disetujui'), 'APPROVED', 'the client decision keeps its own meaning');
});

test('post links in Anya\'s "Strategic Rationale" are picked up, its text and Reference Link are not', () => {
  const rows = ctx.parseIdeaValues_([
    ['No.', 'Rubric / Series', 'Title / Working Title', 'Format', 'Reference Link', 'Angle / Hook', 'Production Notes', 'Status', 'Strategic Rationale'],
    ['1', 'Anatomy', 'Torso Twist Hack', 'Shorts / Reel', 'https://www.youtube.com/watch?v=ref', 'angle', 'notes', 'Completed / Validated', 'Instagram: https://www.instagram.com/reel/A/?x=1 \nTikTok: https://vt.tiktok.com/B/'],
    ['2', 'Anatomy', 'Road to Comifuro', 'Shorts / Reel', '-', 'angle', 'notes', 'Completed / Validated', 'Builds the arc. [Eval: Slightly Adjusted — ...]'],
  ], 'ANYA', '202610', { name: 'Oct', url: 'o' });
  assert.deepStrictEqual(Array.from(rows, r => r.sheetClass), ['PUBLISHED', 'PUBLISHED']);
  assert.deepStrictEqual(Array.from(rows[0].sheetLinks), ['https://www.instagram.com/reel/A/?x=1', 'https://vt.tiktok.com/B/']);
  assert.strictEqual(rows[0].sheetResult, null);
  assert.strictEqual(rows[1].sheetLinks.length, 0);
});

test('reference links are sent for every status, apart from the post links', () => {
  const hdr = ['No.', 'Judul / Working Title', 'Basis / Turunan', 'Angle / Hook', 'Catatan Produksi & Perangkat', 'Referensi Gambar', 'Status', 'Hasil Pertimbangan / Link Tayang'];
  const rows = ctx.parseIdeaValues_([hdr,
    ['1', 'Harga RAM naik terus', 'x', 'y'.repeat(500) + ' https://www.gwi.com/blog/bnpl', '[Footage: data - https://tech.yahoo.com/a-1.html] Sajikan.', 'https://cdn.x.com/a.PNG?s=1, https://x.com/b.mp4', 'Disetujui', 'https://youtu.be/post'],
    ['2', 'Belum tayang sama sekali', 'https://www.instagram.com/harrison.how/', '-', '-', '-', 'Diusulkan', ''],
    ['3', 'Tidak ada referensi', '-', '-', 'Link: https://www.instagram.com/reel/A/', '', 'Sudah Tayang', ''],
  ], 'DEDY', '202610', { name: 'Oct', url: 'o' });
  const out = Array.from(rows, r => JSON.parse(JSON.stringify(ctx.resolveSheetIdea_(r, {}))));
  assert.deepStrictEqual(out[0].links, [{ platform: 'YT', url: 'https://youtu.be/post' }]);
  assert.deepStrictEqual(out[0].refs, [
    { platform: null, kind: 'LINK', host: 'gwi.com', url: 'https://www.gwi.com/blog/bnpl' },
    { platform: null, kind: 'LINK', host: 'tech.yahoo.com', url: 'https://tech.yahoo.com/a-1.html' },
    { platform: null, kind: 'IMAGE', host: 'cdn.x.com', url: 'https://cdn.x.com/a.PNG?s=1' },
    { platform: null, kind: 'VIDEO', host: 'x.com', url: 'https://x.com/b.mp4' },
  ]);
  assert.strictEqual(out[1].status, 'PENDING');
  assert.deepStrictEqual(out[1].refs.map(r => r.platform), ['IG']);
  assert.deepStrictEqual([out[2].links.length, out[2].refs.length], [1, 0], 'a post link in the notes is still a post link');
  const copy = Object.assign({}, rows[1], { refLinks: ['https://youtu.be/ref', rows[1].refLinks[0]] });
  assert.deepStrictEqual(Array.from(ctx.dedupeIdeas_([rows[1], copy])[0].refLinks), ['https://www.instagram.com/harrison.how/', 'https://youtu.be/ref']);
});

test('ideas: the "YouTube Shop Tag / Gear" column becomes a list of items', () => {
  const rows = ctx.parseIdeaValues_([
    ['No.', 'Judul / Working Title', 'Status', 'Hasil Pertimbangan / Link Tayang', 'YouTube Shop Tag / Gear'],
    ['1', 'Texture test', 'Diusulkan', '', 'iPad Pro, Procreate , Xiaomi 18 Pro Max\nipad pro'],
    ['2', 'Kit dalam kurung', 'Diusulkan', '', 'Lampu (key, fill), Tripod; https://shop.id/x'],
    ['3', 'Tidak diisi', 'Diusulkan', '', '-'],
    ['4', 'Kosong sama sekali', 'Diusulkan'],
  ], 'DEDY', '202701', { name: 'f', url: 'u' });
  const gear = Array.from(rows, r => Array.from(ctx.resolveSheetIdea_(r, {}).gear));
  assert.deepStrictEqual(gear, [['iPad Pro', 'Procreate', 'Xiaomi 18 Pro Max'], ['Lampu (key, fill)', 'Tripod'], [], []]);
  const old = Object.assign({}, rows[0], { gear: [] });
  assert.deepStrictEqual(Array.from(ctx.dedupeIdeas_([old, rows[0]])[0].gear), gear[0], 'the copy that lists gear wins');
});

test('ideas: reference links without https, and post links under a blank header', () => {
  const rows = ctx.parseIdeaValues_([
    ['Title', 'Reference Link', 'Production Notes', 'Status', 'Strategic Rationale', ''],
    ['Brush texture', 'domestika.org/en/blog/14410-5', 'Use Procreate 5.4.15 or site.com/x', 'Proposed', '', ''],
    ['Two links', 'youtu.be/RgeA0r292Gw, www.behance.net/a+b', '', 'Proposed', '', ''],
    ['No link', 'Originally posted as an Instagram Story on Dec 21, 2026', '', 'Proposed', '', ''],
    ['Pose tools', 'https://community.wacom.com/poses/', '', 'Completed / Validated', '', 'Instagram (13 Sep 2026): https://www.instagram.com/reel/A/ \nTikTok: https://vt.tiktok.com/B/'],
    ['Not live yet', '-', '', 'Proposed', '', 'https://vt.tiktok.com/C/'],
  ], 'ANYA', '202701', { name: 'f', url: 'u' });
  const refs = i => Array.from(rows[i].refLinks);
  assert.deepStrictEqual(refs(0), ['https://domestika.org/en/blog/14410-5'], 'only the reference column is read loosely');
  assert.deepStrictEqual(refs(1), ['https://youtu.be/RgeA0r292Gw', 'https://www.behance.net/a+b']);
  assert.deepStrictEqual(refs(2), []);
  assert.deepStrictEqual(refs(3), ['https://community.wacom.com/poses/']);
  assert.deepStrictEqual(refs(4), ['https://vt.tiktok.com/C/']);
  const out = ctx.resolveSheetIdea_(rows[3], {});
  assert.deepStrictEqual(Array.from(out.links, l => l.platform), ['IG', 'TT']);
  assert.deepStrictEqual(Array.from(out.refs, r => r.host), ['community.wacom.com']);
});

test('ideas: same month merges with the executed status, a repeat in a later month counts there too', () => {
  const hdr = ['No.', 'Rubrik / Series', 'Judul / Working Title', 'Format', 'Basis / Turunan', 'Angle / Hook', 'Catatan Produksi', 'Status', 'Hasil Pertimbangan'];
  const oct = [hdr, ['1', 'Bedah Masalah', '15 Catatan Kritis iPhone 18 Pro', 'Long-form', 'x', 'angle', 'notes', 'Tervalidasi', 'Tervalidasi (Akurat Sesuai): Dieksekusi 19 Okt']];
  const nov2 = [hdr, ['1', 'Bedah Masalah', '15 Catatan Kritis iPhone 18 Pro', 'Long-form', 'x', 'angle', 'notes', 'Diusulkan', '']];
  const dec = [['PAMAN DEDY — CONTENT IDEATION BANK'], ['Total', '', '100'], [], ['No.', 'Rubrik / Series', 'Judul / Working Title', 'Format', 'Sisi Persona', 'Basis / Turunan', 'Angle / Hook', 'Catatan Produksi & Perangkat', 'Status', 'Hasil Pertimbangan / Link Tayang'],
    ['1', 'Bedah Masalah', '12 Catatan Kritis vivo X500', 'Long-form', 'Tech', 'Rilis', 'angle', 'notes', 'Diusulkan', '']];
  const a = ctx.parseIdeaValues_(nov2, 'DEDY', '202611', { name: 'Nov', url: 'n' });
  const b = ctx.parseIdeaValues_(oct, 'DEDY', '202610', { name: 'Oct', url: 'o' });
  const d = ctx.parseIdeaValues_(dec, 'DEDY', '202612', { name: 'Dec', url: 'd' });
  assert.strictEqual(d.length, 1);
  assert.strictEqual(d[0].title, '12 Catatan Kritis vivo X500');
  const all = ctx.dedupeIdeas_(a.concat(b, d));
  assert.strictEqual(all.length, 3);
  const iphone = ym => all.find(x => /iPhone/.test(x.title) && x.proposedYm === ym);
  assert.strictEqual(iphone('202610').sheetClass, 'PUBLISHED');
  assert.strictEqual(iphone('202611').sheetClass, 'PENDING', "each month keeps its own sheet's status");
  assert.strictEqual(new Set(all.map(x => x.id)).size, 3);
  assert.strictEqual(iphone('202610').id, 'I' + ctx.simpleHash_('DEDY|' + ctx.normTitle_('15 Catatan Kritis iPhone 18 Pro')), 'the first month keeps the old id');
  assert.strictEqual(ctx.dedupeIdeas_(b.concat(a, d)).find(x => x.proposedYm === '202611').id, iphone('202611').id, 'ids do not depend on file order');
  // copies inside one month still merge
  const again = ctx.parseIdeaValues_(oct, 'DEDY', '202611', { name: 'Nov copy', url: 'n2' });
  const same = ctx.dedupeIdeas_(a.concat(again));
  assert.strictEqual(same.length, 1);
  assert.strictEqual(same[0].sheetClass, 'PUBLISHED');
});

test('resolveIdea_: AI cannot reject; sheet marks win; links from matched groups', () => {
  const groups = { G1: { gid: 'G1', ym: '202611', links: [{ platform: 'YT', url: 'https://youtu.be/x' }] } };
  const pendingIdea = { id: 'I1', creator: 'DEDY', proposedYm: '202610', title: 't', sheetClass: 'PENDING', sheetResult: null };
  let r = ctx.resolveIdea_(pendingIdea, { status: 'ADAPTED', matchedGroupIds: ['G1'], note: { id: 'a', en: 'b' } }, groups);
  assert.strictEqual(r.status, 'ADAPTED');
  assert.strictEqual(r.executedYm, '202611');
  assert.strictEqual(r.links.length, 1);
  r = ctx.resolveIdea_(pendingIdea, { status: 'PUBLISHED', matchedGroupIds: [], note: { id: 'a', en: 'b' } }, groups);
  assert.strictEqual(r.status, 'PENDING', 'no matched item -> stays pending');
  r = ctx.resolveIdea_(pendingIdea, null, groups);
  assert.strictEqual(r.status, 'PENDING');
  r = ctx.resolveIdea_(Object.assign({}, pendingIdea, { sheetClass: 'REJECTED' }), { status: 'PUBLISHED', matchedGroupIds: ['G1'] }, groups);
  assert.strictEqual(r.status, 'REJECTED');
  assert.strictEqual(r.links.length, 0);
});

test('content groups merge cross-posts', () => {
  const parsed = ctx.parseTrackerValues_(nov, '202611');
  const g = ctx.buildContentGroups_(parsed.posts.filter(p => p.creator));
  const sat = g.filter(x => x.desc === 'Saturasi warna');
  assert.strictEqual(sat.length, 1);
  assert.deepStrictEqual(Array.from(sat[0].platforms).sort(), ['IG', 'TT']);
  assert.strictEqual(sat[0].links.length, 2);
});

// ---------- time ----------
test('next auto run is Friday 17:00 WIB', () => {
  const sun = new Date('2026-12-06T08:00:00Z'); // Sun 15:00 WIB
  assert.strictEqual(ctx.isoJakarta_(ctx.nextAutoRun_(sun)), '2026-12-11T17:00:00+07:00');
  const friBefore = new Date('2026-12-11T09:00:00Z'); // Fri 16:00 WIB
  assert.strictEqual(ctx.isoJakarta_(ctx.nextAutoRun_(friBefore)), '2026-12-11T17:00:00+07:00');
  const friAfter = new Date('2026-12-11T11:00:00Z'); // Fri 18:00 WIB
  assert.strictEqual(ctx.isoJakarta_(ctx.nextAutoRun_(friAfter)), '2026-12-18T17:00:00+07:00');
  assert.strictEqual(ctx.jakartaDateKey_(new Date('2026-12-06T17:30:00Z')), '2026-12-07'); // past midnight WIB
});

// ---------- client decisions (website) ----------
test('postKey_: one key per post, however the link was copied', () => {
  const same = list => assert.strictEqual(new Set(list.map(ctx.postKey_)).size, 1, list.join(' '));
  same(['https://youtu.be/Ab-1?si=x', 'https://www.youtube.com/watch?v=Ab-1&t=2', 'https://youtube.com/watch?app=desktop&v=Ab-1', 'https://m.youtube.com/shorts/Ab-1/']);
  same(['https://www.instagram.com/reel/Cx_1/?igsh=1', 'https://instagram.com/dedyirvan/p/Cx_1/']);
  same(['https://www.tiktok.com/@a.b/video/123?x=1', 'https://m.tiktok.com/@a.b/video/123']);
  assert.notStrictEqual(ctx.postKey_('https://www.youtube.com/watch?v=aaa'), ctx.postKey_('https://www.youtube.com/watch?v=bbb'));
});

test('client decision words', () => {
  const c = ctx.classifyDecision_;
  assert.strictEqual(c('Disetujui'), 'APPROVED');
  assert.strictEqual(c('Approved'), 'APPROVED');
  assert.strictEqual(c('Disesuaikan'), 'ADJUSTED');
  assert.strictEqual(c('Adjusted'), 'ADJUSTED');
  assert.strictEqual(c('Ditunda'), 'ON_HOLD');
  assert.strictEqual(c('On hold'), 'ON_HOLD');
  assert.strictEqual(c('Ditolak'), 'REJECTED');
  assert.strictEqual(c('Rejected'), 'REJECTED');
  assert.strictEqual(c(''), null);
  assert.strictEqual(c('-'), null);
});

test('decision headers do not steal title/status/notes columns', () => {
  const idx = ctx.mapIdeaHeader_(['No', 'Judul', 'Status', 'Catatan', 'Keputusan Klien', 'Catatan Klien', 'Waktu Keputusan']);
  assert.strictEqual(idx.title, 1);
  assert.strictEqual(idx.status, 2);
  assert.strictEqual(idx.notes, 3);
  assert.strictEqual(idx.decision, 4);
  assert.strictEqual(idx.decisionNote, 5);
  assert.strictEqual(idx.decidedAt, 6);
  const en = ctx.mapIdeaHeader_(['Title', 'Status', 'Notes', 'Client Decision', 'Client Note', 'Decided At']);
  assert.strictEqual(en.notes, 2);
  assert.strictEqual(en.decision, 3);
  assert.strictEqual(en.decisionNote, 4);
  assert.strictEqual(en.decidedAt, 5);
});

test('decision survives parse + dedupe and reaches the API shape', () => {
  const src = { name: 'f', url: 'u', sid: 's', tab: 't' };
  const a = ctx.parseIdeaValues_([['Judul', 'Status', 'Keputusan Klien', 'Catatan Klien', 'Waktu Keputusan'],
    ['Resep rendang 5 menit', '', 'Ditunda', 'Tunggu Lebaran', '2026-12-20T10:00:00+07:00']], 'DEDY', '202611', src);
  const b = ctx.parseIdeaValues_([['Title', 'Status', 'Client Decision', 'Client Note', 'Decided At'],
    ['Resep rendang 5 menit', '', 'Approved', '', '2026-12-21T09:00:00+07:00']], 'DEDY', '202611', src);
  assert.strictEqual(a[0].decision, 'ON_HOLD');
  const merged = ctx.dedupeIdeas_(a.concat(b));
  assert.strictEqual(merged.length, 1);
  assert.strictEqual(merged[0].decision, 'APPROVED');
  const out = ctx.resolveSheetIdea_(merged[0], {});
  assert.deepStrictEqual(JSON.parse(JSON.stringify(out.decision)), { status: 'APPROVED', note: null, at: '2026-12-21T09:00:00+07:00' });
  const none = ctx.parseIdeaValues_([['Judul'], ['Ide tanpa keputusan']], 'ANYA', '202612', src);
  assert.strictEqual(ctx.resolveSheetIdea_(ctx.dedupeIdeas_(none)[0], {}).decision, null);
});

console.log(`\n${passed} tests passed`);
