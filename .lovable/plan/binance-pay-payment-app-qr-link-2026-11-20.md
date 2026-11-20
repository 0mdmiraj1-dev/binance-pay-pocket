# Binance Pay payment app (QR / Link)

## Ki banabo
- **Payment page (/)**: amount (USD/USDT) ar description diye "Create Payment" -> Binance Pay order toiri hobe, QR code ar checkout link dekhabe (copy/share button soho).
- **Live status**: payment pending / paid / expired / failed auto-refresh hobe.
- **Limits (server-e enforce)**:
  - Per transaction max **$50**
  - Per day total max **$100** (UTC din hisabe; paid + pending order count hobe)
  - Limit cross korle clear error message, order toiri hobe na.
- **History page**: aajker used limit ($x / $100), baki limit, ar shob order list.
- **Admin login**: shudhu apni (email/password) app use korte parben, jate onno keu apnar Binance account diye order banate na pare.

## Setup
- Lovable Cloud enable (database + login).
- Binance API Key ar Secret secure form diye save korbo (code-e thakbe na).
- Binance webhook URL toiri korbo, jate payment hole status nije nije update hoy.

## Technical details
- Binance Pay Merchant API v3: `POST /binancepay/openapi/v3/order` (create), `/v2/order/query` (status). HMAC-SHA512 signature (timestamp+nonce+body) Web Crypto diye, server function-e.
- Table `payments` (merchant_trade_no, amount, status, qr_content, checkout_url, prepay_id, created_at, user_id) + RLS.
- Limit check server-side: amount <= 50 and (aajker paid+pending sum + amount) <= 100. Limit value config constant-e, test likhbo duita rule-er jonno.
- Webhook: `src/routes/api/public/binance-webhook` — Binance signature verify kore status update.
- QR render `qrcode.react` diye `qrContent` theke.
- Secrets: `BINANCE_PAY_API_KEY`, `BINANCE_PAY_SECRET_KEY`.
