# 451 Error sthayi bhabe thik kora (Relay server diye)

## Apnar idea check korlam
"Request user-er phone theke Binance-e jabe" — eta test korechi. Binance phone/browser theke sorasori request **block kore** (reply: "Invalid CORS request"). Tai browser theke pathano somvob na. Arekta problem: tahole Secret key phone-e pathate hoto — eta unsafe.

## Asol karon
App-er server (cloud) emon desh-er IP theke Binance-e jay jeta Binance block kore (451). Ei IP amra control korte pari na, tai retry diyeo sob somoy kaj kore na.

## Somadhan: nijer choto "Relay" server
- Ekta choto server (VPS) ja Binance-allowed desh-e (jemon Singapore / Japan) thakbe, ekta **fixed IP** soho. Khoroch prai $4–6/mash (DigitalOcean, Vultr, Contabo ityadi).
- App-er server request **sign kore** (secret server-ei thake) → Relay-ke pathay → Relay Binance-e forward kore → reply ferot dey.
- Bonus: fixed IP thakle Binance API key-te ei IP **whitelist** kora jabe — tahole balance-er "Invalid API-key, IP, or permissions" error-o thik hobe.

```text
App (cloud) --signed request--> Relay (Singapore, fixed IP) --> Binance Pay
```

## Ki ki korbo
1. **Settings-e "Relay server" section:** Relay URL + Relay password set kora jabe, "Test relay" button soho (relay-r IP o dekhabe, jate Binance-e whitelist korte paren).
2. **Sob Binance request relay diye:** Relay set thakle sob (balance, QR pay, receive, order status) relay diye jabe; na thakle ager moto sorasori (retry soho).
3. **Ready relay code:** ekta chhoto file + step-by-step guide (copy-paste command) dibo jate VPS-e 5 minute-e chalu korte paren. Relay shudhu Binance Pay address-ei forward korbe, password chara kaj korbe na.
4. **Clear error:** 451 ashle message dekhabe "Binance is blocking the server region — set up a relay in Settings".

## Apnar kora lagbe
- Ekta VPS kena (Singapore region) — guide-e dekhiye debo.
- Guide-er command chalano, tarpor Settings-e URL + password boshano.
- Binance API key-te relay IP whitelist kora (recommended).

## Technical details
- New columns on `binance_settings`: `relay_url`, `relay_token_enc` (encrypted with existing CREDS_ENC_KEY), service_role only.
- `binance.server.ts`: `binanceOnce` takes optional `relay {url, token}`; when set, POSTs `{path, headers, body}` to `${relay}/forward` with `Authorization: Bearer token`; relay replays to `https://bpay.binanceapi.com` + path (path allowlist `/binancepay/openapi/`), returns status + JSON. Signing stays on app server. 451 retry kept for direct mode.
- `settings.server.ts`: `loadCreds` returns relay config too; all payment/settings functions already pass creds through.
- `settings.functions.ts`: `saveRelay`, `testRelay` (calls relay `/ip` + a balance call).
- Relay: single-file Node (no deps) `relay/server.mjs` + `relay/README.md` (Ubuntu setup, systemd, Caddy for HTTPS). Not deployed by app.
- Limit logic unchanged; run `limits.test.ts`.
