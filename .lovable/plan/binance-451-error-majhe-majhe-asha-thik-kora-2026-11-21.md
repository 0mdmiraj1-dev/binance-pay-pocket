# Binance 451 error majhe majhe asha thik kora

## Keno hoy
App-er server onek jaygar computer theke chole. Kokhono kokhono Binance-e request emon jayga theke jay jeta Binance block kore (451 = region block). Refresh dile onno jayga theke jay, tai kaj kore. Eta app-er code bhul na, kintu app nijei eta samlate pare.

## Ki korbo
1. **Nije nije abar try:** 451 ashle app 3 bar porjonto (ektu thamiye) abar Binance-e request pathabe. Apnake refresh korte hobe na.
2. **Taka double katbe na:** 451 mane Binance request-tai neyni, tai abar try kora safe. Onno kono error-e (jemon balance kom) abar try korbe na.
3. **Payment "Failed" bhul kore dekhabe na:** 3 bar-er poreo 451 hole payment-ta mucche debo (Failed hisebe rakhbo na), jate aajker $100 limit-e bhul gona na hoy.
4. **Poriskar message:** tarporeo na hole dekhabe: "Binance ekhon server-ke block korche, 1 minute por abar try korun" — raw "451" na.

## Technical details
- `src/lib/binance.server.ts`: `binanceRequest`-e HTTP 451 (ba 403 region block) hole up to 3 retry, 400/800ms backoff, prottek bar notun nonce+timestamp+signature. Final e custom `RegionBlockedError` throw.
- `src/lib/payments.functions.ts` `payQr`: confirm-e `RegionBlockedError` hole row delete (status FAILED na), Banglish message return. `previewQr`/`refreshPayment` same retry pabe automatically.
- Limit logic (`limits.ts`) unchanged; existing limit tests run kore check.
