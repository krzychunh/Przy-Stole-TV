# Oprawa graficzna Przy Stole

Ilustracje wyboru gry, scenografia stołu oraz cztery portrety graczy powstały we wbudowanym ImageGen na potrzeby „Przy Stole”. Każda z czterech gier ma własny plakat o wymiarach 690 × 690 px. Portrety tworzą pasek czterech kwadratów po 192 × 192 px. Gracze, karty, podium i animacje są nakładane na scenografię przez lokalny interfejs gry.

| Zasób w projekcie | Zastosowanie |
|---|---|
| `app/src/main/assets/web/remik.webp` | Menu Remika na TV i ekran dołączania na telefonie |
| `app/src/main/assets/web/tysiac.webp` | Menu Tysiąca na TV i ekran dołączania na telefonie |
| `app/src/main/assets/web/makao.webp` | Menu Makao na TV i ekran dołączania na telefonie |
| `app/src/main/assets/web/kanasta.webp` | Menu Kanasty na TV i ekran dołączania na telefonie |
| `app/src/main/assets/web/gracze.webp` | Portrety miejsc od 1 do 4 oraz postacie prowadzącego, w kolejności Pik, Kier, Karo i Trefl |
| `app/src/main/assets/web/studio.webp` | Scenografia wspólnego stołu na TV |
| `app/src/main/res/drawable-nodpi/banner.png` | Baner Android TV z ilustracją kart i tytułem gry |
| `app/src/main/res/drawable-nodpi/icon.png` | Ikona aplikacji z postacią z pierwszego miejsca |

## Opisy przekazane do ImageGen

### Plakaty Remika i Tysiąca

Use case: stylized-concept. A wide 2:1 production diptych, two perfectly equal square edge-to-edge key-art posters for original family card-game television studio, no frame, no dividing gutter. LEFT square: a sweeping sculptural fan of three thick ivory playing cards with individual large dark navy spade, coral heart and teal club pips, no tiny ranks or lettering, floating over a glossy turquoise circular stage with cobalt curved arches, punchy mint beams, a few suspended confetti diamonds. RIGHT square: a jaunty chunky three-point golden crown with a warm red heart gem hovering atop a small ivory playing-card fan on a coral and ruby circular stage; magenta-violet arches and warm marquee lighting. Each square has an iconic tactile dimensional central subject, silhouettes readable even as small crops, centered horizontally and vertically. Close product-shot framing, premium playful retro-futuristic game show art, matte molded resin, realistic soft cast shadow, saturated color blocking, clean dramatic light. No type, no numbers, no lettering, no logos or borrowed characters. Intended to split precisely at the middle for two menu buttons.

### Plakaty Makao i Kanasty

Stylized-concept game menu key art, a 2:1 wide diptych split exactly in the center into two independent equal square posters without any border. Both use a polished, tactile original family television card-game set, matte molded resin, earthen warm ivory playing cards, key art readable when cropped for wide buttons. Left square for Makao: one oversized lively ivory playing card with a big ruby-red heart at the forefront, a raised golden exclamation mark like a sculpted studio buzzer next to it, tangerine and ruby arcs and spotlights, warm yellow podium, energetic angled arrangement. Right square for Canasta: a beautiful fanned rosette of many ivory playing cards bearing simple dark emerald club pips, with a large emerald seven-point rosette medallion and subtle gold accents on a jade, teal and dark emerald performance stage. Keep the primary objects near the vertical center of each square; high contrast and matching studio illumination; no words, no letters, no numbers, no logos or watermark. Leave lower edge uncluttered for UI titles.

### Scenografia stołu

Use case: stylized-concept. A very wide 2.8:1 game environment background plate for a lively original family card-game television studio. Symmetrical, almost top-down view onto the empty playing floor. A broad matte deep indigo oval performance surface fills the frame, its center 75% simple dark blue violet with subtle fine felt, entirely free for live game pieces. Close around its outermost edges, build a custom sculptural Art Deco stage rim with layered navy lacquer, cyan glass rails and a few small grouped warm round bulbs, magenta and coral accents along the right, soft aqua and cobalt at the left. A gentle fan of light falls across the floor from the extreme top corners. Raised bevels, crisp warm metallic glints, dimensional soft shadows like a well-crafted physical tabletop TV set. Playful and tactile, similar to a premium family tabletop game. Croppable detailed perimeter, no central icon, no people, no furniture, no seating, no cards, no scoreboard, no writing or watermark. Balanced illumination so face-up ivory cards and player labels can be visibly placed on top later.

### Postacie

Use case: stylized-concept. Production sprite strip for a playful original card game TV show. Exactly four distinct square portrait tiles in ONE HORIZONTAL ROW in this order, equal widths and a perfectly aligned continuous 4-column layout, no outlines between tiles. Each head centered at 12.5%, 37.5%, 62.5%, 87.5% of the image width. Four new little contestant mascots, distinct tactile sculpted resin faces made from suits, eyes and expressive mouths: 1) a mint teal spade-shaped face with cheerful upward quiff and arched dark navy brows on dark teal; 2) a soft coral heart-shaped face with friendly winking eye and big smile on dark garnet; 3) an amber golden diamond-shaped face with blue angular round glasses and an amused grin on deep ochre; 4) a lavender club-shaped head with three rounded lobes, expressive eyes and an open smile on midnight plum. Close cropped head-and-shoulders of ALL four, identical portrait sizes, centered with generous breathing margin, bright soft studio spotlights, warm white eye glints, friendly silly expressions, character heads occupy the middle 65% of each tile. Uniform studio backdrop per tile with subtle glows, face-on eye-level, clean legible characters for small player avatars. Wide horizontal canvas. No text, numbers, watermarks, props across tiles or borrowed characters.

## Prowadzący 3D

Plik `app/src/main/assets/web/prowadzacy.glb` zawiera cztery sceny glTF 2.0 z oryginalnymi postaciami Pik, Kier, Karo i Trefl. Model z ruchomymi oczami, ustami, głową i ramionami powstaje w `grafika/prowadzacy.py` (Python 3 i NumPy). Na urządzeniach bez WebGL animowane pozy tego samego modelu pochodzą z dołączonego atlasu `prowadzacy.webp`.
