# DreamBank 360 — Delivery Roadmap

## Upgrade principles

- Preserve the existing Spring Boot application, API routes, Snowflake connection, table names and deployed dashboard.
- Make additive changes; do not rename, drop or rewrite existing customer/offer/email-history data.
- Keep existing business rules unchanged until a separately reviewed policy change is agreed.
- Do not use real customer data for portfolio demonstrations.
- Keep scheduler and outbound notification features disabled by default.
- Add tests and verify the complete flow before merging a phase into `main`.

## Target architecture

```text
Operations Dashboard / Customer Portal
                 |
        Spring Boot REST API
                 |
   +-------------+----------------+
   |             |                |
Loan Intelligence  Loan Lifecycle  Operations
   |             |                |
   +-------------+----------------+
                 |
       Existing Snowflake DB
                 |
       Notification Outbox
       Email / SMS / WhatsApp
```

The diagram is the target design. Components are introduced incrementally; it does not imply that every box is already implemented.

## Phase 1 — Explainable recommendation preview (implemented on feature branch)

Endpoint:

```http
GET /api/loan-recommendations/preview?accountNumber={accountNumber}
Authorization: Basic <admin credentials>
```

Behavior:
- Reads one customer from the existing `BANK_CUSTOMER_DATA` table.
- Reuses the existing three balance bands and offer terms.
- Returns a rule code and human-readable explanation.
- Does not create a `LOAN_OFFERS` row or send a notification.
- Returns 404 when the account is not found.
- Leaves all existing endpoints and Snowflake tables intact.

This preview is deliberately not represented as a credit score or underwriting approval.

## Phase 2 — Foundation and controls

- Add regression tests for protected endpoints and health endpoint access.
- Add request validation and consistent error responses.
- Add correlation IDs to API and processing logs.
- Introduce additive database migrations only after inspecting the actual Snowflake schema.
- Add an API contract test suite.

## Phase 3 — Loan intelligence

- Externalize demo rule thresholds to versioned configuration.
- Add reason codes and decision snapshots.
- Introduce income, liabilities and repayment inputs only with verified source, consent and clear data ownership.
- Distinguish recommendation, pre-qualification and formal underwriting statuses.

## Phase 4 — Loan lifecycle (application foundation implemented in Phase 3)

- Add explicit state transitions and permitted transition rules.
- Capture reviewer, timestamps and reason for approval/rejection.
- Track acceptance, disbursement, repayments, arrears and closure.
- Preserve the existing `LOAN_OFFERS` records; new lifecycle data should use additive tables.

## Phase 5 — Audit and notifications

- Add append-only audit events for sensitive operations.
- Add customer notification preferences and consent evidence.
- Add an outbox with delivery state, attempts, retry schedule and provider response metadata.
- Avoid duplicate delivery using stable event/idempotency keys.

## Phase 6 — Scheduler operations

- Record each scheduler run, start/end time, counts and failure details.
- Prevent overlapping runs using a lock strategy suitable for the chosen hosting runtime.
- Make retries idempotent.
- Expose read-only run history and health indicators in the existing dashboard.

## Phase 7 — Customer experience and analytics

- Add customer-scoped access (not shared admin credentials).
- Add loan offer and repayment views.
- Add portfolio metrics, filters and export controls with appropriate authorization.

## Verification gate for every phase

1. Compile with Java 17 and run `mvn --batch-mode --no-transfer-progress clean verify`.
2. Review the changed-file diff.
3. Verify API behavior using synthetic records.
4. Verify that no secrets or real customer data enter Git.
5. Verify that the existing dashboard deployment workflow is unchanged.
6. Merge to `main` only after CI is green and the migration/configuration impact is understood.
