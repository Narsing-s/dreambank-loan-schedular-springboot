const crypto = require("node:crypto");
const { applyCors, handleOptions, requireAdmin } = require("../../lib/http");
const { query } = require("../../lib/snowflake");
const { sendLoanOfferEmail } = require("../../lib/email");

function offerFor(balance) {
  const value = Number(balance || 0);
  if (value >= 500000) return { loanType: "HOME LOAN", offerAmount: 5000000, interestRate: 8.25, tenure: 240 };
  if (value >= 200000) return { loanType: "CAR LOAN", offerAmount: 1000000, interestRate: 9.25, tenure: 84 };
  return { loanType: "PERSONAL LOAN", offerAmount: 200000, interestRate: 11.5, tenure: 60 };
}

module.exports = async function handler(req, res) {
  applyCors(req, res);
  if (handleOptions(req, res)) return;
  if (req.method !== "POST") return res.status(405).json({ error: "Method not allowed" });
  if (!requireAdmin(req, res)) return;

  try {
    const customers = await query(`
      SELECT CUSTOMER_ID, FULLNAME, ACCOUNTNUMBER, EMAIL, MOBILENUMBER, BANKNAME, BALANCE
      FROM BANK_CUSTOMER_DATA WHERE STATUS = 'ACTIVE'
    `);
    let created = 0, skipped = 0, failed = 0;
    let emailsSent = 0, emailsFailed = 0, emailsSkipped = 0;

    for (const customer of customers) {
      try {
        const offer = offerFor(customer.BALANCE);
        const existing = await query(`
          SELECT OFFER_ID FROM LOAN_OFFERS
          WHERE ACCOUNTNUMBER = ? AND LOAN_TYPE = ? AND STATUS = 'ACTIVE' LIMIT 1
        `, [customer.ACCOUNTNUMBER, offer.loanType]);
        if (existing.length) { skipped++; continue; }

        const offerId = "OFF-" + new Date().toISOString().replace(/[-:T.Z]/g, "").slice(0, 14)
          + "-" + crypto.randomUUID().slice(0, 8).toUpperCase();
        await query(`
          INSERT INTO LOAN_OFFERS
          (OFFER_ID, ACCOUNTNUMBER, CUSTOMERID, LOAN_TYPE, OFFER_AMOUNT, INTEREST_RATE,
           TENURE, STATUS, CREATED_AT, EXPIRE_DATE)
          VALUES (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', CURRENT_TIMESTAMP(), DATEADD(MONTH, 1, CURRENT_TIMESTAMP()))
        `, [offerId, customer.ACCOUNTNUMBER, customer.CUSTOMER_ID, offer.loanType,
             offer.offerAmount, offer.interestRate, offer.tenure]);
        created++;

        // Notify only after the new offer is persisted. Existing offers are never re-emailed.
        const emailResult = await sendLoanOfferEmail(customer, { ...offer, offerId });
        if (emailResult.status === "SENT") emailsSent++;
        else if (emailResult.status === "FAILED") emailsFailed++;
        else emailsSkipped++;
      } catch (error) {
        failed++;
        console.error("Customer processing failed:", error && error.message);
      }
    }

    return res.status(200).json({
      customersRead: customers.length,
      offersCreated: created,
      existingOffersSkipped: skipped,
      failed,
      emailsSent,
      emailsFailed,
      emailsSkipped,
      emailMode: String(process.env.MAIL_ENABLED || "false").toLowerCase() === "true" ? "automatic" : "disabled"
    });
  } catch (error) {
    console.error("Loan processing failed:", error && error.message);
    return res.status(500).json({ error: "Loan processing failed. Check Vercel Function logs." });
  }
};
