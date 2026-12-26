# DreamBank free hosting and admin deployment

## Architecture

- Dashboard: GitHub Pages static deployment from the repository's `web/` directory.
- API: Render Free Docker web service using `Dockerfile` and `render.yaml`.
- Database: existing Snowflake account/database. No database secrets are committed.
- Render Free services spin down after 15 minutes without inbound traffic and may take about a minute to wake. This is a demo/test deployment, not an always-on production service.

## 1. Enable the dashboard on GitHub Pages

1. Open the GitHub repository and select **Settings > Pages**.
2. Under **Build and deployment**, choose **GitHub Actions** as the source.
3. Push or rerun `.github/workflows/deploy-dashboard.yml`; it publishes the `web/` directory.
4. The dashboard URL is `https://narsing-s.github.io/dreambank-loan-schedular-springboot/`.

The workflow redeploys automatically when dashboard files change on `main`.

## 2. Deploy the API on Render

1. Sign in to Render and choose **New > Blueprint**.
2. Connect the GitHub repository `Narsing-s/dreambank-loan-schedular-springboot`.
3. Render detects `render.yaml`. Choose the Free plan.
4. Supply the required environment values in Render's dashboard:
   - `ADMIN_PASSWORD`: a new unique password with at least 16 characters.
   - `SNOWFLAKE_ACCOUNT`: account identifier only, not the full JDBC URL.
   - `SNOWFLAKE_USER` and `SNOWFLAKE_PASSWORD`.
5. Confirm database access and deploy. Copy the Render HTTPS service URL.

Do not paste secrets into GitHub, this chat, the Render YAML, or the frontend.

## 3. Configure dashboard

1. Open `https://narsing-s.github.io/dreambank-loan-schedular-springboot/`.
2. Enter the Render API URL in **Spring Boot API URL** and save it.
3. Sign in using username `admin` and the password configured in Render.
4. Verify offer retrieval before using the processing action.

The frontend keeps Basic Auth credentials in JavaScript memory for the current tab only. They are not written to localStorage. Always use the HTTPS GitHub Pages and Render URLs.

## 4. Configure CORS

The default `APP_CORS_ALLOWED_ORIGIN_PATTERNS` is set to `https://narsing-s.github.io`. If you use another dashboard origin, set this Render environment variable to that exact origin and redeploy the API.

## Security and operational constraints

- All `/api/**` endpoints except the minimal `/api/health` endpoint require HTTP Basic admin authentication.
- Passwords are BCrypt-encoded in memory; the API refuses to start if `ADMIN_PASSWORD` is missing or shorter than 16 characters.
- The dashboard does not persist the password and provides sign-out.
- Scheduler, email, SNS and WhatsApp are disabled by default. Keep them disabled until explicitly tested.
- The health endpoint only confirms process liveness; it does not prove Snowflake is reachable.
- Render Free sleeps after 15 minutes idle, may restart, has limited monthly instance hours, and is not suitable for production or guaranteed availability.
- Before using real customer information, add stronger identity management/MFA, rate limiting, audit trails, monitoring, database least-privilege credentials, and formal security review. Basic Auth is a first deployment access gate, not a full banking-grade identity system.
- The manual processing endpoint writes to Snowflake. Test only with synthetic/test records first.
