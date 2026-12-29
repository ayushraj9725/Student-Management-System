# UI/UX Design System & Layout Architecture Guide

## 1. Overview & Reference Blueprint

This document specifies the exact visual language, layout structure, and responsive design system for **My Edu Care**, modelled after modern enterprise SaaS dashboards (MeloSalon, FinTrack Premium, and Fitness Analytics benchmarks).

---

## 2. Core Layout Architecture (Modern SaaS App Shell)

```
┌────────────────────────────────────────────────────────────────────────┐
│                               APP SHELL                                │
├──────────────┬─────────────────────────────────────────────────────────┤
│   SIDEBAR    │                      TOPBAR                             │
│ (W: 260px)   │ [🔍 Search...]   [🏫 Active School ▼]   [🔔] [👤 Profile]│
│              ├─────────────────────────────────────────────────────────┤
│ [Logo & Name]│                                                         │
│              │ MAIN CONTENT CANVAS (Responsive Grid, Max-W: 1400px)   │
│ • Main       │                                                         │
│   - Dashboard│ ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌──────────┐     │
│   - Students │ │ Metric 1 │ │ Metric 2 │ │ Metric 3 │ │ Metric 4 │     │
│   - Courses  │ └──────────┘ └──────────┘ └──────────┘ └──────────┘     │
│              │                                                         │
│ • Governance │ ┌─────────────────────────┐ ┌─────────────────────────┐ │
│   - School IAM│ │ Quick Actions / Summary │ │ Analytics / Breakdown   │ │
│   - Platform │ └─────────────────────────┘ └─────────────────────────┘ │
│              │                                                         │
│ • System     │ ┌─────────────────────────────────────────────────────┐ │
│   - Settings │ │ Data Table / Management View (Filters + Actions)    │ │
│   - Logout   │ └─────────────────────────────────────────────────────┘ │
└──────────────┴─────────────────────────────────────────────────────────┘
```

---

## 3. Visual Design Tokens

### 3.1 Color Palette
- **Canvas Backdrop:** `#f8fafc` (Soft off-white canvas preventing eye strain).
- **Surface / Card Background:** `#ffffff` (Pure white card containers).
- **Borders:** `#e2e8f0` / `#cbd5e1` (Crisp 1px sharp boundary).
- **Primary Button & Action Accent:** `#172b4d` (Deep Enterprise Midnight Navy; Hover: `#112038`; Text: `#ffffff`). Avoid bright/hard blue (`#1d4ed8` / `#4f46e5`) on primary action buttons.
- **Secondary Accent:** `#db2777` (Subtle Rose / Pink highlight for governance & alerts).
- **Pastel Icon Badges (From Samples):**
  - **Sky Blue:** `#e0f2fe` background, `#0369a1` icon.
  - **Soft Rose:** `#fce7f3` background, `#be185d` icon.
  - **Mint Green:** `#dcfce7` background, `#15803d` icon.
  - **Warm Amber:** `#fef3c7` background, `#b45309` icon.

### 3.2 Border Radius System (Sharp Enterprise Standard)
- **Small Pills & Status Badges:** `border-radius: 9999px`
- **Buttons & Form Inputs (Sharp):** `border-radius: 6px`
- **Standard Cards & Containers:** `border-radius: 10px` – `12px`
- **Large Hero & Dashboard Banners:** `border-radius: 12px`

### 3.3 Elevation & Shadows
- **Card Shadow:** `0 4px 20px -2px rgba(15, 23, 42, 0.05)`
- **Hover Elevation:** `0 10px 28px -4px rgba(15, 23, 42, 0.09)`
- **Modal Overlay:** `0 25px 50px -12px rgba(15, 23, 42, 0.25)`

### 3.4 Typography & Content Standards
- **Font Stack:** System Sans-Serif (`-apple-system`, `BlinkMacSystemFont`, `Inter`, `Segoe UI`).
- **Headings:** Always **Title case** or **Sentence case**. **Zero All-Caps titles**.
- **Hero Numbers:** `24px - 30px` bold weights (`700`).
- **Body Text:** `14px - 15px` neutral slate (`#334155`).
- **Muted Labels:** `12px - 13px` (`#64748b`).

---

## 4. Responsive Breakpoint Strategy

1. **Desktop (> 1024px):**
   - Fixed 260px left sidebar.
   - 4-column metric cards row.
   - Split 2-column middle analytics row.
   - Full data table with sticky headers.
2. **Tablet (768px - 1024px):**
   - Compact collapsible sidebar (icon + flyout).
   - 2x2 metric cards grid.
   - Stacked analytics and action cards.
3. **Mobile (< 768px):**
   - Hidden sidebar replaced with hamburger menu and animated slide-over drawer.
   - 1-column stacked metric cards.
   - Horizontally scrollable data tables with clean swipe indicators.

## 5. Forms, progress and review

- Keep one clear page title and a short, visible label above every control. Use the terms staff use at work. Do not use placeholders as labels, repeat the heading in a subtitle or add decorative icons. Put units in the label and explain unusual requirements beside the field.
- Align labels, inputs and dropdowns on a common grid. Use two columns when there is room and one on narrow screens. Keep related questions together. Reveal follow-up questions in place, not in another dialog. Long names, translations and validation messages must wrap without moving neighbouring controls off screen.
- Start the form header with a left-aligned horizontal step tracker. Show the current step in navy, saved steps in green with a check mark, and unfinished steps in neutral grey. Include the step number, label and accessible state. Never use colour alone. Omit unauthorised steps and renumber the rest. Saved progress is not a registration or completion score.
- Allow direct access to a visible step. On a phone keep the current step in view and scroll only the tracker horizontally, never the page. Keep the header and action row stable while loading, saving or retrying. Do not reset focus, answers or scroll position on a background refresh. Respect reduced motion and keyboard navigation.
- Put **Previous** on the left. Keep **Save and exit** and the primary **Save and next** or **Review details** action on the right. Wrap actions on small screens, allow for device safe areas and leave room for the keyboard. Provide at least 44 px touch targets on phones. Never cover the last field or put a second primary action in the header.
- Save progress before moving on. Keep incomplete optional sections available for later. Let staff review early when the minimum details are present, edit a section directly from the summary and return without repeating earlier steps. Mask sensitive answers. Avoid nested menus, repeated confirmations and mandatory visits to blank sections.
- Disable repeat submission while a save is pending. Keep the entered values on failure and show a specific recovery action. Only the final confirmed save creates a record. For an existing record, save only the changed section and offer preview of the saved data.
- Check the full journey on narrow phones (including 320 px), tablets and desktop, in portrait and landscape. Test keyboard-only navigation, long values, large text, slow loading, failed saves, permission changes and read-only access. Check that no page overflows, flickers between access states or shifts its controls unexpectedly.

### Layout checks before release

1. Open each screen at 320 px, tablet width and desktop width. Rotate or resize midway through a later step. The current step must fit inside the tracker, not just inside the window. Keep its label and number readable even with larger text. Use navy `#172b4d` for the current step and green `#166534` on `#ecfdf5` with a check for saved steps.
2. Keep labels visible after typing or choosing an option. Align controls in the same row even if one label wraps. Put **Clear** beside a dropdown so the next field does not jump when an option is selected. Identify the units and distinguish the minimum needed to save from details needed later for registration. A blank optional answer must not require an extra confirmation.
3. Pause a save and compare the primary button's position and size before and during the request. Keep controls in place and disable them rather than removing or renaming them. Reserve space for feedback. On failure, keep answers and allow retry without reopening the form.
4. Offer **Review section** inline. Keep **Review now** available without stepping through blank sections. Name any items required later without blocking the initial save. From the final review, **Edit** returns directly to the chosen section without saving unchanged answers again. Keep previews separate from submission and never display a protected answer in a summary.
5. Repeat with a keyboard, reduced motion and long translated labels. Move between distant fields, then open a dropdown immediately with the keyboard. Focus must settle before the menu opens. Arrow keys should scroll only the options. Verify focus after a background refresh, the last field above the phone keyboard, and the action row above the device safe area. Test on real devices as well as simulated viewports before release.

See the [Student Management screen guide](student_management/ui_ux/screens_and%20pages.md) for the field groups, role rules and counting policy.
