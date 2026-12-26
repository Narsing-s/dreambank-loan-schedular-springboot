# Vercel daily email notifications

The twice-daily GitHub Actions workflow calls the Vercel serverless route
`POST /api/notifications/daily?slot=morning|evening`. It does not call the Spring Boot controller and does not require Render.

## Vercel environment variables

Set these for the Production environment, then redeploy:

- `ADMIN_USERNAME`
- `ADMIN_PASSWORD` (at least 16 characters)
- `SNOWFLAKE_ACCOUNT`
- `SNOWFLAKE_USER`
- `SNOWFLAKE_PASSWORD`
- `SNOWFLAKE_WAREHOUSE` (optional)
- `SNOWFLAKE_DATABASE`
- `SNOWFLAKE_SCHEMA`
- `DAILY_EMAIL_ENABLED=false` initially; enable only after consent and SMTP tests
- `MAIL_ENABLED=false` initially; enable only after consent and SMTP tests
- `MAIL_HOST=smtp.gmail.com`
- `MAIL_PORT=465`
- `MAIL_USERNAME`
- `MAIL_PASSWORD` (Gmail App Password, never the normal Gmail password)
- `MAIL_FROM`

Never use a `NEXT_PUBLIC_` prefix for credentials.

## GitHub Actions secrets

Set repository Actions secrets:

- `DREAMBANK_API_URL=https://dreambank-loan-schedular-springboot.vercel.app` (origin only; no page path or fragment)
- `DREAMBANK_ADMIN_USERNAME` (same value as Vercel `ADMIN_USERNAME`)
- `DREAMBANK_ADMIN_PASSWORD` (same value as Vercel `ADMIN_PASSWORD`)

## Customer consent is required

Before any live sending, apply `database/enable-email-consent.sql` to the Snowflake database/schema that contains `BANK_CUSTOMER_DATA`. The new column defaults to FALSE. Only explicitly opted-in customers should be marked TRUE after the bank has recorded valid consent. Customers without consent are excluded.

Test with a synthetic customer and a controlled mailbox first. The endpoint returns counts; it does not expose recipient addresses. The subject contains the India-local date, slot and offer ID, and successful sends are checked against `EMAIL_HISTORY` to avoid repeating the same offer in the same slot.

The endpoint returns 503 when either email feature flag is disabled. Keep both disabled until configuration and consent are verified. This demo is not a production banking notification system.
