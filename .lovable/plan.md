# Binance call gulo VPS relay (http://web.rapidpay.shop:10057) diye pathano

## 1. Ekhon ki bhul hocche (borman obostha)
- Code ekhon shob Binance call **direct** `https://bpay.binanceapi.com`-e pathay, relay use kore na (`src/lib/binance.server.ts`, `binanceDestination`).
- AGENTS.md-e rule ache: "relay header/config kokhono use korbe na" — eta-i build mode-ke relay boshate badha dey. Ei rule bodlate hobe.
- Test file (`binance.server.test.ts`) ekhon check kore je relay header **jay na** — relay chalu korle egulo ulto korte hobe.

## 2. Keno direct call fail kore (failure cause)
1. **Binance B2B key = Authorized IP mandatory.** Apnar key B2B, "Unrestricted" option nei. Whitelist-e thaka fixed IP chara onno IP theke call ashlei Binance dey: `Invalid API-key, IP, or permissions for your action`.
2. **App server Cloudflare-e chole.** Outgoing IP Cloudflare-er range, dynamic, protibar bodlay, beshirbhag US — kono fixed IP nei, tai whitelist kora jay na.
3. **Binance WAF Cloudflare range / restricted region block kore** → HTTP **451** "Service unavailable from a restricted location".
4. **Cloudflare header:** Cloudflare theke ber howa request-e `cf-*`, `x-forwarded-*`, `x-real-ip` jatiyo header thakte pare, ja WAF-ke Cloudflare origin bole dey. Relay egulo muche fele.
5. **Browser theke call sombhob na:** Binance CORS allow kore na; mobile IP dynamic tai whitelist hoy na; ar Secret key browser-e pathano unsafe.

## 3. Somadhan: apnar VPS relay
```text
App server (Cloudflare) --HTTP + x-relay-secret + x-target-host--> VPS relay :10057
VPS relay (cf-*/x-forwarded-*/x-real-ip/x-relay-* muche) --HTTPS 443--> bpay.binanceapi.com
```
- VPS-er fixed IP Binance-er Trusted IP-te add kora thakbe.
- Relay `x-relay-secret` check kore, `x-target-host` allowlist-e `bpay.binanceapi.com` ache, Cloudflare header filter kore, tarpor HTTPS-e Binance-e pathay.
- **HTTPS force kora hobe na.** Relay port 10057 plain HTTP; owner hishebe apni eta jene-bujhe accept korechen. Binance **Secret key kokhono relay-te jay na** — shudhu API key, signature, timestamp, nonce ar payment body jay; signature server-ei toiri hoy.

## 4. Aaj check kore ja peyechi (gurutto-purno)
- Relay chalu ache: secret chara request-e `401 Unauthorized relay` dey — thik.
- `web.rapidpay.shop` = `69.30.247.244`, IP lookup bole **United States (Kansas City, WholeSale Internet)** — Asian na. Ager live test-eo relay diye Binance 451 "restricted location" diyechilo. Mane relay code thik thakleo **ei VPS IP-ke Binance block korche**; Singapore/Japan/HK ityadi region-er VPS lagbe, ar oi IP Binance Trusted IP-te add korte hobe.

## 5. Build mode-e ki korbo
1. `binance.server.ts`: shob call (balance, parseQr, confirmPayment, queryPaymentStatus, order query, webhook re-check) `BINANCE_RELAY_URL` + path-e POST. Header: `x-relay-secret` (`BINANCE_RELAY_SECRET` theke), `x-target-host: bpay.binanceapi.com`, ar 4ta BinancePay header. `http:` ar `https:` dutoi allowed, kono HTTPS check/warning nei.
2. Safety guard thakbe: path shudhu `/binancepay/openapi/...`, redirect follow korbe na, URL-e username/password/query thakbe na. Relay config na thakle clear error (direct-e chupchap fallback na).
3. 451 ashle message: "Binance relay IP-ke block korche (restricted region) — VPS region check korun". Ar `Invalid API-key, IP` ashle: "VPS IP Binance Trusted IP-te add korun".
4. AGENTS.md rule bodle: "Shob Binance call owner-er VPS relay (BINANCE_RELAY_URL) diye, x-relay-secret + x-target-host soho; relay URL-e HTTPS force kora hobe na (owner decision); Cloudflare header relay-e filter hoy."
5. Test update: relay URL, dui header, HTTP URL accepted, signature unchanged, redirect reject, bhul path reject. Limit test chalano.
6. Live test: relay diye balance call; result apnake janabo (VPS US hole 451 ashbe bole ashonka).

## 6. Apnar kora lagbe
- Asian region-er (Singapore recommended) fixed-IP VPS, relay ota-te chalano, `BINANCE_RELAY_URL` notun address-e update.
- Oi IP Binance API key-er Trusted IP-te add.
- Relay secret chat-e lekha hoyechilo — notun secret diye bodle nin (VPS + Secrets dutotei).

## Technical details
- Secrets already ache: `BINANCE_RELAY_URL`, `BINANCE_RELAY_SECRET`.
- Change files: `src/lib/binance.server.ts`, `src/lib/binance.server.test.ts`, `AGENTS.md`. Callers (`payments.functions.ts`, `settings.functions.ts`, `binance-webhook.ts`) unchanged — shared helper diye jay.
- Retry (451 e 3 bar, notun nonce/signature) rakha hobe. Limit logic (`limits.ts`) unchanged.
