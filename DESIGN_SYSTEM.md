# Suro Design System

**Brand:** Suro  
**Package / Slug:** `suro-music`  
**Android Application ID:** `app.suro.music`  
**Theme:** True OLED Black + Suro Emerald

## 1. Color Tokens

| Token | Hex / Value | Usage |
| :--- | :--- | :--- |
| `--suro-bg-oled` | `#000000` | Pure OLED base background |
| `--suro-bg-splash` | `#020303` | Splash & cold-boot canvas |
| `--suro-surface-card` | `#0B0B0E` / `#0E0E11` | Cards & 3-tab bottom navigation dock |
| `--suro-surface-sheet` | `#141419` / `#16161B` | Bottom sheets, modals & elevated panels |
| `--suro-border-hairline` | `rgba(255, 255, 255, 0.08)` | Hairline dividers & card strokes |
| `--suro-text-primary` | `#EFFBF3` | Primary foreground text |
| `--suro-text-secondary` | `#7D9887` | Secondary captions & metadata |
| `--suro-accent-emerald` | `#22E26A` / `#10B981` | Signature Suro Emerald accent |
| `--suro-accent-glow` | `#3BFF88` | High-luminance highlight & active indicator |

## 2. Logo Geometry (Sculpted Emerald "S")

Centered in `[-100, +100]` with a 6-segment G1-continuous cubic Bezier spine:

1. `(61, -59) -> (51, -43), (37, -45), (19, -55)`
2. `(19, -55) -> (-7, -70), (-47, -69), (-53, -37)`
3. `(-53, -37) -> (-57, -15), (-25, -8), (3, 2)`
4. `(3, 2) -> (31, 12), (63, 20), (55, 47)`
5. `(55, 47) -> (48, 70.5), (11, 73), (-15, 53)`
6. `(-15, 53) -> (-31, 41), (-47, 41), (-61, 59)`

- **Ribbon Thickness:** `31.6 * scale` with circular round cap at top-right `(61, -59)` and crisp finish at bottom-left `(-61, 59)`.
- **Gradient Stops:** `#3BFF88` (0%) -> `#26E86E` (28%) -> `#1CD15D` (66%) -> `#13B34C` (100%).
- **Container:** Superellipse (`n = 4.6`) obsidian squircle with inner emerald radial core (`rgba(34,214,100,0.30)` -> `rgba(14,78,38,0.44)` -> `#070D09` -> `#040605`).
- **Wordmark:** `S U R O` paired with a 5-bar equalizer (`#44FF8D` center bar, `#24D668` outer bars).

## 3. Typography

- **Headings & Wordmark:** `Plus Jakarta Sans`, `Outfit`, or `SF Pro Display`
- **Body, Timers & Counters:** `Inter` with `font-variant-numeric: tabular-nums`

## 4. Layout & Anti-Overlap Rules

- **Navigation Dock:** Strict 3-tab bottom dock (`Home`, `Search`, `Library`) with safe-area bottom inset (`pb-safe`).
- **Floating Mini-Player:** Positioned cleanly above the bottom dock with a `2px` emerald progress line.
- **Artwork:** Strict `1:1` square aspect ratio with `rounded-xl` / `rounded-2xl` corners.
- **Motion:** GPU-composited properties only (`transform` and `opacity`); avoid animated `filter: blur()`.
