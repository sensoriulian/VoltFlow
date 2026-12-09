# Ture & Alarme (v1.6 - Pontaj Exact 00:00–24:00: Ore Noapte + Festive & Weekend)

## Ce este nou în v1.6
- **Calcul strict pe zi calendaristică (`00:00 – 24:00`, Varianta B):**
  - Turele de zi (`Dim.` `06:00–14:00`, `Amiaza` `14:00–22:00`) intră cu toate cele **8 ore** în ziua respectivă.
  - Turele de noapte (`22:00–06:00`) se împart exact la miezul nopții: **2 ore (`22:00–24:00`)** în ziua începerii și **6 ore (`00:00–06:00`)** în ziua următoare.
- **Sumar lunar clar sub calendar:**
  - **Ore de noapte:** `56h (7 ture)` (excluzând zilele marcate cu `CO` sau `Liber1`).
  - **Festive & Weekend (`00:00–24:00`):** `52h (8 zile)` pe Decembrie 2026 (sâmbăta, duminica și sărbătorile legale, fără dublă contorizare când o sărbătoare pică în weekend).
  - **Normă & Concedii:** `128h (16 ture) • CO: 2 zile • Liber1: 2 zile`.

## Compilare APK în Linux Mint cu Claude Code
1. Dezarhivează arhiva și rulează `gradle assembleDebug` în terminal.
2. Instalează `app/build/outputs/apk/debug/app-debug.apk` pe telefon.
