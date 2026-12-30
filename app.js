(() => {
"use strict";
const KEY = "harianku.v1";
let deferredInstallPrompt = null;
let installDone = window.matchMedia("(display-mode: standalone)").matches || navigator.standalone === true;
async function installApp() {
  if (installDone) return;
  if (!deferredInstallPrompt) {
    toast("Buka menu browser ⋮, lalu pilih “Instal aplikasi” atau “Tambahkan ke layar utama”.");
    return;
  }
  const promptEvent = deferredInstallPrompt;
  deferredInstallPrompt = null;
  try {
    await promptEvent.prompt();
    const choice = await promptEvent.userChoice;
    if (choice?.outcome === "accepted") {
      installDone = true;
      render();
    }
  } catch {
    toast("Instalasi belum bisa dimulai. Coba lewat menu browser.");
  }
}
const $ = s => document.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
const esc = s => String(s ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 7);
const day = (d = new Date()) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
const shift = (key, n) => { const d = new Date(key + "T12:00"); d.setDate(d.getDate() + n); return day(d); };
const nice = (key, opt = { day: "numeric", month: "short" }) => new Date(key + "T12:00").toLocaleDateString("id-ID", opt);

/* ---------- data ---------- */
const str = (v, n) => String(v ?? "").slice(0, n);
const isDay = v => /^\d{4}-\d{2}-\d{2}$/.test(v);
const isTime = v => /^([01]\d|2[0-3]):[0-5]\d$/.test(v);
const id = v => /^[a-z0-9]{1,24}$/.test(v) ? v : uid();
const DEFAULTS = { theme: "light", bg: "grid", accent: "#7c5cff", motion: "full", labels: "show", blur: 22, alpha: 7, shine: 55, radius: 24 };
const VALID = { theme: ["light", "dark", "system"], bg: ["aurora", "grid", "solid"], motion: ["full", "reduced"], labels: ["show", "hide"] };
const RANGE = { blur: [0, 40, "Blur"], alpha: [2, 22, "Ketebalan kaca"], shine: [0, 100, "Kilau"], radius: [8, 36, "Kelengkungan"] };
function cleanPrefs(v, oldTheme) {
  const p = { ...DEFAULTS }, s = v && typeof v === "object" ? v : {};
  if (oldTheme === "dark") p.theme = "dark";
  for (const k in VALID) if (VALID[k].includes(s[k])) p[k] = s[k];
  for (const k in RANGE) if (typeof s[k] === "number" && s[k] >= RANGE[k][0] && s[k] <= RANGE[k][1]) p[k] = s[k];
  if (/^#[0-9a-f]{6}$/i.test(s.accent)) p.accent = s.accent.toLowerCase();
  return p;
}
function clean(raw) {
  const r = raw && typeof raw === "object" ? raw : {}, list = v => (Array.isArray(v) ? v : []).filter(x => x && typeof x === "object").slice(0, 3000);
  const out = {
    name: str(r.name, 24), photo: /^data:image\/jpeg;base64,[A-Za-z0-9+/=]+$/.test(r.photo) && r.photo.length < 200000 ? r.photo : "",
    prefs: cleanPrefs(r.prefs, r.theme),
    tasks: list(r.tasks).map(t => ({ id: id(t.id), title: str(t.title, 200), due: isDay(t.due) ? t.due : "", high: !!t.high, time: isTime(t.time) ? t.time : "", warned: str(t.warned, 20), repeat: ["daily", "weekly"].includes(t.repeat) ? t.repeat : "", done: isDay(t.done) ? t.done : "", next: str(t.next, 24) })),
    habits: list(r.habits).map(h => ({ id: id(h.id), title: str(h.title, 80), log: (Array.isArray(h.log) ? h.log : []).filter(isDay) })),
    notes: list(r.notes).map(n => ({ id: id(n.id), title: str(n.title, 120), body: str(n.body, 20000), pin: !!n.pin, at: Number(n.at) || 0 })),
    focus: r.focus && typeof r.focus === "object" ? Object.fromEntries(Object.entries(r.focus).filter(([k, v]) => isDay(k) && Number(v) > 0).map(([k, v]) => [k, Number(v)])) : {},
    focusSessions: list(r.focusSessions).map(x => ({ id: id(x.id), date: isDay(x.date) ? x.date : day(), minutes: Math.min(180, Math.max(1, Math.round(Number(x.minutes) || 25))), mode: x.mode === "custom" ? "custom" : "focus", completedAt: Number(x.completedAt) || 0 })).slice(-1000),
    weeklyGoal: Number.isInteger(Number(r.weeklyGoal)) ? Math.min(100, Math.max(1, Number(r.weeklyGoal))) : 10,
    money: list(r.money).map(m => ({ id: id(m.id), kind: m.kind === "in" ? "in" : "out", amount: Math.min(1e12, Math.max(0, Math.round(Number(m.amount) || 0))), title: str(m.title, 100), date: isDay(m.date) ? m.date : day() })),
    since: Number(r.since) || Date.now(),
    awards: {}
  };
  if (r.awards && typeof r.awards === "object") {
    for (const [k, v] of Object.entries(r.awards)) if (/^[thfxg]:[a-z0-9:-]{1,48}$/.test(k) && (k[0] === "x" ? v < 0 && v >= -10 : v > 0 && v <= 200)) out.awards[k] = Math.round(v);
  } else {
    /* first run after the upgrade: give trophies for what was already finished */
    out.tasks.forEach(t => { if (t.done) out.awards["t:" + t.id] = t.high ? 50 : 30; });
    out.habits.forEach(h => h.log.forEach(d => { out.awards[`h:${h.id}:${d}`] = 30; }));
  }
  return out;
}
let data;
try { data = clean(JSON.parse(localStorage.getItem(KEY))); } catch { data = clean(); }
function save() {
  try { localStorage.setItem(KEY, JSON.stringify(data)); }
  catch { toast("Gagal menyimpan. Penyimpanan penuh atau diblokir."); }
}

/* ---------- look (same controls as TikSnap) ---------- */
const media = matchMedia("(prefers-color-scheme: dark)");
function look() {
  const p = data.prefs, el = document.documentElement, dark = p.theme === "system" ? media.matches : p.theme === "dark";
  el.dataset.theme = dark ? "dark" : "light"; el.dataset.bg = p.bg; el.dataset.motion = p.motion; el.dataset.labels = p.labels;
  const n = parseInt(p.accent.slice(1), 16), r = n >> 16, g = (n >> 8) & 255, b = n & 255;
  el.style.setProperty("--accent", p.accent);
  el.style.setProperty("--accent-2", `rgb(${Math.min(255, r + 80)},${Math.round(g * .9)},${b})`);
  el.style.setProperty("--on-accent", r * .299 + g * .587 + b * .114 > 165 ? "#10152b" : "#fff");
  el.style.setProperty("--blur", p.blur + "px");
  el.style.setProperty("--glass-a", String(dark ? p.alpha / 100 : Math.min(.92, .42 + p.alpha * .035)));
  el.style.setProperty("--shine", String(p.shine / 100));
  el.style.setProperty("--r", p.radius + "px");
  $('meta[name="theme-color"]').content = dark ? "#090c1c" : "#ffffff";
}
media.addEventListener("change", look);

/* ---------- trophies ---------- */
const total = () => Math.max(0, Object.values(data.awards).reduce((a, b) => a + b, 0));
const RANKS = ["Pemula", "Rajin", "Konsisten", "Disiplin", "Juara", "Legenda"];
const level = () => Math.floor(total() / 300) + 1;
const rank = () => RANKS[Math.min(RANKS.length - 1, Math.floor((level() - 1) / 2))];
let tap = { x: innerWidth / 2, y: innerHeight / 2 };
function award(key, points) {
  if (data.awards[key]) return;
  const before = level();
  data.awards[key] = points;
  const c = document.createElement("div");
  c.className = "pop pill"; c.innerHTML = `${icon("trophy")}+${points}`;
  c.style.left = Math.max(60, Math.min(innerWidth - 60, tap.x)) + "px"; c.style.top = tap.y + "px";
  document.body.append(c); setTimeout(() => c.remove(), 1200);
  navigator.vibrate?.(30);
  if (level() > before) toast(`Naik ke level ${level()}: ${rank()}`);
}
const revoke = key => { delete data.awards[key]; };

/* ---------- icons ---------- */
const P = {
  home: "M3 11 12 4l9 7M5 10v10h14V10", chat: "M21 11.5a8.4 8.4 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.4 8.4 0 0 1-3.8-.9L3 21l1.9-5.7a8.4 8.4 0 0 1-.9-3.8A8.5 8.5 0 0 1 8.7 3.9a8.4 8.4 0 0 1 3.8-.9h.5a8.5 8.5 0 0 1 8 8v.5z", tasks: "M10 6h11M10 12h11M10 18h11M3 6l1.5 1.5L7 5M3 12l1.5 1.5L7 11M3 18l1.5 1.5L7 17",
  habits: "M4 12a8 8 0 0 1 14-5l2 2M20 4v5h-5M20 12a8 8 0 0 1-14 5l-2-2M4 20v-5h5", notes: "M6 3h9l4 4v14H6zM9 12h7M9 16h5",
  focus: "M12 6a7.5 7.5 0 1 0 0 15 7.5 7.5 0 0 0 0-15zM12 10v4M9 2h6", user: "M12 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM4 21c1-5 4-7 8-7s7 2 8 7",
  trophy: "M7 4h10v5a5 5 0 0 1-10 0zM7 6H4c0 3 1 4 3 4M17 6h3c0 3-1 4-3 4M12 14v4M8 21h8M9 21l1-3h4l1 3",
  sliders: "M4 7h10M18 7h2M4 17h2M10 17h10M16 4v6M8 14v6", today: "M4 6h16v15H4zM4 10h16M8 3v5M16 3v5M9 15l2 2 4-4",
  lock: "M6 11h12v9H6zM9 11V8a3 3 0 0 1 6 0v3", download: "M12 3v12m0 0 5-5m-5 5-5-5M5 17v3h14v-3", chart: "M4 19V5M4 19h17M8 15l3-4 3 2 5-7", bell: "M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 21h4",
  check: "m5 12.5 4.5 4.5L19 7", trash: "M4 7h16M9 7V4h6v3M6 7l1 14h10l1-14", flame: "M12 3c1 4 6 5 6 11a6 6 0 0 1-12 0c0-3 2-4 2-6 2 1 3 2 3 4 1-2 1-6 1-9z"
};
function icon(n) { return `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${P[n]}"/></svg>`; }
const tile = (n, c, sm) => `<span class="tile c${c}${sm ? " sm" : ""}">${icon(n)}</span>`;
const title = (n, c, text) => `<div class="title">${tile(n, c, true)}<h1>${text}</h1></div>`;

/* ---------- ui helpers ---------- */
let toastTimer;
function toast(text, undo) {
  const t = $("#toast");
  t.textContent = text;
  if (undo) { const b = document.createElement("button"); b.textContent = "Urungkan"; b.onclick = () => { undo(); t.textContent = ""; }; t.append(b); }
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => (t.textContent = ""), undo ? 6000 : 3000);
}
function remove(kind, itemId) {
  const i = data[kind].findIndex(x => x.id === itemId);
  if (i < 0) return;
  const [gone] = data[kind].splice(i, 1);
  if (kind === "tasks" && gone.done) syncWeeklyAward();
  save(); render();
  toast("Dihapus.", () => { data[kind].splice(i, 0, gone); if (kind === "tasks") syncWeeklyAward(); save(); render(); });
}
/* a deleted habit gives back today's trophy, so it cannot be farmed */
function removeHabit(habitId) {
  const key = `h:${habitId}:${day()}`, points = data.awards[key];
  revoke(key);
  remove("habits", habitId);
  const undo = $("#toast button"), back = undo?.onclick;
  if (undo && points) undo.onclick = () => { data.awards[key] = points; back(); };
}
const empty = text => `<p class="empty">${text}</p>`;
/* ---------- deadlines and reminders ---------- */
const PENALTY = 10, SOON = 5 * 60000;
const deadline = t => t.due ? new Date(`${t.due}T${t.time || "23:59"}:${t.time ? "00" : "59"}`).getTime() : 0;
const late = t => !t.done && t.due && deadline(t) <= Date.now();
const locked = t => !t.done && t.repeat && t.due > day();
const canNotify = () => "Notification" in window;
let audio;
function chime() {
  try {
    audio ||= new AudioContext(); audio.resume();
    [0, .22].forEach((at, i) => {
      const o = audio.createOscillator(), g = audio.createGain(), t = audio.currentTime + at;
      o.frequency.value = i ? 1175 : 880; o.connect(g); g.connect(audio.destination);
      g.gain.setValueAtTime(.18, t); g.gain.exponentialRampToValueAtTime(.001, t + .2); o.start(t); o.stop(t + .2);
    });
  } catch { /* sound is optional */ }
}
async function notify(head, body, tag) {
  if (!canNotify() || Notification.permission !== "granted") return;
  const opt = { body, tag, icon: "/icon.svg" };
  try {
    const reg = await navigator.serviceWorker?.getRegistration();
    if (reg) await reg.showNotification(head, opt); else new Notification(head, opt);
  } catch { /* the toast already told the user */ }
}
async function askNotify() {
  if (!canNotify()) return toast("Browser ini tidak mendukung notifikasi. Pakai tombol alarm kalender di tugas.");
  const answer = await Notification.requestPermission();
  if (answer === "granted") { chime(); notify("Notifikasi aktif", "Kamu diingatkan 5 menit sebelum tugas berakhir.", "test"); }
  else toast("Notifikasi diblokir. Izinkan lewat pengaturan situs di browser.");
  render();
}
function nextRepeat(t) {
  const step = t.repeat === "daily" ? 1 : 7;
  let due = shift(t.due || day(), step);
  while (deadline({ ...t, due }) <= Date.now() || due <= day()) due = shift(due, step);
  const copy = { ...t, id: uid(), due, done: "", next: "", warned: "" };
  data.tasks.push(copy);
  return copy.id;
}
/* warns 5 minutes ahead; removes tasks whose time ran out */
function watch() {
  const now = Date.now(), gone = [];
  let changed = false;
  for (const t of [...data.tasks]) {
    if (t.done || !t.due) continue;
    const end = deadline(t), stamp = t.due + " " + t.time;
    if (end <= now) {
      if (end < data.since) continue; /* was already overdue before this rule existed */
      data.tasks = data.tasks.filter(x => x.id !== t.id);
      const lose = Math.min(PENALTY, total());
      if (lose) data.awards["x:" + t.id] = -lose;
      if (t.repeat) nextRepeat(t);
      gone.push([t, lose]); changed = true;
    } else if (end - now <= SOON && t.warned !== stamp) {
      t.warned = stamp; changed = true;
      const mins = Math.max(1, Math.ceil((end - now) / 60000));
      toast(`${mins} menit lagi: ${t.title}`); chime(); navigator.vibrate?.([200, 100, 200]);
      notify(`${mins} menit lagi`, t.title, t.id);
    }
  }
  if (!changed) return;
  if (gone.length) {
    const lost = gone.reduce((a, g) => a + g[1], 0);
    const text = gone.length === 1 ? `Waktu habis: ${gone[0][0].title}` : `${gone.length} tugas terlewat`;
    toast(`${text}. Dihapus, -${lost} trophy.`); notify("Tugas terlewat", `${text}, -${lost} trophy.`, "late");
  }
  save(); render();
}
/* calendar file: the phone's calendar can ring even when this web page is closed */
function toCalendar(t) {
  const utc = ms => new Date(ms).toISOString().replace(/[-:]|\.\d{3}/g, "");
  const text = v => v.replace(/[\\;,]/g, "\\$&").replace(/\r?\n/g, " ");
  const end = deadline(t);
  const ics = ["BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//Harianku//ID", "BEGIN:VEVENT", `UID:${t.id}@harianku`, `DTSTAMP:${utc(Date.now())}`, `DTSTART:${utc(end)}`, `DTEND:${utc(end + 60000)}`, `SUMMARY:${text(t.title)}`, "BEGIN:VALARM", "TRIGGER:-PT5M", "ACTION:DISPLAY", `DESCRIPTION:${text(t.title)}`, "END:VALARM", "END:VEVENT", "END:VCALENDAR"].join("\r\n");
  download(new Blob([ics], { type: "text/calendar" }), "Alarm tugas.ics");
}
function download(blob, name) {
  const link = document.createElement("a");
  link.href = URL.createObjectURL(blob); link.download = name; link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 4000);
}
function taskRow(t) {
  const info = [t.due && (t.due === day() ? "Hari ini" : nice(t.due)) + (t.time ? " " + t.time : ""), t.repeat && (t.repeat === "daily" ? "tiap hari" : "tiap minggu"), t.high && "penting"].filter(Boolean).join(", ");
  return `<li class="row glass${t.done ? " done" : ""}"><button class="check${locked(t) ? " lock" : ""}" data-act="task" data-id="${t.id}" aria-pressed="${!!t.done}" aria-label="${locked(t) ? "Terkunci" : "Selesai"}: ${esc(t.title)}">${icon(locked(t) ? "lock" : "check")}</button>
    <button class="grow" data-act="editTask" data-id="${t.id}"><b>${esc(t.title)}</b><small>${esc(info) || "Tanpa tanggal"}</small></button>${late(t) ? '<span class="late">Terlambat</span>' : `<span class="pts">+${t.high ? 50 : 30}</span>`}</li>`;
}
const order = (a, b) => !!a.done - !!b.done || b.high - a.high || (deadline(a) || 9e15) - (deadline(b) || 9e15);
const addTask = due => `<form class="add" data-form="task"><input name="title" maxlength="200" placeholder="Tulis tugas baru" aria-label="Tugas baru" required><button class="btn main">Tambah</button>
  <div class="opts"><label><small>Tanggal</small><input type="date" name="due" value="${due}"></label><label><small>Jam berakhir</small><input type="time" name="time"></label><select name="high" aria-label="Prioritas"><option value="">Biasa (+30)</option><option value="1">Penting (+50)</option></select><select name="repeat" aria-label="Ulangi"><option value="">Sekali</option><option value="daily">Tiap hari</option><option value="weekly">Tiap minggu</option></select></div></form>`;
function streak(h) {
  const log = new Set(h.log);
  let d = log.has(day()) ? day() : shift(day(), -1), n = 0;
  while (log.has(d)) { n++; d = shift(d, -1); }
  return n;
}
const todayTasks = () => data.tasks.filter(t => (!t.done && t.due && t.due <= day()) || t.done === day()).sort(order);
function progress() {
  const t = todayTasks(), all = t.length + data.habits.length;
  const done = t.filter(x => x.done).length + data.habits.filter(h => h.log.includes(day())).length;
  return { all, done, pct: all ? Math.round(done / all * 100) : 0 };
}
const avatar = () => data.photo ? `<img src="${data.photo}" alt="">` : esc((data.name.trim()[0] || "H").toUpperCase());
const ring = (pct, inner, cls = "", extra = "") => `<div class="ring ${cls}" style="--p:${pct}" ${extra}>${inner}</div>`;

/* ---------- apps ---------- */
let filter = "open", query = "", tab = "notes", month = day().slice(0, 7);
const APPS = [["tasks", "Tugas", "tasks", 4], ["habits", "Kebiasaan", "habits", 1], ["notes", "Catatan", "notes", 2], ["focus", "Fokus", "focus", 3], ["planner", "Planner", "today", 0], ["prayer", "Pengingat Sholat", "bell", 1], ["ask", "Tanya Harianku", "chat", 5], ["trophy", "Trophy", "trophy", 7], ["profile", "Profil", "user", 5], ["settings", "Pengaturan", "sliders", 6], ["stats", "Statistik", "chart", 5]];
const BADGES = [
  ["Langkah awal", "1 tugas selesai", "tasks", 4, s => s.tasks >= 1], ["Si rajin", "10 tugas selesai", "tasks", 0, s => s.tasks >= 10], ["Mesin tugas", "50 tugas selesai", "tasks", 3, s => s.tasks >= 50],
  ["Mulai panas", "3 hari beruntun", "flame", 2, s => s.best >= 3], ["Seminggu penuh", "7 hari beruntun", "flame", 3, s => s.best >= 7], ["Tak terhentikan", "30 hari beruntun", "flame", 4, s => s.best >= 30],
  ["Fokus tajam", "5 sesi fokus", "focus", 5, s => s.focus >= 5], ["Kolektor", "1.000 trophy", "trophy", 7, s => total() >= 1000], ["Target tercapai", "Selesaikan target mingguan", "chart", 5, s => Object.keys(data.awards).some(k => k.startsWith("g:"))]
];
function bestRun(log) {
  let best = 0, run = 0, prev = "";
  [...new Set(log)].sort().forEach(d => { run = prev && shift(prev, 1) === d ? run + 1 : 1; best = Math.max(best, run); prev = d; });
  return best;
}
const stats = () => ({
  tasks: Object.keys(data.awards).filter(k => k[0] === "t").length, best: Math.max(0, ...data.habits.map(h => bestRun(h.log))),
  focus: Object.keys(data.awards).filter(k => k[0] === "f").length
});
const mondayOf = (key = day()) => shift(key, -((new Date(key + "T12:00").getDay() + 6) % 7));
const activityFor = key => ({
  tasks: data.tasks.filter(t => t.done === key).length,
  habits: data.habits.reduce((n, h) => n + (h.log.includes(key) ? 1 : 0), 0),
  focus: Number(data.focus[key]) || 0
});
const activeDay = key => { const a = activityFor(key); return a.tasks + a.habits + a.focus > 0; };
const weekDays = (start = mondayOf()) => Array.from({ length: 7 }, (_, i) => shift(start, i));
const weeklyTaskCount = () => data.tasks.filter(t => t.done && t.done >= mondayOf() && t.done <= day()).length;
const syncWeeklyAward = () => {
  const key = "g:" + mondayOf();
  if (weeklyTaskCount() >= data.weeklyGoal) award(key, 50);
  else revoke(key);
};
const weekFocus = () => weekDays().reduce((n, d) => n + (Number(data.focus[d]) || 0), 0);
const monthCells = key => {
  const first = key + "-01", offset = (new Date(first + "T12:00").getDay() + 6) % 7;
  const count = new Date(Number(key.slice(0, 4)), Number(key.slice(5, 7)), 0).getDate();
  return [...Array(offset).fill(""), ...Array.from({ length: count }, (_, i) => key + "-" + String(i + 1).padStart(2, "0"))];
};
let prayerData = (() => { try { const v = JSON.parse(localStorage.getItem("harianku.prayer.v1")); return v && typeof v === "object" ? v : {timings:null,reminders:false}; } catch { return {timings:null,reminders:false}; } })();
function savePrayer(){ try { localStorage.setItem("harianku.prayer.v1", JSON.stringify(prayerData)); } catch {} }
async function loadPrayer(){
  if (!navigator.geolocation) { prayerData.error = "Browser ini tidak menyediakan lokasi."; render(); return; }
  prayerData.loading = true; prayerData.error = ""; render();
  navigator.geolocation.getCurrentPosition(async pos => {
    try {
      const lat = pos.coords.latitude, lon = pos.coords.longitude;
      const d = day().split("-").reverse().join("-");
      const response = await fetch("https://api.aladhan.com/v1/timings/"+d+"?latitude="+encodeURIComponent(lat)+"&longitude="+encodeURIComponent(lon)+"&method=20");
      if (!response.ok) throw new Error("Layanan jadwal tidak merespons.");
      const json = await response.json(), timings = json?.data?.timings;
      if (!timings) throw new Error("Jadwal sholat belum tersedia untuk lokasi ini.");
      prayerData = {...prayerData, timings, date:day(), lat, lon, label:"Lokasi perangkat", loading:false, error:"", sent: prayerData.date === day() ? (prayerData.sent||{}) : {}};
      savePrayer(); render();
    } catch(err) { prayerData.loading=false; prayerData.error=err.message||"Gagal mengambil jadwal."; render(); }
  }, err => { prayerData.loading=false; prayerData.error=err.code===1 ? "Izin lokasi ditolak. Izinkan lokasi melalui pengaturan browser." : "Lokasi tidak dapat dibaca. Coba lagi atau periksa GPS."; render(); }, {enableHighAccuracy:true,timeout:12000,maximumAge:3600000});
}
function prayerReminderBeat(){
  if (!prayerData?.reminders || prayerData.date !== day() || !prayerData.timings || !("Notification" in window) || Notification.permission !== "granted") return;
  const now = new Date().toLocaleTimeString("en-GB",{hour:"2-digit",minute:"2-digit"});
  for (const [key,name] of [["Fajr","Subuh"],["Dhuhr","Dzuhur"],["Asr","Ashar"],["Maghrib","Maghrib"],["Isha","Isya"]]) {
    const time = String(prayerData.timings[key]||"").slice(0,5);
    if (time === now && prayerData.sent?.[key] !== day()) {
      prayerData.sent = {...prayerData.sent,[key]:day()}; savePrayer();
      notify("Waktu sholat "+name, "Sudah masuk waktu "+name+".", "prayer-"+key);
    }
  }
}
const pages = {
  home() {
    const p = progress(), open = data.tasks.filter(t => !t.done).length, top = Math.max(0, ...data.habits.map(streak)), now = todayTasks().filter(t => !t.done).slice(0, 3);
    const hour = new Date().getHours(), hello = hour < 11 ? "Selamat pagi" : hour < 15 ? "Selamat siang" : hour < 18 ? "Selamat sore" : "Selamat malam";
    return `<div><p class="sub">${hello}${data.name ? ", " + esc(data.name) : ""}</p><h1>${nice(day(), { weekday: "long", day: "numeric", month: "long" })}</h1></div>
      ${installDone ? "" : `<section class="install-guide glass" aria-label="Cara memasang Harianku">
        <div class="install-guide-icon">${icon("download")}</div>
        <div class="install-guide-copy"><b>Pasang Harianku di HP</b><p>Akses lebih cepat dari layar utama, tanpa perlu mencari website lagi.</p><small>Android: tekan Pasang sekarang. Jika belum muncul, buka menu browser ⋮ lalu pilih “Instal aplikasi” atau “Tambahkan ke layar utama”.</small></div>
        <button type="button" class="install-guide-action" data-act="install">Pasang sekarang</button>
      </section>`}
      <div class="stage"><div class="orbit"></div>
        <a class="slab s1" href="#tasks">${icon("tasks")}<span class="big">${open}</span><b>Tugas</b><small>belum selesai</small></a>
        <a class="slab s2" href="#habits">${icon("flame")}<span class="big">${top}</span><b>Beruntun</b><small>hari terbaik saat ini</small></a>
        <a class="pill coin" href="#trophy">${icon("trophy")}${total()} trophy, level ${level()}</a></div>
      <nav class="apps glass" aria-label="Aplikasi">${APPS.map(([k, l, i, c]) => `<a class="app" href="#${k}">${tile(i, c)}${l}</a>`).join("")}</nav>
      <a class="hero glass" href="#tasks">${ring(p.pct, `<span>${p.pct}%</span>`)}<div><span class="big">Progres hari ini</span><small>${p.all ? `${p.done} dari ${p.all} selesai` : "Belum ada rencana hari ini"}</small></div></a>
      ${now.length ? `<h2>Berikutnya</h2><ul>${now.map(taskRow).join("")}</ul>` : ""}`;
  },
  tasks() {
    const tasks = data.tasks.filter(t => filter === "done" ? t.done : !t.done).sort(filter === "done" ? (a, b) => b.done.localeCompare(a.done) : order);
    return `${title("tasks", 4, "Tugas")}${addTask("")}<div class="seg"><button data-act="filter" data-v="open" aria-pressed="${filter === "open"}">Belum selesai</button><button data-act="filter" data-v="done" aria-pressed="${filter === "done"}">Selesai</button></div>
      ${tasks.length ? `<ul>${tasks.map(taskRow).join("")}</ul>` : empty(filter === "done" ? "Belum ada tugas yang selesai." : "Daftar kosong. Tulis tugas di atas.")}`;
  },
  prayer() {
    const p = prayerData, names = [["Fajr","Subuh"],["Dhuhr","Dzuhur"],["Asr","Ashar"],["Maghrib","Maghrib"],["Isha","Isya"]];
    const times = p?.timings || {};
    const ready = p?.date === day() && names.every(([k]) => /^\\d{2}:\\d{2}/.test(times[k] || ""));
    const next = ready ? names.map(([k,n]) => ({name:n,time:times[k].slice(0,5)})).find(x => x.time > new Date().toLocaleTimeString("en-GB",{hour:"2-digit",minute:"2-digit"})) || null : null;
    return `${title("bell", 1, "Pengingat Sholat")}
      <section class="card glass hp-prayer-hero"><span class="sub">JADWAL HARI INI</span><h2>${nice(day(), {weekday:"long",day:"numeric",month:"long"})}</h2><p>${p?.label ? esc(p.label) : "Lokasi belum dipilih"}</p>
      ${ready ? `<div class="hp-next"><small>Waktu berikutnya</small><b>${next ? next.name+" · "+next.time : "Semua waktu sholat hari ini telah masuk"}</b></div>` : `<p class="sub">${p?.error ? esc(p.error) : "Izinkan lokasi agar jadwal sholat sesuai tempatmu."}</p>`}
      <div class="actions"><button class="btn main" data-act="prayerLocate">${p?.loading ? "Memuat..." : "Gunakan lokasi HP"}</button><button class="btn" data-act="prayerRefresh">Perbarui</button></div></section>
      ${ready ? `<section class="card glass"><h2>Jadwal sholat</h2><div class="hp-prayer-list">${names.map(([k,n])=>`<div class="hp-prayer-row"><span>${n}</span><b>${esc(times[k].slice(0,5))}</b></div>`).join("")}</div><p class="sub">Jadwal dihitung dari koordinat perangkat. Periksa kembali dengan jadwal resmi masjid setempat.</p></section>` : ""}
      <section class="card glass"><h2>Notifikasi sholat</h2><p class="sub">Pengingat akan muncul saat Harianku terbuka atau berjalan di latar belakang. Izin notifikasi diperlukan.</p><button class="btn ${p?.reminders ? "" : "main"}" data-act="prayerNotify">${p?.reminders ? "Pengingat aktif · Matikan" : "Aktifkan pengingat"}</button></section>`;
  },
  ask() {
    return `${title("chat", 5, "Tanya Harianku")}<section class="card glass hp-ask-intro"><span class="sub">ASISTEN HARIANKU</span><h2>Tempat bertanya dan menyusun rencana.</h2><p>AI akan membantu memahami tugas, kebiasaan, jadwal, dan progresmu. Koneksi AI belum diaktifkan; nanti kita sambungkan setelah layanan dan pengaturannya siap.</p><span class="hp-status">AI belum terhubung</span></section><section class="card glass hp-chat-preview"><div class="hp-chat-bubble">Halo! Aku Tanya Harianku. Setelah AI tersambung, aku bisa bantu menyusun jadwal dan memahami progresmu.</div><div class="hp-chat-disabled">AI belum dihubungkan. Kolom chat akan aktif setelah koneksi AI disiapkan.</div><div class="hp-chat-compose"><input disabled aria-label="Pesan untuk Tanya Harianku" placeholder="Tanya sesuatu..."><button class="btn" disabled>Kirim</button></div></section><section class="card glass"><h2>Contoh pertanyaan</h2><div class="hp-ask-suggestions"><span>Susun jadwal belajar hari ini</span><span>Bantu prioritaskan tugasku</span><span>Evaluasi progres minggu ini</span><span>Buat rencana agar lebih konsisten</span></div></section>`;
  },
  habits() {
    const monday = shift(day(), -((new Date().getDay() + 6) % 7)), week = [0, 1, 2, 3, 4, 5, 6].map(n => shift(monday, n));
    const done = data.habits.filter(h => h.log.includes(day())).length, pct = data.habits.length ? Math.round(done / data.habits.length * 100) : 0;
    return `${title("habits", 1, "Kebiasaan")}<div class="hero glass c1">${ring(pct, `<span>${pct}%</span>`)}<div><span class="big">${done} dari ${data.habits.length}</span><small>kebiasaan beres hari ini</small></div></div>
      <form class="add" data-form="habit"><input name="title" maxlength="80" placeholder="Kebiasaan baru, misalnya olahraga" aria-label="Kebiasaan baru" required><button class="btn main">Tambah</button></form>
      ${data.habits.length ? `<div class="habits">${data.habits.map((h, i) => { const c = (i + 1) % 6, n = week.filter(d => h.log.includes(d)).length, on = h.log.includes(day()); return `<article class="habit glass c${c}">
        <header>${`<div class="ring" style="--s:60px;--p:${Math.round(n / 7 * 100)}"><small>${n}/7</small></div>`}<div><b>${esc(h.title)}</b><small>${streak(h)} hari beruntun, total ${h.log.length}</small></div><button class="icon" data-act="delHabit" data-id="${h.id}" aria-label="Hapus ${esc(h.title)}">${icon("trash")}</button></header>
        <div class="week">${week.map(d => `<button class="day${d > day() ? " future" : ""}" ${d === day() ? `data-act="habit" data-id="${h.id}" data-day="${d}"` : "disabled"} aria-pressed="${h.log.includes(d)}" aria-label="${nice(d)}${d > day() ? ", terkunci" : ""}">${nice(d, { weekday: "short" })}<b>${Number(d.slice(8))}</b>${d > day() ? icon("lock") : ""}</button>`).join("")}</div>
        <button class="btn" data-act="habit" data-id="${h.id}" data-day="${day()}" aria-pressed="${on}">${on ? icon("check") + "Sudah hari ini" : "Tandai hari ini, +30"}</button></article>`; }).join("")}</div>` : empty("Tambahkan satu kebiasaan kecil yang ingin kamu jaga.")}`;
  },
  notes() {
    const tabs = `<div class="seg"><button data-act="tab" data-v="notes" aria-pressed="${tab === "notes"}">Catatan</button><button data-act="tab" data-v="money" aria-pressed="${tab === "money"}">Keuangan</button></div>`;
    if (tab === "money") return `${title("notes", 2, "Catatan")}${tabs}${moneyView()}`;
    return `${title("notes", 2, "Catatan")}${tabs}<div class="add"><input id="search" type="search" placeholder="Cari catatan" aria-label="Cari catatan" value="${esc(query)}"><button class="btn main" data-act="note">Tulis</button></div><ul id="noteList">${noteList()}</ul>`;
  },
  focus() {
    return `${title("focus", 3, "Fokus")}<div class="seg">${[[25, "Fokus 25"], [5, "Rehat 5"], [15, "Rehat 15"]].map(([m, l]) => `<button data-act="mode" data-v="${m}" aria-pressed="${timer.mins === m}">${l}</button>`).join("")}</div>
      ${ring(timer.left / (timer.mins * 60) * 100, `<span class="big" id="clock">${clockText()}</span>`, "clockring", 'id="clockring"')}
      <div class="actions"><button class="btn main" data-act="run">${timer.end ? "Jeda" : "Mulai"}</button><button class="btn" data-act="reset">Ulang</button></div>
      <div class="card glass focus-summary"><b>${data.focus[day()] || 0} menit fokus hari ini</b><small>${data.focusSessions.filter(x => x.date === day()).length} sesi selesai · 25 menit per sesi memberi 40 trophy</small><a class="btn" href="#stats">Lihat riwayat dan statistik</a></div>`;
  },
  stats() {
    const days = weekDays(), values = days.map(d => ({ date: d, ...activityFor(d) }));
    const max = Math.max(1, ...values.map(v => v.tasks + v.habits));
    const start = mondayOf(), count = weeklyTaskCount(), goal = data.weeklyGoal;
    const cells = monthCells(month);
    const monthName = nice(month + "-01", { month: "long", year: "numeric" });
    const monthTasks = data.tasks.filter(t => t.done && t.done.slice(0, 7) === month).length;
    const monthHabits = data.habits.reduce((n, h) => n + h.log.filter(d => d.slice(0, 7) === month).length, 0);
    const monthFocus = Object.entries(data.focus).filter(([d]) => d.slice(0, 7) === month).reduce((n, [, v]) => n + Number(v), 0);
    const totalFocus = Object.values(data.focus).reduce((n, v) => n + Number(v || 0), 0);
    return `${title("chart", 5, "Statistik")}
      <div class="stats-grid">
        <article class="card glass stat-card"><small>Tugas selesai minggu ini</small><b class="stat-number">${count}</b><span>${goal} target mingguan</span></article>
        <article class="card glass stat-card"><small>Fokus minggu ini</small><b class="stat-number">${weekFocus()}</b><span>menit produktif</span></article>
        <article class="card glass stat-card"><small>Total sesi fokus</small><b class="stat-number">${data.focusSessions.length}</b><span>${totalFocus} menit tercatat</span></article>
      </div>
      <section class="card glass stats-section"><div class="section-head"><div><h2>Target mingguan</h2><small>Target tugas yang selesai dari Senin sampai Minggu</small></div><b>${Math.min(100, Math.round(count / goal * 100))}%</b></div>
        <div class="goal-track"><i style="width:${Math.min(100, count / goal * 100)}%"></i></div><p class="sub">${count} dari ${goal} tugas selesai</p>
        <form class="goal-form" data-form="goal"><label for="weeklyGoal">Target tugas</label><input id="weeklyGoal" name="goal" type="number" inputmode="numeric" min="1" max="100" value="${goal}" required><button class="btn main">Simpan target</button></form>
      </section>
      <section class="card glass stats-section"><h2>Aktivitas 7 hari</h2><small>Jumlah tugas dan kebiasaan yang diselesaikan</small><div class="week-chart">${values.map(v => { const n = v.tasks + v.habits; return `<div class="chart-col"><b>${n}</b><div class="chart-track"><i style="height:${n ? Math.max(5, n / max * 100) : 2}%"></i></div><small>${nice(v.date, { weekday: "short" })}</small></div>`; }).join("")}</div></section>
      <section class="card glass stats-section"><div class="section-head"><h2>Kalender aktivitas</h2><div class="month-controls"><button class="icon" data-act="month" data-v="-1" aria-label="Bulan sebelumnya">‹</button><b>${monthName}</b><button class="icon" data-act="month" data-v="1" aria-label="Bulan berikutnya">›</button></div></div>
        <div class="activity-calendar">${["Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"].map(d => `<small>${d}</small>`).join("")}${cells.map(d => { if (!d) return '<span></span>'; const a = activityFor(d), n = a.tasks + a.habits + (a.focus ? 1 : 0); return `<div class="calendar-day${d === day() ? " current" : ""}${n ? " has-activity" : ""}" title="${nice(d)}: ${a.tasks} tugas, ${a.habits} kebiasaan, ${a.focus} menit fokus"><b>${Number(d.slice(8))}</b>${n ? `<i style="opacity:${Math.min(1, .35 + n * .13)}"></i>` : ""}</div>`; }).join("")}</div>
        <div class="calendar-legend"><span><i></i> Ada aktivitas</span><span><i class="today-dot"></i> Hari ini</span></div>
        <div class="month-summary"><span>${monthTasks} tugas selesai</span><span>${monthHabits} kebiasaan tercatat</span><span>${monthFocus} menit fokus</span></div>
      </section>
      <section class="card glass stats-section"><div class="section-head"><div><h2>Riwayat fokus</h2><small>Sesi yang selesai sepenuhnya</small></div><b>${data.focusSessions.length} sesi</b></div>
        ${data.focusSessions.length ? `<ul class="session-list">${data.focusSessions.slice(-8).reverse().map(x => `<li class="row"><span class="session-icon">${icon("focus")}</span><span class="grow"><b>${x.minutes} menit fokus</b><small>${nice(x.date, { day: "numeric", month: "short", year: "numeric" })}</small></span><span class="pts">+40</span></li>`).join("")}</ul>` : empty("Belum ada sesi fokus yang tercatat. Selesaikan satu sesi untuk mulai membangun riwayat.")}
      </section>
      <button class="btn" data-act="exportStats">Ekspor statistik CSV</button>`;
  },
  trophy() {
    const t = total(), s = stats();
    return `${title("trophy", 7, "Trophy")}<div class="rank" id="rank"><b>${rank()}, level ${level()}</b><div class="big">${t.toLocaleString("id-ID")}</div><small>total trophy</small><div class="bar"><i style="width:${t % 300 / 3}%"></i></div><small>${300 - t % 300} trophy lagi ke level ${level() + 1}</small></div>
      <h2>Lencana</h2><div class="badges">${BADGES.map(([n, d, i, c, ok]) => `<div class="badge glass${ok(s) ? "" : " off"}">${tile(i, c, true)}${n}<small>${ok(s) ? "Terbuka" : d}</small></div>`).join("")}</div>
      <h2>Cara dapat trophy</h2><ul><li class="row glass"><span class="grow">Tugas biasa</span><span class="pts">+30</span></li><li class="row glass"><span class="grow">Tugas penting</span><span class="pts">+50</span></li><li class="row glass"><span class="grow">Kebiasaan, per hari</span><span class="pts">+30</span></li><li class="row glass"><span class="grow">Sesi fokus 25 menit</span><span class="pts">+40</span></li><li class="row glass"><span class="grow">Target tugas mingguan tercapai</span><span class="pts">+50</span></li><li class="row glass"><span class="grow">Tugas terlewat waktunya</span><span class="late">-10</span></li></ul>`;
  },
  profile() {
    const s = stats();
    return `${title("user", 5, "Profil")}<div class="card glass who"><button class="avatar" data-act="photo" aria-label="Ganti foto profil">${avatar()}</button><div><b>${esc(data.name) || "Tamu"}</b><small>${rank()}, level ${level()}</small><small>Ketuk foto untuk mengganti</small>${data.photo ? '<button class="btn" data-act="noPhoto">Hapus foto</button>' : ""}</div></div>
      <input id="name" maxlength="24" value="${esc(data.name)}" placeholder="Tulis namamu" aria-label="Nama profil"><input type="file" id="photo" accept="image/*" hidden>
      <div class="badges"><a class="badge glass" href="#trophy"><span class="big">${total()}</span>trophy</a><a class="badge glass" href="#tasks"><span class="big">${s.tasks}</span>tugas beres</a><a class="badge glass" href="#habits"><span class="big">${s.best}</span>rekor beruntun</a></div>
      <div class="actions"><a class="btn" href="#stats">${icon("chart")}Lihat statistik</a><a class="btn" href="#settings">${icon("sliders")}Atur gaya web</a></div>
      <h2>Cadangan data</h2><p class="sub">Data hanya ada di browser ini. Simpan cadangan sesekali.</p>
      <div class="actions"><button class="btn" data-act="export">Simpan cadangan</button><button class="btn" data-act="import">Pulihkan</button></div><input type="file" id="file" hidden>`;
  },
  settings() {
    const p = data.prefs, seg = (k, opts) => `<div class="seg">${opts.map(([v, l]) => `<button data-act="pref" data-k="${k}" data-v="${v}" aria-pressed="${p[k] === v}">${l}</button>`).join("")}</div>`;
    return `${title("sliders", 6, "Pengaturan")}<div class="playground" id="playground"><i></i><i></i><i></i><strong>Harianku</strong><div class="lens glass" id="lens">Geser aku</div></div>
      <div class="card glass"><h2>Notifikasi</h2><p>Pengingat 5 menit sebelum tugas berakhir. Muncul selama web ini masih terbuka atau berjalan di latar.</p>${canNotify() && Notification.permission === "granted" ? `<button class="btn" data-act="testNotify">${icon("bell")}Aktif. Coba bunyikan</button>` : `<button class="btn main" data-act="askNotify">${icon("bell")}Aktifkan notifikasi</button>`}</div>
      <div class="card glass"><h2>Liquid Glass</h2><div class="seg">${Object.entries(LOOKS).map(([k, v]) => `<button data-act="look" data-v="${k}" aria-pressed="${Object.entries(v).every(([a, b]) => p[a] === b)}">${k}</button>`).join("")}</div>
        ${Object.entries(RANGE).map(([k, [min, max, l]]) => `<label class="slider">${l}<output id="o-${k}">${p[k]}</output><input type="range" data-range="${k}" min="${min}" max="${max}" value="${p[k]}"></label>`).join("")}</div>
      <div class="card glass"><h2>Warna</h2><div class="swatches">${ACCENTS.map(c => `<button data-act="pref" data-k="accent" data-v="${c}" aria-pressed="${p.accent === c}" aria-label="Warna ${c}" style="background:${c}"></button>`).join("")}</div>
        <div class="hex"><input type="color" data-color value="${p.accent}" aria-label="Pemilih warna"><input data-color maxlength="7" value="${p.accent}" aria-label="Kode HEX" spellcheck="false"></div></div>
      <div class="card glass"><h2>Tema dan latar</h2><p>Tema</p>${seg("theme", [["light", "Terang"], ["dark", "Gelap"], ["system", "Sistem"]])}<p>Latar</p>${seg("bg", [["grid", "Grid"], ["aurora", "Aurora"], ["solid", "Polos"]])}<p>Animasi</p>${seg("motion", [["full", "Penuh"], ["reduced", "Minimal"]])}<p>Label dock</p>${seg("labels", [["show", "Tampil"], ["hide", "Sembunyi"]])}</div>
      <button class="btn" data-act="resetLook">Kembalikan ke bawaan</button>`;
  }
};
const ACCENTS = ["#7c5cff", "#3b82ff", "#a855f7", "#22d3ee", "#10b981", "#f43f8e", "#f97316", "#ef4444"];
const LOOKS = { Halus: { blur: 10, alpha: 4, shine: 25 }, Seimbang: { blur: 22, alpha: 7, shine: 55 }, Kuat: { blur: 34, alpha: 14, shine: 90 } };
const rupiah = n => (n < 0 ? "-" : "") + "Rp" + Math.abs(n).toLocaleString("id-ID");
const sum = (list, kind) => list.filter(m => m.kind === kind).reduce((a, m) => a + m.amount, 0);
function moneyView() {
  const inMonth = data.money.filter(m => m.date.startsWith(month)).sort((a, b) => b.date.localeCompare(a.date));
  const balance = sum(data.money, "in") - sum(data.money, "out");
  return `<div class="card glass wallet"><small>Saldo sekarang</small><div class="big">${rupiah(balance)}</div></div>
    <form class="add" data-form="money"><input name="amount" inputmode="numeric" data-money maxlength="17" placeholder="Jumlah (Rp)" aria-label="Jumlah uang" autocomplete="off" required><button class="btn main">Simpan</button>
      <div class="opts"><select name="kind" aria-label="Jenis"><option value="out">Pengeluaran</option><option value="in">Pemasukan</option></select><input type="date" name="date" value="${day()}" aria-label="Tanggal"><input class="wide" name="title" maxlength="100" placeholder="Keterangan, misalnya makan siang" aria-label="Keterangan"></div></form>
    <div class="month"><button class="btn" data-act="month" data-v="-1" aria-label="Bulan sebelumnya">&lsaquo;</button><b>${nice(month + "-01", { month: "long", year: "numeric" })}</b><button class="btn" data-act="month" data-v="1" aria-label="Bulan berikutnya">&rsaquo;</button></div>
    <div class="sums"><div class="card glass"><small>Pemasukan</small><b class="in">${rupiah(sum(inMonth, "in"))}</b></div><div class="card glass"><small>Pengeluaran</small><b class="out">${rupiah(sum(inMonth, "out"))}</b></div></div>
    ${inMonth.length ? `<ul>${inMonth.map(m => `<li class="row glass"><span class="grow"><b>${esc(m.title || (m.kind === "in" ? "Pemasukan" : "Pengeluaran"))}</b><small>${nice(m.date)}</small></span><b class="${m.kind}">${m.kind === "in" ? "+" : "-"}${rupiah(m.amount)}</b><button class="icon" data-act="delMoney" data-id="${m.id}" aria-label="Hapus">${icon("trash")}</button></li>`).join("")}</ul>` : empty("Belum ada catatan uang di bulan ini.")}`;
}
function noteList() {
  const q = query.toLowerCase();
  const notes = data.notes.filter(n => (n.title + "\n" + n.body).toLowerCase().includes(q)).sort((a, b) => b.pin - a.pin || b.at - a.at);
  return notes.length ? notes.map(n => `<li><button class="note glass" data-act="note" data-id="${n.id}"><b>${esc(n.title || "Tanpa judul")}</b><span>${esc(n.body.slice(0, 300))}</span><small>${n.pin ? "Disematkan, " : ""}${nice(day(new Date(n.at)))}</small></button></li>`).join("") : `<li>${empty(q ? "Tidak ada catatan yang cocok." : "Belum ada catatan. Ketuk Tulis untuk mulai.")}</li>`;
}

let shown = day();

/* ---------- timer: based on the end time, so it stays right in the background ---------- */
const timer = { mins: 25, left: 1500, end: 0 };
const clockText = () => `${String(Math.floor(timer.left / 60)).padStart(2, "0")}:${String(timer.left % 60).padStart(2, "0")}`;
function beat() {
  if (shown !== day()) { shown = day(); render(); }
  watch();
  const c = $("#now");
  if (c) c.textContent = new Date().toLocaleTimeString("id-ID", { hour: "2-digit", minute: "2-digit" });
  prayerReminderBeat();
  if (!timer.end) return;
  timer.left = Math.max(0, Math.round((timer.end - Date.now()) / 1000));
  if ($("#clock")) { $("#clock").textContent = clockText(); $("#clockring").style.setProperty("--p", timer.left / (timer.mins * 60) * 100); }
  if (timer.left) return;
  const focused = timer.mins === 25;
  timer.end = 0; timer.left = timer.mins * 60;
  navigator.vibrate?.([300, 150, 300]);
  toast(focused ? "Sesi fokus selesai, +40 trophy. Waktunya rehat." : "Rehat selesai.");
  if (focused) {
    data.focus[day()] = (data.focus[day()] || 0) + 25;
    data.focusSessions.push({ id: uid(), date: day(), minutes: 25, mode: "focus", completedAt: Date.now() });
    if (data.focusSessions.length > 1000) data.focusSessions.splice(0, data.focusSessions.length - 1000);
    award("f:" + uid(), 40); save();
  }
  render();
}

/* ---------- editors ---------- */
const sheet = $("#sheet");
function editNote(noteId) {
  const n = data.notes.find(x => x.id === noteId) || { id: uid(), title: "", body: "", pin: false, at: Date.now() };
  sheet.innerHTML = `<form method="dialog"><input id="nTitle" maxlength="120" placeholder="Judul" aria-label="Judul" value="${esc(n.title)}"><textarea id="nBody" maxlength="20000" placeholder="Tulis di sini" aria-label="Isi catatan">${esc(n.body)}</textarea>
    <label><select id="nPin" aria-label="Sematkan"><option value="">Tidak disematkan</option><option value="1"${n.pin ? " selected" : ""}>Sematkan di atas</option></select></label>
    <div class="actions"><button class="btn danger" value="del">Hapus</button><button class="btn main" value="ok">Selesai</button></div></form>`;
  const keep = () => {
    Object.assign(n, { title: $("#nTitle").value, body: $("#nBody").value, pin: !!$("#nPin").value, at: Date.now() });
    if (!data.notes.includes(n) && (n.title.trim() || n.body.trim())) data.notes.push(n);
    save();
  };
  sheet.oninput = keep;
  sheet.onclose = () => { sheet.oninput = null; if (sheet.returnValue === "del") remove("notes", n.id); else render(); };
  sheet.returnValue = ""; sheet.showModal();
}
function editTask(taskId) {
  const t = data.tasks.find(x => x.id === taskId);
  if (!t) return;
  sheet.innerHTML = `<form method="dialog"><input id="eTitle" maxlength="200" aria-label="Nama tugas" value="${esc(t.title)}"><input type="date" id="eDue" aria-label="Tanggal" value="${t.due}"><input type="time" id="eTime" aria-label="Jam berakhir" value="${t.time}">
    <button type="submit" class="btn" value="cal">${icon("bell")}Pasang alarm di kalender HP</button>
    <select id="eHigh" aria-label="Prioritas"><option value="">Biasa</option><option value="1"${t.high ? " selected" : ""}>Penting</option></select>
    <select id="eRepeat" aria-label="Ulangi">${[["", "Sekali"], ["daily", "Tiap hari"], ["weekly", "Tiap minggu"]].map(([v, l]) => `<option value="${v}"${t.repeat === v ? " selected" : ""}>${l}</option>`).join("")}</select>
    <div class="actions"><button class="btn danger" value="del">Hapus</button><button class="btn" value="">Batal</button><button class="btn main" value="ok">Simpan</button></div></form>`;
  sheet.onclose = () => {
    if (sheet.returnValue === "del") return remove("tasks", t.id);
    const how = sheet.returnValue;
    if (how !== "ok" && how !== "cal") return;
    const time = $("#eTime").value, next = { due: $("#eDue").value || (time ? day() : ""), time };
    if (!t.done && next.due && (next.due !== t.due || next.time !== t.time) && deadline(next) <= Date.now()) return toast("Waktu itu sudah lewat. Pilih waktu yang akan datang.");
    Object.assign(t, { title: $("#eTitle").value.trim() || t.title, ...next, high: !!$("#eHigh").value, repeat: $("#eRepeat").value });
    save(); render();
    if (how === "cal") { if (deadline(t)) toCalendar(t); else toast("Isi tanggal atau jam dulu."); }
  };
  sheet.returnValue = ""; sheet.showModal();
}
function toggleTask(t) {
  if (locked(t)) return toast(`Terkunci. Baru bisa dicentang tanggal ${nice(t.due)}.`);
  if (t.done) {
    if (t.due && deadline(t) <= Date.now() && deadline(t) >= data.since) return toast("Waktunya sudah lewat, jadi tidak bisa dibatalkan.");
    data.tasks = data.tasks.filter(x => x.id !== t.next || x.done);
    revoke("t:" + t.id);
    t.done = ""; t.next = "";
    syncWeeklyAward();
    return;
  }
  t.done = day();
  award("t:" + t.id, t.high ? 50 : 30);
  syncWeeklyAward();
  if (t.repeat) t.next = nextRepeat(t);
}

/* ---------- events ---------- */
const acts = {
  task: b => { const t = data.tasks.find(x => x.id === b.dataset.id); if (t) toggleTask(t); },
  habit: b => {
    const h = data.habits.find(x => x.id === b.dataset.id), d = b.dataset.day;
    if (!h || d !== day()) return;
    if (h.log.includes(d)) { h.log = h.log.filter(x => x !== d); revoke(`h:${h.id}:${d}`); }
    else { h.log.push(d); award(`h:${h.id}:${d}`, 30); }
  },
  filter: b => { filter = b.dataset.v; },
  tab: b => { tab = b.dataset.v; },
  month: b => { const d = new Date(month + "-15T12:00"); d.setMonth(d.getMonth() + Number(b.dataset.v)); month = day(d).slice(0, 7); },
  mode: b => Object.assign(timer, { mins: Number(b.dataset.v), left: b.dataset.v * 60, end: 0 }),
  run: () => { timer.end = timer.end ? 0 : Date.now() + timer.left * 1000; },
  reset: () => Object.assign(timer, { left: timer.mins * 60, end: 0 }),
  pref: b => { data.prefs[b.dataset.k] = b.dataset.v; look(); },
  look: b => { Object.assign(data.prefs, LOOKS[b.dataset.v]); look(); },
  resetLook: () => { data.prefs = { ...DEFAULTS }; look(); },
  noPhoto: () => { data.photo = ""; },
  prayerLocate: () => loadPrayer(),
  prayerRefresh: () => loadPrayer(),
  prayerNotify: async () => { if (!prayerData.timings) return toast("Ambil jadwal sholat dulu."); if (!("Notification" in window)) return toast("Browser tidak mendukung notifikasi."); if (prayerData.reminders) { prayerData.reminders=false; savePrayer(); return; } const p=await Notification.requestPermission(); if(p==="granted"){prayerData.reminders=true;savePrayer();toast("Pengingat sholat diaktifkan.");render();} else {toast("Izin notifikasi belum diberikan.");render();} }
};
document.addEventListener("click", e => {
  const b = e.target.closest("[data-act]");
  if (!b) return;
  const a = b.dataset.act, box = b.getBoundingClientRect();
  tap = { x: box.left + box.width / 2, y: box.top };
  if (a === "install") return installApp();
  if (a === "editTask") return editTask(b.dataset.id);
  if (a === "note") return editNote(b.dataset.id);
  if (a === "delHabit") return removeHabit(b.dataset.id);
  if (a === "delMoney") return remove("money", b.dataset.id);
  if (a === "askNotify") return askNotify();
  if (a === "testNotify") { chime(); notify("Tes Harianku", "Notifikasi berjalan.", "test"); return toast("Notifikasi tes dikirim."); }
  if (a === "import") return $("#file").click();
  if (a === "photo") return $("#photo").click();
  if (a === "export") {
    const backup = { app: "Harianku", formatVersion: 2, exportedAt: new Date().toISOString(), data };
    return download(new Blob([JSON.stringify(backup, null, 2)], { type: "application/json" }), `Harianku-cadangan-${day()}.json`);
  }
  if (a === "exportStats") {
    const rows = [["Tanggal", "Tugas selesai", "Kebiasaan selesai", "Fokus (menit)"]];
    for (let i = 29; i >= 0; i--) { const d = shift(day(), -i), v = activityFor(d); rows.push([d, v.tasks, v.habits, v.focus]); }
    const csv = "\uFEFF" + rows.map(row => row.map(v => `"${String(v).replace(/"/g, '""')}"`).join(",")).join("\r\n");
    return download(new Blob([csv], { type: "text/csv;charset=utf-8" }), `Harianku-statistik-${day()}.csv`);
  }
  acts[a]?.(b); save(); render();
});
document.addEventListener("submit", e => {
  const f = e.target.closest("[data-form]");
  if (!f) return;
  e.preventDefault();
  const v = Object.fromEntries(new FormData(f)), kind = f.dataset.form;
  if (kind === "ask") { return toast("AI Harianku belum terhubung. Koneksi AI akan disiapkan pada tahap berikutnya."); }
  if (kind === "goal") {
    const goal = Math.round(Number(v.goal));
    if (!Number.isFinite(goal) || goal < 1 || goal > 100) return toast("Target harus antara 1 sampai 100 tugas.");
    data.weeklyGoal = goal;
    syncWeeklyAward();
    save(); render(); toast("Target mingguan diperbarui."); return;
  }
  const name = String(v.title || "").trim();
  if (kind === "money") {
    const amount = Number(v.amount.replace(/\D/g, ""));
    if (!amount) return toast("Isi jumlah uangnya dulu.");
    const date = v.date || day();
    data.money.push({ id: uid(), kind: v.kind === "in" ? "in" : "out", amount: Math.min(amount, 1e12), title: name, date });
    month = date.slice(0, 7);
  } else {
    if (!name) return;
    if (kind === "habit") data.habits.push({ id: uid(), title: name, log: [] });
    else {
      const task = { id: uid(), title: name, due: v.due || (v.repeat || v.time ? day() : ""), time: v.time, warned: "", high: !!v.high, repeat: v.repeat, done: "", next: "" };
      if (task.due && deadline(task) <= Date.now()) return toast("Waktu itu sudah lewat. Pilih waktu yang akan datang.");
      data.tasks.push(task);
      if (task.time && canNotify() && Notification.permission === "default") askNotify();
    }
  }
  f.reset(); save(); render(); watch();
  if (route() === "today" && v.due > day()) toast("Disimpan untuk " + nice(v.due) + ". Lihat di Tugas.");
});
function setColor(v, el) {
  if (!/^#[0-9a-f]{6}$/i.test(v)) return;
  data.prefs.accent = v.toLowerCase(); look(); save();
  $$("[data-color]").forEach(i => { if (i !== el) i.value = data.prefs.accent; });
  $$('[data-k="accent"]').forEach(b => b.setAttribute("aria-pressed", b.dataset.v === data.prefs.accent));
}
document.addEventListener("input", e => {
  const t = e.target;
  if (t.hasAttribute("data-money")) { const n = t.value.replace(/\D/g, "").slice(0, 13); t.value = n && Number(n).toLocaleString("id-ID"); }
  if (t.id === "search") { query = t.value; $("#noteList").innerHTML = noteList(); }
  if (t.id === "name") { data.name = t.value; save(); }
  if (t.dataset.range) { data.prefs[t.dataset.range] = Number(t.value); $("#o-" + t.dataset.range).textContent = t.value; look(); save(); }
  if (t.hasAttribute("data-color")) setColor(t.value, t);
});
document.addEventListener("change", async e => {
  const t = e.target, f = t.files?.[0];
  if (!f) return;
  if (t.id === "photo") {
    /* shrink to a small square so it fits in browser storage */
    try {
      const img = await createImageBitmap(f), s = Math.min(img.width, img.height), c = document.createElement("canvas");
      c.width = c.height = 256;
      c.getContext("2d").drawImage(img, (img.width - s) / 2, (img.height - s) / 2, s, s, 0, 0, 256, 256);
      data.photo = c.toDataURL("image/jpeg", .82); save(); render();
    } catch { toast("Foto itu tidak bisa dibaca."); }
  }
  if (t.id === "file") {
    try {
      const raw = JSON.parse(await f.text());
      const payload = raw?.app === "Harianku" && raw?.formatVersion ? raw.data : raw;
      if (!payload || !Array.isArray(payload.tasks) || !Array.isArray(payload.notes) || !Array.isArray(payload.habits)) throw 0;
      if (!confirm("Pulihkan cadangan ini? Data Harianku saat ini akan diganti. Simpan cadangan terbaru dulu jika masih dibutuhkan.")) { t.value = ""; return; }
      const before = data;
      data = clean(payload); save(); look(); render();
      toast("Cadangan dipulihkan.", () => { data = before; save(); look(); render(); });
    } catch { toast("File itu bukan cadangan Harianku."); }
  }
});

/* ---------- glass you can play with ---------- */
let grab = null;
const lensAt = { x: 0, y: 0 };
addEventListener("pointerdown", e => {
  tap = { x: e.clientX, y: e.clientY };
  const l = e.target.closest?.("#lens");
  if (l) { const [x, y] = (l.style.translate || "0 0").split(" ").map(parseFloat); grab = { l, x: e.clientX - (x || 0), y: e.clientY - (y || 0) }; l.setPointerCapture(e.pointerId); }
});
for (const type of ["pointerup", "pointercancel"]) addEventListener(type, () => { grab = null; const r = $("#rank"); if (r) r.style.cssText = ""; });
addEventListener("pointermove", e => {
  if (grab) {
    const box = $("#playground"), mx = (box.clientWidth - grab.l.offsetWidth) / 2, my = (box.clientHeight - grab.l.offsetHeight) / 2;
    lensAt.x = Math.max(-mx, Math.min(mx, e.clientX - grab.x)); lensAt.y = Math.max(-my, Math.min(my, e.clientY - grab.y));
    grab.l.style.translate = `${lensAt.x}px ${lensAt.y}px`;
  }
  const g = e.target.closest?.(".glass");
  if (g) { const r = g.getBoundingClientRect(); g.style.setProperty("--mx", e.clientX - r.left + "px"); g.style.setProperty("--my", e.clientY - r.top + "px"); }
  const card = e.target.closest?.("#rank");
  if (card) { const r = card.getBoundingClientRect(); card.style.setProperty("--ty", ((e.clientX - r.left) / r.width - .5) * 16 + "deg"); card.style.setProperty("--tx", (.5 - (e.clientY - r.top) / r.height) * 16 + "deg"); }
});

/* ---------- dock and router ---------- */
const DOCK = [["home", "Beranda", "home"], ["tasks", "Tugas", "tasks"], ["habits", "Kebiasaan", "habits"], ["notes", "Catatan", "notes"], ["profile", "Profil", "user"]];
const nav = $("#nav");
nav.innerHTML = `<i class="ind"></i>` + DOCK.map(([k, l, i]) => `<a href="#${k}" data-r="${k}" aria-label="${l}" draggable="false">${icon(i)}<span>${l}</span></a>`).join("");
const route = () => location.hash.slice(1) === "today" ? "tasks" : (pages[location.hash.slice(1)] ? location.hash.slice(1) : "home");
function placeDock() {
  const r = route(), i = DOCK.findIndex(d => d[0] === ({ today: "home", focus: "home", trophy: "profile", settings: "profile", stats: "profile", prayer: "home", ask: "home", planner: "home" }[r] || r)), ind = $(".ind", nav);
  ind.style.left = `calc(6px + ${i} * (100% - 12px) / 5)`;
  $$("a", nav).forEach((a, n) => n === i ? a.setAttribute("aria-current", "page") : a.removeAttribute("aria-current"));
}
/* slide a finger across the dock: the glass blob follows, release to open */
(() => {
  let start = null, dragging = false;
  const nearest = x => $$("a", nav).map(a => { const r = a.getBoundingClientRect(); return [Math.abs(x - r.left - r.width / 2), a]; }).sort((a, b) => a[0] - b[0])[0][1];
  nav.addEventListener("pointerdown", e => { start = e.clientX; dragging = false; });
  nav.addEventListener("pointermove", e => {
    if (start === null || (!dragging && Math.abs(e.clientX - start) < 10)) return;
    dragging = true; nav.setPointerCapture(e.pointerId); nav.classList.add("drag");
    const box = nav.getBoundingClientRect(), ind = $(".ind", nav), w = ind.offsetWidth;
    ind.style.left = Math.max(6, Math.min(box.width - w - 6, e.clientX - box.left - w / 2)) + "px";
  });
  const end = e => {
    if (start === null) return;
    nav.classList.remove("drag");
    if (dragging) { if (e.type === "pointerup") location.hash = nearest(e.clientX).getAttribute("href"); placeDock(); }
    start = null;
  };
  nav.addEventListener("pointerup", end);
  nav.addEventListener("pointercancel", end);
})();
function render() {
  const now = route(), y = scrollY, view = $("#view");
  document.documentElement.style.setProperty("--t", -(performance.now() % 14000) + "ms");
  $("#bar").innerHTML = `<b id="now"></b><a href="#home"><b>Harianku</b></a>${installDone ? "" : `<button type="button" class="install-btn" data-act="install" aria-label="Instal aplikasi">${icon("download")}<span>Instal</span></button>`}<a class="pill" href="#trophy" aria-label="Trophy">${icon("trophy")}${total()}</a>`;
  const typed = view.dataset.page === now ? $$("[data-form] [name]", view).map(el => [el.form.dataset.form, el.name, el.value, el === document.activeElement]) : [];
  view.innerHTML = pages[now]();
  for (const [form, name, value, focused] of typed) {
    const el = view.querySelector(`[data-form="${form}"] [name="${name}"]`);
    if (el) { el.value = value; if (focused) el.focus({ preventScroll: true }); }
  }
  if (view.dataset.page !== now) { view.dataset.page = now; view.classList.remove("open"); void view.offsetWidth; view.classList.add("open"); }
  placeDock(); beat(); scrollTo(0, y);
}
addEventListener("hashchange", () => { render(); scrollTo(0, 0); });
addEventListener("storage", e => { if (e.key === KEY) { try { data = clean(JSON.parse(e.newValue)); look(); render(); } catch { /* ignore */ } } });
document.addEventListener("visibilitychange", beat);
look(); save(); render();
addEventListener("beforeinstallprompt", e => {
  e.preventDefault();
  deferredInstallPrompt = e;
});
addEventListener("appinstalled", () => {
  installDone = true;
  deferredInstallPrompt = null;
  render();
});
setInterval(beat, 500);
if ("serviceWorker" in navigator) navigator.serviceWorker.register("/sw.js").catch(() => {});
})();
