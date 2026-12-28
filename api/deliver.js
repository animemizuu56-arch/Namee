import { QueueClient } from "@vercel/queue";
import { getCache } from "@vercel/functions";
import webpush from "web-push";

/* runs when a delayed reminder becomes due */
async function deliver(m) {
  let note = { title: "Tes Harianku", body: "Notifikasi dari server berhasil, walau web ditutup.", tag: "test" };
  if (m.kind !== "test") {
    const current = await getCache().get(m.key);
    if (current && current !== m.stamp) return; /* finished, deleted or rescheduled */
    const mins = Math.max(1, Math.ceil((m.end - Date.now()) / 60000));
    if (m.kind === "soon" && m.end <= Date.now()) return;
    note = m.kind === "soon"
      ? { title: `${mins} menit lagi`, body: m.title, tag: m.tag }
      : { title: "Waktu tugas habis", body: `${m.title}. Trophy berkurang 10.`, tag: "late-" + m.tag };
  }
  webpush.setVapidDetails("https://harianku-eta.vercel.app", process.env.VAPID_PUBLIC, process.env.VAPID_PRIVATE);
  try {
    await webpush.sendNotification(m.sub, JSON.stringify(note), { TTL: 3600, urgency: "high" });
    console.log("push sent", m.kind);
  } catch (error) {
    console.error("push failed", m.kind, error?.statusCode);
    if (error?.statusCode >= 400 && error?.statusCode < 500) return; /* gone or rejected: retrying will not help */
    throw error;
  }
}

export default new QueueClient().handleNodeCallback(deliver);
