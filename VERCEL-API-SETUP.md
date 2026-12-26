# DreamBank Vercel API setup

The existing dashboard stays in `web/`. The `api/` directory adds Vercel Node.js Functions.

## Required Vercel Environment Variables

Configure for Production (and Preview if you test previews), then redeploy:

- `SNOWFLAKE_ACCOUNT` — account identifier without the Snowflake domain
- `SNOWFLAKE_USER`
- `SNOWFLAKE_PASSWORD`
- `SNOWFLAKE_WAREHOUSE` (default `COMPUTE_WH`)
- `SNOWFLAKE_DATABASE` (default `MYDATABASE`)
- `SNOWFLAKE_SCHEMA` (default `PUBLIC`)
- `SNOWFLAKE_ROLE` (optional)
- `ADMIN_USERNAME`
- `ADMIN_PASSWORD` — minimum 16 characters

Optional: `APP_CORS_ALLOWED_ORIGIN_PATTERNS` — comma-separated allowed origins; defaults to the GitHub Pages dashboard origin.

Never commit credentials or expose them in browser JavaScript.

## Safe test sequence

1. `GET /api/health` checks that the function is deployed.
2. `GET /api/health/db` checks Snowflake login and a simple query.
3. `GET /api/loan-offers` requires HTTP Basic admin authentication.
4. `POST /api/loan-offers/process` requires admin authentication and writes rows to `LOAN_OFFERS`.

The scheduler and outbound notifications are intentionally disabled in this serverless implementation. Processing is manual. Use synthetic/test customer data first.
