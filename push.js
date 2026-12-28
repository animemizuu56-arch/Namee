/* keeps the server's reminder list in step with the tasks on this device */
(() => {
"use strict";
if (!("serviceWorker" in navigator && "PushManager" in window && "Notification" in window)) return;
const STORE = "harianku.push", HORIZON = 6.8 * 86400000;
let busy = false, state = "off", retryAt = 0;
const read = k => { try { return JSON.parse(localStorage.getItem(k)) || {}; } catch { return {}; } };
const bytes = s => Uint8Array.from(atob(s.replace(/-/g, "+").replace(/_/g, "/")), c => c.charCodeAt(0));
const post = body => fetch("/api/remind", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body), keepalive: true })
  .then(r => { if (!r.ok) throw new Error(r.status); });

async function subscribe() {
  const reg = await navigator.serviceWorker.ready;
  const old = await reg.pushManager.getSubscription();
  if (old) return old.toJSON();
  const { key } = await (await fetch("/api/remind")).json();
  if (!key) throw new Error("no key");
  return (await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: bytes(key) })).toJSON();
}

/* every deadline in the next days, including coming rounds of repeating tasks */
function wanted() {
  const out = {}, now = Date.now();
  for (const t of read("harianku.v1").tasks || []) {
    if (t.done || !t.due) continue;
    const step = t.repeat === "daily" ? 1 : t.repeat === "weekly" ? 7 : 0;
    for (let i = 0; i < (step ? 7 : 1); i++) {
      const d = new Date(`${t.due}T${t.time || "23:59"}:${t.time ? "00" : "59"}`);
      d.setDate(d.getDate() + i * step);
      const end = d.getTime();
      if (end > now && end - now < HORIZON) out[`${t.id}.${i}`] = { end, title: t.title };
    }
  }
  return out;
}

async function sync() {
  if (busy || Notification.permission !== "granted" || Date.now() < retryAt) return;
  busy = true;
  try {
    const sub = await subscribe(), saved = read(STORE), sent = saved.endpoint === sub.endpoint ? saved.sent || {} : {};
    const want = wanted(), now = Date.now();
    const items = Object.entries(want).filter(([id, w]) => sent[id]?.end !== w.end || sent[id]?.title !== w.title).slice(0, 30).map(([id, w]) => ({ id, ...w }));
    const cancel = Object.keys(sent).filter(id => !want[id] && sent[id].end > now).slice(0, 60);
    if (items.length || cancel.length) {
      await post({ sub, items, cancel });
      cancel.forEach(id => delete sent[id]);
      items.forEach(({ id, end, title }) => { sent[id] = { end, title }; });
    }
    for (const id in sent) if (sent[id].end <= now) delete sent[id];
    localStorage.setItem(STORE, JSON.stringify({ endpoint: sub.endpoint, sent }));
    state = "on";
  } catch {
    state = "error"; retryAt = Date.now() + 30000;
  } finally {
    busy = false; paint();
  }
}

/* the notification card in settings */
const TEXT = {
  off: "Pengingat 5 menit sebelum tugas berakhir. Aktifkan agar dikirim walau web ditutup. Judul dan jam tugas akan disimpan sementara di server.",
  on: "Aktif. Pengingat dikirim walau web ditutup. Judul dan jam tugas dikirim ke server untuk ini.",
  error: "Server pengingat belum tersambung. Cek internet, nanti dicoba lagi otomatis."
};
function paint() {
  const button = document.querySelector('[data-act="askNotify"],[data-act="testNotify"]');
  if (!button) return;
  const card = button.closest(".card"), text = card.querySelector("p");
  if (text.textContent !== TEXT[state]) text.textContent = TEXT[state];
  if (state === "on" && !card.querySelector("#pushTest")) {
    const b = document.createElement("button");
    b.id = "pushTest"; b.className = "btn main"; b.style.cssText = "width:100%;margin-top:8px";
    b.textContent = "Tes dari server, tiba 1 menit";
    b.onclick = async () => {
      b.disabled = true;
      try { await post({ sub: await subscribe(), test: true }); b.textContent = "Terkirim. Tutup web, tunggu 1 menit."; }
      catch { b.textContent = "Gagal. Coba lagi."; b.disabled = false; }
    };
    card.append(b);
  }
}
new MutationObserver(paint).observe(document.getElementById("view"), { childList: true });
setInterval(sync, 2000);
document.addEventListener("visibilitychange", sync);
sync();
})();
