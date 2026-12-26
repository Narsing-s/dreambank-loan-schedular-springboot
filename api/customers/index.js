const { applyCors, handleOptions, requireAdmin } = require("../../lib/http");
const { query } = require("../../lib/snowflake");

module.exports = async function handler(req, res) {
  applyCors(req, res);
  if (handleOptions(req, res)) return;
  if (req.method !== "GET") return res.status(405).json({ error: "Method not allowed" });
  if (!requireAdmin(req, res)) return;

  const filters = [], binds = [];
  const search = String(req.query.search || "").trim();
  const accountNumber = String(req.query.accountNumber || "").trim();
  const status = String(req.query.status || "").trim().toUpperCase();
  if (search) {
    filters.push("(TO_VARCHAR(CUSTOMER_ID) ILIKE ? OR FULLNAME ILIKE ? OR ACCOUNTNUMBER ILIKE ? OR EMAIL ILIKE ? OR MOBILENUMBER ILIKE ?)");
    const term = "%" + search + "%";
    binds.push(term, term, term, term, term);
  }
  if (accountNumber) { filters.push("ACCOUNTNUMBER = ?"); binds.push(accountNumber); }
  if (status) { filters.push("STATUS = ?"); binds.push(status); }
  const where = filters.length ? " WHERE " + filters.join(" AND ") : "";

  try {
    const rows = await query(`
      SELECT CUSTOMER_ID AS "customerId", FULLNAME AS "fullName",
             ACCOUNTNUMBER AS "accountNumber", EMAIL AS "email",
             MOBILENUMBER AS "mobileNumber", BANKNAME AS "bankName",
             BALANCE AS "balance", STATUS AS "status"
      FROM BANK_CUSTOMER_DATA${where}
      ORDER BY FULLNAME ASC
      LIMIT 500
    `, binds);
    return res.status(200).json(rows);
  } catch (error) {
    console.error("Customer records query failed:", error && error.message);
    return res.status(500).json({ error: "Unable to retrieve customer records. Check Vercel Function logs." });
  }
};
