(() => {
  const $ = (id) => document.getElementById(id);
  const savedBase = localStorage.getItem("dreambankApiBase") || "http://localhost:8080";
  $("apiBase").value = savedBase.replace(/\/$/, "");

  const baseUrl = () => $("apiBase").value.trim().replace(/\/$/, "");
  const setConnection = (state, label) => {
    const pill = $("connectionPill");
    pill.className = "status-pill " + state;
    pill.querySelector("span").textContent = label;
  };
  const money = (value) => {
    const n = Number(value);
    return Number.isFinite(n) ? "₹" + n.toLocaleString("en-IN", {maximumFractionDigits:0}) : "—";
  };
  const safe = (value) => String(value ?? "—").replace(/[&<>"']/g, c => ({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));
  const request = async (path, options = {}) => {
    const response = await fetch(baseUrl() + path, { ...options, headers: {"Content-Type":"application/json", ...(options.headers || {})} });
    if (!response.ok) {
      const detail = await response.text();
      throw new Error("HTTP " + response.status + (detail ? ": " + detail.slice(0,220) : ""));
    }
    return response.status === 204 ? null : response.json();
  };

  async function loadOffers() {
    const params = new URLSearchParams();
    const account = $("accountFilter").value.trim();
    const status = $("statusFilter").value;
    if (account) params.set("accountNumber", account);
    if (status) params.set("status", status);
    const data = await request("/api/loan-offers" + (params.size ? "?" + params.toString() : ""));
    const offers = Array.isArray(data) ? data : [];
    $("totalOffers").textContent = offers.length;
    $("activeOffers").textContent = offers.filter(x => String(x.status).toUpperCase() === "ACTIVE").length;
    $("homeLoans").textContent = offers.filter(x => String(x.loanType).toUpperCase().includes("HOME")).length;
    $("otherLoans").textContent = offers.filter(x => !String(x.loanType).toUpperCase().includes("HOME")).length;
    $("offersBody").innerHTML = offers.length ? offers.slice(0,50).map(o => {
      const active = String(o.status).toUpperCase() === "ACTIVE";
      return "<tr><td>" + safe(o.offerId) + "</td><td>" + safe(o.accountNumber) + "</td><td>" + safe(o.loanType) + "</td><td>" + money(o.offerAmount) + "</td><td>" + safe(o.interestRate) + "%</td><td><span class=\"tag " + (active ? "" : "inactive") + "\">" + safe(o.status) + "</span></td></tr>";
    }).join("") : '<tr><td colspan="6" class="empty">No offers found for these filters.</td></tr>';
    $("tableMessage").textContent = offers.length > 50 ? "Showing 50 of " + offers.length + " offers." : "Showing " + offers.length + " offer(s).";
    $("lastUpdated").textContent = "Updated " + new Date().toLocaleTimeString();
  }

  async function refresh() {
    setConnection("unknown", "Checking API");
    try {
      await request("/api/health");
      setConnection("online", "API connected");
      await loadOffers();
    } catch (error) {
      setConnection("offline", "API unavailable");
      $("tableMessage").textContent = error.message + " — check the API URL, CORS and backend status.";
      $("offersBody").innerHTML = '<tr><td colspan="6" class="empty">Could not load data. Check API connection.</td></tr>';
      ["totalOffers","activeOffers","homeLoans","otherLoans"].forEach(id => $(id).textContent = "—");
    }
  }

  $("saveApiBtn").addEventListener("click", () => {
    if (!baseUrl()) return alert("Enter your Spring Boot API URL.");
    localStorage.setItem("dreambankApiBase", baseUrl());
    refresh();
  });
  $("refreshBtn").addEventListener("click", refresh);
  $("loadOffersBtn").addEventListener("click", loadOffers);
  $("filterBtn").addEventListener("click", loadOffers);
  $("accountFilter").addEventListener("keydown", e => { if (e.key === "Enter") loadOffers(); });
  $("processBtn").addEventListener("click", async () => {
    if (!confirm("Run loan processing now? This can create records in Snowflake.")) return;
    const button = $("processBtn");
    button.disabled = true;
    button.textContent = "Processing…";
    $("processResult").textContent = "";
    try {
      const result = await request("/api/loan-offers/process", {method:"POST"});
      $("processResult").textContent = "Completed — customers: " + result.customersRead + ", created: " + result.offersCreated + ", skipped: " + result.existingOffersSkipped + ", failed: " + result.failed;
      await loadOffers();
    } catch (error) {
      $("processResult").textContent = "Processing failed: " + error.message;
    } finally {
      button.disabled = false;
      button.textContent = "▶   Process active customers";
    }
  });
  refresh();
})();