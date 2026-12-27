# KAZI VILLA RENT MANAGEMENT — Companion Website

`web/index.html` is a live-synced web dashboard connected to the **same Firebase project** (`gen-lang-client-0146333233`) and **Firestore database** (`ai-studio-android-rentledg-18c6572b-ab9b-4a06-918a-850f1ae976dd`) as the Android app. Whatever you update in the Android app appears automatically on this website in real time.

## How to Host It Online
1. **Firebase Console → Authentication → Settings → Authorized domains**: add your website domain (for example `localhost`, your Netlify/Vercel domain, or your Firebase Hosting domain).
2. Host the `web/` folder anywhere static:
   - **Firebase Hosting**: run `firebase init hosting` (select `web` as public directory) and `firebase deploy --only hosting`.
   - Or upload `web/index.html` to **Netlify Drop**, **GitHub Pages**, or **Cloudflare Pages**.
3. Open the hosted URL and click **Sign in with Google** using the **exact same Google account** used in the Android app.

## Features Synced in Real Time
- **Overview**: Collection progress, KPI cards, due/overdue bills, active maintenance.
- **Units**: Searchable unit profiles with tenant details, lease dates, payment history, maintenance log, and WhatsApp links.
- **Bills & PDF**: View itemized invoices and click **Print / Save as PDF** (clean A4 print layout) or share via WhatsApp.
- **Finances**: Monthly Net Operating Income, 6-month cash flow bar chart, expense breakdown, and full ledger.
- **Alerts**: Automated reminder schedule status, pending dispatch queue (WhatsApp & Copy for Imo), and sent history.
