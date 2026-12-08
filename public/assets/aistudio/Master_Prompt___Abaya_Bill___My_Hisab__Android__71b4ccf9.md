# Master Prompt: Abaya Bill + My Hisab (Android App)

Paste everything below into your Studio builder. Also upload: (1) `abaya-bill.html` (the working prototype, your reference), (2) the two My Hisab screenshots.

---

## 1. Your role and goal

You are a senior Android engineer and UI designer. Refactor and redesign the attached prototype **"Abaya Bill"** into a production-quality, installable **Android app**. Keep every existing feature and flow exactly as it works now. Add a new **My Hisab** section (a digital credit ledger cloned from the attached screenshots). Improve the invoice Design/Color selector. Fix every bug you find. Do not ask me questions: make sensible decisions, build, test, and deliver a working app (debug APK plus run instructions). No placeholders, no TODOs, no half-built screens.

**Stack:** prefer native Kotlin + Jetpack Compose + Room (SQLite) + WorkManager. If this Studio only supports web stacks, use React + Capacitor with SQLite/IndexedDB and still output an installable Android app. The app must be fully offline-first; all data is stored on the phone.

**Users:** a wholesale abaya factory owner and shopkeepers, not technical. UI language is **English**. Every text field must accept both English and Hindi (Devanagari) typing, and Hindi must render correctly on screen and inside PDFs (embed Noto Sans Devanagari). Currency is ₹ with Indian number format (en-IN).

## 2. Existing features (keep exactly)

- **Bottom navigation:** Home, Customers, a big centered **+ Create** button, and the new **My Hisab** tab right beside Create. The + opens a bottom sheet with two options: *Create Customer* and *Create Invoice*.
- **Home:** business name banner with the **app logo at top right** (replaces the old settings gear; tapping it opens Profile & Settings), two stat cards (Total sales, Total due), recent invoices list, and a weekly backup reminder banner when no backup in 7 days.
- **Customers:** search; list with due balance; customer detail with phone/address, due balance, *New invoice*, *WhatsApp reminder*, *Payment received* (amount + note), and a history of invoices and payments. Due = sum of invoices minus sum of payments.
- **Create Invoice form:** seller name (default from business details), optional pick of a saved customer or type name and address, date, auto invoice number (001, 002… never reused after delete). Item rows in this exact left-to-right order: **PRODUCT NAME | QTY | PRICE**, with a per-row amount shown below, auto serial number, live total qty and total amount. Everything is optional except at least one item. Every field has a clear English label.
- **Invoice preview:** fixed **A4** page (210×297 mm, design canvas 794×1123), always a single page, scaled to fit the phone width. Text size auto-fits: at most 22 px (medium) when there are few rows, shrinking to a minimum of 11 px as rows increase (design-canvas pixels). With few items the page simply shows empty space. If rows exceed what fits at the minimum size, extend the page height (do not clip). Actions: *Share PDF* (Android share sheet, WhatsApp works), *Edit*, *SMS*, *Delete* (with confirmation).
- **Invoice content:** colored header (seller name, address, phone; INVOICE, #number, date), **Bill From / Bill To** boxes, table (serial + Product Name | Qty | Price | Amount), totals box (Total Qty, TOTAL AMOUNT), "Thank you for your business", authorized signature line with seller name.
- **Animations:** screen fade/slide transitions, bottom sheets slide up, invoice preview slides up when opened and down when closed, a spinner then a green ✓ "PDF ready" when generating PDF, staggered list items, press-scale on buttons. Respect the system reduced-motion setting.
- **Backup:** weekly reminder (WorkManager notification + home banner). *Google Drive:* sign in with Google, scope `drive.file`, file `abaya-bill-backup.json`; Back up now / Restore. Also *Save backup file* (share sheet to Drive) and *Restore from file*. Backups include all data (billing and My Hisab). Ask for confirmation before a restore overwrites data.

## 3. NEW: My Hisab (clone of the attached screenshots)

A digital credit ledger (like OK Credit / Khatabook), fully offline. Follow the screenshots closely.

**Main screen**

- Header: title **My Hisab**, subtitle "Digital Credit Ledger & Offline Statements", and a QR icon button on the right (opens a screen where I save my UPI ID and show a QR code to receive payments).
- Summary line: "N Parties • N Today • N Pending" and live date and time on the right.
- Two cards side by side: **Receivable (लेने हैं)** in green and **Payable (देने हैं)** in red, each with the total ₹.
- Three pills: **Parties (n)**, **History (n)**, **Alerts (n)**.
- Search bar "Search name, phone, note…" plus a sort icon (Name, Highest amount, Recent activity).
- Horizontally scrollable filter chips: All, Customers, Suppliers, Pending, Today, 30 Days.
- Party card: colored initial avatar, name, "phone • category", last note or "No entries yet", amount on the right (red with "To Pay" or green with "To Receive"), a ⋮ menu (Edit, Delete, Call, WhatsApp reminder, Statement PDF), and a thin colored line at the bottom of the card.
- Floating button **Add Customer** (green).

**Add New Customer dialog** (exactly as in the screenshot): toggle *Customer | Supplier*; *Customer / Party Name \** ; *Mobile Number \** ; *Category* chips (General, Customer, Supplier, Wholesale, and the user can add custom categories); *Opening Balance ₹ (Optional)*; *Address (Optional)*; *Notes (Optional)*; buttons Cancel and Add Customer.

**Party ledger screen** (not in screenshots, build it): header with name, phone and current balance; two big buttons **You Gave ₹** (red) and **You Got ₹** (green); an entry form with amount, note and date; a list grouped by date with running balance; edit and delete entries; share the statement as PDF or WhatsApp text; send a reminder.

**History tab:** all transactions across parties, newest first, filterable by party and date range. **Alerts tab:** parties with a pending balance older than N days (default 7, configurable), each with one-tap WhatsApp or SMS reminder.

**Balance rules:** for a Customer, "You Gave" increases what they owe me and "You Got" reduces it. For a Supplier, "You Got" (goods or credit) increases what I owe and "You Gave" (payment) reduces it. Receivable total = sum of amounts owed to me; Payable total = sum of amounts I owe. Opening balance counts as the first entry.

Keep My Hisab data separate from billing customers by default, but add an optional *Import from billing customers* action.

## 4. Invoice Design and Color selector (rebuild)

- On the invoice preview screen, **always show two options at the top: "Design" and "Color"**, with no extra tap to reveal them.
- Tapping **Design** opens a bottom sheet grid of every design. Tapping **Color** opens every color palette. Each card is a live thumbnail of *this invoice's real data* rendered with the current color (or design).
- **Known bug to fix:** thumbnails were showing zoomed in and cropped (only a small corner of the page). Every thumbnail must show the **entire A4 page** (aspect ratio 1 : 1.414), scaled by `cellWidth / 794`, with grid cells allowed to shrink (min-width 0). Preferably render each thumbnail from the same page composable or view at logical A4 size and scale it down.
- The main preview updates instantly when a card is tapped. Selected card has a clear highlight. An *Apply* button saves it for this invoice and as the default for new invoices.
- **Designs (6, structurally different; build each as a separate layout in a design registry so more can be added later):**
  1. **Classic Band:** full-width colored header band, accent strip, Bill From/To in one bordered box, striped table, totals box with colored TOTAL bar, signature.
  2. **Minimal Clean:** white page, colored title text, thin accent line, no table fills (only header underline), plain totals with a top rule.
  3. **Split Header:** header split into a colored half (seller) and a white half (invoice info), Bill From/To as two separate cards, fully bordered table grid.
  4. **Centered Pill:** centered header with a pill-shaped INVOICE badge, rounded table header, full-width totals bar.
  5. **Side Stripe:** thick vertical accent stripe on the left edge, white header with colored text, table header with accent left border.
  6. **Rounded Card:** seller details in a rounded colored card, dashed row separators, rounded full-width totals card.
- **Colors (10)**, listed as header / accent / table head / zebra row:
  1. Navy & Orange: `#12285c` / `#e0561b` / `#12285c` / `#eef2fb`
  2. Royal Blue: `#2347b8` / `#3b82f6` / `#2347b8` / `#eaf0ff`
  3. Green (default): `#17583a` / `#34d399` / `#14603a` / `#eafaf1`
  4. Dark & Orange: `#0b1224` / `#ea6a0a` / `#1e4a8c` / `#eef3fb`
  5. Dark & Gold: page `#1c1b2e`, text `#f3efe6`, accent `#f59e0b`, table head `#2b2945`, zebra `#24233a`
  6. Amber: `#e8590c` / `#fdba74` / `#e8590c` / `#fff4e8`
  7. Teal: `#0f766e` / `#2dd4bf` / `#0f766e` / `#ecfdf9`
  8. Slate: `#334155` / `#94a3b8` / `#334155` / `#f1f5f9`
  9. Royal Purple: `#4c1d95` / `#a78bfa` / `#6d28d9` / `#f5f0ff`
  10. Rose Pink: `#be185d` / `#f9a8d4` / `#be185d` / `#fff0f6`
- Add an optional **Custom color**: user picks one primary color and the app derives header, accent, table head and zebra automatically.
- **Text and background must always match:** pick header text, table text and totals text automatically (white or near-black) by luminance so contrast is at least 4.5:1. Never put light text on a light fill or dark text on a dark fill.
- Any design works with any color (60+ combinations). The saved design and color are stored per invoice, so old invoices never change.

## 5. App theme (text and background harmony)

- Simple, flat Material-style UI. **No glassmorphism, blur, heavy gradients or big shadows.** Use only 2 to 3 colors per theme: background/surface, one primary, one accent.
- Define semantic color roles: background, surface, onBackground, onSurface, primary, onPrimary, accent, success (green), danger (red), outline, mutedText. Compute `onPrimary`, `onSurface` etc. automatically so text is always readable (WCAG AA). Receivable stays green and Payable stays red in every theme.
- **Appearance settings:** Light / Dark / System, plus 6 theme presets with live preview: *Violet & Orange* (default), *Emerald Dark* (like the My Hisab screenshot: background `#05080d`, surface `#0f1626`, primary `#10b981`, danger `#f43f5e`), *Navy & Gold*, *Teal*, *Rose*, *Slate*. Changing a theme updates every screen (text, backgrounds, cards, icons) together.

## 6. Profile and Settings (tap the logo on Home)

One compact page that holds everything. **Nothing is directly editable**: each card shows read-only text with a ✏️ edit icon, and tapping the icon switches that card into edit mode with Save and Cancel.

- Header: app logo (receipt with ₹ badge), app name **Abaya Bill**, version (read from the build).
- **Business details** (name, address, phone) with ✏️.
- **Backup** (last backup date, Drive status Connected/Not connected, *Back up now*, *Restore*, *Save file*, *Restore file*) with ✏️ to open Drive setup. Setup shows clear English steps: 1) sign in with Google, 2) type your Gmail so Google opens the right account, 3) tap Connect and Allow.
- **Appearance** (theme mode and presets) with ✏️.
- **About:** Developer **Munwwar Alam**, Customer support email **munwwaralam46@gmail.com** (opens the email app), and a short description of the app.
- Use the same logo as the Android launcher icon.

## 7. Android requirements

- Min SDK 24, target the latest SDK, portrait, edge-to-edge with safe-area insets, correct back-button behavior on every screen, keyboard never covers inputs.
- PDF: generate native A4 PDFs from the same layout used by the preview (vector text where possible), save with FileProvider and share via `ACTION_SEND` (`application/pdf`) so WhatsApp receives the file. SMS via `sms:` intent. WhatsApp reminders via `https://wa.me/<number>?text=` intent.
- Store all data in a local database with migrations. Export and import the whole database as one JSON backup.
- Every list has a friendly empty state, every destructive action asks for confirmation, and every input is validated (no negative quantities or prices, decimals allowed, amounts rounded to 2 decimals).

## 8. Bugs and QA (fix, do not just report)

Test every flow and fix what breaks. At minimum check:

- Invoice thumbnails cropped or zoomed (see section 4).
- Editing an invoice keeps its design, color and number; deleting an invoice never reuses its number.
- Due balance math (invoices minus payments) and My Hisab running balances stay correct after edits and deletes.
- Invoices with 1 item, 10 items and 60 items all look right; text shrinks and nothing is clipped.
- Hindi text renders in the app and in the PDF.
- Cancelling the share sheet never marks a backup as done; Drive token expiry is handled by re-authenticating silently.
- Restore asks for confirmation and never leaves the app in a half-restored state.
- Dark mode and every theme preset keep text readable on every screen.
- No crashes on rotation, process death or slow devices.

## 9. How to work and what to deliver

1. Give a 10-line plan, then build in this order: clean architecture (data, domain, ui, pdf, backup, theme modules) → port all existing features → My Hisab → Design/Color selector → themes → Profile and Settings → QA and bug fixes.
2. Keep all existing behavior unless this prompt changes it.
3. Deliver: full source code, a debug APK, and short run and build steps. Finish with a list of what you fixed.
