const snowflake = require("snowflake-sdk");
let connection;
let connecting;
function required(name) {
  const value = process.env[name];
  if (!value) throw new Error("Missing required environment variable: " + name);
  return value;
}
async function getConnection() {
  if (connection) return connection;
  if (connecting) return connecting;
  connecting = new Promise((resolve, reject) => {
    const config = {
      account: required("SNOWFLAKE_ACCOUNT"),
      username: required("SNOWFLAKE_USER"),
      password: required("SNOWFLAKE_PASSWORD"),
      warehouse: process.env.SNOWFLAKE_WAREHOUSE || "COMPUTE_WH",
      database: process.env.SNOWFLAKE_DATABASE || "MYDATABASE",
      schema: process.env.SNOWFLAKE_SCHEMA || "PUBLIC",
      application: "DREAMBANK_VERCEL_API"
    };
    if (process.env.SNOWFLAKE_ROLE) config.role = process.env.SNOWFLAKE_ROLE;
    const candidate = snowflake.createConnection(config);
    candidate.connect(error => {
      if (error) { connecting = null; reject(error); }
      else { connection = candidate; resolve(candidate); }
    });
  });
  return connecting;
}
async function query(sqlText, binds = []) {
  const conn = await getConnection();
  return new Promise((resolve, reject) => conn.execute({
    sqlText, binds,
    complete(error, statement, rows) { if (error) reject(error); else resolve(rows || []); }
  }));
}
async function testConnection() {
  const rows = await query("SELECT CURRENT_DATABASE() AS DB_NAME, CURRENT_SCHEMA() AS SCHEMA_NAME, CURRENT_WAREHOUSE() AS WAREHOUSE_NAME");
  return rows[0] || {};
}
module.exports = { query, testConnection };
