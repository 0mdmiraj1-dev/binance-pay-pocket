# Processing payment-ke Failed na dhora (v1.0.2)

## Ki hoyechilo (check kora)

- Apnar screenshot: 1.0 USDT, 18:39:29 UTC, payment ID 474020016538263552 — app-e prothome **Failed**, pore "Check with Binance" chaple **Paid**. Binance-er notification bole taka 18:39:31-e pouchheche.
- Karon code-e: Pay-er uttor-e Binance "success" chara onno kichu dile (jemon processing) app sathe sathe Failed likhe dey. Binance tokhon payment-ta process korchilo, 2 second pore shesh koreche.
- Eki bhul "Check with Binance"-eo ache: tokhono processing thakle seta Failed kore dito.
- GitHub-e `v1.0.1` release ar `pocketpay_v1.0.1_release.apk` ache, tai ei fix `v1.0.2` hishebe jabe ar app-er bhitor thekei update hobe.

## Notun niyom

Pay chapar por Binance-er uttor tin rokom dhora hobe:

| Binance-er uttor | App ja korbe |
| --- | --- |
| Success | Sathe sathe animated success screen, record Paid |
| Spostho fail (failed, closed, canceled, expired) ba Binance request reject kore | Record Failed, karon soho popup |
| Onno kichu (processing, pending, ittadi) | Processing screen, bar bar check |

## Processing screen

- Pay chapar por full screen: ghurnto logo loader, "Processing payment", amount ar receiver. Success screen-er jaygatei, jate shesh hole oi screen-i sobuj tick-e bodle jay.
- Check-er somoy: 5 second por prothom, prothom 30 second 5s por por, tarpor 10s por por, mot 120 second.
- Paid hole: animated success screen. Fail hole: Failed + popup.
- Check korar somoy internet-er somossa hole thamabe na, porer bar abar check korbe.
- Pay request ekbar-i jabe; shudhu status jiggesh kora hobe, payment abar pathano hobe na.
- "Continue in background" button: screen bondho korleo check cholbe, Paid hole success screen ashbe.

## 120 second-eo shesh na hole

- Record Failed hobe **na**. Orders-e **Processing** badge niye thakbe, ajker limit-e dhora thakbe, ar delete kora jabe na.
- App khulle, Orders refresh korle ba "Check with Binance" chaple abar check hobe; tokhon Paid ba Failed hobe.
- Popup: "Still processing — check Orders shortly."
- Processing record notun payment atkabe na.

## Onno thik kora

- "Check with Binance": processing uttor-e record bodlabe na, shudhu "Still processing" bolbe.
- Binance-er kono uttor-i na ashle (internet kete geche, payment ID nei) age-r motoi Failed + "Binance history check korun" warning — karon ID chara check kora jay na.
- Age bhul kore Failed hoye jaoa record-e payment ID thakle Orders refresh-e sei gulo ekbar abar check hobe, jate Paid-gulo thik hoye jay.

## Ja bodlabe na

- Binance call phone theke direct; relay/proxy nei; pay request-er auto retry nei.
- 50/100 send limit, receive-e limit nei, Paid record delete hoy na.
- Design, update system, web app, database-er gothon.

## Technical details

- `PaymentRules`: `sendOutcome(raw)` → `PAID` / `FAILED` / `PROCESSING` (FAILED shudhu FAILED, FAIL, CLOSED, CANCELED, CANCELLED, EXPIRED-e); `pollDelays()` → 5s x6, tarpor 10s, mot 120s. `sendStatus` ei diye bodle jabe.
- `BinanceClient.confirm` ar `query` kacha outcome ferot debe.
- `AppModel.pay`: PROCESSING hole row `INITIAL`-i thakbe, `pay_order_id` save, journal-e `orderId`; `processing` state (amount, receiver) set kore alada coroutine-e poll; shesh-e `paid` ba Failed. `syncJournal`, `refresh` ar `refreshOrder` PROCESSING-e row bodlay na.
- `refresh`: `INITIAL` ba `FAILED` send row jar `pay_order_id` ache — shimito shonkhyay (shesh 24 ghontar) query kore thik kora.
- `CloudClient.orders`: `INITIAL` row ar filter hobe na; UI-te `INITIAL` send = "Processing" badge. Delete policy already `INITIAL` mochte dey na.
- `MainActivity`: `PaidScreen`-er pashe `ProcessingScreen` (BrandLoader), eki overlay-te crossfade.
- `gradle.properties`: `pocketpayVersion=1.0.2`.
- Tests: PROCESSING kokhono FAILED noy, spostho fail FAILED, success PAID, poll-er mot somoy 120s ar dhap 5s/10s, processing record delete kora jay na.
- `AGENTS.md`, memory ar `android/README.md`-e niyom update.

## Jachai ar delivery

- Unit test, signed release build, lint.
- Push-er por GitHub Actions `v1.0.2` release toiri korbe; app khulle update popup ashbe.
- Ashol processing payment ekhane toiri kora jay na — apnar phone-e ekta choto payment diye dekhte hobe.
