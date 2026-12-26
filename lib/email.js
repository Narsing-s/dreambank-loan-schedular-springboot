const nodemailer = require("nodemailer");
const { query } = require("./snowflake");

function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, char => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
  })[char]);
}

function lastFour(value) {
  const digits = String(value ?? "").replace(/\s/g, "");
  return digits.slice(-4).padStart(4, "0");
}

function buildEmail(customer, offer, options = {}) {
  const name = escapeHtml(customer.FULLNAME || "Customer");
  const loanType = escapeHtml(offer.loanType);
  const amount = Number(offer.offerAmount).toLocaleString("en-IN");
  const rate = Number(offer.interestRate).toFixed(2);
  const tenure = Number(offer.tenure);
  const accountSuffix = lastFour(customer.ACCOUNTNUMBER);
  const subject = options.subject || "DreamBank | New loan offer available for review";
  const html = `<!doctype html>
<html><body style="margin:0;padding:24px;background:#eef3f8;font-family:Arial,sans-serif;color:#172033">
  <div style="max-width:620px;margin:auto;background:#fff;padding:30px;border-radius:14px">
    <h1 style="color:#123d70;margin-top:0">DreamBank</h1>
    <h2>Loan offer available for review</h2>
    <p>Dear ${name},</p>
    <p>A new indicative loan offer is available for your review. This is not a final loan approval and remains subject to verification and the bank's terms.</p>
    <table cellpadding="9" cellspacing="0" style="border-collapse:collapse;width:100%">
      <tr><td>Loan type</td><td><strong>${loanType}</strong></td></tr>
      <tr><td>Indicative amount</td><td><strong>₹${amount}</strong></td></tr>
      <tr><td>Indicative interest rate</td><td>${rate}% p.a.</td></tr>
      <tr><td>Tenure</td><td>${tenure} months</td></tr>
      <tr><td>Account ending</td><td>•••• ${accountSuffix}</td></tr>
    </table>
    <p style="margin-top:22px">Please contact your bank through its official channels to verify the offer and applicable terms. Do not reply with passwords, PINs or OTPs.</p>
    <p>Regards,<br>DreamBank</p>
    <hr style="border:0;border-top:1px solid #e5eaf0">
    <small style="color:#667085">This is an automated notification. If you believe you received it in error, contact the bank through its official support channel.</small>
  </div>
</body></html>`;
  const text = [
    "DreamBank — Loan offer available for review",
    "",
    `Dear ${customer.FULLNAME || "Customer"},`,
    "A new indicative loan offer is available for your review. It is not a final loan approval and remains subject to verification and the bank's terms.",
    `Loan type: ${offer.loanType}`,
    `Indicative amount: INR ${amount}`,
    `Indicative interest rate: ${rate}% p.a.`,
    `Tenure: ${tenure} months`,
    `Account ending: ${accountSuffix}`,
    "",
    "Please verify the offer through the bank's official channels. Never share passwords, PINs or OTPs."
  ].join("\n");
  return { subject, html, text };
}

async function recordHistory(customer, subject, status) {
  if (!customer.EMAIL) return;
  await query(
    "INSERT INTO EMAIL_HISTORY VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP())",
    [require("node:crypto").randomUUID(), customer.ACCOUNTNUMBER, customer.EMAIL, subject, status]
  );
}

function createTransport() {
  const host = process.env.MAIL_HOST || "smtp.gmail.com";
  const port = Number(process.env.MAIL_PORT || 465);
  const secure = String(process.env.MAIL_SECURE || (port === 465)).toLowerCase() === "true";
  return nodemailer.createTransport({
    host, port, secure,
    auth: { user: process.env.MAIL_USERNAME, pass: process.env.MAIL_PASSWORD },
    connectionTimeout: 10000, greetingTimeout: 10000, socketTimeout: 20000
  });
}

async function sendLoanOfferEmail(customer, offer, options = {}) {
  const recipient = String(customer.EMAIL || "").trim();
  if (!recipient) return { status: "SKIPPED", reason: "Customer email is missing" };
  const { subject, html, text } = buildEmail(customer, offer, options);
  const enabled = String(process.env.MAIL_ENABLED || "false").toLowerCase() === "true";
  const username = process.env.MAIL_USERNAME;
  const password = process.env.MAIL_PASSWORD;
  const from = process.env.MAIL_FROM || username;

  if (!enabled || !username || !password || !from) {
    const reason = !enabled ? "MAIL_ENABLED is not true"
      : !username ? "MAIL_USERNAME is missing"
      : !password ? "MAIL_PASSWORD is missing" : "MAIL_FROM is missing";
    try { await recordHistory(customer, subject, "SKIPPED"); }
    catch (error) { console.error("Email history write failed:", error && error.message); }
    return { status: "SKIPPED", reason };
  }

  let status = "FAILED", reason;
  try {
    const transporter = createTransport();
    await transporter.sendMail({
      from: from.includes("<") ? from : `DreamBank <${from}>`,
      to: recipient, subject, text, html,
      messageId: `<${String(offer.offerId).replace(/[^a-zA-Z0-9._-]/g, "")}@dreambank.local>`
    });
    status = "SENT";
  } catch (error) {
    reason = error && error.message ? error.message : "Gmail SMTP request failed";
    console.error("Loan offer email failed for offer", offer.offerId, reason);
  }
  try { await recordHistory(customer, subject, status); }
  catch (error) { console.error("Email history write failed for offer", offer.offerId, error && error.message); }
  return { status, reason };
}

module.exports = { sendLoanOfferEmail, buildEmail };
