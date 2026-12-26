const { applyCors, handleOptions, requireAdmin } = require("../../lib/http");
const { query } = require("../../lib/snowflake");
const { sendLoanOfferEmail } = require("../../lib/email");

module.exports = async function handler(req, res) {
  applyCors(req, res);
  if (handleOptions(req, res)) return;
  if (req.method !== "POST") return res.status(405).json({ error: "Method not allowed" });
  if (!requireAdmin(req, res)) return;

  const slot = String(req.query.slot || "").toLowerCase();
  if (!["morning", "evening"].includes(slot)) {
    return res.status(400).json({ error: "slot must be morning or evening" });
  }
  if (String(process.env.DAILY_EMAIL_ENABLED || "false").toLowerCase() !== "true") {
    return res.status(503).json({ error: "Daily email notifications are disabled." });
  }
  if (String(process.env.MAIL_ENABLED || "false").toLowerCase() !== "true") {
    return res.status(503).json({ error: "SMTP email delivery is disabled." });
  }

  const date = new Intl.DateTimeFormat("en-CA", {
    timeZone: "Asia/Kolkata", year: "numeric", month: "2-digit", day: "2-digit"
  }).format(new Date());
  let rows;
  try {
    rows = await query(`
      SELECT o.OFFER_ID AS "offerId", o.ACCOUNTNUMBER AS "accountNumber",
             o.LOAN_TYPE AS "loanType", o.OFFER_AMOUNT AS "offerAmount",
             o.INTEREST_RATE AS "interestRate", o.TENURE AS "tenure",
             c.FULLNAME AS "fullName", c.EMAIL AS "email"
      FROM LOAN_OFFERS o
      INNER JOIN BANK_CUSTOMER_DATA c ON c.ACCOUNTNUMBER = o.ACCOUNTNUMBER
      WHERE o.STATUS = 'ACTIVE'
        AND c.STATUS = 'ACTIVE'
        AND COALESCE(c.EMAIL, '') <> ''
        AND COALESCE(TRY_TO_BOOLEAN(TO_VARCHAR(c.EMAIL_CONSENT)), FALSE) = TRUE
      ORDER BY o.CREATED_AT DESC
    `);
  } catch (error) {
    console.error("Daily email recipient query failed:", error && error.message);
    return res.status(500).json({
      error: "Could not load consented recipients. Confirm BANK_CUSTOMER_DATA.EMAIL_CONSENT exists and is populated with Y for opted-in customers."
    });
  }

  let emailsSent = 0, emailsFailed = 0, emailsSkipped = 0;
  for (const row of rows) {
    const subject = `DreamBank | ${slot} reminder ${date} | ${row.offerId}`;
    try {
      const alreadySent = await query(`
        SELECT STATUS FROM EMAIL_HISTORY
        WHERE ACCOUNTNUMBER = ? AND EMAIL = ? AND SUBJECT = ? AND STATUS = 'SENT'
        LIMIT 1
      `, [row.accountNumber, row.email, subject]);
      if (alreadySent.length) { emailsSkipped++; continue; }

      const result = await sendLoanOfferEmail({
        FULLNAME: row.fullName,
        ACCOUNTNUMBER: row.accountNumber,
        EMAIL: row.email
      }, {
        offerId: row.offerId,
        loanType: row.loanType,
        offerAmount: row.offerAmount,
        interestRate: row.interestRate,
        tenure: row.tenure
      }, { subject });

      if (result.status === "SENT") emailsSent++;
      else if (result.status === "FAILED") emailsFailed++;
      else emailsSkipped++;
    } catch (error) {
      emailsFailed++;
      console.error("Daily email failed for offer", row.offerId, error && error.message);
    }
  }

  return res.status(200).json({
    date, slot, eligibleOffers: rows.length, emailsSent, emailsFailed, emailsSkipped,
    emailMode: "enabled",
    note: "Only active customers with explicit EMAIL_CONSENT are eligible."
  });
};
