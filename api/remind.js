import { send } from "@vercel/queue";
import { getCache } from "@vercel/functions";
import { slot, queueKey } from "./_key.js";

/* only real browser push services, so this cannot be used to call other servers */
const HOSTS = [/^fcm\\.googleapis\\.com$/, /\\.push\\.services\\.mozilla\\.com$/, /\\.notify\\.windows\\.com$/, /\\.push\\.apple\\.com$/];
const MAX_AHEAD = 6.9 * 86400, TTL = 7 * 86400;

function subscription(s) {
  try {
    const url = new URL(s.endpoint);
    if (url.protocol !== "https:" || url.port || s.endpoint.length > 800 || !HOSTS.some(h => h.test(url.hostname))) return null;
    const { p256dh, auth } = s.keys;
    if (![p256dh, auth].every(k => typeof k === "string" && /^[A-Za-z0-9_=+/-]{10,200}$/.test(k))) return null;
    return { endpoint: s.endpoint, keys: { p256dh, auth } };
  } catch { return null; }
}
const isId = v => typeof v === "string" && /^[a-z0-9.-]{1,40}$/.test(v);

export default async function handler(req, res) {
  res.setHeader("Cache-Control", "no-store");
  if (req.method === "GET") return res.status(200).json({ key: process.env.VAPID_PUBLIC || "" });
  if (req.method !== "POST") return res.status(405).end();
  if (req.headers.origin) {
    try {
      if (new URL(req.headers.origin).host !== req.headers.host) return res.status(403).end();
    } catch { return res.status(403).end(); }
  }
  const body = req.body || {}, sub = subscription(body.sub);
  if (!sub) return res.status(400).json({ error: "subscription" });
  const cache = getCache(), now = Date.now();
  const put = (msg, at) => {
    const delaySeconds = Math.max(0, Math.round((at - now) / 1000));
    const key = msg.key || slot(sub.endpoint, "test");
    const stamp = msg.stamp || String(Math.floor(now / 60000));
    return send("reminders", msg, {
      delaySeconds,
      retentionSeconds: Math.min(TTL, delaySeconds + 3600),
      idempotencyKey: queueKey(key, msg.kind, stamp)
    });
  };
  try {
    if (body.test) {
      await put({ sub, kind: "test" }, now + 60000);
      return res.status(200).json({ ok: true });
    }
    for (const id of (Array.isArray(body.cancel) ? body.cancel : []).slice(0, 60)) {
      if (isId(id)) await cache.set(slot(sub.endpoint, id), "off", { ttl: TTL });
    }
    for (const item of (Array.isArray(body.items) ? body.items : []).slice(0, 30)) {
      const end = Number(item?.end);
      if (!isId(item?.id) || !(end > now) || end - now > MAX_AHEAD * 1000) continue;
      const key = slot(sub.endpoint, item.id), stamp = String(end) + "|" + String(item.title).slice(0, 200);
      await cache.set(key, stamp, { ttl: TTL });
      const msg = { sub, key, stamp, end, title: String(item.title).slice(0, 200), tag: item.id.split(".")[0] };
      await put({ ...msg, kind: "soon" }, end - 5 * 60000);
      await put({ ...msg, kind: "late" }, end + 1000);
    }
    return res.status(200).json({ ok: true });
  } catch (error) {
    console.error("remind failed", error?.name, error?.message);
    return res.status(500).json({ error: "queue" });
  }
}
