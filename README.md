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
| GET | `/api/health` | Application status |

Manual processing requires a valid Snowflake connection. Protect this endpoint with authentication before exposing it outside a trusted development environment.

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

## Notification configuration
Notifications are independently optional:
- Email: set MAIL_ENABLED=true and MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD, MAIL_FROM.
- SNS SMS: set SNS_ENABLED=true, AWS_REGION and configure AWS credentials using the standard AWS environment/role provider chain. Do not commit credentials.
- WhatsApp: set WHATSAPP_ENABLED=true, ULTRAMSG_BASE_URL, ULTRAMSG_INSTANCE_ID and ULTRAMSG_TOKEN.

The scheduler is disabled by default. Enable only after verifying test data, database permissions and notification settings with `SCHEDULER_ENABLED=true`. The manual process endpoint can be used for controlled testing.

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

Open `web/index.html` locally, or deploy the `web` directory as a Vercel static site (the root `vercel.json` sets `web` as the output directory). Set the dashboard API URL to the deployed Spring Boot service. The backend allows local development origins and `https://*.vercel.app` by default; override with `APP_CORS_ALLOWED_ORIGIN_PATTERNS`.

**Security gate before public use:** the current API endpoints do not yet implement authentication. Do not expose the backend to the public internet or connect real customer data until authentication/authorization, rate limiting, audit logging, and production secrets management are implemented. The dashboard's manual processing button writes to Snowflake.

## Hosting and availability
The dashboard can be served as a free static site, but the Spring Boot API must run on a separate always-on compute service. Free backend instances commonly sleep when idle and are not suitable for an always-available production API. Keep `SCHEDULER_ENABLED=false` until deployment, database access, authentication and notification behavior are validated.
