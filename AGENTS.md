<!-- LOVABLE:BEGIN -->
> [!IMPORTANT]
> This project is connected to [Lovable](https://lovable.dev). Avoid rewriting
> published git history — force pushing, or rebasing/amending/squashing commits
> that are already pushed — as it rewrites history on Lovable's side and the
> user will likely lose their project history.
>
> Commits you push to the connected branch sync back to Lovable and show up in
> the editor, so keep the branch in a working state.

## What Lovable manages

Rules outside this block are the project's own. Change the pieces below in
Lovable, not by hand. With the [Lovable MCP](https://mcp.lovable.dev)
connected, `send_message` asks Lovable to do it; otherwise ask the user to
use the editor.

- **Database.** Do not add or edit `supabase/migrations/` or `drizzle/`.
  Ask Lovable to change the schema.
- **Generated files.** Do not edit a file whose header says it is automatically
  generated.
- **AI gateway.** Keep model calls on Lovable's gateway, and keep
  `LOVABLE_API_KEY` out of browser code.
- **Connectors.** Lovable provides native connectors. `list_connectors` shows
  which are enabled; `add_connector` only returns the dashboard link. When a
  connector is enabled, calls go through the connector gateway and need
  `LOVABLE_API_KEY`. When Lovable does not provide one, users can bring their
  own key and store it in Secrets.
- **Secrets.** Lovable manages them. Do not put secret values in the repo.
<!-- LOVABLE:END -->

- Payment limits live in src/lib/limits.ts and are enforced server-side in createPayment; never trust client checks.
- Binance webhook never trusts its payload: it re-queries order status with our signed API call before updating.
- All outgoing Binance Pay calls use the shared request helper directly over HTTPS to bpay.binanceapi.com; preserve signed bodies and headers, reject redirects, and never send relay headers or use relay configuration, so credentials stay scoped to Binance.
- Keep the separate Android project under android/ in its GitHub pull request, independent of the web tooling, so web deployment stays unchanged.
- Android Binance networking must execute on-device with fixed HTTPS Binance hosts, no redirects, no proxy, and no automatic retries of payment confirmation, to prevent credential leaks and duplicate payments.
- Android credentials and auth sessions are stored in Android Keystore-encrypted private storage and never in CI; the phone never uploads keys, and may only download the owner's saved web keys through /api/public/android-credentials (bearer sign-in token verified in the handler, no CORS, no-store), because the owner chose account import.
- With direct device payments, local payment limits are advisory rather than tamper-proof or atomic across devices; do not claim Cloud records prove Binance settlement.
- An Android payment record left without a Binance payment ID must never block a new payment: it is cleared and marked failed in Cloud history instead (owner's explicit choice).
- Keep Android presentation helpers in PocketUi.kt and screens in PocketScreens.kt; use typed feedback events and operation IDs so UI loading/popups do not alter payment sequencing.
- Android send status: PAID on a Binance success answer, FAILED only on an explicit Binance failure (or no payment ID to check); any other answer is processing — the row stays INITIAL and status is re-read (never the payment re-sent) on a 120s poll and on later refreshes. PAID and INITIAL rows are undeletable (payments DELETE policy). Owner's rule after a processing payment was wrongly shown as failed.
- Android limits apply to sending only; receiving has no limit (owner's rule).
- Android releases are built by the workflow with the owner's signing key from repository secrets and published as GitHub Releases named by pocketpayVersion; the in-app updater downloads only from allowlisted GitHub hosts, so updates stay installable and untampered.
