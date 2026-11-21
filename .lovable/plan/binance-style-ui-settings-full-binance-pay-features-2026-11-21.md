# Binance-style UI + Settings + Full Binance Pay features

## Goal

Make the whole app English with a professional Binance-style look (dark, Binance yellow), and add every feature the Binance Pay API offers.

## Design

- Dark background, Binance yellow (#F0B90B) accent, card panels, mono numbers. Protected by Binance Risk tag in footer
- Bottom tab bar on mobile: Home, Receive, Send, Orders, Settings.
- All text in English.

## Pages

1. **Home (Dashboard)** - Account balance (USDT and other coins from the wallet), today's send/receive limit bars, latest 5 orders.
2. **Receive** - Two tabs:
  - Generate payment QR/link with an amount (existing feature, restyled).
  - My Profile: Binance ID, USDT deposit address (with network picker), personal Binance Pay QR and personal payment link, with copy/share/download.
3. **Send** - Existing QR/link pay flow, restyled.
4. **Orders** - Full order list with filters (All / Sent / Received / Status), order detail sheet, manual status refresh.
5. **Settings** - Update API Key and Secret Key (masked, never shown back), "Test connection" button, limit info, sign out.

## Limits

$50 per transaction and $100 per day stay enforced on the server for both send and receive.

## Not guaranteed

Some data (balance, deposit address, personal QR/Binance ID) depends on what your key is allowed to access. If Binance refuses a call, that card shows a clear message instead of breaking the page. I will test each call with your key and report which ones work.

## Technical details

- New table `api_credentials` (user_id, api_key, secret_key encrypted with a server-side generated secret). RLS: no client read; written/read only by server functions. Binance requests use the user's saved keys, falling back to current project secrets.
- New server functions: `getBalance`, `getDepositAddress`, `getProfile` (Binance ID + personal QR/link), `saveCredentials`, `testCredentials`, `listOrders`.
- Restyle tokens in `src/styles.css`; new `BottomNav`; routes `/dashboard`, `/settings`, `/orders` (History renamed), all with own head metadata.
- Limit tests in `src/lib/limits.test.ts` kept and rerun.