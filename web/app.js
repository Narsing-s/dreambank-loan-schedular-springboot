(() => {
  const $ = (id) => document.getElementById(id);
  const savedBase = localStorage.getItem("dreambankApiBase") || "";
  $("apiBase").value = savedBase.replace(/\/$/, "");
  let authorization = "";

  const baseUrl = () => {
    const raw = $("apiBase").value.trim();
    if (!raw) throw new Error("Backend API URL is not configured. Open Scheduler & settings and enter your deployed backend root URL (not the dashboard URL).");
    let parsed;
    try { parsed = new URL(raw); } catch { throw new Error("Invalid API URL. Enter a complete URL such as https://your-backend.onrender.com."); }
    if (!["https:", "http:"].includes(parsed.protocol)) throw new Error("API URL must start with https:// (http:// is allowed only for local development).");
    if (parsed.username || parsed.password || parsed.search || parsed.hash) throw new Error("Enter only the backend base URL without credentials, query parameters or a fragment.");
    if (parsed.pathname !== "/" && parsed.pathname !== "") throw new Error("Enter the backend root URL only; do not add /api or an endpoint path.");
    return parsed.origin;
  };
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
    const url = baseUrl() + path;
    const headers = {"Accept":"application/json", ...(options.headers || {})};
    if (options.body && !headers["Content-Type"]) headers["Content-Type"] = "application/json";
    if (authorization) headers.Authorization = authorization;
    let response;
    try {
      response = await fetch(url, { ...options, headers, cache: "no-store" });
    } catch (error) {
      if (error instanceof TypeError) throw new Error("Cannot reach the backend at " + url + ". Check that the API is deployed, the URL is correct, and backend CORS allows this dashboard origin.");
      throw error;
    }
    const body = response.status === 204 ? "" : await response.text();
    let data = null;
    if (body) {
      try { data = JSON.parse(body); }
      catch {
        const contentType = response.headers.get("content-type") || "unknown";
        if (/^\\s*<!doctype html|^\\s*<html/i.test(body)) {
          throw new Error("The backend returned an HTML page instead of JSON (" + response.status + "). The API URL may point to the dashboard/frontend host, or the backend route is missing. Enter the backend service root URL in Scheduler & settings.");
        }
        throw new Error("The backend returned a non-JSON response (" + contentType + ", HTTP " + response.status + "). Check the API deployment and route " + path + ".");
      }
    }
    if (!response.ok) {
      const message = data && (data.error || data.message) ? (data.error || data.message) : "Request failed";
      throw new Error("HTTP " + response.status + " — " + String(message).slice(0, 220));
    }
    if (body && (!data || typeof data !== "object")) throw new Error("The backend returned an unexpected JSON response for " + path + ".");
    return data;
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
    $("offersBody").innerHTML = offers.length ? offers.map(o => {
      const active = String(o.status).toUpperCase() === "ACTIVE";
      return `<tr><td>${safe(o.offerId)}</td><td>${safe(o.customerId)}</td><td>${safe(o.accountNumber)}</td><td>${safe(o.loanType)}</td><td>${money(o.offerAmount)}</td><td>${safe(o.interestRate)}%</td><td>${safe(o.tenure)}</td><td><span class="tag ${active ? "" : "inactive"}">${safe(o.status)}</span></td><td>${safe(o.createdAt)}</td><td>${safe(o.expireDate)}</td></tr>`;
    }).join("") : '<tr><td colspan="10" class="empty">No offers found for these filters.</td></tr>';
    $("tableMessage").textContent = "Showing " + offers.length + " offer(s) returned by the database.";
    $("lastUpdated").textContent = "Updated " + new Date().toLocaleTimeString();
  }

  async function loadCustomers() {
    const params = new URLSearchParams();
    const search = $("customerSearch").value.trim();
    const status = $("customerStatusFilter").value;
    if (search) params.set("search", search);
    if (status) params.set("status", status);
    const data = await request("/api/customers" + (params.size ? "?" + params.toString() : ""));
    const customers = Array.isArray(data) ? data : [];
    $("customerCount").textContent = customers.length;
    const body = $("customersBody"); body.replaceChildren();
    customers.forEach(c => {
      const tr = document.createElement("tr");
      [c.customerId,c.fullName,c.accountNumber,c.email,c.mobileNumber,c.bankName,money(c.balance),c.status].forEach(v => {
        const td = document.createElement("td"); td.textContent = String(v ?? "—"); tr.appendChild(td);
      });
      body.appendChild(tr);
    });
    if (!customers.length) { const tr=document.createElement("tr"); const td=document.createElement("td"); td.colSpan=8; td.className="empty"; td.textContent="No customer records found in BANK_CUSTOMER_DATA."; tr.appendChild(td); body.appendChild(tr); }
    $("customerMessage").textContent = "Showing " + customers.length + " customer record(s) returned by the database.";
  }
  async function refresh() {
    setConnection("unknown", "Checking API");
    try {
      await request("/api/health");
      if (authorization) {
        await Promise.all([loadOffers(), loadCustomers()]);
        setConnection("online", "API connected · admin signed in");
      } else {
        setConnection("unknown", "API online · sign in required");
        $("tableMessage").textContent = "Sign in with your admin account to view protected loan data.";
      }
    } catch (error) {
      setConnection("offline", "API unavailable");
      $("tableMessage").textContent = error.message + " — check API URL, CORS and backend status.";
      $("offersBody").innerHTML = '<tr><td colspan="10" class="empty">Could not load current database records.</td></tr>';
      $("customersBody").innerHTML = '<tr><td colspan="8" class="empty">Could not load current database records.</td></tr>';
      $("customerCount").textContent = "—";
      $("customerMessage").textContent = "Customer data unavailable: " + error.message;
      ["totalOffers","activeOffers","homeLoans","otherLoans"].forEach(id => $(id).textContent = "—");
    }
  }

  $("saveApiBtn").addEventListener("click", () => {
    try {
      const api = baseUrl();
      localStorage.setItem("dreambankApiBase", api);
      $("apiBase").value = api;
      $("processResult").textContent = "Backend URL saved. Checking API connectivity…";
      refresh();
    } catch (error) {
      $("processResult").textContent = error.message;
      setConnection("offline", "API URL required");
    }
  });
  $("loginBtn").addEventListener("click", async () => {
    const username = $("adminUser").value.trim();
    const password = $("adminPassword").value;
    if (!username || !password) return alert("Enter the admin username and password.");
    let api;
    try { api = baseUrl(); }
    catch (error) {
      $("processResult").textContent = "Sign-in failed: " + error.message;
      setConnection("offline", "API URL required");
      return;
    }
    $("apiBase").value = api;
    localStorage.setItem("dreambankApiBase", api);
    const encoded = btoa(String.fromCharCode(...new TextEncoder().encode(username + ":" + password)));
    authorization = "Basic " + encoded;
    $("loginBtn").disabled = true;
    $("loginBtn").textContent = "Signing in…";
    try {
      await loadOffers();
      $("adminPassword").value = "";
      setConnection("online", "API connected · admin signed in");
      $("processResult").textContent = "Admin authentication successful.";
      loadCustomers().catch(error => { $("customerMessage").textContent = "Customer records unavailable: " + error.message; });
    } catch (error) {
      authorization = "";
      $("processResult").textContent = "Sign-in failed: " + error.message;
      setConnection("offline", "Sign-in failed");
    } finally {
      $("loginBtn").disabled = false;
      $("loginBtn").textContent = "Sign in securely";
    }
  });
  $("logoutBtn").addEventListener("click", () => {
    authorization = "";
    $("adminPassword").value = "";
    $("offersBody").innerHTML = '<tr><td colspan="10" class="empty">Sign in to view current loan offers.</td></tr>';
    $("customersBody").innerHTML = '<tr><td colspan="8" class="empty">Sign in to view current customer records.</td></tr>';
    $("customerCount").textContent = "—";
    $("customerMessage").textContent = "Customer data loads after admin sign-in.";
    ["totalOffers","activeOffers","homeLoans","otherLoans"].forEach(id => $(id).textContent = "—");
    $("processResult").textContent = "Signed out. Admin credentials cleared from this tab.";
    $("resendResult").textContent = "";
    setConnection("unknown", "Sign in required");
  });
  $("refreshBtn").addEventListener("click", refresh);
  $("loadOffersBtn").addEventListener("click", () => loadOffers().catch(e => $("tableMessage").textContent = e.message));
  $("loadCustomersBtn").addEventListener("click", () => loadCustomers().catch(e => $("customerMessage").textContent = e.message));
  $("customerFilterBtn").addEventListener("click", () => loadCustomers().catch(e => $("customerMessage").textContent = e.message));
  $("customerSearch").addEventListener("keydown", e => { if (e.key === "Enter") loadCustomers().catch(err => $("customerMessage").textContent = err.message); });
  $("filterBtn").addEventListener("click", () => loadOffers().catch(e => $("tableMessage").textContent = e.message));
  $("accountFilter").addEventListener("keydown", e => { if (e.key === "Enter") loadOffers().catch(err => $("tableMessage").textContent = err.message); });
  $("processBtn").addEventListener("click", async () => {
    if (!authorization) return alert("Please sign in as admin first.");
    if (!confirm("Run loan processing now? Newly created offers will trigger automatic email notifications if email is enabled.")) return;
    const button = $("processBtn");
    button.disabled = true;
    button.textContent = "Processing…";
    $("processResult").textContent = "";
    try {
      const result = await request("/api/loan-offers/process", {method:"POST"});
      const mailState = result.emailMode === "automatic" ? "automatic" : "disabled — configure Gmail SMTP in Vercel";
      $("processResult").textContent = "Completed — customers: " + result.customersRead +
        ", offers created: " + result.offersCreated + ", existing offers skipped: " + result.existingOffersSkipped +
        ", processing failed: " + result.failed + ". Email (" + mailState + "): sent " + result.emailsSent +
        ", failed " + result.emailsFailed + ", skipped " + result.emailsSkipped + ".";
      await loadOffers();
    } catch (error) {
      $("processResult").textContent = "Processing failed: " + error.message;
    } finally {
      button.disabled = false;
      button.textContent = "▶   Process active customers";
    }
  });

  $("resendBtn").addEventListener("click", async () => {
    if (!authorization) return alert("Please sign in as admin first.");
    if (!confirm("Send notifications for active offers that do not have a successful email record? Only proceed for synthetic customers or recipients who have consented. Existing successful email records will be skipped.")) return;
    const button = $("resendBtn");
    button.disabled = true;
    button.textContent = "Checking pending emails…";
    $("resendResult").textContent = "";
    try {
      const result = await request("/api/loan-offers/resend-pending", {method:"POST"});
      $("resendResult").textContent = "Completed — active offers checked: " + result.activeOffersFound +
        ". Emails sent: " + result.emailsSent + ", failed: " + result.emailsFailed +
        ", skipped (already sent or unavailable): " + result.emailsSkipped +
        ". Email mode: " + result.emailMode + ".";
    } catch (error) {
      $("resendResult").textContent = "Email retry failed: " + error.message;
    } finally {
      button.disabled = false;
      button.textContent = "✉   Resend pending offer emails";
    }
  });


  document.querySelectorAll("[data-tab]").forEach(link => {
    link.addEventListener("click", event => {
      event.preventDefault();
      const selected = link.dataset.tab;
      document.querySelectorAll("[data-tab]").forEach(item => item.classList.toggle("active", item.dataset.tab === selected));
      document.querySelectorAll("[data-tab-panel]").forEach(panel => panel.classList.toggle("active", panel.dataset.tabPanel === selected));
      history.replaceState(null, "", "#" + selected);
      if (authorization && selected === "customers") loadCustomers().catch(error => { $("customerMessage").textContent = error.message; });
      if (authorization && selected === "offers") loadOffers().catch(error => { $("tableMessage").textContent = error.message; });
    });
  });
  const initialTab = location.hash.slice(1);
  if (["overview","customers","offers","scheduler"].includes(initialTab)) {
    document.querySelectorAll("[data-tab]").forEach(item => item.classList.toggle("active", item.dataset.tab === initialTab));
    document.querySelectorAll("[data-tab-panel]").forEach(panel => panel.classList.toggle("active", panel.dataset.tabPanel === initialTab));
  }
  refresh();
})();
