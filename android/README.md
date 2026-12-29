# PocketPay — pure Kotlin Android

Separate Android Studio project alongside the unchanged TanStack web app. Native Android is not a Lovable preview target; APK compilation runs in GitHub Actions or Android Studio. No Capacitor, WebView, Worker, server function, connector, proxy or relay is used for Binance requests.

## Get the APK and updates

Every push to `main` that touches `android/` runs **Actions → Android APK**. It runs the unit tests, builds a release APK signed with the owner's key and, when the version in `android/gradle.properties` (`pocketpayVersion`) has no release yet, publishes a GitHub Release `vX.X.X` with `pocketpay_vX.X.X_release.apk` attached. Raise `pocketpayVersion` to publish the next version.

The signing key lives only in four repository secrets: `POCKETPAY_KEYSTORE_BASE64`, `POCKETPAY_KEYSTORE_PASSWORD`, `POCKETPAY_KEY_ALIAS`, `POCKETPAY_KEY_PASSWORD`. Without them the workflow refuses to release, because Android only installs an update signed with the same key as the installed app. No Binance secrets are needed in Actions.

On launch the app reads the latest public GitHub Release, offers a newer version, downloads its APK only from GitHub hosts over HTTPS, checks it is PocketPay at that version and opens Android's installer (asking for the "install unknown apps" permission first when needed). A failed update check never blocks the app. Moving from the earlier debug build to v1.0.1 needs one uninstall, because the signature changed; keys can be restored with **Import from my account**.

## Android Studio / command line

Open the `android` directory, not the web root. Use JDK 17, Gradle 8.9 and SDK 35. Android Studio can use a locally installed Gradle 8.9; the repo intentionally has no downloaded wrapper binary. Alternatively with Gradle 8.9 on PATH and ANDROID_HOME set:

```sh
cd android
gradle --no-daemon --max-workers=2 :app:testDebugUnitTest :app:assembleDebug
```

## First launch

1. Sign in using your existing Lovable Cloud email/password account. Registration uses existing email-confirmation settings; this PR creates no new provider, schema or policies.
2. In Settings tap **Import from my account** to copy the keys already saved in the web app onto this phone, or type the Binance API key and secret manually. The import calls one fixed HTTPS address of this project's web app (`CloudConfig.IMPORT_URL`) with your sign-in token; the web app must be published with that endpoint. The phone never uploads keys.
3. Load Funding balance; paste a QR/link or upload its image, preview the receiver, then confirm the amount. Receive uses the Agent Pay `createReceive` endpoint, not merchant order creation.
4. Orders uses the existing `payments` table with your auth token and owner-only policies. Send status refresh calls Binance from the phone. Receive QR creation is recorded as PENDING; incoming settlement is not automatically verified.

Selected outlined Material icons are vendored with their original Apache-2.0 notices and `ICONS-LICENSE.txt`, avoiding the full extended-icon dependency in the APK.

## Native UI

Dark brand theme (#ffbf19 on near-black, Manrope, flat cards with a thin border) using the owner's mark, header and loader artwork. Each page has an icon header; the five tabs sit in a fixed bottom bar with a bar above the active tab; Settings is a list that opens sub-pages (Binance keys, Limits, Update, About). Messages appear as a toast at the top; payment warnings use a dialog. The brand ring loader covers screen loading, four-dot loaders cover buttons and data, and skeletons stand in for data that is loading. Animation respects Android's animator-duration setting.

Send previews by itself: an uploaded QR or pasted link at once, typed text after a short pause, and only the latest link's answer is shown. Orders: tap for details, hold for Share, Download as PNG, Download as PDF and Delete.

## Strict networking boundaries

- Pay C2C: `https://bpay.binanceapi.com/binancepay/openapi/user/c2c/{parseQr,confirmPayment,queryPaymentStatus,createReceive}`. Exact JSON signed locally using HMAC-SHA512 and timestamp/nonce/newlines.
- Funding/time: `https://api.binance.com`, SAPI HMAC-SHA256 flow as in the reference Android app. SAPI may require different key permissions from Agent Pay; balance failures are separate.
- Lovable Cloud: public configuration in `CloudConfig.kt`, used only for Auth and PostgREST. Never a service-role key. The only time Binance credentials travel between Cloud and the phone is the owner-triggered import (download only, signed-in owner, HTTPS, no redirects); Binance requests never use this client.
- Binance transport disables application proxies, redirect following and connection retries. No custom Cloudflare/relay headers. A system VPN or carrier can still change the phone's actual public IP.
- Native HTTP has no browser CORS preflight. Binance authorized IP, account permissions, key type and region restrictions still apply. Binance app login is not API authorization.

## Safety and limits

Sending: 50 USDT/payment and 100 USDT/UTC day from paid/pending/initial Cloud records; confirmation uses the exact original preview and rejects a changed QR; USDT only; positive amount with at most two decimals. Receiving has no limit. These checks are advisory on a user-controlled device, not tamper-proof or an atomic cross-device lock.

Send status (owner's rule): a row is held as INITIAL (shown as Processing, counted in today's total, not deletable) with an encrypted device journal while Binance answers. Confirmation is sent once, never retried. A success answer makes it PAID and shows the full-screen confirmation; an explicit failure (failed, closed, canceled, expired) or a rejected request makes it FAILED. Any other answer means Binance is still processing: the app shows a processing screen and re-reads the status every 5s for 30s, then every 10s, 120s in total, then shows the success screen or the failure. If it is still processing after that, the record stays Processing and is checked again on app start, Orders refresh and "Check with Binance". Recent FAILED sends that have a payment ID are re-read too, so an early mistake corrects itself. A lost response with no payment ID cannot be checked and is saved as Failed — check Binance history before paying again. A journal left without a payment ID never blocks a new payment.

History (owner's rule): PAID records can never be deleted; PENDING/FAILED/EXPIRED/CANCELED ones can, permanently. The database policy enforces this, not only the app. Cloud records are bookkeeping, not proof of settlement.

Keys/session tokens use Android Keystore AES-GCM encryption in private non-backed-up preferences, partitioned by Cloud user ID. Sign-out clears session/UI but preserves that user's encrypted keys and pending journal. Remove device keys explicitly in Settings. Secrets are not embedded in APK, repo, logs or CI. Device/memory compromise remains a risk; use dedicated least-privilege keys.

## Verification

Unit tests cover the send limits, receive having none, UTC rollover, precision, preset checks, original-preview binding, send status never being pending, which records may be deleted, auto-preview readiness, version comparison, the release file name, the update download allowlist, HMAC and the fixed-host allowlist. There is no emulator in the build environment: the native look, update install, receipts and live payments must be checked on the owner's phone.
