const { applyCors, handleOptions, requireAdmin } = require("../../lib/http");
const { query } = require("../../lib/snowflake");
const { sendLoanOfferEmail } = require("../../lib/email");

const SUBJECT = "DreamBank | New loan offer available for review";

module.exports = async function handler(req, res) {
  applyCors(req, res);
  if (handleOptions(req, res)) return;
  if (req.method !== "POST") return res.status(405).json({ error: "Method not allowed" });
  if (!requireAdmin(req, res)) return;

  try {
    const rows = await query(`
      SELECT
        o.OFFER_ID AS "offerId",
        o.ACCOUNTNUMBER AS "accountNumber",
        o.CUSTOMERID AS "customerId",
        o.LOAN_TYPE AS "loanType",
        o.OFFER_AMOUNT AS "offerAmount",
        o.INTEREST_RATE AS "interestRate",
        o.TENURE AS "tenure",
        c.FULLNAME AS "fullName",
        c.EMAIL AS "email"
      FROM LOAN_OFFERS o
      INNER JOIN BANK_CUSTOMER_DATA c
        ON c.ACCOUNTNUMBER = o.ACCOUNTNUMBER
      WHERE o.STATUS = 'ACTIVE'
        AND c.STATUS = 'ACTIVE'
        AND COALESCE(c.EMAIL, '') <> ''
      ORDER BY o.CREATED_AT DESC
    `);

    let emailsSent = 0;
    let emailsFailed = 0;
    let emailsSkipped = 0;

    for (const row of rows) {
      try {
        // EMAIL_HISTORY has no OFFER_ID column. Match the existing account/email/subject
        // tuple and never resend when a successful notification already exists.
        const sent = await query(`
          SELECT STATUS FROM EMAIL_HISTORY
          WHERE ACCOUNTNUMBER = ? AND EMAIL = ? AND SUBJECT = ? AND STATUS = 'SENT'
          LIMIT 1
        `, [row.accountNumber, row.email, SUBJECT]);

        if (sent.length) {
          emailsSkipped++;
          continue;
        }

        const result = await sendLoanOfferEmail(
          {
            FULLNAME: row.fullName,
            ACCOUNTNUMBER: row.accountNumber,
            EMAIL: row.email
          },
          {
            offerId: row.offerId,
            loanType: row.loanType,
            offerAmount: row.offerAmount,
            interestRate: row.interestRate,
            tenure: row.tenure
          }
        );

        if (result.status === "SENT") emailsSent++;
        else if (result.status === "FAILED") emailsFailed++;
        else emailsSkipped++;
      } catch (error) {
        emailsFailed++;
        console.error("Pending offer email failed for offer", row.offerId, error && error.message);
      }
    }

    return res.status(200).json({
      activeOffersFound: rows.length,
      emailsSent,
      emailsFailed,
      emailsSkipped,
      emailMode: String(process.env.MAIL_ENABLED || "false").toLowerCase() === "true" ? "automatic" : "disabled"
    });
  } catch (error) {
    console.error("Pending email retry failed:", error && error.message);
    return res.status(500).json({ error: "Unable to resend pending offer emails. Check Vercel Function logs." });
  }
};
