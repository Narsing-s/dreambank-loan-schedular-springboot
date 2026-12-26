const { applyCors, handleOptions, requireAdmin } = require("../../lib/http");
const { query } = require("../../lib/snowflake");
module.exports = async function handler(req, res) {
  applyCors(req, res);
  if (handleOptions(req, res)) return;
  if (req.method !== "GET") return res.status(405).json({ error: "Method not allowed" });
  if (!requireAdmin(req, res)) return;
  const filters = [], binds = [];
  if (req.query.accountNumber) { filters.push("ACCOUNTNUMBER = ?"); binds.push(String(req.query.accountNumber).trim()); }
  if (req.query.status) { filters.push("STATUS = ?"); binds.push(String(req.query.status).trim().toUpperCase()); }
  const where = filters.length ? " WHERE " + filters.join(" AND ") : "";
  try {
    const rows = await query(`
      SELECT OFFER_ID AS "offerId", ACCOUNTNUMBER AS "accountNumber", CUSTOMERID AS "customerId",
             LOAN_TYPE AS "loanType", OFFER_AMOUNT AS "offerAmount", INTEREST_RATE AS "interestRate",
             TENURE AS "tenure", STATUS AS "status", CREATED_AT AS "createdAt", EXPIRE_DATE AS "expireDate"
      FROM LOAN_OFFERS${where} ORDER BY CREATED_AT DESC LIMIT 500
    `, binds);
    return res.status(200).json(rows);
  } catch (error) {
    console.error("Loan offers query failed:", error && error.message);
    return res.status(500).json({ error: "Unable to retrieve loan offers. Check Vercel Function logs." });
  }
};
