# Phase 0 app fixes (before deploying the security rules)

Companion to Draft PR #2 (`phase-0-security-rules`), which hardens
`database.rules.json` and adds the 28-case acceptance matrix in
`docs/phase-0-security-rules-test-matrix.md` on that branch.

**Deployment order matters:** these app fixes must merge, build, and reach
devices **before** the PR #2 rules are deployed. Deploying the rules first
would break new-store registration, employee invites, and cashier
login/refresh. Rules deployment additionally waits for the full 28-case
matrix to pass in the Firebase emulator or a separate test project.

## Fixed in app code here

1. **Email verification flow.** Creating a store, creating the
   `Kasebo_Users` record, and claiming an employee invite now require a
   verified email. The app creates/signs in the account, sends (or re-sends)
   the verification link while unverified, and only writes after
   `reload()` + forced ID-token refresh (`getIdToken(true)`), so the
   `email_verified` claim the rules read is current. Pressing the same
   create/join button again with the same email/password (and invite token)
   re-sends the link before verification and completes the operation after
   it; an account created by the attempt is not deleted merely because
   verification is pending. Existing store members' day-to-day work is not
   gated on verification, and a denied legacy-record migration no longer
   locks an existing owner out of login.
2. **48-hour invites.** Every invite creation path uses one
   `INVITE_TTL_MS = 48h` constant for both `employeeInvites/$token` and
   `Kasebo_InviteIndex/$token`; the employees UI states the 48-hour
   validity. Invites created before deployment remain claimable until their
   stored expiry.
3. **Role-scoped member fetch.** `loadMemberScopedStore` receives the
   server-read role. Cashiers fetch only `products`/`sales`/`customers` —
   `expenses`/`totalCash`/`totalProfit` are not requested at all — and a
   denied/skipped financial read never fails the whole load. Cashier
   financial totals default to 0/empty, are never synthesized from sales,
   and the dashboard hides the financial card and daily-profit row for
   cashiers instead of presenting fabricated totals. An unknown/blank role
   is treated as least-privilege, never admin.
4. **Per-node member listeners.** Members no longer listen at the store
   root (owner-only read). Listeners attach only to nodes the role may read
   (`products`, `sales`, `customers`, `members/$uid`, plus
   `expenses`/`totalCash`/`totalProfit` for active admins only), are stored
   in `scopedStoreListeners` for removal on store switch/logout, and only
   schedule the existing debounced, request-coalesced, role-scoped refetch.
   Loss of the membership record or a core node
   (`members/$uid`/`products`/`sales`/`customers`) ends the session instead
   of silently keeping stale data; a denied financial node (e.g. after
   demotion) refetches under the current role.
5. **Static-review hardening.** Invite claim checks the existing
   `Kasebo_Users/$uid` record first and never overwrites another store's
   pointer (same-store active membership with the invited role completes
   idempotently); owner registration treats a failed existing-record read
   as an abort, not as "no record"; owner email is lowercased consistently.
   Realtime start callbacks are generation-guarded so a previous
   store/user session cannot attach listeners or clear a newer session,
   and stopping sync removes every stored listener even when
   `activeStoreId` is blank. The local session role is synced from the
   server role on fetch and on membership changes, rebuilding listener
   scope on demotion/promotion without re-login. Fetch results re-check
   store/user identity before being applied or persisted locally.

## Still required before merge/deploy decisions

- Build the app and run it (not done for this change set).
- Run the 28-case matrix from PR #2 in the Firebase emulator or a separate
  test project with owner / active admin / active cashier / revoked member /
  unverified / non-member / second-store accounts; record pass/fail per row.
- Manual app checks on a test project with PR #2 rules deployed there:
  new-store registration through verification (including closing the app
  while pending and resuming), employee join through verification before
  the 48-hour invite expires, cashier login/refresh/realtime updates with
  no permission errors, admin financial data still loading, member
  revocation during an active session, and store switching without
  cross-store listener leakage.
- Only then: merge order is app fixes first, distribute, then PR #2 rules
  to the test project, re-test, then production with backup/rollback ready.
  Merging either PR does not by itself deploy Firebase rules.

## Known limitations (Phase 1)

- `purchasePrice` remains inside the cashier-readable product object, and
  per-sale `profit` remains in member-readable `sales`; hiding both needs
  the data-model split / server-side checkout work.
- A cashier can still set `stockQuantity` to any non-negative value and
  create sales/debt records with forged amounts (create-only) until the
  server-side atomic checkout lands.
- Admin checkout via the store-root transaction and owner-only daily reset
  are unchanged.
- The invite clock keeps running while email verification is pending; an
  invite that expires during verification needs a fresh invite from the
  store owner, which the same verified account can then claim.
