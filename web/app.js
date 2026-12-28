/* DMG Dashboard — client website. Same engine (Apps Script web app) and same screens as the Android app.
 * Reads: index, month, library (all posts of one year), ideas, log, status, refresh (GET, all with the access code).
 * Writes: setDecisions (POST) — the client's Approved / Adjusted / On hold / Rejected per idea;
 *         setPostTags (POST) — Organic / Paid Boost per published post. */
(() => {
"use strict";

/* ---------------- state ---------------- */
const LS = {
  get(k, d) { try { const v = localStorage.getItem("dmg:" + k); return v === null ? d : JSON.parse(v); } catch (e) { return d; } },
  set(k, v) { try { localStorage.setItem("dmg:" + k, JSON.stringify(v)); } catch (e) { /* storage full or blocked */ } },
  del(k) { try { localStorage.removeItem("dmg:" + k); } catch (e) {} },
};
const CFG = window.DMG_CONFIG || {};
// Posts screen: period is "ALL" (lifetime), a year "2026" or a month "202612"; type "ALL" leaves Stories out
const PO_DEFAULT = { creator: "ALL", status: "ALL", platform: "ALL", type: "ALL", period: "ALL", gadgets: [], q: "", sort: "date", page: 0 };
const ID_DEFAULT = { creator: "ALL", status: "ALL", decision: "ALL", month: "ALL", limit: 40, q: "" };
const PO_PAGE = 25;
const S = {
  lang: LS.get("lang", "id"),
  url: LS.get("url", "") || CFG.engineUrl || "",
  code: LS.get("code", ""),
  index: LS.get("index", null),
  months: {},                      // ym -> MonthData (memory; localStorage keeps the last few)
  ideas: LS.get("ideas", null),
  log: LS.get("log", null),
  selectedYm: null,
  cmpA: null, cmpB: null, cmpCreator: "DEDY",
  edits: LS.get("edits", {}),      // ideaId -> { decision, note }
  idF: { ...ID_DEFAULT },
  sheet: null,                     // open filter panel: "posts" | "ideas"
  allGadgets: false,               // the panel lists every gadget, not only the most discussed
  deciding: {},                    // ideaId -> true while a saved decision is being changed
  postF: {}, rankP: {},
  tags: LS.get("tags", {}),        // postId -> the post as seen + { status: ORGANIC|PAID }, not sent yet
  poF: { ...PO_DEFAULT },
  poReq: {},                       // month or year -> index stamp it was last requested for (Posts screen)
  libs: {},                        // "2026" -> every post of that year, compact (memory + localStorage)
  loading: { index: false, month: false, ideas: false, log: false, cmp: false },
  refreshing: false, polling: false, saving: false, connecting: false,
  error: null, setupError: null,
};

/* ---------------- i18n & formatting (ui/Lang.kt) ---------------- */
const tr = (id, en) => (S.lang === "en" ? en : id);
const LOC = () => (S.lang === "en" ? "en-US" : "id-ID");
const MON = { id: ["Jan","Feb","Mar","Apr","Mei","Jun","Jul","Agu","Sep","Okt","Nov","Des"], en: ["Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec"] };
const MONL = { id: ["Januari","Februari","Maret","April","Mei","Juni","Juli","Agustus","September","Oktober","November","Desember"], en: ["January","February","March","April","May","June","July","August","September","October","November","December"] };
const DAYS = { id: ["Min","Sen","Sel","Rab","Kam","Jum","Sab"], en: ["Sun","Mon","Tue","Wed","Thu","Fri","Sat"] };
const isNum = v => typeof v === "number" && isFinite(v);
const esc = s => String(s ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const nf = (min, max) => new Intl.NumberFormat(LOC(), { minimumFractionDigits: min, maximumFractionDigits: max });

const Fmt = {
  num(v) { return isNum(v) ? nf(0, 0).format(Math.round(v)) : "-"; },
  compact(v) {
    if (!isNum(v)) return "-";
    const a = Math.abs(v), en = S.lang === "en";
    let div, suf;
    if (a >= 1e9) { div = 1e9; suf = en ? "B" : " M"; }
    else if (a >= 1e6) { div = 1e6; suf = en ? "M" : " jt"; }
    else if (a >= 1e4) { div = 1e3; suf = en ? "K" : " rb"; }
    else return Fmt.num(v);
    return nf(0, 1).format(v / div) + suf;
  },
  pct(v) { return isNum(v) ? nf(2, 2).format(v) + "%" : "-"; },
  signedPts(v) { return (v >= 0 ? "+" : "−") + nf(2, 2).format(Math.abs(v)); },
  signedNum(v) { return (v >= 0 ? "+" : "−") + Fmt.compact(Math.abs(v)); },
  date(iso) {
    const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(iso || "");
    return m ? `${+m[3]} ${MON[S.lang][+m[2] - 1]} ${m[1]}` : (iso || "-");
  },
  /** "Jum, 11 Des 2026 • 17:00 WIB" — engine times are already in WIB (+07:00). */
  dateTime(iso) {
    const m = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})/.exec(iso || "");
    if (!m) return iso || "-";
    const dow = new Date(Date.UTC(+m[1], +m[2] - 1, +m[3])).getUTCDay();
    return `${DAYS[S.lang][dow]}, ${+m[3]} ${MON[S.lang][+m[2] - 1]} ${m[1]} • ${m[4]}:${m[5]} WIB`;
  },
  ym(ym, short) {
    if (!ym || ym.length !== 6) return "-";
    const i = +ym.slice(4) - 1;
    if (!(i >= 0 && i < 12)) return ym;
    return (short ? MON : MONL)[S.lang][i] + " " + ym.slice(0, 4);
  },
  platform: p => ({ YT: "YouTube", IG: "Instagram", TT: "TikTok", PARTNER: "Partner" }[p] || p || "-"),
  type(t) {
    return ({ SHORT_VIDEO: tr("Video Pendek", "Short Video"), LONG_VIDEO: tr("Video Panjang", "Long Video"), CAROUSEL: "Carousel",
      STORY: "Story", LIVE: tr("Siaran Live", "Live Session"), PHOTO: tr("Foto", "Photo") }[t]) || tr("Lainnya", "Other");
  },
  creator: k => ({ DEDY: "Dedy Irvan", ANYA: "Anya (MalaikaGallery)" }[k] || k || "-"),
  creatorShort: k => ({ DEDY: "Dedy", ANYA: "Anya" }[k] || k || "-"),
  ideaStatus(s) {
    return ({ PUBLISHED: tr("Sudah Dipublikasi", "Published"), ADAPTED: tr("Disesuaikan", "Adapted"), REJECTED: tr("Ditolak", "Rejected") }[s]) || tr("Belum Dieksekusi", "Pending");
  },
  decision(s) {
    return ({ APPROVED: tr("Disetujui", "Approved"), ADJUSTED: tr("Disesuaikan", "Adjusted"), ON_HOLD: tr("Ditunda", "On hold"), REJECTED: tr("Ditolak", "Rejected") }[s]) || tr("Menunggu keputusan", "Awaiting decision");
  },
  trigger(t) {
    return ({ AUTO: tr("Otomatis (Jum 17:00 WIB)", "Auto (Fri 17:00 WIB)"), MANUAL: "Manual", SETUP: tr("Setup awal", "Initial setup"),
      IDEAS: tr("Edit status ide", "Idea status edit"), CLIENT: tr("Keputusan klien", "Client decisions"),
      TAGS: tr("Tanda Organik/Paid", "Organic/Paid tags") }[t]) || t || "-";
  },
  runStatus(s) { return ({ SUCCESS: tr("Berhasil", "Success"), PARTIAL: tr("Sebagian", "Partial"), FAILED: tr("Gagal", "Failed") }[s]) || s || "-"; },
};
const TYPE_ORDER = ["LONG_VIDEO", "SHORT_VIDEO", "CAROUSEL", "PHOTO", "LIVE", "STORY", "OTHER"];
const OWN = ["YT", "IG", "TT"];
const CREATORS = ["DEDY", "ANYA"];
const DECISIONS = ["APPROVED", "ADJUSTED", "ON_HOLD", "REJECTED"];
// the team's execution status: same order and colours as the Android app
const STATUSES = ["PUBLISHED", "ADAPTED", "REJECTED", "PENDING"];
const STATUS_COLORS = { PUBLISHED: "#166534", ADAPTED: "#92400E", REJECTED: "#9F1239", PENDING: "#CBD5E1" };
const DEC_COLORS = { APPROVED: "#166534", ADJUSTED: "#D97706", ON_HOLD: "#0369A1", REJECTED: "#9F1239", PENDING: "#CBD5E1" };
/** Round profile picture. The name always stands next to it, so it is hidden from screen readers. */
const avatar = (k, px) => `<img class="avatar" src="icons/${k === "ANYA" ? "anya" : "dedy"}.jpg" width="${px}" height="${px}" alt="">`;
const cls = k => (k === "ANYA" ? "anya" : "dedy");
const handles = k => (k === "ANYA" ? "@malaika_gallery · @malaikagallery · @malaika_gallery" : "@dedy_irvan · @dedyirvan · @dedy.irvan");

/** Same rules as TextNumbers in the app: readable numbers inside AI/sheet text. */
const TextNumbers = (() => {
  const plainInt = /(?<![\p{L}\d.,/@#_-])(\d{4,})(?:([.,])(\d+))?(?![\p{L}\d/_-])/gu;
  const pctDecimal = /(?<![\d.,])(\d+)[.,](\d{1,2})(\s?%)/g;
  const groupedComma = /(?<![\d.,])\d{1,3}(?:,\d{3})+(?![\d,]|\.\d)/g;
  const groupedDot = /(?<![\d.,])\d{1,3}(?:\.\d{3})+(?![\d.]|,\d)/g;
  function token(t) {
    const en = S.lang === "en", dec = en ? "." : ",";
    let out = en ? t.replace(groupedDot, m => m.replace(/\./g, ",")) : t.replace(groupedComma, m => m.replace(/,/g, "."));
    out = out.replace(pctDecimal, (m, a, b, c) => a + dec + b + c);
    out = out.replace(plainInt, (m, digits, sep, frac) => {
      const n = Number(digits);
      if (!isFinite(n)) return m;
      if (digits.length === 4 && n >= 1900 && n <= 2100) return m;
      const g = new Intl.NumberFormat(en ? "en-US" : "id-ID", { maximumFractionDigits: 0 }).format(n);
      if (frac && frac.length <= 2) return g + dec + frac;
      return frac ? m : g;
    });
    return out;
  }
  return text => String(text).split(/(\s+)/).map(t => (/http|www\./i.test(t) ? t : token(t))).join("");
})();
const bi = b => { if (!b) return null; const v = S.lang === "en" ? (b.en || b.id) : (b.id || b.en); return v ? TextNumbers(v) : null; };

/* ---------------- icons (Material) ---------------- */
const P = {
  home: "M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z",
  date: "M9 11H7v2h2v-2zm4 0h-2v2h2v-2zm4 0h-2v2h2v-2zm2-7h-1V2h-2v2H8V2H6v2H5c-1.11 0-1.99.9-1.99 2L3 20c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2zm0 16H5V9h14v11z",
  star: "M12 17.27L18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z",
  settings: "M19.14 12.94c.04-.3.06-.61.06-.94 0-.32-.02-.64-.07-.94l2.03-1.58c.18-.14.23-.41.12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39.96c-.5-.38-1.03-.7-1.62-.94l-.36-2.54c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43.17-.47.41l-.36 2.54c-.59.24-1.13.57-1.62.94l-2.39-.96c-.22-.08-.47 0-.59.22L2.74 8.87c-.12.21-.08.47.12.61l2.03 1.58c-.05.3-.09.63-.09.94s.02.64.07.94l-2.03 1.58c-.18.14-.23.41-.12.61l1.92 3.32c.12.22.37.29.59.22l2.39-.96c.5.38 1.03.7 1.62.94l.36 2.54c.05.24.24.41.48.41h3.84c.24 0 .44-.17.47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39.96c.22.08.47 0 .59-.22l1.92-3.32c.12-.22.07-.47-.12-.61l-2.01-1.58zM12 15.6c-1.98 0-3.6-1.62-3.6-3.6s1.62-3.6 3.6-3.6 3.6 1.62 3.6 3.6-1.62 3.6-3.6 3.6z",
  refresh: "M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z",
  back: "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z",
  info: "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z",
  warn: "M1 21h22L12 2 1 21zm12-3h-2v-2h2v2zm0-4h-2v-4h2v4z",
  drop: "M7 10l5 5 5-5z",
  filter: "M10 18h4v-2h-4v2zM3 6v2h18V6H3zm3 7h12v-2H6v2z",
  close: "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z",
  search: "M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z",
};
const icon = n => `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${P[n]}"/></svg>`;

/* ---------------- engine API ---------------- */
class EngineError extends Error { constructor(code, msg) { super(msg || code); this.code = code; } }

async function api(params, opts = {}) {
  const url = opts.url || S.url, code = opts.code || S.code;
  let u;
  try { u = new URL(url); } catch (e) { throw new EngineError("BAD_URL"); }
  u.searchParams.set("code", code);
  for (const k in params) u.searchParams.set(k, params[k]);
  const ctl = new AbortController();
  const timer = setTimeout(() => ctl.abort(), 90000);
  let res;
  try { res = await fetch(u.toString(), { redirect: "follow", signal: ctl.signal, cache: "no-store" }); }
  catch (e) { throw new EngineError("NETWORK", e && e.message); }
  finally { clearTimeout(timer); }
  if (!res.ok) throw new EngineError("HTTP_" + res.status);
  const text = await res.text();
  if (!text.trimStart().startsWith("{")) throw new EngineError("NOT_JSON");
  const j = JSON.parse(text);
  if (j.ok === false) throw new EngineError(j.error || "ERROR");
  return j;
}

/** POST as text/plain so the browser sends it without a CORS preflight (Apps Script can't answer one). */
async function apiPost(body) {
  let res;
  try {
    res = await fetch(S.url, { method: "POST", redirect: "follow", headers: { "Content-Type": "text/plain;charset=utf-8" }, body: JSON.stringify({ ...body, code: S.code }) });
  } catch (e) { throw new EngineError("NETWORK", e && e.message); }
  if (!res.ok) throw new EngineError("HTTP_" + res.status);
  const text = await res.text();
  if (!text.trimStart().startsWith("{")) throw new EngineError("NOT_JSON");
  const j = JSON.parse(text);
  if (j.ok === false) throw new EngineError(j.error || "ERROR");
  return j;
}

function errorText(e) {
  const c = e && e.code;
  if (c === "UNAUTHORIZED") return tr("Kode akses salah atau sudah diganti.", "Wrong or changed access code.");
  if (c === "BAD_URL") return tr("URL engine tidak valid.", "Invalid engine URL.");
  if (c === "NOT_JSON") return tr("Engine tidak mengembalikan data. Cek URL deployment Apps Script.", "The engine returned no data. Check the Apps Script deployment URL.");
  if (c === "UNKNOWN_ACTION") return tr("Engine belum diperbarui, jadi perubahan ini belum bisa dikirim. Minta tim PUJAKARYA memperbarui Code.gs.", "The engine hasn't been updated yet, so this change can't be sent. Ask the PUJAKARYA team to update Code.gs.");
  if (c === "BUSY") return tr("Engine sedang sibuk. Coba lagi sebentar.", "The engine is busy. Try again in a moment.");
  if (c && c.startsWith("HTTP_")) return tr(`Engine error (${c}).`, `Engine error (${c}).`);
  if (c === "NETWORK") return tr("Tidak ada koneksi internet. Menampilkan data tersimpan.", "No internet connection. Showing saved data.");
  return tr("Gagal memuat: ", "Failed to load: ") + ((e && e.message) || c || "?");
}

/* ---------------- data loading ---------------- */
function pickMonth(idx, cur) {
  const ms = (idx && idx.months) || [];
  if (cur && ms.some(m => m.ym === cur)) return cur;
  if (idx && idx.currentYm && ms.some(m => m.ym === idx.currentYm)) return idx.currentYm;
  return (idx && idx.latestYm) || (ms[0] && ms[0].ym) || null;
}
function cachedMonth(ym) {
  if (S.months[ym]) return S.months[ym];
  const m = LS.get("m:" + ym, null);
  if (m) S.months[ym] = m;
  return m;
}
function keepMonth(m) {
  S.months[m.ym] = m;
  LS.set("m:" + m.ym, m);
  const keep = LS.get("mkeys", []).filter(k => k !== m.ym);
  keep.unshift(m.ym);
  keep.slice(6).forEach(k => LS.del("m:" + k));
  LS.set("mkeys", keep.slice(0, 6));
}

async function loadIndex() {
  S.loading.index = true; render();
  try {
    const idx = await api({ action: "index" });
    S.index = idx; LS.set("index", idx); S.error = null;
    S.selectedYm = pickMonth(idx, S.selectedYm);
  } catch (e) {
    S.error = errorText(e);
    if (e.code === "UNAUTHORIZED") { signOut(errorText(e)); return; }
  } finally { S.loading.index = false; }
  render();
  if (S.selectedYm) loadMonth(S.selectedYm);
}

async function loadMonth(ym, force) {
  if (!ym) return;
  const has = cachedMonth(ym);
  const ref = ((S.index && S.index.months) || []).find(m => m.ym === ym);
  // a month only needs fetching when it's missing or the index says it changed
  if (has && !force && ref && has.generatedAt && ref.updatedAt && has.generatedAt >= ref.updatedAt) { render(); return has; }
  S.loading.month = true; render();
  try {
    const m = await api({ action: "month", ym });
    keepMonth(m); S.error = null;
    return m;
  } catch (e) {
    if (!has) S.error = errorText(e);
  } finally { S.loading.month = false; render(); }
  return S.months[ym];
}

/* Yearly post files (engine 1.5.0+). index.library lists them with their counts, so totals need no download. */
const libYears = () => (S.index && S.index.library && S.index.library.years) || null;
const libRef = year => (libYears() || []).find(y => y.year === year);
function cachedLib(year) {
  if (!S.libs[year]) { const l = LS.get("lib:" + year, null); if (l) S.libs[year] = l; }
  return S.libs[year];
}
async function loadLib(year) {
  const has = cachedLib(year), ref = libRef(year);
  if (has && ref && has.updatedAt === ref.updatedAt) return has;
  try {
    const l = await api({ action: "library", year });
    S.libs[year] = l; LS.set("lib:" + year, l);
    LS.set("libkeys", [...new Set(LS.get("libkeys", []).concat(year))]);
    return l;
  } catch (e) { if (!has) S.error = errorText(e); }
  return has;
}

async function loadIdeas() {
  S.loading.ideas = true; render();
  try { const r = await api({ action: "ideas" }); S.ideas = r; LS.set("ideas", r); }
  catch (e) { toast(errorText(e)); }
  finally { S.loading.ideas = false; render(); }
}

async function loadLog() {
  S.loading.log = true; render();
  try { const r = await api({ action: "log" }); S.log = r; LS.set("log", r); }
  catch (e) { toast(errorText(e)); }
  finally { S.loading.log = false; render(); }
}

async function manualRefresh() {
  if (S.refreshing || S.polling) return;
  S.refreshing = true; render();
  try {
    const r = await api({ action: "refresh" });
    if (S.index) { S.index.quota = r.quota || S.index.quota; S.index.job = r.job || S.index.job; }
    if (r.accepted) { toast(tr("Pembaruan dimulai di server. Ini bisa memakan beberapa menit.", "Update started on the server. This can take a few minutes.")); poll(); }
    else if (r.reason === "QUOTA") toast(tr("Kuota manual hari ini habis. Reset pukul 00:00 WIB.", "Today's manual quota is used up. Resets at 00:00 WIB."));
    else if (r.reason === "RUNNING") { toast(tr("Pembaruan sedang berjalan.", "An update is already running.")); poll(); }
    else toast(tr("Engine sedang sibuk. Coba lagi sebentar.", "The engine is busy. Try again in a moment."));
  } catch (e) { toast(errorText(e)); }
  finally { S.refreshing = false; render(); }
}

async function poll() {
  if (S.polling) return;
  S.polling = true; render();
  const started = Date.now();
  try {
    while (Date.now() - started < 25 * 60 * 1000) {
      await new Promise(r => setTimeout(r, 10000));
      let st;
      try { st = await api({ action: "status" }); } catch (e) { continue; }
      if (S.index) { S.index.job = st.job; S.index.quota = st.quota || S.index.quota; S.index.lastRun = st.lastRun || S.index.lastRun; }
      render();
      if (!st.job || !st.job.running) break;
    }
  } finally { S.polling = false; }
  toast(tr("Data sudah diperbarui.", "Data updated."));
  await loadIndex();
  if (S.selectedYm) loadMonth(S.selectedYm, true);
  loadIdeas(); loadLog();
}

/* ---------------- decisions ---------------- */
function setEdit(id, patch) {
  const idea = ideaById(id);
  if (!idea) return;
  const cur = S.edits[id] || { decision: (idea.decision && idea.decision.status) || null, note: (idea.decision && idea.decision.note) || "" };
  const next = { ...cur, ...patch };
  const savedD = (idea.decision && idea.decision.status) || null, savedN = (idea.decision && idea.decision.note) || "";
  if (next.decision === savedD && (next.note || "") === savedN) delete S.edits[id];
  else S.edits[id] = next;
  LS.set("edits", S.edits);
}
async function saveDecisions() {
  const ids = Object.keys(S.edits);
  if (!ids.length || S.saving) return;
  S.saving = true; renderSaveBar();
  try {
    const changes = ids.map(id => ({ id, decision: S.edits[id].decision || "NONE", note: (S.edits[id].note || "").trim() }));
    const r = await apiPost({ action: "setDecisions", changes });
    const failed = new Set((r.failed || []).map(f => f.id));
    // apply locally right away; the reload below confirms it from the engine
    (S.ideas && S.ideas.ideas || []).forEach(i => {
      if (!S.edits[i.id] || failed.has(i.id)) return;
      const e = S.edits[i.id];
      i.decision = e.decision ? { status: e.decision, note: (e.note || "").trim() || null, at: r.at || null } : null;
    });
    ids.forEach(id => { if (!failed.has(id)) delete S.edits[id]; });
    S.deciding = {};
    LS.set("edits", S.edits);
    let msg = tr(`Keputusan terkirim: ${r.updated} ide. Tim PUJAKARYA bisa melihatnya di sheet.`, `Decisions sent: ${r.updated} ideas. The PUJAKARYA team can see them in the sheets.`);
    if ((r.failed || []).length) msg += tr(` ${r.failed.length} gagal: `, ` ${r.failed.length} failed: `) + r.failed.map(f => (f.title || f.id) + " (" + f.error + ")").join("; ");
    toast(msg, 7000);
    loadIdeas(); loadLog();
  } catch (e) { toast(errorText(e), 7000); }
  finally { S.saving = false; render(); }
}

/* ---------------- Organic / Paid Boost tags ---------------- */
/** The unsent tag of a post. Ids are sheet rows, so check it is still the same post. */
function tagEdit(p) {
  const e = S.tags[p.id];
  return e && e.creator === p.creator && e.link === (p.link || null) && e.desc === p.desc ? e : null;
}
function setTag(id, status) {
  const m = S.months[id.slice(0, 6)], p = m && (m.posts || []).find(x => x.id === id);
  if (!p) return;
  if ((status === "PAID") === !!p.paid) delete S.tags[id];
  else S.tags[id] = { id, status, creator: p.creator, platform: p.platform, type: p.type, date: p.date || null, link: p.link || null, desc: p.desc };
  LS.set("tags", S.tags);
}
async function saveTags() {
  const changes = Object.values(S.tags);
  if (!changes.length || S.saving) return;
  S.saving = true; render();
  try {
    let updated = 0, failed = [];
    const months = new Set();
    for (let i = 0; i < changes.length; i += 100) { // the engine takes 100 per call
      const part = changes.slice(i, i + 100);
      const r = await apiPost({ action: "setPostTags", source: "WEB", changes: part });
      const bad = new Set((r.failed || []).map(f => f.id));
      part.forEach(c => {
        if (bad.has(c.id)) return;
        const p = ((S.months[c.id.slice(0, 6)] || {}).posts || []).find(x => x.id === c.id);
        const lp = ((S.libs[c.id.slice(0, 4)] || {}).posts || []).find(x => x.id === c.id);
        [p, lp].forEach(x => { if (x) x.paid = c.status === "PAID"; }); // right away; the reload below confirms it
        delete S.tags[c.id];
      });
      LS.set("tags", S.tags);
      updated += r.updated; failed = failed.concat(r.failed || []);
      (r.months || []).forEach(ym => months.add(ym));
    }
    let msg = tr(`Tersimpan ke Campaign Tracker: ${updated} konten.`, `Saved to the Campaign Tracker: ${updated} posts.`);
    if (failed.length) msg += tr(` ${failed.length} gagal: `, ` ${failed.length} failed: `) + failed.map(f => (f.title || f.id) + " (" + tagError(f.error) + ")").join("; ");
    toast(msg, 7000);
    for (const ym of months) await loadMonth(ym, true); // the totals and average ER changed too
    if (libYears()) loadIndex(); // tells which yearly file changed
    loadLog();
  } catch (e) { toast(errorText(e), 7000); }
  finally { S.saving = false; render(); }
}
const tagError = c => (c === "POST_NOT_FOUND" || c === "ROW_MOVED" ? tr("baris di sheet sudah berubah, tekan Perbarui lalu coba lagi", "the sheet row has changed, press Update now and try again") : c);

/* ---------------- gadgets (rules in gadgets.json, shared with the Android app) ---------------- */
let GADGETS = [];
const gadgetCache = new Map(); // description -> keys
async function loadGadgets() {
  try {
    const j = await (await fetch("gadgets.json", { cache: "no-cache" })).json();
    GADGETS = j.categories.map(c => ({ ...c, match: c.match.map(x => new RegExp(x, "i")), ignore: (c.ignore || []).map(x => new RegExp(x, "gi")) }));
    gadgetCache.clear(); render();
  } catch (e) { /* the gadget filter stays hidden */ }
}
function gadgetsOf(p) {
  const text = p.desc || "";
  let keys = gadgetCache.get(text);
  if (!keys) {
    keys = GADGETS.filter(c => { const t = c.ignore.reduce((s, x) => s.replace(x, " "), text); return c.match.some(x => x.test(t)); }).map(c => c.key);
    gadgetCache.set(text, keys);
  }
  return keys;
}
const gadgetLabel = k => { const c = GADGETS.find(x => x.key === k); return c ? tr(c.id, c.en) : k; };

/* ---------------- routing ---------------- */
function route() {
  const h = location.hash.replace(/^#\/?/, "");
  const [tab, arg] = h.split("/");
  if (tab === "creator" && CREATORS.includes(arg)) return { tab: "home", creator: arg };
  if (["home", "posts", "compare", "ideas", "settings"].includes(tab)) return { tab };
  return { tab: "home" };
}
const go = h => { if (location.hash !== h) location.hash = h; else render(); };

/* ---------------- shared UI pieces ---------------- */
function header({ title, subtitle, below, back, tint, who }) {
  const style = tint ? ` style="--hdr-bg:var(--cont)"` : "";
  return `<header class="hdr ${tint ? "tinted " + tint : ""}"${style}>
    <div class="hdr-row ${back ? "back" : ""}">
      ${back ? `<button class="iconbtn ${tint ? "on" : ""}" data-act="back" aria-label="${tr("Kembali", "Back")}">${icon("back")}</button>` : ""}
      ${who ? avatar(who, 44) : ""}
      <div class="hdr-title"><h1 class="headline ${tint ? "on" : ""}" style="margin:0">${esc(title)}</h1>${subtitle ? `<div class="body-s c2">${esc(subtitle)}</div>` : ""}</div>
      ${langToggle()}
    </div>
    ${below ? `<div class="hdr-below">${below}</div>` : ""}
  </header>`;
}
const langToggle = () => `<div class="lang" role="group" aria-label="${tr("Bahasa", "Language")}">
  <button data-act="lang" data-v="id" aria-pressed="${S.lang === "id"}">ID</button><button data-act="lang" data-v="en" aria-pressed="${S.lang === "en"}">EN</button></div>`;
const card = (inner, extra = "", tag = "section") => `<${tag} class="card ${extra}">${inner}</${tag}>`;
const sectTitle = (t, sub, color) => `<div class="sect-title"><div><h2 class="title-m ${color || ""}" style="margin:0">${esc(t)}</h2>${sub ? `<div class="body-s c2">${esc(sub)}</div>` : ""}</div></div>`;
const note = (text, warn) => `<div class="note ${warn ? "warn" : ""}">${icon(warn ? "warn" : "info")}<span>${esc(text)}</span></div>`;
const pill = (text, c) => `<span class="pill ${c}">${esc(text)}</span>`;
const kpi = (label, value, hint, color) => `<div class="kpi"><span class="label-m c2">${esc(label)}</span><span class="v ${color || ""}">${esc(value)}</span>${hint ? `<span class="body-s cm">${esc(hint).replace(/\+(?=\w)/g, "+<wbr>")}</span>` : ""}</div>`;
const progress = () => `<div class="progress" role="progressbar" aria-label="${tr("Memuat", "Loading")}"></div>`;
const empty = (t, b) => `<div class="empty"><div class="title-m">${esc(t)}</div><div class="body-m c2">${esc(b)}</div></div>`;
function dropdown(act, value, options, label) {
  return `<label class="ddp"><span class="sr" style="position:absolute;width:1px;height:1px;overflow:hidden;clip:rect(0 0 0 0)">${esc(label || "")}</span>
    <select data-act="${act}">${options.map(([v, l]) => `<option value="${esc(v)}" ${v === value ? "selected" : ""}>${esc(l)}</option>`).join("")}</select>${icon("drop")}</label>`;
}
/** One Filter button replaces the rows of buttons; what is switched on shows as removable tags below it. */
const filterButton = (sheet, n) => `<button class="btn outline filterbtn" data-act="sheet" data-v="${sheet}" aria-haspopup="dialog">${icon("filter")}${tr("Filter", "Filter")}${n ? `<span class="count">${n}</span>` : ""}</button>`;
const activeFilters = items => (items.length ? `<div class="active">${items.map(([k, v, l]) =>
  `<button class="tag" data-act="unfilter" data-k="${k}" data-v="${esc(v)}" aria-label="${tr("Hapus filter", "Remove filter")} ${esc(l)}">${esc(l)}${icon("close")}</button>`).join("")}<button class="clear" data-act="clearfilters">${tr("Hapus semua", "Clear all")}</button></div>` : "");
const choice = (act, label, value, options) => `<label class="choice"><span class="label-m c2">${esc(label)}</span><span class="ddp"><select data-act="${act}">${options.map(([v, l]) =>
  `<option value="${esc(v)}" ${v === value ? "selected" : ""}>${esc(l)}</option>`).join("")}</select>${icon("drop")}</span></label>`;
const chips = (act, options, selected, big) => `<div class="chips" role="group">${options.map(([v, l]) =>
  `<button class="chip ${big ? "big" : ""}" data-act="${act}" data-v="${esc(v)}" aria-pressed="${v === selected}">${esc(l)}</button>`).join("")}</div>`;
function stack(segs, h16) {
  const total = segs.reduce((a, s) => a + (s.v > 0 ? s.v : 0), 0);
  return `<div class="stack ${h16 ? "h16" : ""}">${total > 0 ? segs.filter(s => s.v > 0).map(s => `<span style="flex-grow:${s.v};flex-basis:0;background:${s.c}" title="${esc(s.t || "")}"></span>`).join("") : ""}</div>`;
}
const legend = items => `<div class="legend">${items.map(([l, c]) => `<span><i style="background:${c}"></i>${esc(l)}</span>`).join("")}</div>`;
function hbars(rows) {
  const max = Math.max(1, ...rows.map(r => (isNum(r[1]) ? r[1] : 0)));
  return `<div class="hbars">${rows.map(([l, v, c]) => `<div class="hbar"><span class="body-s c2">${esc(l)}</span>
    <div class="t"><span class="${isNum(v) && v > 0 ? "" : "zero"}" style="width:${isNum(v) ? Math.max(0, v) / max * 100 : 0}%;background:${c}"></span></div>
    <span class="v">${esc(Fmt.compact(v))}</span></div>`).join("")}</div>`;
}
function table(cols, headers, rows, opts = {}) {
  const headColors = opts.headColors || [];
  return `<div class="tbl" style="--cols:${cols}">
    <div class="tr head"><span></span>${headers.map((h, i) => `<span class="r" style="${headColors[i] ? `color:${headColors[i]};font-weight:600` : ""}">${esc(h)}</span>`).join("")}</div>
    ${rows.map((r, i) => `<div class="tr ${i % 2 ? "alt" : ""}"><span>${esc(r[0])}</span>${r.slice(1).map((v, j) => `<span class="r" style="${j === r.length - 2 && opts.boldLast ? "font-weight:600" : ""}">${esc(v)}</span>`).join("")}</div>`).join("")}
  </div>`;
}

/* ---------------- screens: home ---------------- */
function updateControls() {
  const idx = S.index, q = idx && idx.quota, running = S.polling || (idx && idx.job && idx.job.running);
  const remaining = q ? q.remaining : 0;
  const busy = S.refreshing || running;
  return `<div style="display:flex;flex-direction:column;align-items:flex-end;gap:4px">
    <button class="btn dark sm" data-act="refresh" ${remaining > 0 && !busy && idx ? "" : "disabled"}>${busy ? `<span class="spin"></span>` : icon("refresh")}${tr("Perbarui", "Update now")}</button>
    <span class="label-s" style="color:${remaining > 0 ? "var(--org-fg)" : "var(--rej-fg)"}">${tr("Kuota: ", "Quota: ")}${remaining}/${(q && q.limit) || 2} ${tr("hari ini", "today")}</span></div>`;
}
function syncCard() {
  const idx = S.index, q = idx && idx.quota, running = S.polling || (idx && idx.job && idx.job.running);
  let body = `<div style="display:flex;flex-direction:column;gap:4px">
    <div class="body-m">${tr("Terakhir diperbarui: ", "Last updated: ")}${esc(idx && idx.lastRun && idx.lastRun.at ? Fmt.dateTime(idx.lastRun.at) : "-")}${idx && idx.lastRun && idx.lastRun.trigger ? " · " + esc(Fmt.trigger(idx.lastRun.trigger)) : ""}</div>
    <div class="body-s c2">${tr("Update otomatis berikutnya: ", "Next automatic update: ")}${esc(Fmt.dateTime(idx && idx.nextAutoRun))}</div></div>`;
  if (running) body += progress() + `<div class="body-s c2">${tr("Sedang memperbarui di server", "Updating on the server")}${idx.job && idx.job.progress ? " · " + tr("langkah ", "step ") + esc(idx.job.progress) : ""}…</div>`;
  else if (q && q.remaining === 0) body += `<div class="body-s" style="color:var(--rej-fg)">${tr("Kuota manual hari ini habis. Reset pukul 00:00 WIB.", "Today's manual quota is used up. Resets at 00:00 WIB.")}</div>`;
  return card(body);
}
function keySummary(m) {
  const t = m.totals || {};
  let h = sectTitle(tr("Ringkasan Utama", "Key Summary"), Fmt.ym(m.ym) + " · " + tr("Dedy & Anya, semua kanal", "Dedy & Anya, all channels"));
  h += `<p class="body-l" style="margin:0">${esc(bi(m.summary) || tr("Ringkasan AI belum tersedia untuk bulan ini. Angka di bawah tetap dihitung langsung dari Campaign Tracker.", "The AI summary isn't available for this month yet. The numbers below are still calculated directly from the Campaign Tracker."))}</p>`;
  h += `<div class="kpis four">${kpi("Total views", Fmt.compact(t.views))}${kpi("Total engagement", Fmt.compact(t.engagements), tr("likes+komentar+share+saves", "likes+comments+shares+saves"))}${kpi(tr("Konten tayang", "Published content"), Fmt.num(t.contents || 0), tr("di luar Story", "excluding Stories"))}${kpi("Story", Fmt.num(t.stories || 0), tr("jumlah saja", "count only"))}</div>`;
  const org = t.organic, paid = t.paidBoost;
  if (org && paid && paid.contents > 0) h += `<div class="body-s c2">${tr("Organik: ", "Organic: ")}${esc(Fmt.compact(org.views))} views · ER ${esc(Fmt.pct(org.avgEr))} &nbsp;|&nbsp; <button class="inlinebtn" data-act="paid" data-v="ALL">Paid Boost: ${esc(Fmt.compact(paid.views))} views · ER ${esc(Fmt.pct(paid.avgEr))} ›</button></div>`;
  if (t.pending > 0) h += note(tr(`${t.pending} konten belum diisi metriknya oleh tim. Angka akan bertambah setelah tracker diperbarui (setiap Jumat sebelum 17:00 WIB).`, `${t.pending} posts don't have metrics yet. Numbers will grow once the tracker is updated (every Friday before 17:00 WIB).`));
  return card(h);
}
const creatorOf = (m, k) => ((m && m.creators) || []).find(c => c.key === k);
/** With a creator key, the Paid Boost cell opens that creator's paid posts. */
function erRow(m, color, key) {
  const paidN = (m.paidBoost && m.paidBoost.contents) || 0;
  const cell = (label, value, c, hint, open) => {
    const inner = `<span class="label-m c2">${esc(label)}</span><span class="v" style="color:${c}">${esc(value)}</span>${hint ? `<span class="body-s ${open ? "more" : "cm"}">${esc(hint)}</span>` : ""}`;
    return open ? `<button class="ercell open" data-act="paid" data-v="${esc(open)}" title="${tr("Lihat konten Paid Boost", "See the Paid Boost posts")}">${inner}</button>` : `<div class="ercell">${inner}</div>`;
  };
  return `<div class="er3">${cell(tr("Rata-rata ER", "Average ER"), Fmt.pct(m.avgEr), color || "var(--text)", tr("organik + paid", "organic + paid"))}${cell(tr("ER Organik", "Organic avg ER"), Fmt.pct(m.organic && m.organic.avgEr), "var(--er-org)")}${cell(tr("ER Paid Boost", "Paid Boost avg ER"), paidN > 0 ? Fmt.pct(m.paidBoost.avgEr) : "-", "var(--er-paid)", paidN + tr(" konten paid", " paid posts") + (paidN > 0 && key ? " ›" : ""), paidN > 0 && key)}</div>`;
}
function organicPaidTable(m, compact) {
  const org = m.organic || {}, paid = m.paidBoost || {};
  const cols = [org, paid, m];
  const rows = [[tr("Konten", "Posts"), x => String(x.contents || 0)], ["Views", x => Fmt.compact(x.views)], ["Engagement", x => Fmt.compact(x.engagements)]];
  if (!compact) rows.push(["Likes", x => Fmt.compact(x.likes)], [tr("Komentar", "Comments"), x => Fmt.compact(x.comments)], ["Share & Repost", x => Fmt.compact(x.shares)], ["Saves", x => Fmt.compact(x.saves)]);
  rows.push([tr("Rata-rata ER", "Average ER"), x => Fmt.pct(x.avgEr)], [tr("ER keseluruhan", "Overall ER"), x => Fmt.pct(x.overallEr)]);
  let h = table("1.25fr 1fr 1fr 1fr", [tr("Organik", "Organic"), "Paid Boost", "Total"], rows.map(([l, f]) => [l, ...cols.map(f)]), { boldLast: true, headColors: ["var(--org-fg)", "var(--paid-fg)", "var(--text)"] });
  if (!(paid.contents > 0)) h += `<div class="body-s cm">${tr("Tidak ada konten Paid Boost bulan ini.", "No Paid Boost posts this month.")}</div>`;
  return h;
}
function creatorCard(m, key) {
  const c = creatorOf(m, key);
  if (!c) return "";
  const t = (c.metrics && c.metrics.total) || {};
  let h = `<div class="row">${avatar(key, 52)}<div class="grow"><div class="title-l on">${esc(Fmt.creator(key))}</div><div class="body-s strong">${esc(handles(key))}</div></div><span class="label-l strong semi">${tr("Detail ›", "Details ›")}</span></div>`;
  const s = bi(c.summary);
  if (s) h += `<p class="body-m on" style="margin:0">${esc(s)}</p>`;
  h += `<div class="kpis">${kpi("Views", Fmt.compact(t.views), null, "on")}${kpi("Engagement", Fmt.compact(t.engagements), null, "on")}${kpi(tr("Konten", "Content"), Fmt.num(t.contents || 0), "+ " + (t.stories || 0) + " Story", "on")}</div>`;
  h += erRow(t, "var(--on)", key);
  h += `<div class="label-l on">${tr("Organik vs Paid Boost", "Organic vs Paid Boost")}</div>` + organicPaidTable(t, true);
  const views = OWN.map(p => [p, ((c.metrics.byPlatform || []).find(x => x.platform === p) || {}).metrics?.views || 0]);
  if (views.some(v => v[1] > 0)) {
    h += `<div class="label-m on">${tr("Porsi views per platform", "Views share by platform")}</div>`;
    h += stack(views.map(([p, v], i) => ({ v, c: `var(--s${i})`, t: Fmt.platform(p) })));
    h += legend(views.map(([p, v], i) => [`${Fmt.platform(p)} ${Fmt.compact(v)}`, `var(--s${i})`]));
  }
  const fol = (c.followers || []).filter(f => isNum(f.end));
  if (fol.length) h += `<div class="body-s on">${tr("Followers/subscriber: ", "Followers/subscribers: ")}${esc(fol.map(f => `${Fmt.platform(f.platform)} ${Fmt.compact(f.end)}${isNum(f.start) && f.end !== f.start ? ` (${Fmt.signedNum(f.end - f.start)})` : ""}`).join(" · "))}</div>`;
  return `<a class="card link ${cls(key)}" href="#/creator/${key}" aria-label="${esc(Fmt.creator(key))} · ${tr("Detail", "Details")}">${h}</a>`;
}
function sheetCta(m) {
  if (!m.sheetUrl) return "";
  return card(sectTitle(tr("Rekap lengkap", "Full recap"), tr("Semua konten tayang ", "Every published post for ") + Fmt.ym(m.ym) + tr(" ada di Campaign Tracker.", " is in the Campaign Tracker.")) +
    `<div><a class="btn outline" href="${esc(m.sheetUrl)}" target="_blank" rel="noopener">${tr("Buka ", "Open ")}Campaign Tracker ${esc(m.ym)}${tr(" di Google Sheets ↗", " in Google Sheets ↗")}</a></div>`);
}
/* ---------------- home: compared with last month, and goals ---------------- */
let GOALS = [];
async function loadGoals() {
  try { GOALS = (await (await fetch("goals.json", { cache: "no-cache" })).json()).periods || []; render(); }
  catch (e) { /* the goals card stays hidden */ }
}
const prevYm = ym => { const y = +ym.slice(0, 4), m = +ym.slice(4); return m === 1 ? `${y - 1}12` : String(y * 100 + m - 1); };
const monthDays = ym => new Date(Date.UTC(+ym.slice(0, 4), +ym.slice(4), 0)).getUTCDate();
const prevTried = new Set();
/** Loads the month before the chosen one, once per tracker update, so a failed download is not retried in a loop. */
function ensurePrevMonth(ym) {
  const ref = ((S.index && S.index.months) || []).find(m => m.ym === prevYm(ym));
  if (!ref) return null;
  const key = ref.ym + "|" + ref.updatedAt;
  if (!prevTried.has(key)) { prevTried.add(key); setTimeout(() => loadMonth(ref.ym)); }
  return cachedMonth(ref.ym);
}
/** Days of the month the numbers cover: up to the last measured post while the month is running, else the whole month. Same rule as daysCovered_ in Code.gs. */
function daysCovered(m) {
  const running = (m.generatedAt || "").slice(0, 7).replace("-", "") === m.ym;
  if (!running) return monthDays(m.ym);
  const last = (m.posts || []).filter(p => isNum(p.views) && p.type !== "STORY").reduce((d, p) => (p.date > d ? p.date : d), "");
  return last ? +last.slice(8, 10) : 0;
}
const MIN_DAYS = 7; // fewer days than this say nothing about a month
function paceOf(m, key) {
  const c = creatorOf(m, key), o = c && c.metrics.total && c.metrics.total.organic, days = daysCovered(m);
  if (!o || !days) return null;
  return { viewsDay: isNum(o.views) ? o.views / days : null, engDay: isNum(o.engagements) ? o.engagements / days : null,
    viewsPost: isNum(o.views) && o.measured > 0 ? o.views / o.measured : null, er: o.avgEr };
}
/** Whole percent, rounded the same way as the headline above the table. */
function change(a, b) {
  const n = Math.round((b - a) / a * 100);
  return n === 0 ? ["0%", "flat"] : [(n > 0 ? "▲" : "▼") + Math.abs(n) + "%", n > 0 ? "up" : "down"];
}
function versusBlock(m, prev, key) {
  const a = paceOf(prev, key), b = paceOf(m, key);
  let h = `<div class="row">${avatar(key, 36)}<span class="title-s on">${esc(Fmt.creator(key))}</span></div>`;
  if (!a || !b || !isNum(a.viewsDay) || !isNum(b.viewsDay)) return `<div class="vs ${cls(key)}">${h}<div class="body-s c2">${tr("Data belum cukup untuk dibandingkan.", "Not enough data to compare yet.")}</div></div>`;
  const ch = a.viewsDay > 0 ? (b.viewsDay - a.viewsDay) / a.viewsDay * 100 : null, last = Fmt.ym(prev.ym);
  const n = isNum(ch) ? Math.round(Math.abs(ch)) : 0;
  if (daysCovered(m) < MIN_DAYS) h += `<div class="verdict flat">${tr("Masih terlalu awal untuk dinilai", "Too early to judge")}</div>`;
  else if (isNum(ch)) h += `<div class="verdict ${n < 5 ? "flat" : ch > 0 ? "up" : "down"}">${n < 5 ? tr(`Views hampir sama dengan ${last}`, `Views about the same as ${last}`)
    : ch > 0 ? tr(`▲ Views naik ${n}% dari ${last}`, `▲ Views up ${n}% on ${last}`) : tr(`▼ Views turun ${n}% dari ${last}`, `▼ Views down ${n}% on ${last}`)}</div>`;
  const rows = [[tr("Views per hari", "Views per day"), "viewsDay", "num"], [tr("Views per konten", "Views per post"), "viewsPost", "num"],
    [tr("Engagement per hari", "Engagement per day"), "engDay", "num"], [tr("Rata-rata ER", "Average ER"), "er", "pct"]];
  const f = (kind, v) => (!isNum(v) ? "-" : kind === "pct" ? Fmt.pct(v) : Fmt.compact(Math.round(v)));
  h += `<div class="tbl" style="--cols:1.5fr 1fr 1fr .9fr"><div class="tr head"><span></span><span class="r">${esc(Fmt.ym(prev.ym, true))}</span><span class="r">${esc(Fmt.ym(m.ym, true))}</span><span class="r">Δ</span></div>${rows.map(([l, k, kind], i) => {
    const [dt, dc] = kind === "pct" || !(a[k] > 0) || !isNum(b[k]) ? delta(kind, a[k], b[k]) : change(a[k], b[k]);
    return `<div class="tr ${i % 2 ? "alt" : ""}"><span>${esc(l)}</span><span class="r">${esc(f(kind, a[k]))}</span><span class="r semi">${esc(f(kind, b[k]))}</span><span class="r ${dc}">${esc(dt)}</span></div>`;
  }).join("")}</div>`;
  return `<div class="vs ${cls(key)}">${h}</div>`;
}
function versusCard(m) {
  const prev = ensurePrevMonth(m.ym);
  if (!prev) return "";
  const days = daysCovered(m), all = monthDays(m.ym);
  let h = sectTitle(tr("Dibanding bulan lalu", "Compared with last month"), tr("Hanya konten organik, tanpa Paid Boost", "Organic posts only, without Paid Boost"));
  h += `<div class="two">${CREATORS.map(k => versusBlock(m, prev, k)).join("")}</div>`;
  if (days < all) h += `<div class="body-s cm">${tr(`Data ${Fmt.ym(m.ym)} baru mencakup ${days} dari ${all} hari, jadi dibandingkan per hari. Views konten baru masih bisa bertambah.`,
    `${Fmt.ym(m.ym)} covers ${days} of ${all} days so far, so totals are compared per day. Newer posts can still gain views.`)}</div>`;
  return card(h);
}
function goalValue(g, m) {
  if (g.kind === "SAVES") {
    const v = CREATORS.flatMap(k => ((creatorOf(m, k) || { metrics: {} }).metrics.byPlatform || []).filter(p => g.platforms.includes(p.platform)).map(p => p.metrics.organic && p.metrics.organic.saves)).filter(isNum);
    return { v: v.length ? v.reduce((a, b) => a + b, 0) : null, c: "var(--primary)", l: tr("Saves bulan ini, ", "Saves this month, ") + g.platforms.map(Fmt.platform).join(" + "), hint: tr("Dedy + Anya, organik", "Dedy + Anya, organic") };
  }
  const f = ((creatorOf(m, g.creator) || {}).followers || []).find(x => x.platform === g.platform);
  const on = (m.posts || []).filter(p => p.creator === g.creator && p.platform === g.platform && isNum(p.followers)).reduce((d, p) => (p.date > d ? p.date : d), "");
  return { v: f && isNum(f.end) ? f.end : null, k: g.creator, c: "var(--s0)", l: tr(`${g.platform === "YT" ? "Subscriber" : "Followers"} ${Fmt.platform(g.platform)} ${Fmt.creatorShort(g.creator)}`, `${Fmt.creatorShort(g.creator)}'s ${Fmt.platform(g.platform)} ${g.platform === "YT" ? "subscribers" : "followers"}`), hint: on ? tr("tercatat ", "recorded ") + Fmt.date(on) : "" };
}
function goalsCard(m) {
  const p = GOALS.find(x => m.ym >= x.from && m.ym <= x.to);
  if (!p) return "";
  return card(sectTitle(tr("Progres target", "Progress towards goals"), tr(p.id, p.en)) + `<div class="goals">${p.goals.map(g => {
    const x = goalValue(g, m), has = isNum(x.v), done = has && x.v >= g.target;
    const pct = has ? Math.min(100, Math.floor(x.v / g.target * 1000) / 10) : 0;
    return `<div class="goal ${x.k ? cls(x.k) : ""}"><div class="label-l">${esc(x.l)}</div>
      <div><span class="gv">${esc(has ? Fmt.num(x.v) : "-")}</span> <span class="body-s c2">${tr("dari ", "of ")}${esc(Fmt.num(g.target))}</span></div>
      <div class="gbar" role="progressbar" aria-label="${esc(x.l)}" aria-valuemin="0" aria-valuemax="100" aria-valuenow="${pct}"><span style="width:${pct}%;background:${x.c}"></span></div>
      <div class="body-s ${done ? "up" : ""}">${!has ? tr("Belum tercatat bulan ini", "Not recorded this month yet") : done ? tr("Target tercapai", "Goal reached") : `${nf(0, 1).format(pct)}% · ${tr("kurang ", "")}${esc(Fmt.num(g.target - x.v))}${tr("", " to go")}`}</div>
      <div class="body-s cm">${esc(x.hint)}</div></div>`;
  }).join("")}</div>`);
}

function homeScreen() {
  const months = (S.index && S.index.months) || [];
  const curSuffix = tr(" (berjalan)", " (current)");
  const below = `<div class="row">${months.length ? dropdown("month", S.selectedYm, months.map(m => [m.ym, Fmt.ym(m.ym) + (m.ym === S.index.currentYm ? curSuffix : "")]), tr("Bulan", "Month")) : ""}
    ${S.loading.month || S.loading.index ? `<span class="spin" style="color:var(--primary)"></span>` : ""}<span class="grow"></span>${updateControls()}</div>`;
  let body = "";
  if (S.error) body += note(S.error, true);
  body += syncCard();
  const m = S.selectedYm ? cachedMonth(S.selectedYm) : null;
  if (m) {
    body += versusCard(m) + goalsCard(m) + keySummary(m);
    body += `<div class="two">${creatorCard(m, "DEDY")}${creatorCard(m, "ANYA")}</div>`;
    body += contentCountsCard();
    body += sheetCta(m);
  } else if (S.loading.month || S.loading.index) body += card(progress() + `<div class="c2">${tr("Memuat data…", "Loading data…")}</div>`);
  else if (!months.length) body += card(empty(tr("Belum ada data", "No data yet"), tr("Engine belum menyelesaikan pembaruan pertama. Coba lagi beberapa menit lagi.", "The engine hasn't finished its first update yet. Try again in a few minutes.")));
  else body += card(empty(tr("Data bulan ini belum tersedia", "This month isn't available yet"), tr("Pilih bulan lain atau perbarui data.", "Pick another month or update the data.")));
  return header({ title: "DMG Dashboard", subtitle: "Paman Dedy × Anya MalaikaGallery", below }) + `<main class="page">${body}</main>`;
}

/* ---------------- screens: creator detail ---------------- */
function creatorScreen(key) {
  const m = S.selectedYm ? cachedMonth(S.selectedYm) : null;
  const c = creatorOf(m, key);
  const hdr = header({ title: Fmt.creator(key), subtitle: Fmt.ym(S.selectedYm) + " · " + handles(key), back: true, tint: cls(key), who: key });
  if (!m || !c) return hdr + `<main class="page">${card(empty(tr("Data belum tersedia", "No data yet"), tr("Kembali dan pilih bulan lain.", "Go back and choose another month.")))}</main>`;
  const t = c.metrics.total || {};
  const plats = (c.metrics.byPlatform || []).filter(p => OWN.includes(p.platform));

  let summary = sectTitle(tr("Ringkasan ", "Summary · ") + Fmt.ym(m.ym), "YouTube, Instagram & TikTok", "on");
  summary += `<p class="body-l on" style="margin:0">${esc(bi(c.summary) || tr("Ringkasan AI belum tersedia. Angka tetap dihitung langsung dari tracker.", "AI summary not available yet. Numbers are still calculated from the tracker."))}</p>`;
  summary += `<div class="kpis">${kpi("Views", Fmt.num(t.views), null, "on")}${kpi("Engagement", Fmt.num(t.engagements), null, "on")}${kpi(tr("Konten tayang", "Published"), String(t.contents || 0), "+ " + (t.stories || 0) + " Story", "on")}</div>`;
  summary += erRow(t, "var(--on)", key);
  if (t.pending > 0) summary += note(tr(`${t.pending} konten belum diisi metriknya; ditampilkan sebagai "-" dan belum ikut dihitung.`, `${t.pending} posts have no metrics yet; shown as "-" and not counted yet.`));

  const types = TYPE_ORDER.filter(x => (c.volume.total || {})[x] > 0);
  const tc = x => `var(--s${Math.min(TYPE_ORDER.indexOf(x), 6)})`;
  const total = Object.values(c.volume.total || {}).reduce((a, b) => a + b, 0);
  let vol = sectTitle(tr("Jumlah konten per jenis", "Content count by type"), tr(`Total ${total} konten bulan ini`, `${total} posts this month`));
  vol += `<div class="flow">${types.map(x => pill(`${Fmt.type(x)} ${c.volume.total[x]}`, "p-cont")).join("")}</div>`;
  (c.volume.byPlatform || []).forEach(pc => {
    const n = Object.values(pc.counts || {}).reduce((a, b) => a + b, 0);
    vol += `<div style="display:flex;flex-direction:column;gap:6px"><div class="row"><span class="label-l grow">${esc(Fmt.platform(pc.platform))}</span><span class="label-m c2 num">${n} ${tr("konten", "posts")}</span></div>
      ${stack(types.map(x => ({ v: (pc.counts || {})[x] || 0, c: tc(x), t: Fmt.type(x) })))}
      <div class="body-s c2">${esc(types.filter(x => (pc.counts || {})[x] > 0).map(x => `${pc.counts[x]} ${Fmt.type(x)}`).join(" · ") || tr("Tidak ada konten", "No content"))}</div></div>`;
  });
  vol += legend(types.map(x => [Fmt.type(x), tc(x)]));
  vol += note(tr('Story dihitung jumlahnya saja; views dan engagement Story tidak dicatat ("-").', 'Stories are counted only; their views and engagement aren\'t tracked ("-").'));

  let op = sectTitle(tr("Organik vs Paid Boost", "Organic vs Paid Boost"), tr("Semua kanal · Total = gabungan organik + paid", "All channels · Total = organic + paid combined"));
  op += organicPaidTable(t);
  plats.filter(p => p.metrics.paidBoost && p.metrics.paidBoost.contents > 0).forEach(p => { op += `<div class="label-l">${esc(Fmt.platform(p.platform))}</div>` + organicPaidTable(p.metrics, true); });
  op += `<div class="body-s cm">${tr("Rata-rata ER = rata-rata ER tiap konten. ER keseluruhan = total engagement ÷ total views.", "Average ER = mean of each post's ER. Overall ER = total engagement ÷ total views.")}</div>`;

  let met = sectTitle(tr("Perolehan performa", "Performance totals"), tr("Grand total & dipisah per platform", "Grand total & split by platform"));
  met += `<div class="kpis">${kpi("Views", Fmt.num(t.views), null, "on")}${kpi(tr("Komentar", "Comments"), Fmt.num(t.comments), null, "on")}${kpi("Share & Repost", Fmt.num(t.shares), null, "on")}${kpi("Saves", Fmt.num(t.saves), null, "on")}${kpi("Likes", Fmt.num(t.likes), null, "on")}</div>`;
  met += `<hr class="div"><div class="label-l">${tr("Views per platform", "Views by platform")}</div>`;
  met += hbars(plats.map((p, i) => [Fmt.platform(p.platform), p.metrics.views, `var(--s${Math.min(i, 6)})`]));
  met += `<hr class="div">`;
  const all = plats.map(p => p.metrics).concat([t]);
  const mrows = [[tr("Konten", "Posts"), x => String(x.contents || 0)], ["Story", x => String(x.stories || 0)], ["Views", x => Fmt.compact(x.views)], ["Likes", x => Fmt.compact(x.likes)],
    [tr("Komentar", "Comments"), x => Fmt.compact(x.comments)], ["Share & Repost", x => Fmt.compact(x.shares)], ["Saves", x => Fmt.compact(x.saves)], ["Engagement", x => Fmt.compact(x.engagements)], [tr("Rata-rata ER", "Avg ER"), x => Fmt.pct(x.avgEr)]];
  met += table(`1.3fr ${all.map(() => "1fr").join(" ")}`, plats.map(p => Fmt.platform(p.platform)).concat(["Total"]), mrows.map(([l, f]) => [l, ...all.map(f)]), { boldLast: true });
  met += `<div class="body-s cm">${tr('"-" = data tidak tersedia di platform itu (mis. YouTube tidak punya data share & saves) atau belum diisi.', '"-" = not available on that platform (e.g. YouTube has no share & save data) or not filled in yet.')}</div>`;

  const left = [card(summary, cls(key)), card(vol), card(op), card(met)].join("");
  const right = [rankingsCard(m, c), contentList(m, key), sheetCta(m)].join("");
  return hdr + `<main class="page ${cls(key)}"><div class="two"><div class="col">${left}</div><div class="col">${right}</div></div></main>`;
}

function rankingsCard(m, c) {
  const first = (c.rankings || []).find(r => r.poolSize > 0);
  const p = S.rankP[c.key] || (first && first.platform) || "YT";
  const r = (c.rankings || []).find(x => x.platform === p);
  let h = sectTitle(tr("Konten works & kurang works", "Top & underperforming content"), tr("Per platform · views, engagement & ER dibanding rata-rata platform bulan ini", "Per platform · views, engagement & ER vs. the platform's monthly average"));
  h += note(tr("Hanya konten Organik. Konten bertanda Paid Boost tidak pernah ditampilkan di sini. Konten masuk jika ER-nya dalam rentang ±0,75 poin dari rata-rata ER organik platform.", "Organic posts only. Posts tagged Paid Boost are never featured here. A post qualifies when its ER is within ±0.75 points of the platform's organic average ER."));
  h += chips("rankp", OWN.map(x => [x, Fmt.platform(x)]), p, true);
  if (!r || !r.poolSize) return card(h + note(tr(`Belum ada konten ${Fmt.platform(p)} dengan metrik bulan ini.`, `No ${Fmt.platform(p)} posts with metrics this month yet.`)));
  h += `<div class="body-s c2">${tr(`Rata-rata ER organik ${Fmt.platform(p)}: `, `${Fmt.platform(p)} organic average ER: `)}${esc(Fmt.pct(r.avgEr))}${tr(` · dari ${r.poolSize} konten organik terukur`, ` · from ${r.poolSize} measured organic posts`)}</div>`;
  const post = id => (m.posts || []).find(x => x.id === id);
  const ins = id => (m.insights || []).find(x => x.postId === id);
  h += `<div class="rankhdr top">${tr("3 konten yang works", "3 content that works")}</div>`;
  if (!r.top.length) h += `<div class="body-s c2">${tr("Belum ada konten yang memenuhi kriteria.", "No posts meet the criteria yet.")}</div>`;
  r.top.forEach((id, i) => { const x = post(id); if (x) h += postCard(x, ins(id), i + 1, true, r.avgEr); });
  if (r.top.length > 0 && r.top.length < 3) h += `<div class="body-s cm">${tr(`Hanya ${r.top.length} konten yang memenuhi kriteria.`, `Only ${r.top.length} post(s) meet the criteria.`)}</div>`;
  h += `<div class="rankhdr bottom">${tr("3 konten yang kurang works", "3 content that underperformed")}</div>`;
  if (!r.bottom.length) h += `<div class="body-s c2">${tr("Tidak ada konten yang memenuhi kriteria.", "No posts meet the criteria.")}</div>`;
  r.bottom.forEach((id, i) => { const x = post(id); if (x) h += postCard(x, ins(id), i + 1, false, r.avgEr); });
  return card(h);
}
function postCard(p, ins, rank, top, avgEr) {
  let h = `<div class="flow">${pill("#" + rank, top ? "st-PUBLISHED" : "st-REJECTED")}${pill(Fmt.platform(p.platform) + " · " + Fmt.type(p.type), "p-cont")}${pill(p.paid ? "Paid Boost" : tr("Organik", "Organic"), p.paid ? "p-paid" : "p-org")}${pill(Fmt.date(p.date), "p-track")}</div>`;
  h += `<div class="body-m">${esc(p.desc)}</div>`;
  h += `<div class="mini">${[["Views", Fmt.num(p.views)], ["Likes", Fmt.num(p.likes)], [tr("Komentar", "Comments"), Fmt.num(p.comments)], ["Share", Fmt.num(p.shares)], ["Saves", Fmt.num(p.saves)], ["ER", Fmt.pct(p.er)]].map(([l, v]) => `<div><span class="label-s cm">${esc(l)}</span><b>${esc(v)}</b></div>`).join("")}</div>`;
  if (isNum(p.er) && isNum(avgEr)) h += `<div class="label-m num" style="color:${top ? "var(--pub-fg)" : "var(--rej-fg)"}">ER ${esc(Fmt.pct(p.er))} · ${esc(Fmt.signedPts(p.er - avgEr))} ${tr("poin vs rata-rata", "pts vs average")} ${esc(Fmt.pct(avgEr))}</div>`;
  if (ins) {
    const box = (t, b) => `<div class="aibox"><span class="h">${esc(t)}</span><span class="body-m">${esc(bi(b) || "-")}</span></div>`;
    h += box(tr("Konten apa ini", "What it is"), ins.what) + box(top ? tr("Kenapa works", "Why it worked") : tr("Kenapa kurang works", "Why it underperformed"), ins.why) + box(top ? tr("Cara mengulang", "How to repeat it") : tr("Saran perbaikan", "How to improve"), ins.tip);
  } else h += `<div class="body-s cm">${tr("Analisis AI belum tersedia untuk konten ini.", "AI analysis isn't available for this post yet.")}</div>`;
  if (p.link) h += `<div><a class="btn outline" href="${esc(p.link)}" target="_blank" rel="noopener">${tr("Lihat konten ↗", "View post ↗")}</a></div>`;
  return `<div class="post">${h}</div>`;
}
function contentList(m, key) {
  const f = S.postF[key] || (S.postF[key] = { platform: "ALL", type: "ALL", limit: 30 });
  const all = (m.posts || []).filter(p => p.creator === key);
  const plats = ["ALL"].concat(["YT", "IG", "TT", "PARTNER"].filter(p => all.some(x => x.platform === p)));
  const types = ["ALL"].concat(TYPE_ORDER.filter(t => all.some(x => x.type === t)));
  const list = all.filter(p => (f.platform === "ALL" || p.platform === f.platform) && (f.type === "ALL" || p.type === f.type));
  let h = sectTitle(tr("Semua konten tayang", "All published content"), tr(`${list.length} konten · ketuk ↗ untuk membuka`, `${list.length} posts · tap ↗ to open`));
  h += `<div class="row wrap">${dropdown("postp", f.platform, plats.map(p => [p, p === "ALL" ? tr("Semua platform", "All platforms") : Fmt.platform(p)]), "Platform")}
    ${dropdown("postt", f.type, types.map(t => [t, t === "ALL" ? tr("Semua jenis", "All types") : Fmt.type(t)]), tr("Jenis konten", "Content type"))}</div>`;
  h += `<div class="list">${list.slice(0, f.limit).map(p => {
    const metric = p.type === "STORY" ? tr("Story · metrik tidak dihitung (-)", "Story · metrics not tracked (-)") : p.pending ? tr("Metrik belum diisi (-)", "Metrics not filled in yet (-)")
      : `${Fmt.compact(p.views)} views · ${Fmt.compact(p.eng)} eng · ER ${Fmt.pct(p.er)}`;
    return `<div class="postrow"><div><span class="label-m strong">${esc(Fmt.date(p.date) + " · " + Fmt.platform(p.platform) + " · " + Fmt.type(p.type) + (p.paid ? " · Paid Boost" : ""))}</span>
      <span class="body-s">${esc(p.desc)}</span>${p.collab ? `<span class="label-s cm">${tr("Kolaborasi: ", "Collab: ")}${esc(p.collab)}</span>` : ""}
      <span class="label-s c2 num">${esc(metric)}</span></div>${p.link ? `<a class="linkbtn" href="${esc(p.link)}" target="_blank" rel="noopener" aria-label="${tr("Buka konten", "Open post")}">↗</a>` : ""}</div>`;
  }).join("")}</div>`;
  if (list.length > f.limit) h += `<div><button class="btn text" data-act="postmore">${tr(`Tampilkan lebih banyak (${list.length - f.limit})`, `Show more (${list.length - f.limit})`)}</button></div>`;
  return card(h);
}

/* ---------------- screens: posts (search & Organic / Paid Boost tags) ---------------- */
const indexYms = () => ((S.index && S.index.months) || []).map(m => m.ym);
const indexYears = () => [...new Set(indexYms().map(ym => ym.slice(0, 4)))].sort().reverse();
/** Files behind the chosen period: one month, or one compact file per year (month files if the engine is older than 1.5.0). */
function postSources() {
  const f = S.poF, yms = indexYms();
  if (f.period.length === 6) { const y = f.period.slice(0, 4); return [libRef(y) && cachedLib(y) ? y : f.period]; } // no download if the year is here
  if (libYears()) return libYears().map(y => y.year).filter(y => f.period === "ALL" || y === f.period);
  return yms.filter(ym => f.period === "ALL" || ym.startsWith(f.period));
}
const sourceData = k => (k.length === 4 ? cachedLib(k) : cachedMonth(k));
/** Fetches the files being shown, once per index version. */
function ensurePosts() {
  postSources().forEach(k => {
    const ref = k.length === 4 ? libRef(k) : ((S.index && S.index.months) || []).find(m => m.ym === k);
    const stamp = (ref && ref.updatedAt) || "-";
    if (S.poReq[k] === stamp) return;
    S.poReq[k] = stamp;
    S.loading["p" + k] = true;
    setTimeout(() => (k.length === 4 ? loadLib(k) : loadMonth(k)).finally(() => { S.loading["p" + k] = false; render(); }));
  });
}
function openPosts(filter) {
  S.poF = { ...PO_DEFAULT, ...filter };
  go("#/posts");
}
const SORTS = () => [["date", tr("Terbaru", "Most recent")], ["er", tr("ER tertinggi", "Highest ER")], ["views", tr("Views terbanyak", "Most views")],
  ["likes", tr("Likes terbanyak", "Most likes")], ["comments", tr("Komentar terbanyak", "Most comments")], ["saves", tr("Saves terbanyak", "Most saves")],
  ["shares", tr("Share & Repost terbanyak", "Most shares & reposts")], ["eng", tr("Engagement tertinggi", "Highest engagement")]];
const typeMatches = (p, type) => (type === "ALL" ? p.type !== "STORY" : p.type === type);
const searchWords = q => q.toLowerCase().split(/\s+/).filter(Boolean);
/** Every filter except the content type, so the type counts always match the list below them. */
function postsInScope(skipGadgets) {
  const f = S.poF, words = searchWords(f.q);
  return postSources().flatMap(k => (sourceData(k) || {}).posts || []).filter(p => {
    if (f.period !== "ALL" && !p.id.startsWith(f.period)) return false;
    if (f.creator !== "ALL" && p.creator !== f.creator) return false;
    if (f.status !== "ALL" && (f.status === "PAID") !== !!p.paid) return false;
    if (f.platform !== "ALL" && p.platform !== f.platform) return false;
    if (!skipGadgets && f.gadgets.length && !gadgetsOf(p).some(g => f.gadgets.includes(g))) return false;
    if (!words.length) return true;
    const text = ((p.desc || "") + " " + (p.collab || "")).toLowerCase();
    return words.every(w => text.includes(w));
  });
}
/** Highest first; posts without that number go last, then newest first. */
function sortPosts(list, key) {
  const newest = (a, b) => (b.date || "").localeCompare(a.date || "");
  return list.sort(key === "date" ? newest : (a, b) => (isNum(b[key]) ? b[key] : -1) - (isNum(a[key]) ? a[key] : -1) || newest(a, b));
}
function addCounts(into, counts) { Object.keys(counts || {}).forEach(t => { into[t] = (into[t] || 0) + counts[t]; }); return into; }
/** Counts by type from the index alone (no download). */
function libCounts(year, creator) {
  const out = {};
  (libYears() || []).filter(y => year === "ALL" || y.year === year).forEach(y =>
    CREATORS.filter(k => creator === "ALL" || k === creator).forEach(k => addCounts(out, y.counts[k])));
  return out;
}
const noStory = counts => Object.keys(counts).reduce((n, t) => n + (t === "STORY" ? 0 : counts[t]), 0);
const since = () => { const first = indexYms().sort()[0]; return first ? tr("Sejak ", "Since ") + Fmt.ym(first) : ""; };
function typeCounts(scope) {
  const f = S.poF, ks = postSources();
  let counts = null;
  if (ks.every(sourceData)) { counts = {}; scope.forEach(p => { counts[p.type] = (counts[p.type] || 0) + 1; }); }
  else if (libYears() && f.period.length !== 6 && f.status === "ALL" && f.platform === "ALL" && !f.gadgets.length && !f.q.trim()) counts = libCounts(f.period, f.creator);
  const types = TYPE_ORDER.filter(t => t !== "STORY" && ((counts && counts[t]) || f.type === t)).concat("STORY");
  const tile = (t, label, n) => `<button class="typetab" data-act="pot" data-v="${t}" aria-pressed="${f.type === t}">${esc(label)} <b>${counts ? Fmt.num(n || 0) : "…"}</b></button>`;
  return `<div class="types" role="group" aria-label="${tr("Jenis konten", "Content type")}">${tile("ALL", tr("Semua", "All"), counts && noStory(counts))}${types.map(t => tile(t, Fmt.type(t), counts && counts[t])).join("")}</div>`;
}
function tagCard(p) {
  const ed = tagEdit(p), cur = ed ? ed.status : p.paid ? "PAID" : "ORGANIC", gs = gadgetsOf(p);
  let h = `<div class="flow">${pill(Fmt.creatorShort(p.creator), "p-contS")}<label class="pill tagpick ${cur === "PAID" ? "p-paid" : "p-org"}"><span class="sr">${tr("Organik atau Paid Boost", "Organic or Paid Boost")}</span>
    <select data-act="tag" data-id="${esc(p.id)}" ${S.saving ? "disabled" : ""}><option value="ORGANIC" ${cur === "ORGANIC" ? "selected" : ""}>${tr("Organik", "Organic")}</option><option value="PAID" ${cur === "PAID" ? "selected" : ""}>Paid Boost</option></select>${icon("drop")}</label>${ed ? pill(tr("Belum dikirim", "Not sent yet"), "st-ADAPTED") : ""}</div>`;
  h += `<div class="label-m c2">${esc([Fmt.date(p.date), Fmt.platform(p.platform), Fmt.type(p.type)].join(" · "))}</div>`;
  h += `<div class="body-m">${esc(p.desc || "-")}</div>`;
  if (gs.length) h += `<div class="label-m strong">${esc(gs.map(gadgetLabel).join(" · "))}</div>`;
  if (p.collab) h += `<div class="label-s cm">${tr("Kolaborasi: ", "Collab: ")}${esc(p.collab)}</div>`;
  if (p.type === "STORY") h += `<div class="label-s c2">${tr("Story · metrik tidak dihitung (-)", "Story · metrics not tracked (-)")}</div>`;
  else if (p.pending) h += `<div class="label-s c2">${tr("Metrik belum diisi (-)", "Metrics not filled in yet (-)")}</div>`;
  else h += `<div class="mini">${[["views", "Views"], ["likes", "Likes"], ["comments", tr("Komentar", "Comments")], ["shares", "Share & Repost"], ["saves", "Saves"], ["eng", "Engagement"], ["er", "ER"]].map(([k, l]) => `<div class="${S.poF.sort === k ? "hit" : ""}"><span class="label-s cm">${esc(l)}</span><b>${esc(k === "er" ? Fmt.pct(p.er) : Fmt.num(p[k]))}</b></div>`).join("")}</div>`;
  if (p.link) h += `<div><a class="linkbtn" href="${esc(p.link)}" target="_blank" rel="noopener">${tr("Lihat konten ↗", "View post ↗")}</a></div>`;
  return `<article class="card p16 ${cls(p.creator)}">${h}</article>`;
}
/** Everything under the search box. Re-rendered on its own while typing, so the keyboard isn't interrupted. */
function postResults(scope) {
  const f = S.poF, ks = postSources(), list = sortPosts(scope.filter(p => typeMatches(p, f.type)), f.sort);
  const loading = ks.some(k => S.loading["p" + k]), missing = ks.filter(k => !sourceData(k) && !S.loading["p" + k]);
  const pages = Math.max(1, Math.ceil(list.length / PO_PAGE)), page = Math.min(f.page, pages - 1), from = page * PO_PAGE;
  const shown = list.slice(from, from + PO_PAGE);
  let h = `<div class="span"><div class="label-l c2" role="status">${tr(`${Fmt.num(list.length)} konten`, `${Fmt.num(list.length)} posts`)} · ${esc(periodLabel())}</div>
    ${list.length ? `<div class="body-s cm">${tr("Label Organik / Paid Boost di kartu bisa diketuk untuk mengubahnya.", "Tap the Organic / Paid Boost label on a post to change it.")}</div>` : ""}</div>`;
  if (loading) h += `<div class="span">${progress()}</div>`;
  if (missing.length && !loading) h += `<div class="span">${note(tr("Belum bisa dimuat: ", "Couldn't load: ") + missing.map(k => (k.length === 4 ? k : Fmt.ym(k))).join(", "), true)}<div style="margin-top:8px"><button class="btn outline sm" data-act="poretry">${tr("Coba lagi", "Try again")}</button></div></div>`;
  if (!list.length && !loading && !missing.length) h += `<div class="span">${card(empty(tr("Tidak ada konten", "No posts"), f.period !== "ALL" ? tr("Coba kata lain, atau hapus filter periode.", "Try another word, or remove the period filter.") : tr("Tidak ada konten yang cocok dengan pencarian ini.", "No posts match this search.")))}</div>`;
  h += shown.map(tagCard).join("");
  if (pages > 1) h += `<nav class="span pager" aria-label="${tr("Halaman", "Pages")}"><button class="btn outline sm" data-act="popage" data-v="${page - 1}" ${page ? "" : "disabled"}>${tr("Sebelumnya", "Previous")}</button>
    <span class="label-m c2 num">${Fmt.num(from + 1)}–${Fmt.num(from + shown.length)} ${tr("dari", "of")} ${Fmt.num(list.length)}<br>${tr("Halaman", "Page")} ${page + 1}/${pages}</span>
    <button class="btn outline sm" data-act="popage" data-v="${page + 1}" ${page < pages - 1 ? "" : "disabled"}>${tr("Berikutnya", "Next")}</button></nav>`;
  return h;
}
function periodLabel() {
  const p = S.poF.period;
  return p === "ALL" ? since() || tr("Sepanjang waktu", "Lifetime") : p.length === 6 ? Fmt.ym(p) : tr("Tahun ", "Year ") + p;
}
/** What is switched on, as [filter, value, label]. */
function postFilters() {
  const f = S.poF, out = [];
  if (f.period !== "ALL") out.push(["period", "", periodLabel()]);
  if (f.creator !== "ALL") out.push(["creator", "", Fmt.creator(f.creator)]);
  if (f.status !== "ALL") out.push(["status", "", f.status === "PAID" ? "Paid Boost" : tr("Organik", "Organic")]);
  if (f.platform !== "ALL") out.push(["platform", "", Fmt.platform(f.platform)]);
  f.gadgets.forEach(g => out.push(["gadgets", g, gadgetLabel(g)]));
  return out;
}
const searchBox = (id, act, q, label) => `<label class="search"><span class="sr">${label}</span>${icon("search")}<input type="search" id="${id}" data-act="${act}" enterkeyhint="search" autocomplete="off" placeholder="${label}…" value="${esc(q)}"></label>`;
function postsScreen() {
  ensurePosts();
  const f = S.poF, scope = postsInScope(), on = postFilters();
  let filter = searchBox("postq", "poq", f.q, tr("Cari konten", "Search posts"));
  filter += `<div class="bar">${filterButton("posts", on.length)}${dropdown("pos-sort", f.sort, SORTS(), tr("Urutkan", "Sort by"))}</div>`;
  filter += activeFilters(on);
  if (f.sort === "saves" || f.sort === "shares") filter += note(tr("Sebagian besar konten YouTube tidak punya data saves dan share, jadi muncul di urutan akhir.", "Most YouTube posts have no saves or shares data, so they come last."));
  filter += `<div id="postcounts">${typeCounts(scope)}</div>`;
  const hdr = header({ title: tr("Konten Tayang", "Published Posts"), subtitle: tr("Cari, saring, dan urutkan semua konten", "Search, filter and sort every post") });
  return hdr + `<main class="page">${card(filter, "")}<div class="ideas" id="postresults">${postResults(scope)}</div><div style="height:${Object.keys(S.tags).length ? 72 : 0}px"></div></main>`;
}
const GADGETS_SHORT = 8;
function gadgetChoices() {
  if (!GADGETS.length) return "";
  const f = S.poF, n = {};
  postsInScope(true).filter(p => typeMatches(p, f.type)).forEach(p => gadgetsOf(p).forEach(g => { n[g] = (n[g] || 0) + 1; }));
  // most discussed first; a category without posts only shows while it is ticked
  const all = GADGETS.filter(c => n[c.key] || f.gadgets.includes(c.key)).sort((a, b) => (n[b.key] || 0) - (n[a.key] || 0));
  const shown = S.allGadgets ? all : all.filter((c, i) => i < GADGETS_SHORT || f.gadgets.includes(c.key));
  return `<fieldset class="gadgets"><legend class="label-l">${tr("Gadget yang dibahas", "Gadget discussed")}</legend>
    <div class="body-s c2">${tr("Bisa pilih lebih dari satu. Dibaca dari deskripsi di Campaign Tracker.", "You can pick more than one. Read from the descriptions in the Campaign Tracker.")}</div>
    <div class="checks">${shown.map(c => `<label class="check"><input type="checkbox" data-act="pog" value="${c.key}" ${f.gadgets.includes(c.key) ? "checked" : ""}><span class="grow">${esc(tr(c.id, c.en))}</span><span class="cm num">${Fmt.num(n[c.key] || 0)}</span></label>`).join("") || `<div class="body-s cm">${tr("Tidak ada gadget pada konten ini.", "No gadgets in these posts.")}</div>`}</div>
    ${all.length > shown.length || S.allGadgets ? `<button type="button" class="linkbtn" data-act="allgadgets">${S.allGadgets ? tr("Tampilkan lebih sedikit", "Show fewer") : tr(`Tampilkan ${all.length - shown.length} gadget lainnya`, `Show ${all.length - shown.length} more gadgets`)}</button>` : ""}</fieldset>`;
}
/** The filter panel: slides up on phones, a window on wider screens. Every change applies right away. */
function renderSheet() {
  const el = document.getElementById("sheet"), tab = route().tab;
  if (!S.sheet || S.sheet !== tab || !S.code) { S.sheet = null; if (el.open) el.close(); return; }
  let body, n, label;
  if (S.sheet === "posts") {
    const f = S.poF, months = indexYms();
    body = `<div class="choices">${choice("f-period", tr("Periode", "Period"), f.period, [["ALL", tr("Sepanjang waktu", "Lifetime")]].concat(indexYears().map(y => [y, tr("Tahun ", "Year ") + y]), months.map(m => [m, Fmt.ym(m)])))}
      ${choice("f-creator", tr("Kreator", "Creator"), f.creator, [["ALL", tr("Semua kreator", "All creators")]].concat(CREATORS.map(k => [k, Fmt.creator(k)])))}
      ${choice("f-platform", "Platform", f.platform, [["ALL", tr("Semua platform", "All platforms")]].concat(OWN.concat(["PARTNER"]).map(p => [p, Fmt.platform(p)])))}
      ${choice("f-status", tr("Organik / Paid", "Organic / Paid"), f.status, [["ALL", tr("Organik & Paid", "Organic & Paid")], ["ORGANIC", tr("Organik", "Organic")], ["PAID", "Paid Boost"]])}</div>${gadgetChoices()}`;
    n = postsInScope().filter(p => typeMatches(p, f.type)).length;
    label = tr(`Lihat ${Fmt.num(n)} konten`, `Show ${Fmt.num(n)} posts`);
  } else {
    const f = S.idF;
    body = `<div class="choices">${choice("f-creator", tr("Kreator", "Creator"), f.creator, [["ALL", tr("Semua kreator", "All creators")]].concat(CREATORS.map(k => [k, Fmt.creator(k)])))}
      ${choice("f-month", tr("Bulan usulan", "Proposed month"), f.month, ideaMonths().map(m => [m, m === "ALL" ? tr("Semua bulan", "All months") : Fmt.ym(m)]))}
      ${choice("f-status", tr("Status tayang", "Publishing status"), f.status, [["ALL", tr("Semua status", "All statuses")]].concat(STATUSES.map(s => [s, Fmt.ideaStatus(s)])))}
      ${choice("f-decision", tr("Keputusan klien", "Client decision"), f.decision, [["ALL", tr("Semua keputusan", "All decisions")]].concat(["PENDING"].concat(DECISIONS).map(s => [s, Fmt.decision(s)])))}</div>`;
    n = ideasShown().list.length;
    label = tr(`Lihat ${Fmt.num(n)} ide`, `Show ${Fmt.num(n)} ideas`);
  }
  const old = el.querySelector(".sheet-body"), top = old ? old.scrollTop : 0, ae = document.activeElement;
  const focus = ae && el.contains(ae) && ae.dataset.act ? `[data-act="${ae.dataset.act}"]${ae.type === "checkbox" ? `[value="${ae.value}"]` : ""}` : null;
  el.innerHTML = `<div class="sheet-head"><h2 class="title-l grow" style="margin:0">Filter</h2><button class="iconbtn" data-act="closesheet" aria-label="${tr("Tutup", "Close")}">${icon("close")}</button></div>
    <div class="sheet-body">${body}</div>
    <div class="sheet-foot"><button class="btn text" data-act="clearfilters">${tr("Hapus semua", "Clear all")}</button><button class="btn grow" data-act="closesheet">${label}</button></div>`;
  if (!el.open) el.showModal();
  el.querySelector(".sheet-body").scrollTop = top;
  if (focus) { const t = el.querySelector(focus); if (t) t.focus(); }
}
/** Changes one filter of the screen being shown. */
function setFilter(k, v) {
  if (route().tab === "ideas") { S.idF[k] = v; S.idF.limit = 40; }
  else { S.poF[k] = v; S.poF.page = 0; }
  render();
}
/** Home: published content by type, per year and lifetime. Uses only the index, so it adds no download. */
function contentCountsCard() {
  const months = (S.index && S.index.months) || [];
  if (!months.length) return "";
  const years = indexYears().slice(0, 3), cols = years.concat("ALL");
  const typed = !!libYears();
  const data = cols.map(y => {
    if (typed) return libCounts(y, "ALL");
    const ms = months.filter(m => y === "ALL" || m.ym.startsWith(y)); // engine before 1.5.0: totals only
    return { OTHER: ms.reduce((n, m) => n + (m.contents || 0), 0), STORY: ms.reduce((n, m) => n + (m.stories || 0), 0) };
  });
  const all = data[data.length - 1];
  const rows = (typed ? TYPE_ORDER.filter(t => t !== "STORY" && all[t]) : []).map(t => [Fmt.type(t), ...data.map(d => Fmt.num(d[t] || 0))]);
  rows.push([tr("Total di luar Story", "Total excl. Stories"), ...data.map(d => Fmt.num(noStory(d)))], ["Story", ...data.map(d => Fmt.num(d.STORY || 0))]);
  return card(sectTitle(tr("Konten tayang per jenis", "Published content by type"), since() + " · " + "Dedy & Anya") +
    table(`1.4fr ${cols.map(() => "1fr").join(" ")}`, years.concat(tr("Total", "Lifetime")), rows, { boldLast: true }) +
    `<div><button class="btn outline" data-act="allposts">${tr("Lihat & urutkan semua konten ›", "See & sort all posts ›")}</button></div>`);
}

/* ---------------- screens: compare ---------------- */
function ensureCompare() {
  const months = ((S.index && S.index.months) || []).map(m => m.ym);
  if (!months.length) return;
  if (!S.cmpB || !months.includes(S.cmpB)) S.cmpB = ((S.index.months || []).find(m => m.measured > 0) || {}).ym || months[0];
  if (!S.cmpA || !months.includes(S.cmpA)) S.cmpA = months[months.indexOf(S.cmpB) + 1] || months[months.length - 1];
  [S.cmpA, S.cmpB].forEach(ym => { if (!cachedMonth(ym) && !S.loading["c" + ym]) { S.loading["c" + ym] = true; setTimeout(() => loadMonth(ym).finally(() => { S.loading["c" + ym] = false; render(); })); } });
}
function delta(kind, a, b) {
  if (!isNum(a) || !isNum(b)) return ["-", "flat"];
  if (kind === "pct") {
    const d = b - a;
    if (Math.abs(d) < 0.005) return ["0", "flat"];
    return [(d > 0 ? "▲" : "▼") + Fmt.signedPts(d).slice(1), d > 0 ? "up" : "down"];
  }
  if (a === 0 && b === 0) return ["0", "flat"];
  if (a === 0) return [tr("baru", "new"), "up"];
  const p = (b - a) / Math.abs(a) * 100;
  if (Math.abs(p) < 0.05) return ["0%", "flat"];
  return [(p > 0 ? "▲" : "▼") + Fmt.pct(Math.abs(p)).replace(/[.,]\d+%$/, "%"), p > 0 ? "up" : "down"];
}
function channelCompare(platform, ca, cb, ma, mb) {
  const met = c => (platform === "TOTAL" ? c.metrics.total : ((c.metrics.byPlatform || []).find(x => x.platform === platform) || {}).metrics) || {};
  const cnt = c => (platform === "TOTAL" ? c.volume.total : ((c.volume.byPlatform || []).find(x => x.platform === platform) || {}).counts) || {};
  const fol = c => {
    const l = platform === "TOTAL" ? (c.followers || []) : (c.followers || []).filter(f => f.platform === platform);
    const s = l.filter(f => isNum(f.start)), e = l.filter(f => isNum(f.end));
    return [l.length && s.length === l.length ? s.reduce((x, f) => x + f.start, 0) : null, l.length && e.length === l.length ? e.reduce((x, f) => x + f.end, 0) : null];
  };
  const a = met(ca), b = met(cb), ka = cnt(ca), kb = cnt(cb), [fa0, fa1] = fol(ca), [fb0, fb1] = fol(cb);
  const types = TYPE_ORDER.filter(t => (ka[t] || 0) > 0 || (kb[t] || 0) > 0);
  const org = tr("Organik", "Organic");
  const o = x => x.organic || {}, pb = x => x.paidBoost || {};
  const R = [];
  const sec = l => R.push({ sec: l });
  const row = (l, va, vb, kind, sub) => R.push({ l, va, vb, kind, sub });
  sec(tr("Konten", "Content"));
  row(tr("Konten tayang (non-Story)", "Posts (non-Story)"), a.contents || 0, b.contents || 0, "count");
  types.forEach(t => row(Fmt.type(t), ka[t] || 0, kb[t] || 0, "count", true));
  sec("Views"); row("Total", a.views, b.views, "num"); row(org, o(a).views, o(b).views, "num", true); row("Paid Boost", pb(a).views, pb(b).views, "num", true);
  sec("Engagement"); row("Total", a.engagements, b.engagements, "num"); row(org, o(a).engagements, o(b).engagements, "num", true); row("Paid Boost", pb(a).engagements, pb(b).engagements, "num", true);
  row("Likes", a.likes, b.likes, "num", true); row(tr("Komentar", "Comments"), a.comments, b.comments, "num", true); row("Share & Repost", a.shares, b.shares, "num", true); row("Saves", a.saves, b.saves, "num", true);
  sec(tr("Rata-rata ER", "Average ER")); row("Total", a.avgEr, b.avgEr, "pct"); row(org, o(a).avgEr, o(b).avgEr, "pct", true); row("Paid Boost", pb(a).avgEr, pb(b).avgEr, "pct", true); row(tr("ER keseluruhan", "Overall ER"), a.overallEr, b.overallEr, "pct", true);
  sec("Followers"); row(tr("Akhir bulan", "End of month"), fa1, fb1, "num"); row(tr("Pertumbuhan", "Growth"), isNum(fa0) && isNum(fa1) ? fa1 - fa0 : null, isNum(fb0) && isNum(fb1) ? fb1 - fb0 : null, "num", true);
  const f = (k, v) => (k === "count" ? (isNum(v) ? Fmt.num(v) : "-") : k === "pct" ? Fmt.pct(v) : Fmt.compact(v));
  const rows = R.map(r => {
    if (r.sec) return `<div class="tr sec"><span>${esc(r.sec)}</span></div>`;
    const [dt, dc] = delta(r.kind, r.va, r.vb);
    return `<div class="tr"><span class="${r.sub ? "sub" : ""}">${esc(r.l)}</span><span class="r">${esc(f(r.kind, r.va))}</span><span class="r semi">${esc(f(r.kind, r.vb))}</span><span class="r label-s ${dc}">${esc(dt)}</span></div>`;
  }).join("");
  return card(sectTitle(platform === "TOTAL" ? tr("Semua kanal", "All channels") : Fmt.platform(platform), null, "on") +
    `<div class="tbl" style="--cols:1.5fr 1fr 1fr .9fr"><div class="tr head"><span></span><span class="r">${esc(Fmt.ym(ma.ym, true))}</span><span class="r">${esc(Fmt.ym(mb.ym, true))}</span><span class="r">Δ</span></div>${rows}</div>`, "p14");
}
function compareColumn(key, ma, mb) {
  const ca = creatorOf(ma, key), cb = creatorOf(mb, key);
  let h = `<div class="row ${cls(key)}">${avatar(key, 40)}<span class="title-l on">${esc(Fmt.creator(key))}</span></div>`;
  if (!ca || !cb) return `<div class="col ${cls(key)}">${h}${note(tr("Data kreator ini belum lengkap untuk salah satu bulan.", "This creator's data is missing for one of the months."))}</div>`;
  if ((ma.totals && ma.totals.pending > 0) || (mb.totals && mb.totals.pending > 0)) h += note(tr("Salah satu bulan masih punya konten yang metriknya belum diisi, jadi angkanya bisa berubah.", "One of the months still has posts without metrics, so numbers may still change."));
  ["TOTAL"].concat(OWN).forEach(p => { h += channelCompare(p, ca, cb, ma, mb); });
  h += `<div class="body-s cm">${tr("Δ = perubahan dari bulan kiri ke bulan kanan. ER dalam poin persentase.", "Δ = change from the left month to the right month. ER changes are in percentage points.")}</div>`;
  return `<div class="col ${cls(key)}">${h}</div>`;
}
function compareScreen() {
  ensureCompare();
  const months = (S.index && S.index.months) || [];
  const opts = months.map(m => [m.ym, Fmt.ym(m.ym)]);
  const below = `<div class="row wrap">${dropdown("cmpa", S.cmpA, opts, tr("Bulan pertama", "First month"))}<span class="label-l c2">vs</span>${dropdown("cmpb", S.cmpB, opts, tr("Bulan kedua", "Second month"))}</div>`;
  const hdr = header({ title: tr("Bandingkan", "Compare"), subtitle: tr("Performa per kanal antar 2 bulan", "Per-channel performance between 2 months"), below });
  const ma = S.cmpA && cachedMonth(S.cmpA), mb = S.cmpB && cachedMonth(S.cmpB);
  const loading = (S.loading["c" + S.cmpA] || S.loading["c" + S.cmpB]) ? progress() : "";
  let body;
  if (months.length < 2) body = card(empty(tr("Butuh minimal 2 bulan data", "Needs at least 2 months of data"), tr("Data bulan lain akan muncul setelah engine selesai.", "Other months appear once the engine finishes.")));
  else if (!ma || !mb) body = card(`<div class="c2">${tr("Memuat data bulan…", "Loading month data…")}</div>`);
  else {
    const narrow = window.matchMedia("(max-width: 599px)").matches;
    if (narrow) body = `<div class="${cls(S.cmpCreator)}">${chips("cmpc", [["DEDY", "Dedy Irvan"], ["ANYA", "Anya"]], S.cmpCreator)}</div>` + compareColumn(S.cmpCreator, ma, mb);
    else body = `<div class="two">${compareColumn("DEDY", ma, mb)}${compareColumn("ANYA", ma, mb)}</div>`;
  }
  return hdr + loading + `<main class="page">${body}</main>`;
}

/* ---------------- screens: ideas & client decisions ---------------- */
const ideaById = id => ((S.ideas && S.ideas.ideas) || []).find(i => i.id === id);
const decisionOf = i => (S.edits[i.id] ? S.edits[i.id].decision : (i.decision && i.decision.status)) || "PENDING";
const savedDecision = i => (i.decision && i.decision.status) || "PENDING";
const statusOf = i => (STATUSES.includes(i.status) ? i.status : "PENDING");
const ideaMonths = () => ["ALL"].concat([...new Set(((S.ideas && S.ideas.ideas) || []).map(i => i.proposedYm).filter(Boolean))].sort().reverse());
/** Every search word must appear somewhere in the text shown on the idea card. */
function ideaHas(i, words) {
  if (!words.length) return true;
  const text = [i.title, i.rubric, i.format, i.angle, bi(i.note)].concat(i.gear || []).filter(Boolean).join(" ").toLowerCase();
  return words.every(w => text.includes(w));
}
/** base = the creator and month chosen (for the summaries); list = also the status, decision and search words. */
function ideasShown() {
  const f = S.idF, order = ["PENDING"].concat(DECISIONS);
  if (!ideaMonths().includes(f.month)) f.month = "ALL";
  const base = ((S.ideas && S.ideas.ideas) || []).filter(i => (f.creator === "ALL" || i.creator === f.creator) && (f.month === "ALL" || i.proposedYm === f.month));
  const words = searchWords(f.q);
  const list = base.filter(i => (f.status === "ALL" || statusOf(i) === f.status) && (f.decision === "ALL" || savedDecision(i) === f.decision) && ideaHas(i, words))
    .sort((a, b) => (b.proposedYm || "").localeCompare(a.proposedYm || "") || order.indexOf(savedDecision(a)) - order.indexOf(savedDecision(b)) || (a.creator || "").localeCompare(b.creator || ""));
  return { base, list };
}
function ideaFilters() {
  const f = S.idF, out = [];
  if (f.month !== "ALL") out.push(["month", "", Fmt.ym(f.month)]);
  if (f.creator !== "ALL") out.push(["creator", "", Fmt.creator(f.creator)]);
  if (f.status !== "ALL") out.push(["status", "", tr("Status: ", "Status: ") + Fmt.ideaStatus(f.status)]);
  if (f.decision !== "ALL") out.push(["decision", "", tr("Keputusan: ", "Decision: ") + Fmt.decision(f.decision)]);
  return out;
}
function ideaCount(list) {
  const all = ((S.ideas && S.ideas.ideas) || []).length;
  return list.length === all ? tr(`${all} ide`, `${all} ideas`) : tr(`${list.length} dari ${all} ide`, `${list.length} of ${all} ideas`);
}
/** Everything under the search box. While searching the summaries step aside, so the matches sit right below the box. */
function ideaResults({ base, list }) {
  const ideas = (S.ideas && S.ideas.ideas) || [], f = S.idF, searching = !!f.q.trim();
  let h = searching ? "" : statusSummary(base) + decisionSummary(base);
  if (!ideas.length && !S.loading.ideas) h += `<div class="span">${card(empty(tr("Belum ada data ide", "No idea data yet"), tr("Engine belum memproses file Content Ideas.", "The engine hasn't processed the Content Ideas files yet.")))}</div>`;
  else if (ideas.length && !list.length) h += `<div class="span">${card(empty(tr("Tidak ada ide", "No ideas"), !searching ? tr("Tidak ada ide yang cocok dengan filter ini.", "No ideas match these filters.")
    : ideaFilters().length ? tr("Coba kata lain, atau hapus filter.", "Try another word, or remove the filters.") : tr("Tidak ada ide yang cocok dengan pencarian ini.", "No ideas match this search.")))}</div>`;
  h += list.slice(0, f.limit).map(ideaCard).join("");
  if (list.length > f.limit) h += `<div class="span" style="text-align:center"><button class="btn outline" data-act="idmore">${tr(`Tampilkan lebih banyak (${list.length - f.limit})`, `Show more (${list.length - f.limit})`)}</button></div>`;
  return h;
}
function ideasScreen() {
  const shown = ideasShown(), on = ideaFilters();
  const filter = searchBox("ideaq", "idq", S.idF.q, tr("Cari ide", "Search ideas")) +
    `<div class="row">${filterButton("ideas", on.length)}<span class="body-s c2 grow" id="ideacount" role="status">${ideaCount(shown.list)}</span></div>${activeFilters(on)}${S.loading.ideas ? progress() : ""}`;
  const hdr = header({ title: "Content Ideas", subtitle: tr("Usulan ide untuk Dedy & Anya. Pilih keputusan Anda untuk setiap ide.", "Ideas proposed for Dedy & Anya. Choose your decision for each idea.") });
  return hdr + `<main class="page">${card(filter)}<div class="ideas" id="idearesults">${ideaResults(shown)}</div><div style="height:${Object.keys(S.edits).length ? 72 : 0}px"></div></main>`;
}
/** One bar per creator, split by valueOf(idea). */
function ideaBars(ideas, order, valueOf, colors, label) {
  let h = "";
  CREATORS.forEach(k => {
    const mine = ideas.filter(i => i.creator === k);
    if (!mine.length) return;
    const n = Object.fromEntries(order.map(s => [s, mine.filter(i => valueOf(i) === s).length]));
    h += `<div class="${cls(k)}" style="display:flex;flex-direction:column;gap:6px"><div class="row"><span class="label-l on grow">${esc(Fmt.creator(k))}</span><span class="label-m c2">${mine.length} ${tr("ide", "ideas")}</span></div>
      ${stack(order.map(s => ({ v: n[s], c: colors[s], t: label(s) })), true)}
      <div class="body-s c2">${esc(order.map(s => `${label(s)} ${n[s]}`).join(" · "))}</div></div>`;
  });
  return h + legend(order.map(s => [label(s), colors[s]]));
}
function statusSummary(ideas) {
  return card(sectTitle(tr("Konversi ide", "Idea conversion"), tr("Berapa ide yang dipublikasi, disesuaikan, ditolak, atau belum dieksekusi", "How many ideas were published, adapted, rejected or not executed yet")) +
    ideaBars(ideas, STATUSES, statusOf, STATUS_COLORS, Fmt.ideaStatus) +
    note(tr("Diisi oleh tim PUJAKARYA lewat kolom Status di sheet Content Ideas.", "Filled in by the PUJAKARYA team in the Status column of the Content Ideas sheets.")));
}
function decisionSummary(ideas) {
  return card(sectTitle(tr("Keputusan klien", "Client decisions"), tr("Berapa ide yang disetujui, disesuaikan, ditunda, ditolak, atau masih menunggu keputusan", "How many ideas were approved, adjusted, put on hold, rejected, or still await a decision")) +
    ideaBars(ideas, DECISIONS.concat(["PENDING"]), savedDecision, DEC_COLORS, Fmt.decision) +
    note(tr("Keputusan Anda langsung tercatat di sheet Content Ideas (kolom \"Keputusan Klien\") setelah menekan Kirim. Keputusan ini terpisah dari status tayang di atas.", "Your decision is written to the Content Ideas sheet (\"Client Decision\" column) once you press Send. It is separate from the publishing status above.")));
}
function refLabel(r) {
  if (r.platform) return Fmt.platform(r.platform);
  if (r.kind === "IMAGE") return tr("Gambar", "Image");
  if (r.kind === "VIDEO") return "Video";
  return r.host || "Link";
}
/** Published and reference links each get their own titled box, so they can't be mistaken for one another. */
const linkBox = (kind, title, items) => `<div class="linkbox ${kind}"><span class="label-m">${esc(title)}</span><div class="flow">${items.map(([url, label]) =>
  `<a class="linkbtn" href="${esc(url)}" target="_blank" rel="noopener">${esc(label)} ↗</a>`).join("")}</div></div>`;
const ideaSource = i => `<a class="src" href="${esc(i.sourceUrl)}" target="_blank" rel="noopener">${tr("Sumber: ", "Source: ")}${esc(i.source || "Sheet")} ↗</a>`;
function ideaCard(i) {
  const k = cls(i.creator), d = decisionOf(i), ed = S.edits[i.id];
  let h = `<div class="flow">${pill(Fmt.creatorShort(i.creator), "p-contS")}${pill(tr("Eksekusi: ", "Execution: ") + Fmt.ideaStatus(i.status), "st-" + (i.status || "PENDING"))}${i.format ? pill(i.format, "p-track") : ""}</div>`;
  h += `<div class="title-s">${esc(i.title)}</div>`;
  if (i.rubric) h += `<div class="body-s strong">${esc(i.rubric)}</div>`;
  h += `<div class="label-m c2">${tr("Diusulkan: ", "Proposed: ")}${esc(Fmt.ym(i.proposedYm, true))}${i.executedYm ? tr("  →  Tayang: ", "  →  Published: ") + esc(Fmt.ym(i.executedYm, true)) : ""}</div>`;
  if (i.angle) h += `<div class="body-s c2">${esc(TextNumbers(i.angle))}</div>`;
  const n = bi(i.note);
  if (n) h += `<div class="body-s">${esc(n)}</div>`;
  const links = i.links || [], refs = (i.refs || []).filter(r => /^https?:\/\//i.test(r.url));
  if (links.length) h += linkBox("published", tr("Link tayang", "Published link"), links.map(l => [l.url, Fmt.platform(l.platform)]));
  if (refs.length) h += linkBox("reference", tr("Link referensi", "Reference link"), refs.map(r => [r.url, refLabel(r)]));
  const gear = (i.gear || []).filter(Boolean);
  if (gear.length) h += `<div class="linkbox gear"><span class="label-m">YouTube Shop Tag / Gear</span><ul class="gearlist">${gear.map(g => `<li>${esc(g)}</li>`).join("")}</ul></div>`;
  // decision: once saved it is one line with "Change"; the buttons are only for ideas that still need one
  if (d !== "PENDING" && !ed && !S.deciding[i.id]) {
    h += `<div class="decbox"><div class="row"><span class="label-l">${tr("Keputusan Anda", "Your decision")}</span>${pill(Fmt.decision(d), "dc-" + d)}<span class="grow"></span><button class="btn text sm" data-act="change" data-id="${esc(i.id)}">${tr("Ubah", "Change")}</button></div>
      ${i.decision.note ? `<div class="body-s">${esc(i.decision.note)}</div>` : ""}${i.decision.at ? `<span class="label-s cm">${tr("Diputuskan ", "Decided ")}${esc(Fmt.dateTime(i.decision.at))}</span>` : ""}</div>`;
    if (i.sourceUrl) h += ideaSource(i);
    return `<article class="card p16 ${k}" data-idea="${esc(i.id)}">${h}</article>`;
  }
  let dec = `<div class="row"><span class="label-l grow">${tr("Keputusan Anda", "Your decision")}</span>${ed ? pill(tr("Belum dikirim", "Not sent yet"), "st-ADAPTED") : ""}</div>`;
  dec += `<div class="seg" role="group" aria-label="${tr("Keputusan", "Decision")}">${DECISIONS.map(s => `<button class="dc-${s}" data-act="decide" data-id="${esc(i.id)}" data-v="${s}" aria-pressed="${d === s}">${esc(Fmt.decision(s))}</button>`).join("")}</div>`;
  const noteVal = ed ? ed.note || "" : (i.decision && i.decision.note) || "";
  if (d !== "PENDING" || noteVal) dec += `<label class="field"><span class="label-m c2">${d === "ADJUSTED" ? tr("Apa yang perlu disesuaikan? (opsional)", "What should be adjusted? (optional)") : tr("Catatan untuk tim (opsional)", "Note for the team (optional)")}</span><textarea data-act="note" data-id="${esc(i.id)}" maxlength="500" rows="2">${esc(noteVal)}</textarea></label>`;
  const meta = [];
  if (i.decision && i.decision.at) meta.push(tr("Diputuskan ", "Decided ") + Fmt.dateTime(i.decision.at));
  dec += `<div class="row">${meta.length ? `<span class="label-s cm grow">${esc(meta.join(" · "))}</span>` : `<span class="grow"></span>`}
    ${ed ? `<button class="btn text sm" data-act="undo" data-id="${esc(i.id)}">${tr("Urungkan", "Undo")}</button>` : d !== "PENDING" ? `<button class="btn text sm" data-act="decide" data-id="${esc(i.id)}" data-v="PENDING">${tr("Hapus keputusan", "Clear decision")}</button>` : ""}</div>`;
  h += `<div class="decbox">${dec}</div>`;
  if (i.sourceUrl) h += ideaSource(i);
  return `<article class="card p16 ${k}" data-idea="${esc(i.id)}">${h}</article>`;
}
function renderSaveBar() {
  const bar = document.getElementById("savebar");
  const tab = route().tab, tags = tab === "posts";
  const n = tags ? Object.keys(S.tags).length : tab === "ideas" ? Object.keys(S.edits).length : 0;
  if (!n || !S.code) { bar.hidden = true; return; }
  bar.hidden = false;
  if (tags) {
    bar.innerHTML = `<span class="label-l grow">${S.saving ? tr("Menyimpan ke sheet…", "Saving to the sheet…") : tr(`${n} tanda belum dikirim`, `${n} tag(s) not sent yet`)}<span class="body-s c2 block">${tr("Mengubah METRIC STATUS di Campaign Tracker", "Changes METRIC STATUS in the Campaign Tracker")}</span></span>
      <button class="btn text" data-act="tagdiscard" ${S.saving ? "disabled" : ""}>${tr("Batal", "Discard")}</button>
      <button class="btn" data-act="tagsave" ${S.saving ? "disabled" : ""}>${S.saving ? `<span class="spin"></span>` : ""}${tr("Kirim", "Send")}</button>`;
    return;
  }
  bar.innerHTML = `<span class="label-l grow">${S.saving ? tr("Mengirim keputusan…", "Sending decisions…") : tr(`${n} keputusan belum dikirim`, `${n} decision(s) not sent yet`)}</span>
    <button class="btn text" data-act="discard" ${S.saving ? "disabled" : ""}>${tr("Batal", "Discard")}</button>
    <button class="btn" data-act="save" ${S.saving ? "disabled" : ""}>${S.saving ? `<span class="spin"></span>` : ""}${tr("Kirim keputusan", "Send decisions")}</button>`;
}

/* ---------------- screens: settings ---------------- */
function settingsScreen() {
  const idx = S.index;
  let lang = sectTitle(tr("Bahasa", "Language"), tr("Semua menu dan hasil analisis AI ikut berganti.", "All menus and AI analysis switch too.")) + `<div>${langToggle()}</div>`;
  const entries = (S.log && S.log.entries) || [];
  let log = sectTitle("Update Log", tr("Riwayat pembaruan data (otomatis Jumat 17:00 WIB & manual) dan keputusan klien", "Data update history (auto Fri 17:00 WIB & manual) and client decisions"));
  if (S.loading.log) log += progress();
  log += entries.length ? entries.slice(0, 30).map(e => `<div class="logentry"><div class="row"><span class="label-l grow">${esc(Fmt.dateTime(e.at))}</span>${pill(Fmt.runStatus(e.status), e.status === "SUCCESS" ? "st-PUBLISHED" : e.status === "FAILED" ? "st-REJECTED" : "st-ADAPTED")}</div>
      <span class="label-m c2">${esc(Fmt.trigger(e.trigger))}</span><span class="body-s">${esc(bi(e.summary) || "-")}</span>
      ${(e.errors || []).length ? `<details class="err"><summary>${tr(`Lihat detail kendala (${e.errors.length})`, `See issue details (${e.errors.length})`)}</summary><ul class="body-s c2">${e.errors.map(x => `<li>${esc(x)}</li>`).join("")}</ul></details>` : ""}</div>`).join("")
    : `<div class="body-m c2">${tr("Belum ada riwayat.", "No history yet.")}</div>`;
  log += `<div><button class="btn outline sm" data-act="reloadlog">${tr("Muat ulang log", "Reload log")}</button></div>`;
  let conn = sectTitle(tr("Koneksi engine", "Engine connection"), tr("Data diambil dari engine Apps Script milik PUJAKARYA", "Data comes from PUJAKARYA's Apps Script engine"));
  conn += `<div class="body-m">${idx ? tr("Terhubung · engine v", "Connected · engine v") + esc(idx.engineVersion || "?") + (idx.aiEnabled ? " · AI " + tr("aktif", "on") : tr(" · AI belum aktif", " · AI not configured")) : "-"}</div>`;
  conn += `<div class="body-s c2">${tr("Kode akses tersimpan di browser ini saja.", "The access code is saved in this browser only.")}</div>`;
  conn += `<div><button class="btn outline sm" data-act="signout">${tr("Keluar", "Sign out")}</button></div>`;
  return header({ title: tr("Pengaturan", "Settings"), subtitle: null }) + `<main class="page"><div class="two"><div class="col">${card(lang)}${card(conn)}</div><div class="col">${card(log)}</div></div></main>`;
}

/* ---------------- setup (access code) ---------------- */
function setupScreen() {
  const needUrl = !CFG.engineUrl;
  return `<div class="setup">
    <img class="logo" src="icons/mark.svg" alt="">
    <div><h1 class="headline" style="margin:0">DMG Dashboard</h1><div class="body-m c2">Paman Dedy × Anya MalaikaGallery · PUJAKARYA</div></div>
    ${card(`${sectTitle(tr("Hubungkan", "Connect"), tr("Masukkan kode akses dari tim PUJAKARYA. Kode ini cukup dimasukkan sekali di browser ini.", "Enter the access code from the PUJAKARYA team. You only need to do this once in this browser."))}
      <form id="setupform" style="display:flex;flex-direction:column;gap:12px">
        ${needUrl ? `<label class="field"><span class="label-m c2">${tr("URL engine (Apps Script)", "Engine URL (Apps Script)")}</span><input name="url" type="url" required placeholder="https://script.google.com/macros/s/…/exec" value="${esc(S.url)}"></label>` : ""}
        <label class="field"><span class="label-m c2">${tr("Kode akses (mis. DMG-ABC123)", "Access code (e.g. DMG-ABC123)")}</span><input name="code" required autocomplete="off" autocapitalize="characters" spellcheck="false" value="${esc(S.code)}"></label>
        ${S.setupError ? note(S.setupError, true) : ""}
        <div><button class="btn" type="submit" ${S.connecting ? "disabled" : ""}>${S.connecting ? `<span class="spin"></span>` + tr("Menghubungkan…", "Connecting…") : tr("Hubungkan", "Connect")}</button></div>
      </form>`)}
    <div>${langToggle()}</div></div>`;
}
async function connect(url, code) {
  S.connecting = true; S.setupError = null; render();
  try {
    const idx = await api({ action: "index" }, { url, code });
    S.url = url; S.code = code; LS.set("url", url); LS.set("code", code);
    S.index = idx; LS.set("index", idx); S.selectedYm = pickMonth(idx, null);
    S.connecting = false; render();
    if (S.selectedYm) loadMonth(S.selectedYm);
    loadIdeas(); loadLog();
  } catch (e) { S.connecting = false; S.setupError = errorText(e); render(); }
}
function signOut(msg) {
  ["code", "index", "ideas", "log", "edits", "tags"].forEach(LS.del);
  LS.get("mkeys", []).forEach(k => LS.del("m:" + k)); LS.del("mkeys");
  LS.get("libkeys", []).forEach(k => LS.del("lib:" + k)); LS.del("libkeys");
  Object.assign(S, { code: "", index: null, ideas: null, log: null, months: {}, libs: {}, edits: {}, tags: {}, poReq: {}, setupError: msg || null });
  render();
}

/* ---------------- render ---------------- */
const NAV = [["home", "home", "Beranda", "Home"], ["posts", "search", "Konten", "Posts"], ["compare", "date", "Bandingkan", "Compare"], ["ideas", "star", "Ide Konten", "Ideas"], ["settings", "settings", "Pengaturan", "Settings"]];
let lastKey = "";
function render() {
  document.documentElement.lang = S.lang;
  const view = document.getElementById("view");
  const configured = !!(S.code && S.url);
  document.getElementById("rail").hidden = !configured;
  document.getElementById("bottom").hidden = !configured;
  if (!configured) {
    // keep typed values while re-rendering the setup form
    const fm = document.getElementById("setupform");
    if (fm) { if (fm.url) S.url = fm.url.value; if (fm.code) S.code = fm.code.value; }
    view.innerHTML = setupScreen();
    if (fm) S.code = "";
    renderSaveBar(); renderSheet();
    return;
  }
  const r = route();
  const navHtml = NAV.map(([t, ic, id, en]) => `<a class="navitem" href="#/${t}" ${r.tab === t ? 'aria-current="page"' : ""}><span class="ind">${icon(ic)}</span><span>${tr(id, en)}</span></a>`).join("");
  document.getElementById("rail").innerHTML = navHtml;
  document.getElementById("bottom").innerHTML = navHtml;
  // keep focus and caret in a note box across re-renders
  const ae = document.activeElement;
  const keep = ae && ae.dataset && ["note", "poq", "idq"].includes(ae.dataset.act) ? { id: ae.dataset.id, box: ae.id, s: ae.selectionStart, e: ae.selectionEnd } : null;
  const html = r.creator ? creatorScreen(r.creator) : r.tab === "posts" ? postsScreen() : r.tab === "compare" ? compareScreen() : r.tab === "ideas" ? ideasScreen() : r.tab === "settings" ? settingsScreen() : homeScreen();
  view.innerHTML = html;
  if (keep) {
    const el = keep.id ? view.querySelector(`textarea[data-act="note"][data-id="${CSS.escape(keep.id)}"]`) : document.getElementById(keep.box);
    if (el) { el.focus(); try { el.setSelectionRange(keep.s, keep.e); } catch (e) {} }
  }
  const key = r.tab + (r.creator || "");
  if (key !== lastKey) { window.scrollTo(0, 0); lastKey = key; }
  renderSheet();
  document.title = (r.creator ? Fmt.creator(r.creator) + " · " : "") + "DMG Dashboard";
  renderSaveBar();
}

let toastTimer = null;
function toast(msg, ms = 4500) {
  const el = document.getElementById("toast");
  el.textContent = msg; el.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { el.hidden = true; }, ms);
}

/* ---------------- events ---------------- */
document.addEventListener("click", e => {
  const b = e.target.closest("[data-act]");
  if (!b || ["SELECT", "TEXTAREA", "INPUT"].includes(b.tagName)) return;
  const act = b.dataset.act, v = b.dataset.v;
  switch (act) {
    case "lang": S.lang = v; LS.set("lang", v); render(); break;
    case "back": go("#/home"); break;
    case "refresh": manualRefresh(); break;
    case "rankp": { const k = route().creator; if (k) { S.rankP[k] = v; render(); } break; }
    case "postmore": { const k = route().creator; if (k) { S.postF[k].limit += 30; render(); } break; }
    case "paid": e.preventDefault(); openPosts({ creator: v, status: "PAID", period: S.selectedYm || "ALL" }); break; // it sits inside the creator card's link
    case "allposts": openPosts({}); break;
    case "pot": setFilter("type", v); break;
    case "sheet": S.sheet = v; S.allGadgets = false; renderSheet(); break;
    case "closesheet": document.getElementById("sheet").close(); break;
    case "allgadgets": S.allGadgets = !S.allGadgets; renderSheet(); break;
    case "unfilter": { const k = b.dataset.k; setFilter(k, k === "gadgets" ? S.poF.gadgets.filter(g => g !== v) : "ALL"); break; }
    case "clearfilters": // keeps the search words, content type and order
      if (route().tab === "ideas") S.idF = { ...ID_DEFAULT, q: S.idF.q }; else S.poF = { ...PO_DEFAULT, q: S.poF.q, sort: S.poF.sort, type: S.poF.type };
      render(); break;
    case "popage": S.poF.page = +v; render(); document.getElementById("postresults").scrollIntoView(); break;
    case "poretry": S.poReq = {}; render(); break;
    case "tagdiscard": S.tags = {}; LS.set("tags", S.tags); render(); break;
    case "tagsave": saveTags(); break;
    case "cmpc": S.cmpCreator = v; render(); break;
    case "change": S.deciding[b.dataset.id] = true; render(); break;
    case "idmore": S.idF.limit += 40; render(); break;
    case "decide": {
      setEdit(b.dataset.id, { decision: v === "PENDING" ? null : v });
      render(); break;
    }
    case "undo": delete S.edits[b.dataset.id]; delete S.deciding[b.dataset.id]; LS.set("edits", S.edits); render(); break;
    case "discard": S.edits = {}; LS.set("edits", S.edits); render(); break;
    case "save": saveDecisions(); break;
    case "reloadlog": loadLog(); break;
    case "signout": signOut(); break;
  }
});
document.addEventListener("change", e => {
  const el = e.target, act = el.dataset && el.dataset.act;
  if (act === "month") { S.selectedYm = el.value; render(); loadMonth(el.value); }
  else if (act === "cmpa") { S.cmpA = el.value; render(); }
  else if (act === "cmpb") { S.cmpB = el.value; render(); }
  else if (act === "tag") { setTag(el.dataset.id, el.value); render(); }
  else if (act === "postp" || act === "postt") { const f = S.postF[route().creator]; if (f) { f[act === "postp" ? "platform" : "type"] = el.value; f.limit = 30; render(); } }
  else if (act === "pog") setFilter("gadgets", el.checked ? S.poF.gadgets.concat(el.value) : S.poF.gadgets.filter(g => g !== el.value));
  else if (act && act.startsWith("f-")) setFilter(act.slice(2), el.value);
  else if (act === "pos-sort") { S.poF.sort = el.value; S.poF.page = 0; render(); }
});
document.addEventListener("input", e => {
  const el = e.target;
  if (el.dataset && el.dataset.act === "poq") {
    S.poF.q = el.value; S.poF.page = 0;
    const scope = postsInScope();
    document.getElementById("postcounts").innerHTML = typeCounts(scope);
    document.getElementById("postresults").innerHTML = postResults(scope);
  } else if (el.dataset && el.dataset.act === "idq") {
    S.idF.q = el.value; S.idF.limit = ID_DEFAULT.limit;
    const shown = ideasShown();
    document.getElementById("ideacount").textContent = ideaCount(shown.list);
    document.getElementById("idearesults").innerHTML = ideaResults(shown);
  } else if (el.dataset && el.dataset.act === "note") {
    const id = el.dataset.id, idea = ideaById(id);
    const cur = S.edits[id] || { decision: (idea && idea.decision && idea.decision.status) || null };
    setEdit(id, { decision: cur.decision, note: el.value });
    // update only the bits that change, so typing isn't interrupted
    renderSaveBar();
    const art = el.closest("article");
    if (art && !!S.edits[id] !== !!art.querySelector('[data-act="undo"]')) render();
  }
});
document.addEventListener("submit", e => {
  if (e.target.id !== "setupform") return;
  e.preventDefault();
  const fm = e.target;
  const url = (fm.url ? fm.url.value : CFG.engineUrl || S.url).trim();
  const code = fm.code.value.trim().toUpperCase();
  connect(url, code);
});
{
  const sheet = document.getElementById("sheet");
  sheet.addEventListener("close", () => { S.sheet = null; });
  sheet.addEventListener("click", e => { if (e.target === sheet) sheet.close(); }); // a tap outside the panel
}
addEventListener("hashchange", render);
let wasNarrow = matchMedia("(max-width: 599px)").matches;
addEventListener("resize", () => { const n = matchMedia("(max-width: 599px)").matches; if (n !== wasNarrow) { wasNarrow = n; render(); } });
addEventListener("visibilitychange", () => {
  // like the app: refresh when the page comes back to the front, at most every 5 minutes
  if (document.visibilityState === "visible" && S.code && Date.now() - lastSync > 5 * 60 * 1000) sync();
});

/* ---------------- boot ---------------- */
let lastSync = 0;
function sync() {
  lastSync = Date.now();
  loadIndex(); loadIdeas(); loadLog();
}
function boot() {
  loadGoals();
  loadGadgets(); // first, because a link with the code returns early below
  // a shared link can carry the code: …/#code=DMG-ABC123 (it is removed from the address bar right away)
  const m = /[#&?]code=([A-Za-z0-9-]+)/.exec(location.hash + location.search);
  if (m) {
    const code = m[1].toUpperCase();
    history.replaceState(null, "", location.pathname + "#/home");
    if (S.url) { S.code = ""; connect(S.url, code); return; }
    S.code = code;
  }
  if (S.index) S.selectedYm = pickMonth(S.index, null);
  render();
  if (S.code && S.url) { sync(); if (S.index && S.index.job && S.index.job.running) poll(); }
}
boot();
})();
