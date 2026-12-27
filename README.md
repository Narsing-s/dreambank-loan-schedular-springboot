# Dream Bank Loan Scheduler — Spring Boot

Java 17 / Spring Boot conversion of the original MuleSoft project:
https://github.com/Narsing-s/dreambank-loan-schedular

## Features carried over
- Scheduled processing of ACTIVE customers from Snowflake.
- Same balance-to-loan mapping and offer values as the Mule application.
- Duplicate ACTIVE offer check by account number and loan type.
- Insert into LOAN_OFFERS with ACTIVE status and one-month expiry.
- HTML email, Amazon SNS SMS and optional UltraMsg WhatsApp notifications.
- EMAIL_HISTORY audit record.
- REST endpoints to view offers and manually trigger processing.
- Scheduler and external notifications disabled by default for safe first run.

> This is a portfolio/demo implementation. Loan values are not real underwriting policy. Use synthetic data only.

## Technology
Java 17, Spring Boot 3.4, Spring JDBC, Snowflake JDBC, Spring Mail, AWS SDK v2 SNS, RestClient, Maven.

## Run locally
1. Install JDK 17 and Maven 3.9+.
2. Copy `.env.example` to `.env` and set Snowflake account/user/password and database details.
3. Export the variables in your shell (Spring Boot does not automatically load a plain .env file).
4. Start the application:

```bash
mvn clean test
mvn spring-boot:run
```

The API listens on http://localhost:8080.

## API
| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/api/loan-offers` | List all offers |
| GET | `/api/loan-offers?accountNumber=...&status=ACTIVE` | Filter offers |
| POST | `/api/loan-offers/process` | Manually process active customers |
| GET | `/api/loan-recommendations/preview?accountNumber=...` | Preview the existing balance-band recommendation and its explanation (no offer is created) |
| POST | `/api/loan-applications` | Submit an application against an active offer |
| GET | `/api/loan-applications?accountNumber=...` | List applications (optionally by account) |
| POST | `/api/loan-applications/{applicationId}/decision` | Admin approves or rejects a submitted application |
| POST | `/api/loan-applications/{applicationId}/accept` | Accept an approved application |
| GET | `/api/health` | Application status |

All endpoints under `/api/**` except `/api/health` require HTTP Basic admin authentication. Configure `ADMIN_USERNAME` and a unique `ADMIN_PASSWORD` of at least 16 characters. The API refuses to start without a valid admin password. Use HTTPS outside localhost.

## Snowflake configuration
Required environment variables:
- `SNOWFLAKE_ACCOUNT` — account identifier without `.snowflakecomputing.com`
- `SNOWFLAKE_USER`, `SNOWFLAKE_PASSWORD`
- `SNOWFLAKE_WAREHOUSE` (default COMPUTE_WH)
- `SNOWFLAKE_DATABASE` (default MYDATABASE)
- `SNOWFLAKE_SCHEMA` (default PUBLIC)
- `SNOWFLAKE_ROLE` (optional)

The implementation expects the source project's tables and column names:
- `BANK_CUSTOMER_DATA`: CUSTOMER_ID, FULLNAME, ACCOUNTNUMBER, EMAIL, MOBILENUMBER, BANKNAME, BALANCE, STATUS
- `LOAN_OFFERS`: OFFER_ID, ACCOUNTNUMBER, CUSTOMERID, LOAN_TYPE, OFFER_AMOUNT, INTEREST_RATE, TENURE, STATUS, CREATED_AT, EXPIRE_DATE
- `EMAIL_HISTORY`: six values in the same order used by the original Mule application (email ID, account number, email, subject, status, timestamp)

The EMAIL_HISTORY insert deliberately retains the original Mule flow's positional six-value insert so it does not assume a timestamp column name.

## Loan application lifecycle (DreamBank 360 Phase 3)\n\nBefore using the new application endpoints, review and run `database/migrations/V001__loan_application_lifecycle.sql` in the configured Snowflake database/schema (defaults: `MYDATABASE.PUBLIC`). The migration creates only the new `LOAN_APPLICATIONS` table; it does not alter the existing customer, offer or email-history tables. The migration is manual and is not run automatically by application startup.\n\nLifecycle: `SUBMITTED` → `APPROVED` or `REJECTED`; an approved application can move to `ACCEPTED`. Rejection requires a reason. Decision updates use a conditional status update so an application cannot be decided twice from the same state. The requested amount must be positive and cannot exceed the active offer amount. One open application per offer is checked before insertion; because Snowflake standard-table uniqueness constraints are not enforced and the check/insert are separate statements, concurrent duplicate submissions still require a future idempotency/serialization control before production use.\n\nAll these endpoints currently use the existing admin-only HTTP Basic policy. This is an operations/demo workflow, not a customer self-service or actual funds-disbursement system.\n\n## Notification configuration
Notifications are independently optional:
- Email: set MAIL_ENABLED=true and MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD, MAIL_FROM.
- SNS SMS: set SNS_ENABLED=true, AWS_REGION and configure AWS credentials using the standard AWS environment/role provider chain. Do not commit credentials.
- WhatsApp: set WHATSAPP_ENABLED=true, ULTRAMSG_BASE_URL, ULTRAMSG_INSTANCE_ID and ULTRAMSG_TOKEN.

The scheduler is disabled by default. Enable only after verifying test data, database permissions and notification settings with `SCHEDULER_ENABLED=true`. The manual process endpoint can be used for controlled testing.

## Twice-daily customer email notifications

The GitHub Actions workflow `.github/workflows/daily-customer-emails.yml` triggers at **09:00 and 17:00 Asia/Kolkata** each day. It calls the protected Spring Boot endpoint `POST /api/notifications/daily?slot=morning|evening`. The endpoint sends an offer reminder for each ACTIVE loan offer joined to an ACTIVE customer with a non-empty email address.

Before enabling delivery:
1. Verify that every selected recipient has explicitly consented to these recurring email notifications. The current source schema does not expose a per-customer email-consent field, so do not enable bulk sending to real customers until an approved consent filter/column is available.
2. Configure `MAIL_ENABLED=true`, `DAILY_EMAIL_ENABLED=true`, and the SMTP variables on the Spring Boot host.
3. Add GitHub repository Actions secrets: `DREAMBANK_API_URL` (backend root URL), `DREAMBANK_ADMIN_USERNAME`, and `DREAMBANK_ADMIN_PASSWORD`.
4. Test first with synthetic customer records and a controlled mailbox. The scheduled workflow can also be started manually from the Actions tab.

Each email subject includes the India-local date, morning/evening slot and offer ID. A successful matching entry in `EMAIL_HISTORY` prevents that offer from being sent twice in the same slot. Failed sends are recorded as FAILED and can be retried on a later workflow run. The workflow is separate from the in-process scheduler because the free Render web service can sleep; GitHub Actions provides the twice-daily trigger, but scheduled workflow start times can be delayed by GitHub.

The endpoint is admin-authenticated. Email delivery remains disabled by default and will not begin until the host environment variables and GitHub Actions secrets are configured. This is a demo workflow, not a production banking notification service.

## Business rules
| Balance | Loan type | Amount | Rate | Tenure |
|---:|---|---:|---:|---:|
| >= ₹500,000 | HOME LOAN | ₹5,000,000 | 8.25% | 240 months |
| >= ₹200,000 | CAR LOAN | ₹1,000,000 | 9.25% | 84 months |
| < ₹200,000 | PERSONAL LOAN | ₹200,000 | 11.50% | 60 months |

## Important production hardening
- Add authentication/authorization to manual processing and offer-query endpoints.
- Add database uniqueness protection for one active offer per account and loan type (with a transaction-safe strategy).
- Confirm EMAIL_HISTORY physical column names and email/SMS/WhatsApp delivery requirements.
- Add retry/outbox handling for notifications and idempotency for scheduler runs.
- Use a secrets manager and TLS; never commit credentials or real customer data.

## Operations dashboard
A responsive static dashboard is included in `web/`:
- Offer summary cards and searchable/filterable offer table.
- API connectivity indicator and configurable Spring Boot API base URL.
- Manual processing control with a confirmation prompt and processing summary.

Deploy the dashboard to GitHub Pages using `.github/workflows/deploy-dashboard.yml` (enable Settings > Pages > Build and deployment > GitHub Actions). The dashboard URL is `https://narsing-s.github.io/dreambank-loan-schedular-springboot/`. It includes an admin sign-in form and keeps credentials in tab memory only. Set the API URL to the deployed Spring Boot service. The backend CORS default allows `https://narsing-s.github.io`; override with `APP_CORS_ALLOWED_ORIGIN_PATTERNS`.

**Security note:** the first admin access gate is now implemented with stateless HTTP Basic authentication and BCrypt password hashing. This is suitable for a restricted demo, not banking-grade production identity. Before real customer data, add MFA/SSO, rate limiting, audit trails, monitoring, database least-privilege credentials and a security review. The dashboard's manual processing button writes to Snowflake.

## Hosting and availability
The dashboard can be hosted free on GitHub Pages. The Spring Boot API has a Render Free Docker blueprint (`render.yaml`); Render free services sleep after 15 minutes without inbound traffic and may take about a minute to wake. This is for testing/demo only, not guaranteed 24/7 service. Keep `SCHEDULER_ENABLED=false` and notifications disabled until Snowflake access, customer test data and notification behavior are validated. See [Free hosting deployment](docs/FREE-HOSTING-DEPLOYMENT.md).


## DreamBank 360 evolution

### Phase 2 — Request traceability

- Each HTTP request receives an `X-Correlation-ID` response header.
- A safe caller-provided ID (1–64 letters, digits, dots, underscores or hyphens) is retained; unsafe or missing values are replaced with a generated UUID.
- The ID is added to the SLF4J MDC for request-scoped logs and removed after request completion to avoid thread-pool leakage.
- Log level output includes the correlation ID.


DreamBank 360 is being delivered incrementally on a feature branch so the existing `main` deployment and current database remain untouched until each phase is reviewed and verified.

### Phase 1 — Explainable loan recommendation preview

- Adds `GET /api/loan-recommendations/preview?accountNumber=...`.
- Reads the customer from the existing `BANK_CUSTOMER_DATA` table.
- Returns a stable rule code, recommended demo product, indicative amount/rate/tenure, and a plain-language explanation.
- Preserves the existing balance thresholds and offer terms used by scheduled/manual offer generation.
- Does not insert a loan offer, send a notification, or change any existing Snowflake table.
- Unknown account numbers return HTTP 404; the endpoint is protected by the existing admin authentication policy.

**Important:** The balance-band mapping is a portfolio demonstration rule only. It is not a credit score, affordability check, pre-approval, or lending decision. Real underwriting needs verified income, liabilities, repayment history, customer consent, applicable policy controls and appropriate review.

### Planned phases

1. **Foundation and controls:** security regression tests, request validation, API contract tests, safe database change process and operational correlation IDs.
2. **Loan intelligence:** configurable policy rules, reason codes, customer-provided/verified affordability inputs and explainable decision history.
3. **Loan lifecycle:** review, approval, acceptance, disbursement, repayment tracking, closure, expiry and rejection transitions.
4. **Audit and notifications:** append-only operational audit records, consent-aware notification preferences and durable notification outbox/retry.
5. **Scheduler operations:** run history, idempotent processing, lock strategy, failure recovery and dashboard visibility.
6. **Customer experience and analytics:** customer self-service views, portfolio reporting and operational KPIs.

Every schema addition will be additive and delivered as a reviewed migration. Existing tables and columns will not be renamed or dropped as part of this upgrade. New features remain disabled or preview-only until their configuration and tests are complete.
