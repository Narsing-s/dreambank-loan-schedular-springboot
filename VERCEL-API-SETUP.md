# DreamBank Vercel API setup

The existing dashboard remains in `web/`. The Vercel Node.js Functions in `api/` use the existing Snowflake connection.

## Required Vercel Production environment variables

- `SNOWFLAKE_ACCOUNT`, `SNOWFLAKE_USER`, `SNOWFLAKE_PASSWORD`
- `SNOWFLAKE_WAREHOUSE` (default `COMPUTE_WH`)
- `SNOWFLAKE_DATABASE` (default `MYDATABASE`)
- `SNOWFLAKE_SCHEMA` (default `PUBLIC`)
- `ADMIN_USERNAME`
- `ADMIN_PASSWORD` (minimum 16 characters)

## Automatic email notifications

The dashboard's existing **Process active customers** action creates missing offers in Snowflake. After each new offer is inserted successfully, the API sends one transactional email to that customer's `EMAIL` address. Existing active offers are skipped and are not emailed again. A Resend idempotency key based on the offer ID protects provider retries.

Configure these variables in Vercel → Project → Settings → Environment Variables, scoped to **Production**:

- `MAIL_ENABLED` = `true`
- `RESEND_API_KEY` = your Resend **Sending access** API key
- `MAIL_FROM` = a sender address permitted by Resend (for initial testing, `DreamBank <onboarding@resend.dev>` (Resend restricts this sender to your own Resend account email); for customer recipients, verify a domain in Resend and use a sender on that domain)

After saving the variables, redeploy Production. Keep the API key server-side; never add it to dashboard JavaScript or GitHub.

Resend's free tier currently lists 3,000 emails/month and 100/day. Provider limits and sender verification rules apply: https://resend.com/pricing and https://resend.com/docs/dashboard/api-keys/permissions.

The process API response includes `emailsSent`, `emailsFailed`, and `emailsSkipped`; the dashboard displays these counts. Attempts are written to the existing `EMAIL_HISTORY` table using its six-value positional layout. Email delivery failures do not roll back an offer already inserted in Snowflake.

**Important:** this Vercel API sends emails only when the admin runs processing from the UI; it does not run a background hourly scheduler on Vercel. Use synthetic data for testing and send only to recipients who have consented to receive the notification. The email clearly describes the offer as indicative and subject to verification, not as final loan approval.

## Safe test sequence

1. `GET /api/health` checks that the function is deployed.
2. `GET /api/health/db` checks Snowflake connectivity.
3. `GET /api/loan-offers` requires HTTP Basic admin authentication.
4. Run processing from the dashboard with one synthetic customer whose email you control.
5. Confirm the process summary reports one email sent and check the inbox and `EMAIL_HISTORY`.

Optional: `APP_CORS_ALLOWED_ORIGIN_PATTERNS` defaults to the GitHub Pages dashboard origin. Never commit credentials or expose them in browser JavaScript.
