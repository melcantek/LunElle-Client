# LunElle Customizer

Mod client-side Fabric: 30 desain alat, 37 kosmetik 3D beranimasi, preview karakter, preset, dan pengaturan.

## Status (baca dulu)
| Bagian | Status |
| --- | --- |
| Inti (aset, simpan/preset, animasi, follow, layout menu) | Diuji dengan `CoreTest` (tanpa Minecraft) |
| Lapisan 1.21.11 dan 26.3 | Lolos kompilasi terhadap stub saja |
| Build Gradle asli | **Belum dijalankan** |
| Tes di dalam game | **Belum dilakukan** |

## Build lewat GitHub
Unggah isi folder ini (termasuk `.github`) ke repository, buka tab Actions, unduh artifact
`lunelle-mc1.21.11` atau `lunelle-mc26.3`. Pakai jar tanpa akhiran `-sources`.

Build lokal: `cd versions/1.21.11 && gradle build` (JDK 21, Gradle 9.2.1) atau
`cd versions/26.3 && gradle build` (JDK 25, Gradle 9.9.2).

## Pasang
Fabric Loader + Fabric API sesuai versi, taruh jar di `mods`. Buka menu dengan tombol **K** atau `/lunelle`.

## Pemakaian
- Tab Tools: pilih kategori lalu desain. Vanilla / Reset All mengembalikan tampilan asli.
- Tab Head/Back/Body/Special: klik untuk pakai, klik lagi untuk lepas. Satu per slot.
- Area karakter: seret untuk memutar 360 derajat, scroll untuk zoom.
- Preset (maks 8): simpan, rename, hapus, terapkan.
- Config: `config/lunelle.json`, posisi familiar: `config/lunelle_familiars/*.json` (dibaca saat game dimulai).

## Batasan
- Sinematik terjadi di preview dalam menu; kamera dunia tidak digerakkan.
- Model slim/classic mengikuti skin akunmu; tidak ada tombol untuk menggantinya.
- Hanya kamu yang melihat kosmetik dan desain alat.
- Kosmetik tidak tampil di tangan first-person; familiar bisa diaktifkan untuk first-person.
- Animasi alat berupa 16 frame model. Sebagian kosmetik lama hanya bergerak ringan atau diam.
- Tidak ada normal map; efek logam/kristal dilukis di tekstur.
- Belum dites dengan shader, mod armor/kosmetik lain, atau resource pack CIT.
- Target mixin memakai `require = 0`: kalau tidak cocok, desain alat tidak muncul tetapi game tidak crash.

## Struktur
    common/              kode Java bersama (tanpa Minecraft), semua aset, unit test
    versions/1.21.11/    lapisan platform + Gradle
    versions/26.3/       lapisan platform + Gradle
    scripts/             generator aset (tools_gen.py, new_cosmetics.py; butuh numpy + Pillow)
    scripts/provenance/  konverter kosmetik lama; catatan asal aset, tidak bisa dijalankan sendiri

Penambahan kosmetik: taruh `cosmetics/<id>.json`, `animations/<id>.json`, `textures/cosmetic/<id>.png`,
lalu daftarkan di `catalog.json`.
