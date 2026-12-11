# Current work

- Done: prepared separate Kotlin Android source and APK workflow; web application files are unchanged.
- Done: opened https://github.com/0mdmiraj1-dev/binance-pay-pocket/pull/1.
- Done: the exact Android source passed 16 tests, APK compilation, signature verification and lint (zero errors); existing web tests also pass.
- Waiting on GitHub Actions: the corrected PR build is compiling; APK artifact pending at https://github.com/0mdmiraj1-dev/binance-pay-pocket/actions/runs/48777252684.
- Waiting on owner: install the APK and exercise sign-in and a small Binance payment on the owner's authorized Android network.
- Done: Android Settings "Import from my account" copies the saved web keys to the phone through a signed-in HTTPS endpoint.
- Waiting on owner: publish the web app so the import endpoint is live, then install the new APK from GitHub Actions.
- In progress: Android Send now confirms the original QR preview instead of parsing the QR a second time and rejecting a fresh checkout ID; Android tests and APK build pending.
