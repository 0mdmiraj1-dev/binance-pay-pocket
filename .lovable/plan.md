# PocketPay Android: clean layout, bottom navigation ar popup feedback

## Lokkhyo

Pure Kotlin Android app-ke Telegram-er moto clean, compact ar smooth kora. Binance dark + yellow rong thakbe. Generic decoration, oversized heading, beshi explanatory text ar uporer text-only tab bad deya hobe. App-er label English-e thakbe.

## Ekhon ja dekha jacche

Screenshot ar `MainActivity.kt`-e Home, Send, Receive, Orders, Settings upore text button hishebe ache. Status message header-er niche permanent yellow text hishebe dekhay. Home ar Settings-e lomba explanatory text ache, ar screen-er content ekta scrollable column-e sajano. `AppModel.kt`-e success, error ar information eki `message` string diye ashe; QR image error alada inline text-e dekhay.

## 1. App-er main layout

- Compact top bar: Home-e PocketPay, onno page-e nijer title.
- Fixed bottom navigation: Home, Send, Receive, Orders, Settings—protitay icon ar choto label.
- Active tab yellow icon/label diye clearly dekhabe; inactive tab muted thakbe.
- Bottom bar scroll-er sathe norbe na; content bar-er ar phone-er system navigation-er niche dhakbe na.
- Login-er shomoy bottom navigation thakbe na.
- Tab bodlale form ar scroll position dhore rakha; account change/sign-out-e sensitive form state clear kora.

## 2. Page design

### Home
- Funding wallet-er compact balance section; balance load na hole fake zero na dekhano.
- Refresh icon, readable asset rows, ajker sent total ar 100 USDT limit-er progress.
- Send/Receive quick action, recent order-er short list.
- 50 USDT/payment ar 100 USDT/day choto summary. Lombা technical explanation Settings-er About & safety-te thakbe.

### Send
- QR/link input ar Upload QR ekshathe compact section.
- Receiver preview-e name, currency ar amount clearly grouped.
- Confirm and pay primary button; request cholakalin loading state ar repeated tap disabled.
- Original preview ar existing payment checks unchanged.

### Receive
- Amount ar description-er simple form.
- Generated QR centered, high-contrast QR surface; link wrap korbe ar Copy action easily accessible thakbe.
- QR generate kora-ke payment received bole dekhano hobe na.

### Orders
- Compact list: sent/received icon, amount, date ar status badge.
- Existing order details ar Query Binance status action details sheet-e.
- Empty list ar loading-er porishkar state; long ID main list-ke bhangbe na.

### Settings
- Grouped sections: saved key status, Import from my account, manual keys, account, About & safety.
- Manual key form compact; secret masked thakbe.
- Import, save, remove ar sign-out-er existing behavior thakbe.
- Long security/network explanation expandable information section-e; guruttopurno warning bad deya hobe na.

## 3. Alert, success ar info popup

- Header-er permanent message text tule deya hobe.
- Success/info: bottom navigation-er upore compact floating popup/snackbar, relevant icon, short message ar dismiss action.
- Error: clear error popup; long explanation hole readable, dismissible dialog.
- Unknown payment result ba history sync failure: explicit warning dialog—automatic retry ba abar payment-er shortcut thakbe na.
- QR image decode error ar copy confirmation-o eki feedback system diye dekhabe.
- Proti event ekbar dekhabe; eki message porpor ashle-o notun event hishebe dekhabe. Tab bodlale purono popup abar uthbe na.
- PAID-ke success, PENDING-ke processing/info, FAILED-ke failure hishebe dekhano; uncertain result-ke success bola hobe na.

## 4. Smooth interaction

- Short, subtle fade/slide tab transition; flashy gradient, glow, bouncing card ba heavy animation noy.
- Consistent spacing, typography, icon size ar button height.
- Keyboard khulle input/button visible; small phone, large font ar system bars-er sathe clipping na hoy.
- Android animation setting respect kora; Orders-er jonno lazy list.
- Loading state layout jump korbe na; slow network-e screen freeze korbe na.

## Ja bodlabe na

- Binance call shudhu phone theke direct HTTPS-e; kono relay/proxy/worker noy.
- Lovable Cloud-er existing sign-in, key import ar payment history unchanged.
- 50 USDT per payment, 100 USDT per UTC day, original QR preview ar no automatic payment retry rules unchanged.
- Binance ID-hin purono unresolved record notun payment block korbe na—existing owner decision thakbe.
- Web app-er design/deployment, credentials endpoint ar database schema change hobe na.

## Technical details

- Jetpack Compose Material 3 `Scaffold`, `NavigationBar`, `NavigationBarItem`, top bar, snackbar/dialog ar order details sheet use kora.
- Android theme-e dark/yellow semantic colors, shared typography ar reusable screen controls.
- `MainActivity.kt`-er presentation separate UI files-e organize kora; supported Compose icons use kora.
- `AppModel.kt`-e typed one-time feedback event (ID, severity, message) ar consume/dismiss handling; request sequence/payment calculation bodlano noy. Existing message assignments-ke explicit feedback type-e map kora, text-er substring dekhe classification noy.
- Tab/form state saveable rakha; secrets disk-e UI-state hishebe save noy, existing Keystore storage unchanged.
- Feedback classification/consumption-er small unit tests ar existing payment/signing tests run kora.

## Verification ar delivery

1. Android unit tests, debug APK compilation ar lint run kora.
2. Native emulator available hole bottom nav, tab state, keyboard, popup dismissal ar loading check kora; na thakle oi visual checks unverified bole janano.
3. GitHub Actions-er existing APK workflow diye updated APK delivery; web preview-ke native Android verification bola hobe na.
4. Phone-e check: shob five tab, key import feedback, invalid QR popup, generated receive QR ar order status dialog. Kono live payment test owner-er confirmation chara kora hobe na.

## Acceptance

Nicher icon navigation shob signed-in screen-e thakbe, upore text tab/permanent yellow alert thakbe na. Success/info/error appropriate popup-e dekhabe. App compact ar consistent hobe, Binance dark/yellow identity thakbe, ar existing payment behavior unchanged thakbe.
