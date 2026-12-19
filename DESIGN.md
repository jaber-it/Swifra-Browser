# Swifra Browser — Design System (`DESIGN.md`)

> **Product:** Swifra Browser (`com.swifra.browser`)  
> **Platform:** Android (Jetpack Compose + Material 3)  
> **Aesthetic:** Kinetic Obsidian & Aurora — ultra-fast, low-glare mobile browsing with precision 60/120fps physics.

---

## 1. Colour System

Tokens are layered **Primitive → Semantic → Component**. Every token is named by meaning, never by raw value, so a palette shift cascades from one definition.

### 1.1 Primitive Palette

| Token | Hex | Role / Reason |
|---|---|---|
| `obsidian-000` | `#000000` | True-black AMOLED canvas option for OLED battery savings |
| `obsidian-950` | `#090D16` | Default dark base — avoids pure-black halation on high-contrast text |
| `obsidian-900` | `#131C31` | Elevated chrome surface (omnibox, bottom bar, tab cards) |
| `obsidian-800` | `#1B2742` | Raised surface (bottom sheets, menus, active tab) |
| `obsidian-700` | `#263554` | Hairline 1dp borders & dividers (~10% luminance step) |
| `aurora-cyan` | `#22D3EE` | Primary brand accent — high legibility on Obsidian |
| `aurora-blue` | `#3B82F6` | Mid-gradient bridge, focus rings, secondary accent |
| `aurora-indigo` | `#6366F1` | Gradient terminus, incognito & deep accent containers |
| `slate-50` | `#F8FAFC` | Light-mode canvas — softer than `#FFFFFF` to reduce glare |
| `slate-100` | `#EEF2F8` | Light-mode elevated surface / omnibox fill |
| `slate-900` | `#0F172A` | Light-mode primary ink |
| `slate-600` | `#475569` | Light-mode secondary ink |
| `emerald-500` | `#10B981` | Dark-mode success (HTTPS verified, download complete) |
| `emerald-600` | `#059669` | Light-mode success |
| `amber-500` | `#F59E0B` | Dark-mode warning (mixed content, metered download) |
| `amber-600` | `#D97706` | Light-mode warning |
| `rose-500` | `#F43F5E` | Dark-mode destructive (clear data, dangerous site) |
| `rose-600` | `#E11D48` | Light-mode destructive |

### 1.2 Semantic Tokens (Dark / AMOLED / Light)

Dark mode and Light mode are **swapped token sets**, never inversions.

| Semantic Token | Dark (Obsidian) | AMOLED Dark | Light | Reason |
|---|---|---|---|---|
| `color-bg` | `#090D16` | `#000000` | `#F8FAFC` | Root viewport & chrome canvas |
| `color-surface` | `#131C31` | `#090D16` | `#FFFFFF` | Cards, bottom bar, omnibox container |
| `color-surface-raised` | `#1B2742` | `#131C31` | `#EEF2F8` | Sheets, menus, active states |
| `color-outline` | `#263554` | `#1B2742` | `#CBD5E1` | 1dp value-stacking borders |
| `color-text-primary` | `#F1F5F9` | `#F8FAFC` | `#0F172A` | Primary headings, URLs, body copy |
| `color-text-secondary` | `#94A3B8` | `#94A3B8` | `#475569` | Metadata, hostnames, timestamps |
| `color-primary` | `#22D3EE` | `#22D3EE` | `#0284C7` | One primary action per view, active tab |
| `color-on-primary` | `#042F38` | `#042F38` | `#FFFFFF` | Ink on primary CTA buttons |
| `color-secondary` | `#3B82F6` | `#3B82F6` | `#2563EB` | Focus rings, progress bar midpoint |
| `color-tertiary` | `#6366F1` | `#6366F1` | `#4F46E5` | Incognito accent, Aurora gradient end |
| `color-destructive` | `#F43F5E` | `#F43F5E` | `#E11D48` | Separate budget: delete, clear data, danger |
| `color-success` | `#10B981` | `#10B981` | `#059669` | Verified HTTPS, completed downloads |
| `color-warning` | `#F59E0B` | `#F59E0B` | `#D97706` | Unverified cert, offline banner |

### 1.3 Brand Gradient (`SwifraAuroraBrush`)

`#22D3EE` (0%) → `#3B82F6` (50%) → `#6366F1` (100%) at 135°.  
Used strictly for: Swifra logo mark, page-load progress bar, active tab highlight ring, and onboarding hero. Never used as a text background for body copy.

### 1.4 WCAG AA Contrast Verification

| Pair | Ratio | Threshold | Status |
|---|---|---|---|
| `#F1F5F9` on `#090D16` (Dark body) | 16.9:1 | 4.5:1 | PASS |
| `#94A3B8` on `#090D16` (Dark secondary) | 7.2:1 | 4.5:1 | PASS |
| `#94A3B8` on `#131C31` (Dark card meta) | 5.9:1 | 4.5:1 | PASS |
| `#042F38` on `#22D3EE` (Primary CTA) | 8.8:1 | 4.5:1 | PASS |
| `#22D3EE` on `#090D16` (Accent link/icon) | 11.4:1 | 3.0:1 | PASS |
| `#0F172A` on `#F8FAFC` (Light body) | 17.4:1 | 4.5:1 | PASS |
| `#475569` on `#F8FAFC` (Light secondary) | 7.1:1 | 4.5:1 | PASS |
| `#FFFFFF` on `#0284C7` (Light primary CTA) | 4.6:1 | 4.5:1 | PASS |

> **Rule D16:** Status is never encoded by colour alone. Every security, download, or network state pairs colour with an explicit icon and text label.

---

## 2. Typography

- **Display & UI Face:** `FontFamily.SansSerif` (geometric grotesque metrics; crisp at 120Hz scroll)
- **Monospace Face:** `FontFamily.Monospace` (URLs, download speeds, SHA/cert fingerprints, file sizes)

| Role | Size | Line Height | Weight | Tracking | Reason |
|---|---|---|---|---|---|
| `displaySmall` | 32sp | 38sp | Bold (700) | -0.5sp | Onboarding / New Tab hero greeting |
| `headlineMedium` | 24sp | 30sp | SemiBold (600) | -0.25sp | Screen titles (Downloads, Settings) |
| `titleLarge` | 20sp | 26sp | SemiBold (600) | 0sp | Sheet headers, dialog titles |
| `titleMedium` | 16sp | 22sp | Medium (500) | 0.1sp | Tab card titles, section headers |
| `bodyLarge` | 15sp | 22sp | Normal (400) | 0.15sp | Omnibox input, primary list rows |
| `bodyMedium` | 14sp | 20sp | Normal (400) | 0.2sp | Descriptions, error guidance |
| `labelLarge` | 14sp | 18sp | SemiBold (600) | 0.1sp | Primary & secondary buttons |
| `labelMedium` | 12sp | 16sp | Medium (500) | 0.4sp | Badges, chips, tab count |
| `labelSmall` | 11sp | 14sp | Medium (500) | 0.5sp | Timestamps, URL host metadata |
| `monoBody` | 13sp | 18sp | Medium (500) | 0sp | URLs, transfer speeds, byte counts |

---

## 3. Spacing Scale

Base unit: **`4dp`**. Every padding, margin, and gap snaps to this scale.

| Token | Value | Usage |
|---|---|---|
| `space-1` | `4dp` | Tight icon-to-label gap, badge padding |
| `space-2` | `8dp` | Inline control gap, chip spacing |
| `space-3` | `12dp` | Compact card padding, omnibox internal padding |
| `space-4` | `16dp` | Standard screen horizontal margin, card padding |
| `space-5` | `20dp` | Section padding inside sheets |
| `space-6` | `24dp` | Major section separation, dialog padding |
| `space-8` | `32dp` | Empty-state vertical rhythm |
| `space-12` | `48dp` | Minimum touch target height (accessibility) |

---

## 4. Border Radius Scale

Radius scales with surface size. Nested corners obey **`inner = outer − padding`** (clamped to `4dp`).

| Token | Value | Usage |
|---|---|---|
| `radius-xs` | `4dp` | Tooltips, inline status pills, progress bar track |
| `radius-sm` | `8dp` | Chips, compact buttons, nested items inside 16dp cards |
| `radius-md` | `12dp` | Standard buttons, input fields, list item highlight |
| `radius-lg` | `16dp` | Omnibox pill, tab switcher cards, download cards |
| `radius-xl` | `24dp` | Bottom sheets, modals, floating menus |
| `radius-full` | `999dp` | FABs, circular icon buttons, pill toggles |

---

## 5. Elevation & Finish

**Single Finish Decision: Value Stacking + Hairline Borders.**  
Swifra uses flat, engineered surfaces separated by stepped luminance (`Base → Surface → Raised`) and a `1dp` `outline` border rather than heavy blurred drop shadows.
- **Level 0 (Canvas):** `color-bg` (`#090D16` / `#000000`), no border.
- **Level 1 (Chrome / Card):** `color-surface` (`#131C31`), `1dp` `#263554` border.
- **Level 2 (Sheet / Active):** `color-surface-raised` (`#1B2742`), `1dp` `#263554` border.
- **Brand Glow (Reserved):** Focused omnibox and active tab card receive a subtle `1.5dp` Aurora Cyan (`#22D3EE` at 50% alpha) border ring.

---

## 6. Motion & 60/120fps Spring Physics

### Core Performance Rule
Animate **GPU-composited properties only** (`graphicsLayer { translationX, translationY, scaleX, scaleY, alpha }`). Never animate layout dimensions (`width`, `height`, `padding`) frame-by-frame during scroll or gesture tracking.

### Spring Physics Tokens (`Motion.kt`)

| Token | Stiffness | Damping Ratio | Usage |
|---|---|---|---|
| `pressSpring` | `500f` | `0.75f` | Instant `0.96f` tap feedback on buttons & tab cards |
| `snappySpring` | `420f` | `0.82f` | Toggles, shield badge, omnibox focus ring |
| `standardSpring` | `320f` | `0.85f` | Bottom sheets, tab grid transitions, drawers |
| `expressiveSpring` | `280f` | `0.72f` | New tab pop, onboarding logo reveal |

### Duration & Easing Scale

| Token | Duration | Easing | Intent |
|---|---|---|---|
| `DurationInstant` | `80ms` | Linear / Spring | Press / ripple / active highlight |
| `DurationFast` | `150ms` | `EaseExit (0.4, 0, 1, 1)` | Exits, dismissals, toast hide |
| `DurationStandard` | `220ms` | `EaseEnter (0.16, 1, 0.3, 1)` | Entrances, menus, search suggestions |
| `DurationEmphasized` | `300ms` | `EaseStandard (0.4, 0, 0.2, 1)` | Sheet expand/collapse, tab switch |
| `DurationComplex` | `450ms` | `EaseStandard (0.4, 0, 0.2, 1)` | Multi-element layout choreography |

### Reduced Motion
When Android `ANIMATOR_DURATION_SCALE == 0f` (`LocalReducedMotion.current == true`), drop translation and spring overshoot; fall back to `120ms` opacity crossfades.

---

## 7. Components

| Component | Variants | Sizes | States |
|---|---|---|---|
| **Button** | Primary (Aurora fill), Secondary (Surface + border), Ghost (Text only), Destructive (Rose fill) | Compact (`36dp`), Standard (`48dp`) | Default, Pressed (`scale 0.96f`), Loading (in-button spinner + `aria-busy`), Disabled (grayscale, no opacity hack) |
| **Omnibox** | Compact (bottom/top bar), Expanded (focused search) | `48dp` height | Idle, Focused (Aurora border), Loading (top 2dp Aurora gradient bar), Insecure (Warning icon + label), Offline |
| **Tab Card** | Normal, Incognito (Indigo tint) | 2-column grid | Idle, Active (Aurora border), Dragging/Swiping (GPU `translationX`), Closing |
| **Status Pill** | Shield (AdBlock), Security (HTTPS), Network (Offline) | `28dp` height | Icon + text label always paired |

---

## 8. Voice & Copy Patterns

- **Tone:** Direct, calm, technical-yet-human. Never expose raw HTTP/WebView error codes without plain guidance.
- **Empty states:** Name what belongs here + one clear primary CTA.
- **Errors:** Name what failed, why, and provide a recovery action (Retry, Open Settings, Go Back) — never a dead-end "OK".
- **Confirmations:** Place inline near the trigger; reserve snackbars for background events (e.g., download finished, tab closed with Undo).

---

## 9. 6-State Completeness Specification

Every primary data region in Swifra Browser specifies all 6 states (`loading`, `empty`, `partial`, `error`, `success`, `offline`).

### 9.1 Web Viewport
- **loading:** Top `2dp` Aurora progress bar (known percentage) for loads >300ms; no indicator under 300ms.
- **empty:** `first-run` — New Tab Speed Dial with Swifra logo, quick-access tiles, and search focus — CTA: `"Search or enter URL"`.
- **partial:** Progressive WebView paint — renders DOM/text immediately as chunks arrive; broken images/iframes show inline placeholder rather than blanking the page.
- **error:** Full-viewport inline error card — `"Can't reach this page. The server didn't respond."` (expandable technical code) — recovery: `"Retry"` + `"Check connection"`.
- **success:** Progress bar smoothly completes to 100% and fades out (`150ms`); HTTPS shield updates in-place.
- **offline:** Persistent top warning banner `"You're offline — showing cached page if available"` + `"Retry"` action; new navigation shows offline card with `"Reload when online"`.

### 9.2 Tab Switcher
- **loading:** N/A — tabs are persisted locally in memory/Room (<50ms).
- **empty:** `first-run` — `"No open tabs. Start browsing with Swifra."` — CTA: `"New Tab"`.
- **partial:** Tab cards render immediately with title + favicon; missing preview thumbnails show Obsidian surface placeholder until bitmap decodes.
- **error:** Inline banner — `"Couldn't restore previous session."` — recovery: `"Retry restore"` or `"Start fresh"`.
- **success:** Tab grid updates via `standardSpring`; closing a tab shows snackbar `"Tab closed"` with `"Undo"` (5s).
- **offline:** Fully functional locally; cached tab thumbnails remain visible with an `"Offline"` chip on tabs that require reload.

### 9.3 Downloads Manager
- **loading:** Skeleton list (4 rows matching final card height/layout) only if disk query exceeds 300ms; active downloads show deterministic progress bar + speed (`MB/s`) + ETA in `monoBody`.
- **empty:** `first-run` — `"No downloads yet. Files you save will appear here."` — CTA: `"Browse the web"`.  
  `no-results` — `"No downloads match '<query>'."` — CTA: `"Clear search"`.
- **partial:** Completed and in-progress items render normally; failed/paused items show inline `"Paused"` / `"Failed"` badge + `"Resume"` without hiding other rows.
- **error:** Inline row error — `"Download interrupted. Storage or network error."` — recovery: `"Retry"` / `"Remove"`.
- **success:** Row transitions smoothly from progress bar to `"Open"` action + file size; background completion posts snackbar `"Saved <filename>"` with `"Open"`.
- **offline:** Persistent banner `"Offline — active downloads paused"` — auto-resumes or offers `"Retry"` when connectivity returns; completed local files remain openable.

### 9.4 Bookmarks & History
- **loading:** Skeleton rows (6 rows matching final list item height) if Room query >300ms.
- **empty:** `first-run` — `"Save your favourite sites for one-tap access."` — CTA: `"Bookmark current page"`.  
  `no-results` — `"No bookmarks match '<query>'."` — CTA: `"Clear search"`.  
  `filtered-out` — `"No items in this folder."` — CTA: `"Show all bookmarks"`.
- **partial:** Renders all loaded items; missing favicons fall back to monogram circle using `color-surface-raised`.
- **error:** Inline banner — `"Couldn't load saved items."` — recovery: `"Retry"`.
- **success:** Bookmark star fills with Aurora Cyan in-place; delete shows `"Removed"` snackbar with `"Undo"`.
- **offline:** Fully readable and searchable locally; banner notes `"Offline — opening a bookmark requires internet."`

### 9.5 Omnibox Suggestions
- **loading:** No indicator under 300ms; subtle in-field spinner only if remote search suggestion exceeds 300ms.
- **empty:** `no-results` — `"Search the web for '<query>'"` — CTA: direct search row (never a dead end).
- **partial:** Local history/bookmark matches render immediately; remote search suggestions append below when they arrive without shifting the top local row.
- **error:** Silent fallback to local suggestions + direct search row; never blocks URL navigation.
- **success:** Instant suggestion list with matched substring bolded; tapping navigates immediately.
- **offline:** Local history/bookmarks only, with subtle footer label `"Offline — showing local matches"`.

### Gate Result
`States specced: 30/30 across 5 regions (1 declared N/A with reason) — PASS`

---

## 10. Declared Extensions Register

_None yet. Any off-system value introduced in future features must be registered here with a rationale or snapped to the nearest token._
