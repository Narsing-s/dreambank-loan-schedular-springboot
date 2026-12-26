const { applyCors, handleOptions } = require("../../lib/http");
const { testConnection } = require("../../lib/snowflake");
module.exports = async function handler(req, res) {
  applyCors(req, res);
  if (handleOptions(req, res)) return;
  if (req.method !== "GET") return res.status(405).json({ error: "Method not allowed" });
  try {
    const result = await testConnection();
    return res.status(200).json({
      status: "UP", database: "CONNECTED",
      databaseName: result.DB_NAME || result.db_name || null,
      schema: result.SCHEMA_NAME || result.schema_name || null,
      warehouse: result.WAREHOUSE_NAME || result.warehouse_name || null
    });
  } catch (error) {
    console.error("Snowflake health check failed:", error && error.message);
    return res.status(503).json({ status: "DOWN", database: "UNAVAILABLE",
      message: "Snowflake connection failed. Check Vercel Function logs, environment variables, Snowflake network policy and warehouse access." });
  }
};
