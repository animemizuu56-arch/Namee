# Harianku — Peningkatan Produktivitas

Paket ini berangkat dari source ZIP Harianku yang diberikan, dengan identitas visual lama tetap dipertahankan.

## Yang ditambahkan

- **Statistik produktivitas:** ringkasan tugas mingguan, menit fokus, jumlah sesi fokus, dan grafik aktivitas tujuh hari.
- **Kalender aktivitas:** penanda hari aktif dan rekap tugas, kebiasaan, serta menit fokus per bulan.
- **Target mingguan:** target tugas selesai yang bisa diatur (1–100). Saat tercapai, pengguna mendapat bonus 50 trophy; bonus diselaraskan kembali bila tugas dibatalkan atau target dinaikkan.
- **Riwayat fokus:** sesi fokus 25 menit yang selesai disimpan dan ditampilkan pada halaman Statistik.
- **Ekspor statistik CSV:** ringkasan harian 30 hari terakhir.
- **Cadangan data lebih aman:** format ekspor JSON diberi versi dan tanggal ekspor; pemulihan meminta konfirmasi sebelum mengganti data. Format cadangan lama tetap diterima.
- **Cache PWA:** versi cache dinaikkan agar file baru tidak tertahan oleh cache lama.

## Identitas visual yang dipertahankan

Font Grotesk dan Jakarta, aksen ungu/pink, glassmorphism, bentuk membulat, efek blur/kilau, tema light/dark/system, dan pengaturan tampilan yang sudah ada tidak diganti.

## Pemeriksaan

- `node --check app.js` — lolos.
- Parsing CSS — lolos.
- Pemeriksaan JSON untuk `package.json`, `vercel.json`, dan `manifest.webmanifest` — lolos.
- Pengujian browser untuk halaman Statistik, penyimpanan target, seluruh 10 rute, dan ekspor cadangan — lolos pada sesi pengujian awal.

## Catatan data

Data Harianku tetap disimpan di penyimpanan browser perangkat. Paket ini tidak menambahkan sinkronisasi cloud atau akun lintas perangkat. Pengguna tetap perlu menyimpan file cadangan secara berkala.

## Deployment

Source di paket ini belum dipublikasikan ke production. Tinjau dan deploy sebagai Preview terlebih dahulu sebelum mempromosikannya ke production.
