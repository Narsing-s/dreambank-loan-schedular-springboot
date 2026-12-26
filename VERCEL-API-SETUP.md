# DreamBank Vercel API setup

The dashboard remains in `web/`. Vercel Node.js Functions in `api/` use the existing Snowflake connection.

## Required Vercel Production environment variables

- `SNOWFLAKE_ACCOUNT`, `SNOWFLAKE_USER`, `SNOWFLAKE_PASSWORD`
- `SNOWFLAKE_WAREHOUSE` (default `COMPUTE_WH`)
- `SNOWFLAKE_DATABASE` (default `MYDATABASE`)
- `SNOWFLAKE_SCHEMA` (default `PUBLIC`)
- `ADMIN_USERNAME`
- `ADMIN_PASSWORD` (minimum 16 characters)

## Automatic email notifications using Gmail SMTP

When the dashboard's **Process active customers** action creates a new offer in Snowflake, the API sends an email to that customer's `EMAIL` address using Gmail SMTP. Existing active offers are skipped. Email delivery is server-side; Gmail credentials are never sent to the browser.

Add these Vercel environment variables, scoped to **Production**:

- `MAIL_ENABLED` = `true`
- `MAIL_HOST` = `smtp.gmail.com`
- `MAIL_PORT` = `465`
- `MAIL_SECURE` = `true`
- `MAIL_USERNAME` = your Gmail address
- `MAIL_PASSWORD` = your Google **App Password** (not your normal Gmail password)
- `MAIL_FROM` = your Gmail address (optional; defaults to `MAIL_USERNAME`)

For Gmail, enable 2-Step Verification on the Google account and create an App Password in Google Account security settings. Use that 16-character App Password as `MAIL_PASSWORD`. Do not commit it, paste it into chat, or put it in dashboard JavaScript. If Google Workspace administrator policy blocks App Passwords, SMTP AUTH may need to be enabled by the administrator or an approved relay used.

After saving the variables, redeploy the Vercel Production deployment. The process API response includes `emailsSent`, `emailsFailed`, and `emailsSkipped`; email attempts are recorded in `EMAIL_HISTORY` using the existing six-value positional layout.

**Important:** The Vercel API sends emails when the admin runs processing from the UI and a new offer is inserted. It does not independently poll Snowflake or run a background schedule. Existing offers are not re-emailed. Use synthetic customer data or recipients who have consented to receive these notifications. The email labels the offer indicative and subject to verification, not final approval.

## Safe test sequence

1. Confirm `GET /api/health` returns healthy.
2. Confirm `GET /api/health/db` returns connected.
3. Sign in to the dashboard as admin.
4. Use one synthetic customer with an email address you control and no existing active offer of that loan type.
5. Run **Process active customers** and confirm the dashboard reports `emailsSent: 1`; check the inbox and `EMAIL_HISTORY`.

Optional: `APP_CORS_ALLOWED_ORIGIN_PATTERNS` defaults to the GitHub Pages dashboard origin. Keep all credentials in Vercel Production environment variables.
