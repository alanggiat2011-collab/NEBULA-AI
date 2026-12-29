(() => {
  const API = (window.NEBULA_API_BASE || "").replace(/\/$/, "");
  const $ = id => document.getElementById(id);
  let adminToken = sessionStorage.getItem("nebula_admin_token") || "";
  let accounts = [];
  const esc = s => String(s == null ? "" : s).replace(/[&<>"']/g, c => ({"&":"&amp;","<":"&lt;",">":"&gt;","\"":"&quot;","'":"&#39;"}[c]));
  const fmtDate = s => s ? new Date(s).toLocaleDateString("vi-VN") : "Không thời hạn";
  async function api(path, options = {}) {
    const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
    if (adminToken) headers.Authorization = "Bearer " + adminToken;
    const response = await fetch(API + path, { ...options, headers });
    const data = await response.json().catch(() => ({}));
    if (!response.ok || data.success === false) throw new Error(data.message || "Yêu cầu không thành công.");
    return data;
  }
  function status(el, msg, bad = false) { el.textContent = msg || ""; el.style.color = bad ? "#f19aa7" : "#9aa4bb"; }
  function showDashboard(admin) {
    $("loginView").classList.add("hidden"); $("dashboard").classList.remove("hidden"); $("adminBadge").classList.remove("hidden");
    $("adminName").textContent = admin && admin.username ? admin.username : "Admin";
    refreshAll();
  }
  function logout() { adminToken = ""; sessionStorage.removeItem("nebula_admin_token"); $("dashboard").classList.add("hidden"); $("loginView").classList.remove("hidden"); $("adminBadge").classList.add("hidden"); }
  $("loginForm").addEventListener("submit", async e => {
    e.preventDefault(); status($("loginStatus"), "Đang xác thực Admin…");
    try {
      const data = await api("/admin/login", { method: "POST", body: JSON.stringify({ username: $("loginUser").value, password: $("loginPass").value }) });
      adminToken = data.token; sessionStorage.setItem("nebula_admin_token", adminToken); showDashboard(data.admin);
    } catch (err) { status($("loginStatus"), err.message, true); }
  });
  $("bootstrapForm").addEventListener("submit", async e => {
    e.preventDefault(); status($("loginStatus"), "Đang khởi tạo Admin…");
    try {
      const data = await api("/admin/bootstrap", { method: "POST", headers: { "X-Bootstrap-Key": $("bootstrapKey").value }, body: JSON.stringify({ username: $("bootstrapUser").value, password: $("bootstrapPass").value }) });
      status($("loginStatus"), data.message + " Bây giờ đăng nhập ở trên.");
    } catch (err) { status($("loginStatus"), err.message, true); }
  });
  $("logoutBtn").addEventListener("click", logout);
  $("refreshBtn").addEventListener("click", refreshAll);
  $("tokensRefresh").addEventListener("click", loadTokens);
  $("ordersRefresh").addEventListener("click", loadOrders);
  $("codesRefresh").addEventListener("click", loadCodes);
  async function refreshAll() {
    await Promise.all([loadOverview(), loadAccounts()]);
    await Promise.all([loadTokens(), loadOrders(), loadCodes(), loadProducts(), loadAiModel()]);
  }
  async function loadOverview() {
    try {
      const d = await api("/admin/overview"); const v = d.overview;
      $("statAccounts").textContent = v.accounts; $("statTokens").textContent = v.active_tokens; $("statOrders").textContent = v.pending_orders;
      $("statLock").textContent = v.app_locked ? "ĐANG KHÓA" : "ĐANG MỞ";
      $("statLock").style.color = v.app_locked ? "#e77c8b" : "#70c9ad";
      $("lockBtn").textContent = v.app_locked ? "Mở khóa ứng dụng" : "Khóa ứng dụng";
      $("lockBtn").classList.toggle("danger", !v.app_locked);
      $("lockHint").textContent = v.app_locked ? "Người dùng sẽ bị từ chối đăng nhập/API cho đến khi mở khóa." : "Ứng dụng đang cho phép tài khoản hợp lệ đăng nhập.";
      $("lockBtn").dataset.locked = v.app_locked ? "true" : "false";
    } catch (e) { status($("dashStatus"), e.message, true); }
  }
  async function loadAccounts() {
    try {
      const d = await api("/admin/accounts"); accounts = d.accounts || [];
      const html = accounts.map(a => `<tr><td><b>${esc(a.username)}</b><br><span class="muted">${esc(a.display_name || "")}</span></td><td><button class="tiny" data-account-status="${a.id}" data-value="${a.status}">${a.status === "active" ? "Đang hoạt động" : "Đã khóa"}</button></td><td><label class="check"><input type="checkbox" data-account-gemini="${a.id}" ${a.gemini_enabled ? "checked" : ""}> Cho phép</label></td><td><button class="tiny ${a.app_locked ? "danger" : ""}" data-account-lock="${a.id}" data-value="${a.app_locked}">${a.app_locked ? "Đang khóa" : "Đang mở"}</button></td></tr>`).join("");
      $("accountsBody").innerHTML = html || `<tr><td colspan="4">Chưa có tài khoản nào.</td></tr>`;
      $("accountsBody").querySelectorAll("[data-account-status]").forEach(btn => btn.addEventListener("click", async () => {
        const id = btn.dataset.accountStatus; const next = btn.dataset.value === "active" ? "locked" : "active";
        try { await api("/admin/accounts/" + id, { method: "PATCH", body: JSON.stringify({ status: next }) }); loadAccounts(); }
        catch (e) { status($("dashStatus"), e.message, true); }
      }));
      $("accountsBody").querySelectorAll("[data-account-gemini]").forEach(box => box.addEventListener("change", async () => {
        try { await api("/admin/accounts/" + box.dataset.accountGemini, { method: "PATCH", body: JSON.stringify({ gemini_enabled: box.checked }) }); }
        catch (e) { box.checked = !box.checked; status($("dashStatus"), e.message, true); }
      }));
      $("accountsBody").querySelectorAll("[data-account-lock]").forEach(btn => btn.addEventListener("click", async () => {
        const id = btn.dataset.accountLock; const next = btn.dataset.value !== "true";
        try { await api("/admin/accounts/" + id, { method: "PATCH", body: JSON.stringify({ app_locked: next }) }); loadAccounts(); }
        catch (e) { status($("dashStatus"), e.message, true); }
      }));
    } catch (e) { status($("dashStatus"), e.message, true); }
  }
  async function loadTokens() {
    try {
      const d = await api("/admin/tokens");
      const accountNames = Object.fromEntries(accounts.map(a => [a.id, a.username]));
      const html = (d.tokens || []).map(t => `<tr><td>${esc(accountNames[t.account_id] || t.account_id)}</td><td>${esc(t.token_type)}</td><td>${fmtDate(t.expires_at)}</td><td><label class="check"><input type="checkbox" data-token-gemini="${t.id}" ${t.gemini_enabled ? "checked" : ""} ${t.status !== "active" ? "disabled" : ""}> Cho phép</label></td><td><span class="pill ${t.status === "active" ? "" : "bad"}">${esc(t.status)}</span></td><td>${t.status === "active" ? `<button class="tiny" data-extend="${t.id}">+30 ngày</button> <button class="tiny danger" data-revoke="${t.id}">Thu hồi</button>` : "—"}</td></tr>`).join("");
      $("tokensBody").innerHTML = html || `<tr><td colspan="6">Chưa có token.</td></tr>`;
      $("tokensBody").querySelectorAll("[data-token-gemini]").forEach(box => box.addEventListener("change", async () => {
        try { await api("/admin/gemini", { method: "POST", body: JSON.stringify({ scope: "token", id: box.dataset.tokenGemini, enabled: box.checked }) }); }
        catch (e) { box.checked = !box.checked; status($("dashStatus"), e.message, true); }
      }));
      $("tokensBody").querySelectorAll("[data-extend]").forEach(btn => btn.addEventListener("click", async () => {
        const days = Number(prompt("Gia hạn thêm bao nhiêu ngày?", "30") || 0); if (!days) return;
        try { await api("/admin/tokens/" + btn.dataset.extend + "/extend", { method: "POST", body: JSON.stringify({ days }) }); loadTokens(); }
        catch (e) { status($("dashStatus"), e.message, true); }
      }));
      $("tokensBody").querySelectorAll("[data-revoke]").forEach(btn => btn.addEventListener("click", async () => {
        if (!confirm("Thu hồi token này ngay lập tức?")) return;
        try { await api("/admin/tokens/" + btn.dataset.revoke + "/revoke", { method: "POST", body: "{}" }); loadTokens(); loadOverview(); }
        catch (e) { status($("dashStatus"), e.message, true); }
      }));
    } catch (e) { status($("dashStatus"), e.message, true); }
  }
  async function loadCodes() {
    try { const d = await api("/admin/getkey-codes"); $("codesBody").innerHTML = (d.codes || []).map(c => `<tr><td>${esc(c.id)}</td><td><span class="pill ${c.status === "pending" ? "" : "bad"}">${esc(c.status)}</span></td><td>${c.token_days} ngày</td><td>${fmtDate(c.expires_at)}</td><td>${c.gemini_enabled ? "Có" : "Không"}</td></tr>`).join("") || `<tr><td colspan="5">Chưa phát hành mã.</td></tr>`; }
    catch (e) { status($("dashStatus"), e.message, true); }
  }
  async function loadProducts() {
    try {
      const d = await api("/admin/products");
      $("productsBody").innerHTML = (d.products || []).map(p => `<tr><td><b>${esc(p.name)}</b></td><td>${Number(p.price_amount).toLocaleString("vi-VN")} ${esc(p.currency)}</td><td>${p.token_days} ngày</td><td>${p.token_gemini_enabled ? "Có" : "Không"}</td><td><button class="tiny ${p.active ? "" : "danger"}" data-product-toggle="${p.id}" data-active="${p.active}">${p.active ? "Đang bán" : "Đã ẩn"}</button></td></tr>`).join("") || `<tr><td colspan="5">Chưa có gói sản phẩm.</td></tr>`;
      $("productsBody").querySelectorAll("[data-product-toggle]").forEach(btn => btn.addEventListener("click", async () => {
        try { await api("/admin/products/" + btn.dataset.productToggle, { method: "PATCH", body: JSON.stringify({ active: btn.dataset.active !== "true" }) }); await loadProducts(); }
        catch (e) { status($("dashStatus"), e.message, true); }
      }));
    } catch (e) { status($("dashStatus"), e.message, true); }
  }
  async function loadAiModel() {
    try {
      const d = await api("/admin/ai-model");
      const select = $("aiModelSelect");
      const models = d.models || [];
      select.innerHTML = models.map(m => `<option value="${esc(m)}">${esc(m)}</option>`).join("");
      if (d.model && models.indexOf(d.model) >= 0) select.value = d.model;
      $("thinkingEnabled").checked = d.thinking_enabled !== false;
      status($("aiModelStatus"), "Model mặc định hiện tại: " + (d.model || "chưa thiết lập") + " · Thinking " + (d.thinking_enabled === false ? "OFF" : "ON"));
    } catch (e) { status($("aiModelStatus"), e.message, true); }
  }
  $("aiModelForm").addEventListener("submit", async e => {
    e.preventDefault(); status($("aiModelStatus"), "Đang lưu model Gemini…");
    try {
      const d = await api("/admin/ai-model", { method: "POST", body: JSON.stringify({ model: $("aiModelSelect").value, thinking_enabled: $("thinkingEnabled").checked }) });
      status($("aiModelStatus"), d.message || "Đã lưu cấu hình AI.");
    } catch (err) { status($("aiModelStatus"), err.message, true); }
  });
  async function loadOrders() {
    try {
      const d = await api("/admin/orders");
      $("ordersBody").innerHTML = (d.orders || []).map(o => `<tr><td>${esc(o.id)}</td><td>${esc(o.buyer_username)}</td><td>${esc(o.product && o.product.name || "Gói")}</td><td>${Number(o.amount).toLocaleString("vi-VN")} ${esc(o.currency)}</td><td><span class="pill ${o.status === "paid" ? "" : "bad"}">${esc(o.status)}</span></td><td>${o.status === "pending" ? `<button class="tiny" data-mark-paid="${o.id}">Xác nhận đã thu</button>` : "—"}</td></tr>`).join("") || `<tr><td colspan="6">Chưa có đơn hàng.</td></tr>`;
      $("ordersBody").querySelectorAll("[data-mark-paid]").forEach(btn => btn.addEventListener("click", async () => {
        if (!confirm("Chỉ xác nhận sau khi bạn đã kiểm tra tiền thực nhận. Tiếp tục?")) return;
        const reference = prompt("Mã giao dịch / ghi chú (có thể để trống):", "ADMIN_MANUAL");
        if (reference === null) return;
        try { const result = await api("/admin/orders/" + btn.dataset.markPaid + "/mark-paid", { method: "POST", body: JSON.stringify({ payment_reference: reference || "ADMIN_MANUAL" }) }); status($("dashStatus"), result.message); await Promise.all([loadOrders(), loadOverview()]); }
        catch (e) { status($("dashStatus"), e.message, true); }
      }));
    } catch (e) { status($("dashStatus"), e.message, true); }
  }
  $("createAccountForm").addEventListener("submit", async e => {
    e.preventDefault(); status($("dashStatus"), "Đang tạo tài khoản và token…");
    try {
      const d = await api("/admin/accounts", { method: "POST", body: JSON.stringify({ username: $("newUsername").value, display_name: $("newDisplayName").value,
        days: Number($("newDays").value || 30), gemini_enabled: $("newGemini").checked }) });
      $("issuedToken").textContent = d.issued_token; $("issuedBox").classList.remove("hidden");
      status($("dashStatus"), d.message); $("createAccountForm").reset(); $("newDays").value = "30";
      await Promise.all([loadOverview(), loadAccounts(), loadTokens()]);
    } catch (err) { status($("dashStatus"), err.message, true); }
  });
  $("copyToken").addEventListener("click", async () => {
    try { await navigator.clipboard.writeText($("issuedToken").textContent); $("copyToken").textContent = "Đã sao chép"; }
    catch { status($("dashStatus"), "Không sao chép tự động được. Hãy chọn và copy token.", true); }
  });
  $("lockBtn").addEventListener("click", async () => {
    const locked = $("lockBtn").dataset.locked !== "true";
    if (locked && !confirm("Khóa ứng dụng trên toàn hệ thống? Người dùng hiện tại sẽ không gọi được API.")) return;
    try { const d = await api("/admin/app-lock", { method: "POST", body: JSON.stringify({ locked }) }); status($("dashStatus"), d.message); loadOverview(); }
    catch (e) { status($("dashStatus"), e.message, true); }
  });
  $("freeCodeForm").addEventListener("submit", async e => {
    e.preventDefault(); status($("freeCodeStatus"), "Đang tạo mã miễn phí…");
    try { const d = await api("/admin/getkey-codes", { method: "POST", body: JSON.stringify({ token_days: Number($("freeCodeDays").value), valid_hours: Number($("freeCodeHours").value), gemini_enabled: $("freeCodeGemini").checked }) });
      $("freeCodeValue").textContent = d.code; $("freeCodeBox").classList.remove("hidden"); status($("freeCodeStatus"), d.message); loadCodes();
    } catch (e) { status($("freeCodeStatus"), e.message, true); }
  });
  $("copyFreeCode").addEventListener("click", async () => { try { await navigator.clipboard.writeText($("freeCodeValue").textContent); $("copyFreeCode").textContent = "Đã sao chép"; } catch { status($("freeCodeStatus"), "Hãy copy mã thủ công.", true); } });
  $("productForm").addEventListener("submit", async e => {
    e.preventDefault(); status($("productStatus"), "Đang lưu gói…");
    try {
      await api("/admin/products", { method: "POST", body: JSON.stringify({ name: $("productName").value, description: $("productDesc").value,
        price_amount: Number($("productPrice").value), token_days: Number($("productDays").value), token_gemini_enabled: $("productGemini").checked }) });
      status($("productStatus"), "Đã lưu gói bán."); $("productForm").reset(); $("productDays").value = "30"; await loadProducts();
    } catch (e) { status($("productStatus"), e.message, true); }
  });
  if (adminToken) api("/admin/me").then(d => showDashboard(d.admin)).catch(logout);
})();
