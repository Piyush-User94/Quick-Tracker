(() => {
  const $ = (selector, root = document) => root.querySelector(selector);
  const page = document.body.dataset.page || "home";
  const statuses = ["BOOKED", "PICKUP_SCHEDULED", "PICKED_UP", "IN_TRANSIT", "ARRIVED_AT_HUB", "OUT_FOR_DELIVERY", "DELIVERED", "DELIVERY_FAILED", "RETURN_IN_TRANSIT", "RETURNED", "CANCELLED"];
  const transitions = {
    BOOKED: ["PICKUP_SCHEDULED", "PICKED_UP", "CANCELLED"], PICKUP_SCHEDULED: ["PICKED_UP", "CANCELLED"],
    PICKED_UP: ["IN_TRANSIT", "DELIVERY_FAILED"], IN_TRANSIT: ["ARRIVED_AT_HUB", "OUT_FOR_DELIVERY", "DELIVERY_FAILED", "RETURN_IN_TRANSIT"],
    ARRIVED_AT_HUB: ["IN_TRANSIT", "OUT_FOR_DELIVERY", "RETURN_IN_TRANSIT"], OUT_FOR_DELIVERY: ["DELIVERED", "DELIVERY_FAILED"],
    DELIVERY_FAILED: ["OUT_FOR_DELIVERY", "RETURN_IN_TRANSIT", "RETURNED"], RETURN_IN_TRANSIT: ["ARRIVED_AT_HUB", "RETURNED"],
    DELIVERED: [], RETURNED: [], CANCELLED: []
  };
  let currentUser = null;
  let staffChoices = [];
  let refreshAdminParcelList = null;
  const nice = (value) => String(value || "Unknown").replaceAll("_", " ").toLowerCase().replace(/\b\w/g, (letter) => letter.toUpperCase());
  const date = (value) => value ? new Date(value).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" }) : "Date unavailable";
  const node = (tag, cls, text) => { const item = document.createElement(tag); if (cls) item.className = cls; if (text !== undefined) item.textContent = text; return item; };
  const message = (target, text, error = false) => { if (!target) return; target.textContent = text || ""; target.classList.toggle("error", error); };
  const query = (entries) => { const params = new URLSearchParams(); Object.entries(entries).forEach(([key, value]) => { if (value !== "" && value != null) params.set(key, value); }); return params.toString(); };
  const toast = (text) => { const target = $("#toast"); if (!target) return; target.textContent = text; target.classList.add("show"); setTimeout(() => target.classList.remove("show"), 3000); };
  const safeMap = (parcel) => { if (window.quickTrackMaps && parcel?.id) window.quickTrackMaps.showParcelMap(parcel.id, parcel.trackingNumber); else toast("Map is unavailable on this page."); };
  const setBusy = (form, busy) => { const button = form.querySelector("button[type=submit]"); if (button) { button.disabled = busy; button.dataset.originalText ||= button.textContent; button.textContent = busy ? "Working…" : button.dataset.originalText; } };
  const authPage = (href) => { location.href = href; };

  function renderTracking(result, target) {
    target.replaceChildren();
    const card = node("article", "panel tracking-summary");
    const heading = node("div", "section-title");
    const title = node("div");
    title.append(node("span", "eyebrow", "TRACKING NUMBER"), node("h2", "", result.trackingNumber));
    heading.append(title, node("span", `status-badge status-${String(result.status || "").toLowerCase()}`, nice(result.status)));
    card.append(heading, node("p", "muted", `Booked ${date(result.createdAt)} · Public tracking hides private contact and address data.`));
    const timeline = node("ol", "timeline");
    (result.trackingHistory || []).slice().reverse().forEach((event) => {
      const entry = node("li", "timeline-item");
      entry.append(node("span", "timeline-dot"), node("div", "timeline-copy", ""));
      const copy = entry.querySelector(".timeline-copy");
      copy.append(node("strong", "", nice(event.status)), node("span", "", event.location || "Location not provided"), node("time", "", date(event.timestamp)));
      if (event.remarks) copy.append(node("p", "muted", event.remarks));
      timeline.append(entry);
    });
    if (!timeline.childElementCount) timeline.append(node("li", "empty-state", "No tracking events have been recorded yet."));
    card.append(timeline);
    target.append(card);
  }

  function parcelCard(parcel, options = {}) {
    const card = node("article", "record-card");
    const info = node("div", "record-main");
    info.append(node("span", "eyebrow", parcel.trackingNumber || "Parcel"), node("h3", "", parcel.description || "Parcel booking"), node("p", "", parcel.deliveryAddress || "Destination unavailable"), node("small", "muted", `Booked ${date(parcel.createdAt)} · ${Number(parcel.weightKg || 0).toFixed(2)} kg`));
    const meta = node("div", "record-meta");
    meta.append(node("span", `status-badge status-${String(parcel.status || "").toLowerCase()}`, nice(parcel.status)));
    const actions = node("div", "record-actions");
    const details = node("a", "button quiet small", "Details"); details.href = `parcel-details.html?id=${encodeURIComponent(parcel.id)}`; actions.append(details);
    if (options.map) { const map = node("button", "button quiet small", "Map"); map.type = "button"; map.addEventListener("click", () => safeMap(parcel)); actions.append(map); }
    if (options.staff) { const update = node("a", "button dark small", "Update"); update.href = `update-tracking.html?id=${encodeURIComponent(parcel.id)}`; actions.append(update); }
    if (options.admin) { const update = node("a", "button dark small", "Update status"); update.href = `update-tracking.html?id=${encodeURIComponent(parcel.id)}`; actions.append(update); }
    meta.append(actions); card.append(info, meta);
    if (options.customerName || options.assignedStaffName) {
      const people = node("p", "record-people", `${options.customerName ? `Customer: ${options.customerName}` : ""}${options.customerName && options.assignedStaffName ? " · " : ""}${options.assignedStaffName ? `Assigned: ${options.assignedStaffName}` : "Unassigned"}`);
      card.append(people);
    }
    if (options.admin) card.append(adminControls(parcel, options));
    return card;
  }

  function adminControls(parcel, options) {
    const tools = node("div", "admin-controls");
    const assignSelect = node("select"); assignSelect.setAttribute("aria-label", `Assign staff to ${parcel.trackingNumber}`); assignSelect.append(new Option("Assign active staff…", ""));
    staffChoices.forEach((staff) => assignSelect.append(new Option(staff.fullName, staff.id, false, staff.id === parcel.assignedStaffId)));
    const assign = node("button", "button quiet small", "Assign"); assign.type = "button";
    assign.addEventListener("click", async () => {
      try { if (!assignSelect.value) throw new Error("Choose an active staff account first."); await apiRequest(`/admin/parcels/${encodeURIComponent(parcel.id)}/assign`, { method: "PATCH", body: JSON.stringify({ staffId: assignSelect.value }) }); toast("Staff assignment saved."); loadAdminParcels(); }
      catch (error) { toast(error.message); }
    });
    tools.append(assignSelect, assign);
    if (options.update !== false) {
      const status = node("select"); status.setAttribute("aria-label", `Next status for ${parcel.trackingNumber}`); status.append(new Option("Next status…", ""));
      (transitions[parcel.status] || []).forEach((item) => status.append(new Option(nice(item), item)));
      const location = node("input"); location.placeholder = "Scan location / hub"; location.maxLength = 160; location.setAttribute("aria-label", "Scan location");
      const remarks = node("input"); remarks.placeholder = "Remarks (optional)"; remarks.maxLength = 500; remarks.setAttribute("aria-label", "Status remarks");
      const save = node("button", "button primary small", "Save update"); save.type = "button";
      save.addEventListener("click", async () => {
        try { if (!status.value || !location.value.trim()) throw new Error("Choose a valid next status and enter a scan location."); await apiRequest(`/admin/parcels/${encodeURIComponent(parcel.id)}/status`, { method: "PATCH", body: JSON.stringify({ status: status.value, location: location.value.trim(), remarks: remarks.value.trim(), coordinates: null }) }); toast("Tracking history updated."); runAdminParcels(); }
        catch (error) { toast(error.message); }
      });
      tools.append(status, location, remarks, save);
    }
    return tools;
  }

  function renderPageLinks(host, pageData, onPage) {
    host.replaceChildren();
    if ((pageData.totalPages || 0) <= 1) return;
    const summary = node("span", "muted", `Page ${pageData.page + 1} of ${pageData.totalPages} · ${pageData.totalElements} records`);
    const controls = node("div", "pagination-controls");
    const previous = node("button", "button quiet small", "← Previous"); previous.type = "button"; previous.disabled = pageData.page <= 0; previous.addEventListener("click", () => onPage(pageData.page - 1));
    const next = node("button", "button quiet small", "Next →"); next.type = "button"; next.disabled = pageData.page + 1 >= pageData.totalPages; next.addEventListener("click", () => onPage(pageData.page + 1));
    controls.append(previous, next); host.append(summary, controls);
  }

  async function loadPageList({ form, result, pagination, endpoint, renderOptions = {}, initialPage = 0 }) {
    let pageNumber = initialPage;
    const submit = async (event) => {
      event?.preventDefault(); if (event?.type === "submit") pageNumber = 0;
      const data = form ? Object.fromEntries(new FormData(form).entries()) : {};
      result.replaceChildren(node("p", "muted", "Loading records…"));
      try {
        const response = await apiRequest(`${endpoint}?${query({ ...data, page: pageNumber, size: 10 })}`);
        result.replaceChildren();
        if (!response.content?.length) result.append(node("div", "empty-state panel", "No matching records were found."));
        response.content?.forEach((item) => {
          const parcel = item.parcel || item;
          result.append(parcelCard(parcel, { ...renderOptions, customerName: item.customerName, assignedStaffName: item.assignedStaffName }));
        });
        if (pagination) renderPageLinks(pagination, response, (nextPage) => { pageNumber = nextPage; submit(); });
      } catch (error) { result.replaceChildren(node("p", "form-message error", error.message)); if (pagination) pagination.replaceChildren(); }
    };
    if (form) {
      form.addEventListener("submit", submit);
      form.addEventListener("reset", () => setTimeout(() => { pageNumber = 0; submit(); }, 0));
    }
    await submit();
    return () => submit();
  }

  function fillStatusSelects() {
    document.querySelectorAll("select[name=status]").forEach((select) => statuses.forEach((status) => select.append(new Option(nice(status), status))));
  }

  async function loadCustomerDashboard() {
    const [summary, response] = await Promise.all([apiRequest("/parcels/my/summary"), apiRequest("/parcels/my/search?size=5")]);
    const parcels = response.content || [];
    const metrics = $("#customer-metrics"); metrics.replaceChildren();
    const counts = summary.statusCounts || {};
    const inTransit = (counts.PICKED_UP || 0) + (counts.IN_TRANSIT || 0) + (counts.ARRIVED_AT_HUB || 0);
    const pending = (counts.BOOKED || 0) + (counts.PICKUP_SCHEDULED || 0);
    [["All parcels", summary.totalParcels], ["In transit", inTransit], ["Delivered", counts.DELIVERED || 0], ["Pending", pending]].forEach(([label, amount]) => {
      const tile = node("article", "metric-card"); tile.append(node("strong", "", String(amount)), node("span", "", label)); metrics.append(tile);
    });
    const recent = $("#customer-recent"); recent.replaceChildren();
    if (!parcels.length) recent.append(node("div", "empty-state", "No bookings yet. Your confirmed parcels will appear here."));
    parcels.slice(0, 5).forEach((parcel) => recent.append(parcelCard(parcel, { map: true })));
  }

  async function loadStaffDashboard() {
    const parcels = await apiRequest("/staff/parcels");
    const metrics = $("#staff-metrics"); metrics.replaceChildren();
    [["Assigned parcels", parcels.length], ["Needs progress", parcels.filter((p) => !["DELIVERED", "RETURNED", "CANCELLED"].includes(p.status)).length], ["Delivered", parcels.filter((p) => p.status === "DELIVERED").length]].forEach(([label, value]) => { const card = node("article", "metric-card"); card.append(node("strong", "", String(value)), node("span", "", label)); metrics.append(card); });
    const recent = $("#staff-recent"); recent.replaceChildren();
    if (!parcels.length) recent.append(node("div", "empty-state", "No parcels are assigned to your account."));
    parcels.slice(0, 5).forEach((parcel) => recent.append(parcelCard(parcel, { staff: true, map: true })));
  }

  async function loadAdminSummary() {
    const data = await apiRequest("/admin/dashboard");
    const metrics = $("#admin-metrics") || $("#report-summary");
    if (metrics) {
      metrics.replaceChildren();
      const counts = data.statusCounts || {};
      [["Total parcels", data.totalParcels], ["Customers", data.totalCustomers], ["Active staff", data.activeStaff], ["Booked", counts.BOOKED || 0], ["In transit", counts.IN_TRANSIT || 0], ["Out for delivery", counts.OUT_FOR_DELIVERY || 0], ["Delivered", counts.DELIVERED || 0], ["Cancelled", counts.CANCELLED || 0]].forEach(([label, value]) => { const card = node("article", "metric-card"); card.append(node("strong", "", String(value ?? 0)), node("span", "", label)); metrics.append(card); });
    }
    const recentTargets = [$("#admin-recent"), $("#report-recent")].filter(Boolean);
    recentTargets.forEach((target) => { target.replaceChildren(); if (!data.recentBookings?.length) target.append(node("div", "empty-state", "No parcel bookings are stored yet.")); data.recentBookings?.forEach((item) => target.append(parcelCard(item.parcel, { customerName: item.customerName, assignedStaffName: item.assignedStaffName, admin: true, update: false }))); });
    const bars = $("#status-report");
    if (bars) {
      bars.replaceChildren();
      const total = Math.max(1, Number(data.totalParcels || 0));
      statuses.forEach((status) => { const value = Number(data.statusCounts?.[status] || 0); const row = node("div", "bar-row"); const label = node("div", "bar-label"); label.append(node("span", "", nice(status)), node("strong", "", String(value))); const track = node("div", "bar-track"); const fill = node("span", `bar-fill status-${status.toLowerCase()}`); fill.style.width = `${Math.min(100, value / total * 100)}%`; track.append(fill); row.append(label, track); bars.append(row); });
    }
  }

  async function loadAdminParcels() {
    const form = $("#admin-parcel-search");
    const customerSelect = form.elements.customerId;
    const [activeStaff, customers] = await Promise.all([
      apiRequest("/admin/staff"),
      apiRequest("/admin/users/search?role=CUSTOMER&page=0&size=100")
    ]);
    staffChoices = activeStaff;
    if (!customerSelect.dataset.loaded) {
      customerSelect.replaceChildren(new Option("All customers", ""));
      customers.content.forEach((customer) => customerSelect.append(new Option(`${customer.fullName} · ${customer.email}`, customer.id)));
      customerSelect.dataset.loaded = "true";
    }
    if (refreshAdminParcelList) return refreshAdminParcelList();
    refreshAdminParcelList = await loadPageList({ form, result: $("#admin-parcel-results"), pagination: $("#admin-parcel-pagination"), endpoint: "/admin/parcels/search", renderOptions: { admin: true, map: true } });
    return refreshAdminParcelList;
  }

  async function loadAdminUsers() {
    const form = $("#admin-user-search"), result = $("#admin-user-results"), pagination = $("#admin-user-pagination");
    let pageNumber = 0;
    const submit = async (event) => {
      event?.preventDefault(); if (event?.type === "submit") pageNumber = 0;
      const filters = Object.fromEntries(new FormData(form).entries()); result.replaceChildren(node("p", "muted", "Loading accounts…"));
      try {
        const data = await apiRequest(`/admin/users/search?${query({ ...filters, page: pageNumber, size: 10 })}`); result.replaceChildren();
        if (!data.content?.length) result.append(node("div", "empty-state panel", "No accounts match these filters."));
        data.content?.forEach((user) => {
          const card = node("article", "record-card user-card"), identity = node("div", "record-main"); identity.append(node("span", "eyebrow", user.role), node("h3", "", user.fullName), node("p", "", user.email), node("small", "muted", `${user.phone || "No phone"} · Joined ${date(user.createdAt)}`));
          const actions = node("div", "user-actions"), role = node("select"); role.setAttribute("aria-label", `Role for ${user.email}`); ["CUSTOMER", "STAFF", "ADMIN"].forEach((item) => role.append(new Option(nice(item), item, false, item === user.role)));
          role.addEventListener("change", async () => { try { await apiRequest(`/admin/users/${encodeURIComponent(user.id)}/role`, { method: "PATCH", body: JSON.stringify({ role: role.value }) }); toast("User role updated."); submit(); } catch (error) { toast(error.message); submit(); } });
          const active = node("button", user.active ? "button quiet small" : "button primary small", user.active ? "Deactivate" : "Activate"); active.type = "button"; active.addEventListener("click", async () => { try { await apiRequest(`/admin/users/${encodeURIComponent(user.id)}/active`, { method: "PATCH", body: JSON.stringify({ active: !user.active }) }); toast("Account state updated."); submit(); } catch (error) { toast(error.message); } });
          actions.append(role, active); card.append(identity, actions); result.append(card);
        });
        renderPageLinks(pagination, data, (n) => { pageNumber = n; submit(); });
      } catch (error) { result.replaceChildren(node("p", "form-message error", error.message)); pagination.replaceChildren(); }
    };
    form.addEventListener("submit", submit); form.addEventListener("reset", () => setTimeout(() => { pageNumber = 0; submit(); }, 0)); await submit();
  }

  async function loadDetails() {
    const target = $("#parcel-detail"), id = new URLSearchParams(location.search).get("id");
    if (!id) { target.append(node("div", "empty-state panel", "A parcel id is required. Open a parcel from My Parcels.")); return; }
    try {
      const parcel = await apiRequest(`/parcels/${encodeURIComponent(id)}`);
      const card = node("article", "panel"); const head = node("div", "section-title"); head.append(node("div", "", ""), node("span", `status-badge status-${String(parcel.status).toLowerCase()}`, nice(parcel.status)));
      const h = node("div"); h.append(node("span", "eyebrow", "TRACKING NUMBER"), node("h2", "", parcel.trackingNumber)); head.replaceChild(h, head.firstChild); card.append(head);
      const details = node("dl", "detail-grid"); [["Description", parcel.description], ["Parcel type", nice(parcel.parcelType)], ["Weight", `${parcel.weightKg} kg`], ["Booked", date(parcel.createdAt)], ["Sender", `${parcel.sender?.name || ""} · ${parcel.sender?.phone || ""}`], ["Pickup address", parcel.pickupAddress], ["Recipient", `${parcel.receiver?.name || ""} · ${parcel.receiver?.phone || ""}`], ["Delivery address", parcel.deliveryAddress], ["Declared value", parcel.declaredValue ?? "Not provided"]].forEach(([label, value]) => { details.append(node("dt", "", label), node("dd", "", String(value ?? "Not provided"))); });
      const map = node("button", "button quiet", "View route map"); map.type = "button"; map.addEventListener("click", () => safeMap(parcel)); card.append(details, map, node("h3", "timeline-heading", "Tracking history"));
      const timeline = node("ol", "timeline"); [...(parcel.trackingHistory || [])].reverse().forEach((event) => { const li = node("li", "timeline-item"); li.append(node("span", "timeline-dot")); const copy = node("div", "timeline-copy"); copy.append(node("strong", "", nice(event.status)), node("span", "", event.location || "Location not provided"), node("time", "", date(event.timestamp))); if (event.remarks) copy.append(node("p", "muted", event.remarks)); li.append(copy); timeline.append(li); });
      if (!timeline.childElementCount) timeline.append(node("li", "empty-state", "No tracking events are recorded yet.")); card.append(timeline); target.append(card);
    } catch (error) { target.append(node("p", "form-message error", error.message)); }
  }

  async function loadUpdateTracking() {
    const form = $("#status-form"), parcelSelect = form.elements.parcelId, statusSelect = form.elements.status;
    let coordinates = null;
    const captureLocation = $("#capture-location");
    captureLocation.addEventListener("click", () => {
      if (!navigator.geolocation) { message($("#status-message"), "Device location is not available in this browser.", true); return; }
      captureLocation.disabled = true;
      navigator.geolocation.getCurrentPosition((position) => {
        coordinates = { latitude: position.coords.latitude, longitude: position.coords.longitude };
        captureLocation.textContent = "Coordinates captured ✓";
        captureLocation.disabled = false;
        message($("#status-message"), "Coordinates captured. Enter a recognizable scan location before saving.");
      }, () => {
        captureLocation.disabled = false;
        message($("#status-message"), "Location permission was denied or unavailable. You can still enter the scan location manually.", true);
      }, { enableHighAccuracy: true, timeout: 8000, maximumAge: 30000 });
    });
    try {
      const parcels = await apiRequest("/staff/parcels"); parcelSelect.replaceChildren(new Option("Choose assigned parcel…", ""));
      parcels.forEach((parcel) => parcelSelect.append(new Option(`${parcel.trackingNumber} · ${nice(parcel.status)}`, parcel.id)));
      const id = new URLSearchParams(location.search).get("id"); if (id) parcelSelect.value = id;
      const updateStatuses = () => { statusSelect.replaceChildren(new Option("Choose next status…", "")); (transitions[parcels.find((p) => p.id === parcelSelect.value)?.status] || []).forEach((item) => statusSelect.append(new Option(nice(item), item))); };
      parcelSelect.addEventListener("change", updateStatuses); updateStatuses();
      const selected = $("#selected-parcel");
      form.addEventListener("submit", async (event) => { event.preventDefault(); const target = $("#status-message"); const parcel = parcels.find((item) => item.id === parcelSelect.value); try { if (!parcel) throw new Error("Choose one of your assigned parcels."); setBusy(form, true); const payload = { status: statusSelect.value, location: form.elements.location.value.trim(), remarks: form.elements.remarks.value.trim(), coordinates }; await apiRequest(`/staff/parcels/${encodeURIComponent(parcel.id)}/status`, { method: "PATCH", body: JSON.stringify(payload) }); message(target, "Tracking update saved to parcel history."); toast("Tracking update saved."); const refreshed = await apiRequest("/staff/parcels"); const updated = refreshed.find((item) => item.id === parcel.id); if (updated) { selected.replaceChildren(parcelCard(updated, { staff: true, map: true })); parcels.splice(parcels.findIndex((item) => item.id === parcel.id), 1, updated); updateStatuses(); } }
        catch (error) { message(target, error.message, true); } finally { setBusy(form, false); } });
    } catch (error) { parcelSelect.replaceChildren(new Option(error.message, "")); }
  }

  async function loadMapSearch() {
    const form = $("#map-parcel-search"), result = $("#map-parcel-results"), pagination = $("#map-parcel-pagination");
    await loadPageList({ form, result, pagination, endpoint: "/admin/parcels/search", renderOptions: { admin: false, map: true } });
  }

  function setupSearches() {
    fillStatusSelects();
    if (page === "my-parcels") loadPageList({ form: $("#parcel-search-form"), result: $("#parcel-results"), pagination: $("#parcel-pagination"), endpoint: "/parcels/my/search", renderOptions: { map: true } });
    if (page === "staff-parcels") loadPageList({ form: $("#staff-search-form"), result: $("#staff-results"), pagination: $("#staff-pagination"), endpoint: "/staff/parcels/search", renderOptions: { staff: true, map: true } });
    if (page === "admin-parcels") loadAdminParcels();
    if (page === "admin-users") loadAdminUsers();
    if (page === "admin-map") loadMapSearch();
  }

  function setupForms() {
    const login = $("#login-form");
    if (login) login.addEventListener("submit", async (event) => { event.preventDefault(); const target = $("#login-message"); setBusy(login, true); try { const data = await apiRequest("/auth/login", { method: "POST", body: JSON.stringify(Object.fromEntries(new FormData(login).entries())) }); currentUser = data; window.quickTrackShell.renderUser(currentUser); const destination = new URLSearchParams(location.search).get("next"); authPage(destination || ({ CUSTOMER: "customer-dashboard.html", STAFF: "staff-dashboard.html", ADMIN: "admin-dashboard.html" }[currentUser.role] || "index.html")); } catch (error) { message(target, error.message, true); } finally { setBusy(login, false); } });
    const register = $("#register-form");
    if (register) register.addEventListener("submit", async (event) => { event.preventDefault(); const target = $("#register-message"); setBusy(register, true); try { const data = Object.fromEntries(new FormData(register).entries()); await apiRequest("/auth/register", { method: "POST", body: JSON.stringify(data) }); message(target, "Account created. You can now sign in."); toast("Registration complete."); setTimeout(() => authPage("login.html"), 900); } catch (error) { message(target, error.message, true); } finally { setBusy(register, false); } });
    const contact = $("#contact-form");
    if (contact) contact.addEventListener("submit", async (event) => { event.preventDefault(); const target = $("#contact-message"); setBusy(contact, true); try { const data = await apiRequest("/contact", { method: "POST", body: JSON.stringify(Object.fromEntries(new FormData(contact).entries())) }); message(target, data.message || "Your message was saved."); contact.reset(); } catch (error) { message(target, error.message, true); } finally { setBusy(contact, false); } });
    const booking = $("#booking-form");
    if (booking) booking.addEventListener("submit", async (event) => { event.preventDefault(); const target = $("#booking-result"); setBusy(booking, true); try { const values = Object.fromEntries(new FormData(booking).entries()); const payload = { sender: { name: values.senderName, phone: values.senderPhone, address: values.pickupAddress }, receiver: { name: values.receiverName, phone: values.receiverPhone, address: values.deliveryAddress }, pickupAddress: values.pickupAddress, deliveryAddress: values.deliveryAddress, description: values.description, weightKg: Number(values.weightKg), parcelType: values.parcelType, declaredValue: values.declaredValue ? Number(values.declaredValue) : null }; const parcel = await apiRequest("/parcels", { method: "POST", body: JSON.stringify(payload) }); target.replaceChildren(node("span", "success-text", `Booking saved. Tracking number: ${parcel.trackingNumber}`)); const link = node("a", "button quiet", "View parcel details"); link.href = `parcel-details.html?id=${encodeURIComponent(parcel.id)}`; target.append(link); booking.reset(); } catch (error) { message(target, error.message, true); } finally { setBusy(booking, false); } });
    const profile = $("#profile-form");
    if (profile) (async () => { try { const user = await apiRequest("/users/me"); profile.elements.fullName.value = user.fullName || ""; profile.elements.email.value = user.email || ""; profile.elements.phone.value = user.phone || ""; } catch (error) { message($("#profile-message"), error.message, true); } })();
    if (profile) profile.addEventListener("submit", async (event) => { event.preventDefault(); const target = $("#profile-message"); setBusy(profile, true); try { const data = { fullName: profile.elements.fullName.value.trim(), phone: profile.elements.phone.value.trim() }; await apiRequest("/users/me", { method: "PATCH", body: JSON.stringify(data) }); message(target, "Profile saved."); toast("Profile updated."); } catch (error) { message(target, error.message, true); } finally { setBusy(profile, false); } });
    const trackingForms = [$("#track-form"), $("#home-track-form"), $("#dashboard-track-form")].filter(Boolean);
    trackingForms.forEach((form) => form.addEventListener("submit", async (event) => { event.preventDefault(); const input = form.elements.trackingNumber; const number = input.value.trim(); if (page === "home" || form.id === "dashboard-track-form") { authPage(`track.html?trackingNumber=${encodeURIComponent(number)}`); return; } const target = $("#tracking-result"); target.replaceChildren(node("p", "muted", "Looking up parcel…")); try { const result = await apiRequest(`/tracking/${encodeURIComponent(number)}`); renderTracking(result, target); } catch (error) { target.replaceChildren(node("p", "form-message error", error.message)); } }));
    const logout = $("#logout-button");
    if (logout) logout.addEventListener("click", async () => { try { await apiRequest("/auth/logout", { method: "POST" }); } catch { /* Clear local role UI even if the session already expired. */ } currentUser = null; authPage("index.html"); });
    const refresh = $("#admin-refresh"); if (refresh) refresh.addEventListener("click", () => loadAdminSummary().catch((error) => toast(error.message)));
    const reportRefresh = $("#report-refresh"); if (reportRefresh) reportRefresh.addEventListener("click", () => loadAdminSummary().catch((error) => toast(error.message)));
  }

  async function initialize() {
    try { currentUser = await apiRequest("/auth/me"); } catch { currentUser = null; }
    window.quickTrackShell.renderUser(currentUser);
    const required = document.body.dataset.requires;
    if (required && !currentUser) { authPage(`login.html?next=${encodeURIComponent(location.pathname.split("/").pop() + location.search)}`); return; }
    if (required && required !== "AUTH" && required !== currentUser?.role) {
      const fallback = currentUser?.role === "CUSTOMER" ? "customer-dashboard.html" : currentUser?.role === "STAFF" ? "staff-dashboard.html" : currentUser?.role === "ADMIN" ? "admin-dashboard.html" : "index.html";
      toast("This page is not available for your account role."); authPage(fallback); return;
    }
    setupForms();
    if (page === "update-tracking") loadUpdateTracking();
    if (["track", "home"].includes(page)) {
      const number = new URLSearchParams(location.search).get("trackingNumber");
      if (number && $("#tracking-number")) { $("#tracking-number").value = number; $("#track-form").requestSubmit(); }
      if (number && page === "home") location.href = `track.html?trackingNumber=${encodeURIComponent(number)}`;
    }
    if (page === "customer-dashboard") { const welcome = $("#welcome-line"); if (welcome) welcome.textContent = `Welcome, ${currentUser.fullName}. Here's the latest from your bookings.`; loadCustomerDashboard().catch((error) => toast(error.message)); }
    if (page === "staff-dashboard") loadStaffDashboard().catch((error) => toast(error.message));
    if (page === "admin-dashboard" || page === "admin-reports") loadAdminSummary().catch((error) => toast(error.message));
    if (page === "parcel-details") loadDetails();
    if (["my-parcels", "staff-parcels", "admin-parcels", "admin-users", "admin-map"].includes(page)) setupSearches();
  }
  initialize();
})();
