# PocketPay Android V1.0.1 update

## Lokkhyo

Android app-ke V1.0.1-e newa: nijer logo ar notun design, app-er bhitor thekei update, QR/link dilei auto preview, Binance-style full screen payment success, history-te hold-tap menu, ar receive-er limit bad. Binance request age-r motoi shudhu phone theke direct jabe; kono relay, proxy ba server function jog hobe na.

## Ekhon ja ache (check kora)

- App version `1.0.0`; GitHub Actions shudhu `pocketpay-android-debug` name-e ekta zip artifact dey, kono Release toiri kore na.
- Pay chaple record age `PENDING` hoye save hoy; Binance-er uttor `SUCCESS` na hole seta `PENDING`-i theke jay.
- Receive QR toirir age-o 50/100 limit check hoy.
- History theke kono record mocha jay na (database-e delete-er onumoti nei).
- Send page-e alada "Preview" button ache; paste button nei.
- `Pocket_Pay.zip`-e nirdesh ar 10-ta asset-er nam ache (app-icon, header-dark, header-light, icon 48/192/512/1024, loader, mark, Pocket Pay Logo). Archive-er shesh ongsho missing, kintu 10-ta asset-i puro ar thik ache (checksum mile).

## 1. APK-er nam ar GitHub Release

- Actions-er output hobe shorashori `pocketpay_vX.X.X_release.apk` (zip noy), ar proti notun version-e GitHub-e ekta Release toiri hobe jekhane APK-ta attach thakbe.
- Version number ek jaygay thakbe; seta barale-i notun Release hobe. Eki version dui bar release hobe na.
- Protibar eki signing key diye APK sign hobe — na hole phone purono app-er upor notun APK install korte dey na. Key-ta GitHub repository-r secret-e thakbe, code-e noy.

## 2. App-er bhitor theke update

- App khulle GitHub-er latest Release check hobe (public repo, kono token lagbe na). Notun version thakle popup: version, "Update" ar "Later".
- Update chaple APK download hobe four-dot loader soho, tarpor Android-er install screen khulbe.
- "Install unknown apps" permission na thakle age bujhiye seta-r setting-e niye jabe, fire ashle install cholbe.
- Shudhu nirdisto GitHub address theke download; check fail hole app shadharon bhabe cholbe, payment atkabe na.
- Settings-e "Check for update" ar bortoman version dekhabe.

## 3. Notun design ar brand asset

Dui reference site khule dekha hoyeche: Vault (`https://1onecloud.com`, test account diye bhitorer Home, Files, Notes, Vault, Settings screen) ar Seloku (`https://seloku.lovable.app`). Vault-i mul reference.

Vault theke ja newa hobe:

- Pray-kalo background, tar upor shamanyo halka card; card-e 1px shukkho border, choto-majhari gol kona, chhaya nei.
- Proti page-er upore: gol-kona icon tile + boro title + niche choto subtitle (jemon "Settings — Account, appearance and security").
- Section-er nam choto, boro hater okkhor, faka letter spacing-e (OVERVIEW, QUICK ACTIONS).
- Settings: upore account card (logo, email, status badge), tarpor ek card-er bhitor list — proti row-te icon tile, title, choto bornona, dan pashe chevron; row tap korle alada sub-page khule. Niche lal outline "Sign out".
- Quick actions: card-er bhitor outline button, icon + lekha.
- Nicher navigation: icon + choto label; active tab-er upore choto rong-in dag.
- Loading-e card-er akar-er skeleton; message upore choto toast (icon + lekha + bondho).
- Login: majhe logo, "Sign in" title, choto subtitle, label-soho input, pura-chowra button, niche link.

Seloku theke: gol-kona border-ola icon button ar porishkar, faka spacing.

PocketPay-er nijer brand:

- Vault-er nil accent-er jaygay apnar logo-r holud `#ffbf19`; background logo-r `#0d1017`-er kachakachi dark. Font Manrope (logo-r font).
- Zip-er 10-ta asset-i thik ache (jachai kora): app icon → phone-er launcher icon; `header-dark`/`header-light` → login ar Home-er upore; `mark` → account card ar receipt; `loader.svg` (ghurnto ring-er majhe logo) → screen loader. Button ar data loading-e four-dot loader thakbe.
- Settings bhag hobe: Binance keys, Limits, Update, About — proti-ta alada sub-page.
- Age-r niyom thakbe: nicher icon navigation, popup feedback, skeleton, chorano text noy.

## 4. Send: auto preview ar paste

- QR chobi upload korle porar sathe sathe preview load hobe.
- Link paste ba type korle-o nije theke preview load hobe (type shesh hole, protiti okkhor-e noy).
- Input box-er dan pashe Paste icon — chaple clipboard theke link boshbe ar preview shuru hobe.
- "Preview" button bad. Link bodlale purono preview muche jabe; shudhu shesh link-er uttor dekhabe.

## 5. Send-er status ar full screen success

- Pay chaple Binance `SUCCESS` dile record shorashori **Paid**. Onno je kono uttor ba error-e **Failed**. Send kokhono Pending dekhabe na.
- Pay cholar somoy record-ta ekta bhitorer "processing" obosthay thakbe (history-te dekhabe na, kintu ajker limit-e dhora hobe); uttor ashle Paid ba Failed hobe. App majhpothe bondho hole porer bar khulle seta Failed hoye jabe.
- Paid hole Binance-style full screen: majhe sobuj tick, boro kore koto USDT paid holo, niche receiver, payment ID, somoy, ar "Done" button.
- Failed hole error popup, karon soho.
- Pending shudhu Receive request-er jonno thakbe.

Jana jhuki: internet kete giye Binance-er uttor na ashle record Failed hobe, jodio taka chole giye thakte pare. Popup-e "Binance history check korun" bola thakbe; auto retry hobe na.

## 6. History: hold-tap menu

Kono record-e hold korle menu:

- **Delete** — shudhu Pending ba Failed record-e; confirm-er por permanently muche jabe. Paid record-e Delete option-i thakbe na, ar database-o Paid mocha reject korbe.
- **Download as PNG** — receipt chobi phone-er Downloads-e.
- **Download as PDF** — eki receipt PDF hishebe.
- **Share** — receipt onno app-e pathano.

Receipt-e: logo, Sent/Received, amount, status, receiver/note, payment ID, tarikh-somoy.

## 7. Receive-e kono limit nei

- Receive QR/link toirite 50/100 check bad; shudhu thik amount (0-r beshi, 2 doshomik) lagbe.
- Send-er limit age-r motoi: 50 USDT proti payment, 100 USDT proti din (UTC).
- Home-er limit summary shudhu Send-er kotha bolbe.

## Ja bodlabe na

- Binance call phone theke direct HTTPS; no relay/proxy/worker; redirect ar auto retry nei.
- Sign-in, "Import from my account", key phone-e encrypted rakha.
- Original preview diye pay; atke thaka record notun payment block kore na.
- Web app-er page ar tar limit-er niyom.

## Technical details

- **Workflow** (`.github/workflows/android-apk.yml`): `assembleRelease`, signing config env theke (keystore base64 + password GitHub secret), output rename `pocketpay_v${versionName}_release.apk`, `contents: write`, tag `v${versionName}` na thakle `gh release create`; PR-e shudhu test + build, release noy. Keystore toiri kore secret set kora GitHub connection diye cheshta; scope na dile owner-ke 4-ta secret boshate bola hobe.
- **Prothom install**: V1.0.1-er signature age-r debug build theke alada, tai ekbar purono app uninstall kore install korte hobe (phone-er saved key muche jabe; "Import from my account" diye abar ana jabe). Er por theke update app-er bhitor thekei.
- **Updater**: `UpdateClient.kt` — `api.github.com/repos/0mdmiraj1-dev/binance-pay-pocket/releases/latest`, version compare `PaymentRules`-er moto pure helper-e (unit test), asset nam pattern match, download host allowlist (github.com / objects.githubusercontent.com / release-assets.githubusercontent.com), app cache-e save, `FileProvider` + `ACTION_VIEW`, manifest-e `REQUEST_INSTALL_PACKAGES`, `canRequestPackageInstalls()` check. Binance client theke alada OkHttp instance.
- **Status**: `PaymentRules.sendStatus(raw)` → `PAID` shudhu SUCCESS/PAID/COMPLETED-e, baki `FAILED`; reserve `INITIAL` status-e; `syncJournal` INITIAL/ID-chara record FAILED kore; Orders list `INITIAL` filter kore. Receive-er `status()` mapping unchanged.
- **Database migration**: `payments`-e DELETE policy `auth.uid() = user_id AND status IN ('PENDING','FAILED','EXPIRED','CANCELED')` ar `GRANT DELETE ... TO authenticated`. Onno kono schema change nei.
- **History menu**: `combinedClickable` long-press → bottom sheet; receipt `Canvas` → Bitmap (PNG) ar `PdfDocument` (PDF); `MediaStore.Downloads` (API 29+), API 26–28-e app files + share; Share `FileProvider` diye.
- **Auto preview**: debounce ~500ms, link pattern check, operation ID diye latest-wins; QR decode-er por direct `preview()`.
- **Assets**: SVG → Android vector drawable, PNG → mipmap/adaptive icon; `loader.svg` screen loader hishebe Compose-e ghurnto arc + mark, animation off hole static; `FourDots` button/data loading-e. Manrope font (OFL license soho) app-e bundle.
- **Theme**: dark scheme — background `#0d1017`-bhittik, card halka, 1px outline border, primary `#ffbf19`, radius ~12dp; `PageHeader`, `SectionLabel`, `SettingsRow`, top toast helper `PocketUi.kt`-e; Settings sub-page state saveable.
- **Files**: `PocketUi.kt` (theme/helper), `PocketScreens.kt` (screen), notun `UpdateClient.kt`, `Receipt.kt`; `AppModel.kt`, `PaymentRules.kt`, `CloudClient.kt` (delete), `build.gradle.kts` (version 1.0.1, signing), `AndroidManifest.xml`, `android/README.md`, `AGENTS.md`.
- **Tests**: send status mapping (SUCCESS→PAID, onno→FAILED, kokhono PENDING noy), receive-e limit nei / send-e ache, delete shudhu Pending/Failed, version compare, release asset nam.

## Jachai ar delivery

- Unit test, release APK build, lint, signature verify.
- Database-e Paid record delete reject hoy ar Failed delete hoy — query diye check.
- GitHub-e push-er por Actions run ar Release-e `pocketpay_v1.0.1_release.apk` ache kina dekha.
- Emulator nei, tai design, update install, full screen success ar receipt download apnar phone-e dekhte hobe.

## Optional ideas

- Web app-er Receive theke-o limit tola (ekhon web-e server-e limit check hoy).
- Database-e Paid record-er status bodlano bondho kora, jate limit-er hisab aro shokto hoy.
