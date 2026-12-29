(() => {
  "use strict";
  const API = String(window.NEBULA_API_BASE || "").replace(/\/+$/, "");
  const $ = id => document.getElementById(id);
  const TOKEN_KEY = "nebula_admin_token";
  let adminToken = sessionStorage.getItem(TOKEN_KEY) || "";
  let accounts = [];
  let overviewState = { app_locked: false };

  const esc = value => String(value ?? "").replace(/[&<>"']/g, c => ({
    "&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"
  }[c]));
  const date = value => value ? new Date(value).toLocaleString("vi-VN",{dateStyle:"medium",timeStyle:"short"}) : "Không thời hạn";
  const money = (value,currency="VND") => `${Number(value || 0).toLocaleString("vi-VN")} ${esc(currency)}`;

  function toast(message, type="success", timeout=3600) {
    const node = document.createElement("div");
    node.className = `toast ${type}`;
    node.textContent = message || (type === "error" ? "Có lỗi xảy ra." : "Thao tác hoàn tất.");
    $("toastRegion").appendChild(node);
    setTimeout(() => node.remove(), timeout);
  }
  function setStatus(id, message, type="") {
    const el = $(id); if (!el) return;
    el.textContent = message || "";
    el.className = `inline-status ${type}`;
  }
  function setConnection(online) {
    const el = $("connectionState");
    el.classList.toggle("online", !!online);
    el.innerHTML = `<i></i> ${online ? "API đã kết nối" : "API chưa kết nối"}`;
  }
  async function api(path, options={}) {
    if (!API) throw new Error("Thiếu cấu hình NEBULA_API_BASE trong config.js.");
    const headers = { ...(options.headers || {}) };
    if (options.body !== undefined && !headers["Content-Type"]) headers["Content-Type"] = "application/json";
    if (adminToken) headers.Authorization = `Bearer ${adminToken}`;
    let response;
    try {
      response = await fetch(API + path, { ...options, headers, mode:"cors", cache:"no-store" });
    } catch {
      throw new Error("Không kết nối được Worker API. Kiểm tra URL Worker và ALLOWED_ORIGINS (CORS).");
    }
    const contentType = response.headers.get("content-type") || "";
    const data = contentType.includes("application/json") ? await response.json().catch(() => ({})) : {};
    if (!response.ok || data.success === false) {
      if (response.status === 401 && adminToken && path !== "/admin/login") {
        clearSession();
        showLogin();
      }
      throw new Error(data.message || `API trả về HTTP ${response.status}.`);
    }
    setConnection(true);
    return data;
  }
  function clearSession() {
    adminToken = "";
    sessionStorage.removeItem(TOKEN_KEY);
  }
  function showLogin() {
    $("dashboard").classList.add("hidden");
    $("loginView").classList.remove("hidden");
    $("adminBadge").classList.add("hidden");
    $("logoutBtn").classList.add("hidden");
  }
  function showDashboard(admin) {
    $("loginView").classList.add("hidden");
    $("dashboard").classList.remove("hidden");
    $("adminBadge").classList.remove("hidden");
    $("logoutBtn").classList.remove("hidden");
    $("adminName").textContent = admin?.username || "Admin";
    refreshAll();
  }
  function logout() {
    clearSession();
    showLogin();
    toast("Đã đăng xuất khỏi phiên Admin.", "info");
  }
  function statusPill(value) {
    const active = value === "active" || value === "pending" || value === true;
    return `<span class="pill ${active ? "" : "bad"}">${esc(value === true ? "Đang mở" : value === false ? "Đang khóa" : value)}</span>`;
  }
  function emptyRow(cols, message) {
    return `<tr><td colspan="${cols}" class="empty">${esc(message)}</td></tr>`;
  }

  async function loadOverview() {
    try {
      const d = await api("/admin/overview");
      const v = d.overview || {};
      overviewState.app_locked = !!v.app_locked;
      $("statAccounts").textContent = v.accounts ?? 0;
      $("statTokens").textContent = v.active_tokens ?? 0;
      $("statOrders").textContent = v.pending_orders ?? 0;
      $("statLock").textContent = v.app_locked ? "ĐANG KHÓA" : "ĐANG MỞ";
      $("statLock").style.color = v.app_locked ? "var(--bad)" : "var(--good)";
      $("lockLabel").textContent = v.app_locked ? "Hệ thống đang bị khóa" : "Hệ thống đang hoạt động";
      $("lockIndicator").classList.toggle("locked", !!v.app_locked);
      const label = v.app_locked ? "Mở khóa ứng dụng" : "Khóa ứng dụng";
      $("lockBtn").textContent = label;
      $("systemLockBtn").textContent = label;
      $("lockHint").textContent = v.app_locked ? "Người dùng sẽ bị từ chối đăng nhập/API cho đến khi mở khóa." : "Ứng dụng đang cho phép tài khoản hợp lệ đăng nhập.";
    } catch (e) { setStatus("dashStatus", e.message, "error"); }
  }
  async function loadAccounts() {
    try {
      const d = await api("/admin/accounts");
      accounts = d.accounts || [];
      $("accountsBody").innerHTML = accounts.map(a => `<tr>
        <td><b>${esc(a.username)}</b><br><span class="micro">${esc(a.display_name || a.id)}</span></td>
        <td><button class="tiny-btn" data-account-status="${esc(a.id)}" data-value="${esc(a.status)}">${a.status === "active" ? "Đang hoạt động" : "Đã khóa"}</button></td>
        <td><input class="table-check" type="checkbox" aria-label="Gemini ${esc(a.username)}" data-account-gemini="${esc(a.id)}" ${a.gemini_enabled ? "checked" : ""}></td>
        <td><button class="tiny-btn ${a.app_locked ? "danger" : ""}" data-account-lock="${esc(a.id)}" data-value="${a.app_locked}">${a.app_locked ? "Đang khóa" : "Đang mở"}</button></td>
        <td>${date(a.created_at)}</td></tr>`).join("") || emptyRow(5,"Chưa có tài khoản nào.");
      $("accountsBody").querySelectorAll("[data-account-status]").forEach(btn => btn.addEventListener("click", async () => {
        const next = btn.dataset.value === "active" ? "locked" : "active";
        try { await api(`/admin/accounts/${btn.dataset.accountStatus}`,{method:"PATCH",body:JSON.stringify({status:next})}); toast("Đã cập nhật trạng thái tài khoản."); await Promise.all([loadAccounts(),loadOverview()]); }
        catch(e){toast(e.message,"error");}
      }));
      $("accountsBody").querySelectorAll("[data-account-gemini]").forEach(box => box.addEventListener("change", async () => {
        try { await api(`/admin/accounts/${box.dataset.accountGemini}`,{method:"PATCH",body:JSON.stringify({gemini_enabled:box.checked})}); toast("Đã cập nhật quyền Gemini."); }
        catch(e){box.checked=!box.checked;toast(e.message,"error");}
      }));
      $("accountsBody").querySelectorAll("[data-account-lock]").forEach(btn => btn.addEventListener("click", async () => {
        const next = btn.dataset.value !== "true";
        try { await api(`/admin/accounts/${btn.dataset.accountLock}`,{method:"PATCH",body:JSON.stringify({app_locked:next})}); toast("Đã cập nhật khóa riêng."); await loadAccounts(); }
        catch(e){toast(e.message,"error");}
      }));
    } catch(e){$("accountsBody").innerHTML=emptyRow(5,e.message);setStatus("dashStatus",e.message,"error");}
  }
  async function loadTokens() {
    try {
      const d = await api("/admin/tokens");
      const names = Object.fromEntries(accounts.map(a=>[a.id,a.username]));
      const tokens = d.tokens || [];
      $("tokensBody").innerHTML = tokens.map(t=>`<tr>
        <td>${esc(names[t.account_id] || t.account_id)}</td><td>${esc(t.token_type)}</td><td>${date(t.expires_at)}</td>
        <td><input class="table-check" type="checkbox" aria-label="Gemini token" data-token-gemini="${esc(t.id)}" ${t.gemini_enabled?"checked":""} ${t.status!=="active"?"disabled":""}></td>
        <td>${statusPill(t.status)}</td><td>${t.status==="active"?`<button class="tiny-btn" data-extend="${esc(t.id)}">Gia hạn</button><button class="tiny-btn danger" data-revoke="${esc(t.id)}">Thu hồi</button>`:"—"}</td></tr>`).join("") || emptyRow(6,"Chưa có token.");
      $("tokensBody").querySelectorAll("[data-token-gemini]").forEach(box=>box.addEventListener("change",async()=>{
        try{await api("/admin/gemini",{method:"POST",body:JSON.stringify({scope:"token",id:box.dataset.tokenGemini,enabled:box.checked})});toast("Đã cập nhật quyền Gemini của token.");}
        catch(e){box.checked=!box.checked;toast(e.message,"error");}
      }));
      $("tokensBody").querySelectorAll("[data-extend]").forEach(btn=>btn.addEventListener("click",async()=>{
        const raw=prompt("Gia hạn thêm bao nhiêu ngày?","30"); if(raw===null)return;
        const days=Number(raw);if(!Number.isInteger(days)||days<1||days>3650){toast("Số ngày phải từ 1 đến 3650.","error");return;}
        try{const r=await api(`/admin/tokens/${btn.dataset.extend}/extend`,{method:"POST",body:JSON.stringify({days})});toast(r.message||"Đã gia hạn token.");await Promise.all([loadTokens(),loadOverview()]);}
        catch(e){toast(e.message,"error");}
      }));
      $("tokensBody").querySelectorAll("[data-revoke]").forEach(btn=>btn.addEventListener("click",async()=>{
        if(!confirm("Thu hồi token này ngay lập tức?"))return;
        try{const r=await api(`/admin/tokens/${btn.dataset.revoke}/revoke`,{method:"POST",body:"{}"});toast(r.message||"Đã thu hồi token.");await Promise.all([loadTokens(),loadOverview()]);}
        catch(e){toast(e.message,"error");}
      }));
    }catch(e){$("tokensBody").innerHTML=emptyRow(6,e.message);setStatus("dashStatus",e.message,"error");}
  }
  async function loadCodes(){
    try{const d=await api("/admin/getkey-codes");$("codesBody").innerHTML=(d.codes||[]).map(c=>`<tr><td>${esc(c.id)}</td><td>${statusPill(c.status)}</td><td>${Number(c.token_days)} ngày</td><td>${date(c.expires_at)}</td><td>${c.gemini_enabled?"Có":"Không"}</td></tr>`).join("")||emptyRow(5,"Chưa phát hành mã.");}
    catch(e){$("codesBody").innerHTML=emptyRow(5,e.message);}
  }
  async function loadProducts(){
    try{const d=await api("/admin/products");$("productsBody").innerHTML=(d.products||[]).map(p=>`<tr><td><b>${esc(p.name)}</b><br><span class="micro">${esc(p.description||"")}</span></td><td>${money(p.price_amount,p.currency)}</td><td>${Number(p.token_days)} ngày</td><td>${p.token_gemini_enabled?"Có":"Không"}</td><td><button class="tiny-btn ${p.active?"":"danger"}" data-product-toggle="${esc(p.id)}" data-active="${p.active}">${p.active?"Đang bán":"Đã ẩn"}</button></td></tr>`).join("")||emptyRow(5,"Chưa có gói sản phẩm.");
      $("productsBody").querySelectorAll("[data-product-toggle]").forEach(btn=>btn.addEventListener("click",async()=>{
        try{await api(`/admin/products/${btn.dataset.productToggle}`,{method:"PATCH",body:JSON.stringify({active:btn.dataset.active!=="true"})});toast("Đã cập nhật trạng thái gói.");await loadProducts();}
        catch(e){toast(e.message,"error");}
      }));
    }catch(e){$("productsBody").innerHTML=emptyRow(5,e.message);}
  }
  async function loadOrders(){
    try{const d=await api("/admin/orders");$("ordersBody").innerHTML=(d.orders||[]).map(o=>`<tr><td>${esc(o.id)}</td><td>${esc(o.buyer_username)}</td><td>${esc(o.product?.name||"Gói")}</td><td>${money(o.amount,o.currency)}</td><td>${statusPill(o.status)}</td><td>${o.status==="pending"?`<button class="tiny-btn" data-mark-paid="${esc(o.id)}">Xác nhận đã thu</button>`:"—"}</td></tr>`).join("")||emptyRow(6,"Chưa có đơn hàng.");
      $("ordersBody").querySelectorAll("[data-mark-paid]").forEach(btn=>btn.addEventListener("click",async()=>{
        if(!confirm("Chỉ xác nhận sau khi đã kiểm tra tiền thực nhận. Tiếp tục?"))return;
        const reference=prompt("Mã giao dịch / ghi chú:","ADMIN_MANUAL");if(reference===null)return;
        try{const r=await api(`/admin/orders/${btn.dataset.markPaid}/mark-paid`,{method:"POST",body:JSON.stringify({payment_reference:reference||"ADMIN_MANUAL"})});toast(r.message||"Đã xác nhận đơn hàng.");await Promise.all([loadOrders(),loadOverview()]);}
        catch(e){toast(e.message,"error");}
      }));
    }catch(e){$("ordersBody").innerHTML=emptyRow(6,e.message);}
  }
  async function loadAiModel(){
    try{const d=await api("/admin/ai-model");const select=$("aiModelSelect");select.innerHTML=(d.models||[]).map(m=>`<option value="${esc(m)}">${esc(m)}</option>`).join("");if(d.model)select.value=d.model;$("thinkingEnabled").checked=d.thinking_enabled!==false;setStatus("aiModelStatus",`Model: ${d.model||"chưa thiết lập"} · Thinking ${d.thinking_enabled===false?"OFF":"ON"}`,"success");}
    catch(e){setStatus("aiModelStatus",e.message,"error");}
  }
  async function refreshAll(){
    await Promise.all([loadOverview(),loadAccounts()]);
    await Promise.all([loadTokens(),loadCodes(),loadProducts(),loadOrders(),loadAiModel()]);
  }

  $("loginForm").addEventListener("submit",async e=>{
    e.preventDefault();const button=e.submitter;button.disabled=true;button.textContent="Đang đăng nhập…";setStatus("loginStatus","Đang xác thực Admin…");
    try{const d=await api("/admin/login",{method:"POST",body:JSON.stringify({username:$("loginUser").value.trim(),password:$("loginPass").value})});adminToken=d.token;sessionStorage.setItem(TOKEN_KEY,adminToken);setConnection(true);toast("Đăng nhập thành công.");showDashboard(d.admin);}
    catch(err){setStatus("loginStatus",err.message,"error");setConnection(false);}
    finally{button.disabled=false;button.innerHTML='Đăng nhập <span>→</span>';}
  });
  $("bootstrapForm").addEventListener("submit",async e=>{
    e.preventDefault();try{const d=await api("/admin/bootstrap",{method:"POST",headers:{"X-Bootstrap-Key":$("bootstrapKey").value},body:JSON.stringify({username:$("bootstrapUser").value,password:$("bootstrapPass").value})});setStatus("loginStatus",d.message,"success");toast(d.message,"success");}
    catch(err){setStatus("loginStatus",err.message,"error");toast(err.message,"error");}
  });
  $("logoutBtn").addEventListener("click",logout);
  $("refreshBtn").addEventListener("click",()=>refreshAll().then(()=>toast("Đã làm mới dữ liệu.")));
  $("refreshAccounts").addEventListener("click",loadAccounts);
  $("tokensRefresh").addEventListener("click",loadTokens);
  $("codesRefresh").addEventListener("click",loadCodes);
  $("productsRefresh").addEventListener("click",loadProducts);
  $("ordersRefresh").addEventListener("click",loadOrders);
  $("copyToken").addEventListener("click",async()=>{try{await navigator.clipboard.writeText($("issuedToken").textContent);toast("Đã sao chép token.");}catch{toast("Không thể sao chép tự động. Hãy chọn và copy token.","error");}});
  $("copyFreeCode").addEventListener("click",async()=>{try{await navigator.clipboard.writeText($("freeCodeValue").textContent);toast("Đã sao chép mã GetKey.");}catch{toast("Không thể sao chép tự động. Hãy copy thủ công.","error");}});

  $("createAccountForm").addEventListener("submit",async e=>{
    e.preventDefault();
    try{const d=await api("/admin/accounts",{method:"POST",body:JSON.stringify({username:$("newUsername").value.trim(),display_name:$("newDisplayName").value,days:Number($("newDays").value||30),gemini_enabled:$("newGemini").checked})});$("issuedToken").textContent=d.issued_token||"";$("issuedBox").classList.remove("hidden");toast(d.message||"Đã tạo tài khoản và token.");$("createAccountForm").reset();$("newDays").value="30";await Promise.all([loadOverview(),loadAccounts(),loadTokens()]);}
    catch(err){toast(err.message,"error");}
  });
  async function toggleAppLock(){
    const locked=!overviewState.app_locked;
    if(locked&&!confirm("Khóa ứng dụng trên toàn hệ thống? Người dùng hiện tại sẽ không gọi được API."))return;
    try{const d=await api("/admin/app-lock",{method:"POST",body:JSON.stringify({locked})});toast(d.message||"Đã cập nhật trạng thái ứng dụng.");await loadOverview();}
    catch(e){toast(e.message,"error");}
  }
  $("lockBtn").addEventListener("click",toggleAppLock);
  $("systemLockBtn").addEventListener("click",toggleAppLock);

  $("freeCodeForm").addEventListener("submit",async e=>{
    e.preventDefault();try{const d=await api("/admin/getkey-codes",{method:"POST",body:JSON.stringify({token_days:Number($("freeCodeDays").value),valid_hours:Number($("freeCodeHours").value),gemini_enabled:$("freeCodeGemini").checked})});$("freeCodeValue").textContent=d.code||"";$("freeCodeBox").classList.remove("hidden");setStatus("freeCodeStatus",d.message||"Đã tạo mã.","success");toast(d.message||"Đã tạo mã GetKey.");await loadCodes();}
    catch(err){setStatus("freeCodeStatus",err.message,"error");toast(err.message,"error");}
  });
  $("productForm").addEventListener("submit",async e=>{
    e.preventDefault();try{await api("/admin/products",{method:"POST",body:JSON.stringify({name:$("productName").value,description:$("productDesc").value,price_amount:Number($("productPrice").value),token_days:Number($("productDays").value),token_gemini_enabled:$("productGemini").checked})});setStatus("productStatus","Đã lưu gói bán.","success");toast("Đã tạo gói sản phẩm.");$("productForm").reset();$("productDays").value="30";await loadProducts();}
    catch(err){setStatus("productStatus",err.message,"error");toast(err.message,"error");}
  });
  $("aiModelForm").addEventListener("submit",async e=>{
    e.preventDefault();try{const d=await api("/admin/ai-model",{method:"POST",body:JSON.stringify({model:$("aiModelSelect").value,thinking_enabled:$("thinkingEnabled").checked})});setStatus("aiModelStatus",d.message||"Đã lưu cấu hình AI.","success");toast(d.message||"Đã lưu cấu hình AI.");}
    catch(err){setStatus("aiModelStatus",err.message,"error");toast(err.message,"error");}
  });

  document.querySelectorAll(".tab").forEach(tab=>tab.addEventListener("click",()=>{
    document.querySelectorAll(".tab").forEach(t=>t.classList.toggle("active",t===tab));
    tab.scrollIntoView({behavior:"smooth",block:"nearest",inline:"center"});
  }));
  const sections=[...document.querySelectorAll(".section-block")];
  if("IntersectionObserver" in window){
    const observer=new IntersectionObserver(entries=>{
      const visible=entries.filter(x=>x.isIntersecting).sort((a,b)=>b.intersectionRatio-a.intersectionRatio)[0];
      if(!visible)return;
      document.querySelectorAll(".tab").forEach(t=>t.classList.toggle("active",t.dataset.target===visible.target.id));
    },{rootMargin:"-125px 0px -60% 0px",threshold:[0,.1,.3,.6]});
    sections.forEach(s=>observer.observe(s));
  }

  // Validate API availability without requiring a login.
  fetch(API + "/health",{cache:"no-store"}).then(r=>{if(!r.ok)throw new Error();return r.json();}).then(d=>setConnection(!!d.success)).catch(()=>setConnection(false));
  if(adminToken){
    api("/admin/me").then(d=>showDashboard(d.admin)).catch(()=>{clearSession();showLogin();});
  }
})();
