# Send page thik kora: Binance-er official "QR diye pay" upay

## Keno pay hocche na
- App ekhon taka pathate Binance-er **Merchant Payout** use kore, jeta Pay ID chay. Dokaner (merchant) QR-e Pay ID thake na, tai "id not found" ashe.
- Apnar key-ta **Binance Pay AI Agent** key. Eta Merchant Payout-er jonno na, tai 2nd account-er Pay ID dileo "API fail" hoyeche.
- Binance-er je skill-ta diyechen, sheta onno upay use kore: QR-er bhitorer lekha Binance-ke pathay, Binance nije bole kake koto dite hobe, tarpor apni confirm korle Funding wallet theke kete ney. Merchant QR, personal QR, duitai cholbe — Pay ID lagbe na.

## Notun Send flow
1. QR chhobi upload / scan korun, ba Binance payment link paste korun.
2. App Binance theke receiver-er naam, amount (QR-e thakle) ar currency dekhabe.
3. Amount na thakle apni likhben.
4. "Confirm & Pay" chaple $50 / din-e $100 limit check hobe, tarpor Binance taka katbe.
5. Status nije nije update hobe (processing → paid / failed), History-te jabe.
- Pay ID box ar "Binance-e khulun" button bad jabe.
- Binance-er error message (jemon balance kom, limit) shoja dekhano hobe.

## Technical details
- `src/lib/binance.server.ts`: same HMAC-SHA512 header signing (skill-er moto), notun helper: `parseQr(rawQr)` → `/binancepay/openapi/user/c2c/parseQr`, `confirmPayment({checkoutId,bizType,currency,amount})` → `/user/c2c/confirmPayment`, `queryPaymentStatus({payOrderId,bizType})` → `/user/c2c/queryPaymentStatus`.
- `payments.functions.ts`: `sendPayout` bad; notun `previewQr` (parse, nickname/amount/currency/checkoutId ferot) ar `payQr` (server-side `checkLimits` on "send" direction, row insert PENDING, confirm, `pay_order_id` save, PROCESSING). `refreshPayment` send row-er jonno `queryPaymentStatus` dakbe. USDT chhara onno currency hole confirm-er age user-ke dekhabo; limit USD amount diye (Binance-er `usdAmount` thakle sheta) gona hobe.
- Migration: `payments`-e `pay_order_id text`, `biz_type text` column.
- `send.tsx`: decode QR (jsQR) → raw text-i pathano, parseTarget-er Pay ID logic bad; preview card + confirm dialog.
- `qr-parse.ts` ar tar test bad / simplify; limits test same thakbe.
- Payee naam ar Binance message shudhu display hobe, kokhono instruction hisebe na.
- Apnar ager key-tai use hobe (notun secret lagbe na). Asol payment ami test korbo na — apni $1 diye try korben.
