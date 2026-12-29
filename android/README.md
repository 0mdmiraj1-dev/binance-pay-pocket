# PocketPay — pure Kotlin Android

Separate Android Studio project alongside the unchanged TanStack web app. Native Android is not a Lovable preview target; APK compilation runs in GitHub Actions or Android Studio. No Capacitor, WebView, Worker, server function, connector, proxy or relay is used for Binance requests.

## Get the APK

Open the PR's **Checks → Android APK** or repository **Actions → Android APK**. On a successful run download **pocketpay-android-debug**, extract the ZIP and install `app-debug.apk` on Android 8.0+ (API 26). Allow installation from your file manager when Android prompts. This is a debug-signed personal testing APK, not a production Play Store release. No Binance secrets are needed in Actions.

Manual run: **Actions → Android APK → Run workflow**, select the Android PR branch. Merge the PR to make the workflow available on the default branch. The workflow builds only `android/`; it does not deploy or rewrite the web app.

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

The signed-in app has a fixed five-tab icon navigation bar, compact Binance dark/yellow screens and contextual info dialogs. Routine success/info/errors appear in dismissible floating messages; unknown payment results and sync warnings use dialogs. Message severity is explicit, and repeated messages are separate one-time events.

Four-dot ellipsis loaders are shared across screen restore, active buttons and data loading. Initial account/history/balance data uses layout-shaped skeletons; refresh retains existing data. Animation respects Android's animator-duration setting. Optional explanations are behind info buttons; essential receiver/amount/status details remain visible. Tab form/scroll state is retained, with sensitive manual credentials kept only in memory and cleared when leaving that form or signing out.

## Strict networking boundaries

- Pay C2C: `https://bpay.binanceapi.com/binancepay/openapi/user/c2c/{parseQr,confirmPayment,queryPaymentStatus,createReceive}`. Exact JSON signed locally using HMAC-SHA512 and timestamp/nonce/newlines.
- Funding/time: `https://api.binance.com`, SAPI HMAC-SHA256 flow as in the reference Android app. SAPI may require different key permissions from Agent Pay; balance failures are separate.
- Lovable Cloud: public configuration in `CloudConfig.kt`, used only for Auth and PostgREST. Never a service-role key. The only time Binance credentials travel between Cloud and the phone is the owner-triggered import (download only, signed-in owner, HTTPS, no redirects); Binance requests never use this client.
- Binance transport disables application proxies, redirect following and connection retries. No custom Cloudflare/relay headers. A system VPN or carrier can still change the phone's actual public IP.
- Native HTTP has no browser CORS preflight. Binance authorized IP, account permissions, key type and region restrictions still apply. Binance app login is not API authorization.

## Safety and limits

Checks: 50 USDT/payment, 100 USDT/UTC day from paid/pending/initial Cloud records, separately for send and receive; confirmation uses the exact original preview and rejects a changed QR without re-parsing it; USDT only; positive amount with at most two decimals. These are advisory on a user-controlled device, not tamper-proof or an atomic cross-device spending lock. They do not cover spending outside the app. For hard enforcement use Binance's own limits/permissions; no Binance server relay is added.

A PENDING Cloud row and encrypted device journal are saved before confirmation. Confirmation is sent once, with no automatic retry. A lost response can have an unknown outcome even if Binance completed it: do not resend. Known payment IDs can be refreshed and synced through Orders. A journal without a payment ID no longer blocks new sends: it is marked failed in Cloud history and cleared so payment can continue (owner's explicit choice). Because of that, a lost response whose payment actually reached Binance can be paid twice — check Binance history before paying again. Reinstalling/switching phones can lose the journal. Cloud records are bookkeeping, not proof of settlement.

Keys/session tokens use Android Keystore AES-GCM encryption in private non-backed-up preferences, partitioned by Cloud user ID. Sign-out clears session/UI but preserves that user's encrypted keys and pending journal. Remove device keys explicitly in Settings. Secrets are not embedded in APK, repo, logs or CI. Device/memory compromise remains a risk; use dedicated least-privilege keys.

## Verification

Unit tests also cover popup severity, event consumption and active-action loading. Native visual/keyboard checks require an emulator or the owner's phone; the web preview is not the Kotlin UI.

Unit tests cover 50/100 boundaries, UTC rollover, precision, USDT/preset checks, original-preview binding and changed-QR rejection, unresolved-journal clearing, status normalization, exact HMAC and fixed-host path allowlisting. GitHub Actions must be green before installing. These are not live Binance payment tests; the owner must verify on their Android device with their credentials and authorized network.
