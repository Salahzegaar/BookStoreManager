# Phase 0 security rules — test matrix

Draft rules only. **Do not deploy these rules to the production Firebase project
until the app-side blockers below are done and every row passes in the Firebase
emulator or a separate test project.**

## App-side blockers before deployment

1. **Email verification flow.** The current app creates the Firebase Auth
   account and immediately writes the store/member records, and never sends a
   verification email. These rules require `email_verified == true` to create a
   store, create the `Kasebo_Users` record, or claim an invite, so new-store
   registration and employee invite registration will fail until the app sends
   verification, waits for the user to verify, and refreshes the ID token
   before writing. Existing stores/members are not locked out of day-to-day
   writes by this change.
2. **48-hour invites.** The current app creates invites with a 7-day expiry
   (`EmployeeAuthService`). These rules cap newly created invites at 48 hours
   (+5 minutes clock skew), so invite creation will fail until the app expiry
   is changed to 48 hours. Invites created before deployment can still be
   claimed until their stored expiry.
3. **Cashier data fetch.** `loadMemberScopedStore` reads `expenses`,
   `totalCash`, and `totalProfit` for admins and cashiers, and throws if the
   expenses read fails. Cashiers are now denied those nodes, so the fetch must
   become role-scoped (skip/ignore denied financial nodes for cashiers) before
   deployment, or cashier login/refresh will fail.
4. **Member realtime listener.** Members attach a listener at the store root,
   but the store root is readable only by the owner (unchanged). Member
   realtime sync already depends on fixing this in the app; these rules do not
   grant members root read, because that would expose every node.

## Known limitations (Phase 1, not fixed by rules alone)

- `purchasePrice` lives inside the product object the POS must read, so a
  cashier can still read it via the API. Hiding it requires splitting product
  data into a cashier-visible node and an owner/admin-only cost node.
- `sales` records (including `profit`) and `checkoutOperations` totals remain
  readable by active members because the current cashier fetch/invoice flow
  reads them. Hiding `totalProfit`/`expenses` does not hide per-sale profit.
- A cashier can still set `stockQuantity` to any non-negative value (only that
  field, no delete, no other field changes). Rules cannot distinguish a sale
  decrement, a rollback increment, and tampering in the current client flow;
  that needs the Phase 1 server-side atomic checkout.
- A cashier can still create sales/checkout/customer-debt records with forged
  amounts (create-only, cannot edit or delete existing ones). Binding amounts
  to products/prices/stock needs the Phase 1 server-side checkout.
- `Kasebo_InviteIndex/$token` remains publicly readable because the current
  invite flow looks the token up before authentication. It contains only
  `storeId`, the SHA-256 `emailKey`, status, and expiry; the token itself is
  the lookup secret. Claim writes now require a verified matching email,
  pending status, and unexpired invite.
- Admin checkout still uses the store-root transaction, which only the owner
  may write (unchanged). Granting admins store-root write would grant every
  child node, so admin checkout stays broken until Phase 1 unifies checkout.
- Daily reset (`resetDailyDataAsync`) deletes `sales`/`checkoutOperations`
  collections, which only the owner can do via store-root write (unchanged).

## Acceptance matrix (emulator / test project)

Accounts: owner, active admin, active cashier, inactive/revoked member,
unverified user, non-member, owner of a second store.

| # | Action | Expected |
|---|---|---|
| 1 | Unverified user creates store + `Kasebo_Users` | Denied |
| 2 | Verified user creates store + `Kasebo_Users` | Allowed |
| 3 | Cashier deletes a product | Denied |
| 4 | Cashier changes product price/name/barcode/purchasePrice | Denied |
| 5 | Cashier changes only `stockQuantity` (sale decrement and rollback increment) | Allowed, stock stays >= 0 |
| 6 | Cashier sets negative stock | Denied |
| 7 | Inactive admin/cashier writes products, sales, expenses, invites | Denied |
| 8 | Cashier reads `expenses`, `totalCash`, `totalProfit`, `archives` | Denied |
| 9 | Active admin reads `expenses`, `totalCash`, `totalProfit` | Allowed |
| 10 | Cashier creates sale/checkout/customer record | Allowed (create-only) |
| 11 | Cashier edits or deletes existing sale/checkout/customer record | Denied |
| 12 | Admin creates `admin` invite | Denied |
| 13 | Admin creates `cashier` invite (48h expiry) | Allowed |
| 14 | Owner creates `admin` invite (48h expiry) | Allowed |
| 15 | Invite created with >48h expiry | Denied |
| 16 | Unverified or wrong-email user claims invite | Denied |
| 17 | Verified matching-email user claims pending unexpired invite (full multi-path claim) | Allowed, role matches invite |
| 18 | Claim expired, claimed, or deleted invite | Denied |
| 19 | Non-invitee flips invite/index/global-index status to `claimed` | Denied |
| 20 | Owner edits member role/active, then deletes member | Allowed |
| 21 | Owner root-transaction checkout with existing members/invites/sales present | Allowed |
| 22 | Member of store A reads/writes store B nodes | Denied |
| 23 | Non-member reads products/sales/customers/expenses | Denied |
| 24 | Cashier POS sale end-to-end (stock decrement, sale + checkout create) | Allowed |
| 25 | Owner POS sale end-to-end | Allowed |
| 26 | Admin product/customer/expense merge sync | Allowed |
| 27 | Owner daily reset | Allowed |
| 28 | Cashier fetch after role-scoped fetch fix (blocker 3) | Allowed without financial nodes |

Record pass/fail per row with the exact account and path used. Any failure in
rows 1, 3, 4, 6-8, 11, 12, 15-20, or 22-23 blocks deployment.
