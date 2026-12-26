const { applyCors, handleOptions } = require("../lib/http");
module.exports = async function handler(req, res) {
  applyCors(req, res);
  if (handleOptions(req, res)) return;
  if (req.method !== "GET") return res.status(405).json({ error: "Method not allowed" });
  return res.status(200).json({ status: "UP", application: "dreambank-loan-scheduler", runtime: "vercel-serverless" });
};
