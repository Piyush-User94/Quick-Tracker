const $ = (selector, root = document) => root.querySelector(selector);
const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];
const toast = (message) => {
  const element = $("#toast");
  element.textContent = message;
  element.classList.add("show");
  window.setTimeout(() => element.classList.remove("show"), 3200);
};
const setMessage = (element, message, isError = false) => {
  element.textContent = message;
  element.classList.toggle("error", isError);
};
const formatDate = (value) => value ? new Date(value).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" }) : "Date unavailable";
let currentUser = null;

function showAuth(tab = "login") {
  $("#account").classList.remove("hidden");
  $("#account").scrollIntoView({ behavior: "smooth", block: "start" });
  setAuthTab(tab);
}
function setAuthTab(tab) {
  $$("[data-auth-tab]").forEach((button) => button.classList.toggle("active", button.dataset.authTab === tab));
  $("#login-form").classList.toggle("hidden", tab !== "login");
  $("#register-form").classList.toggle("hidden", tab !== "register");
}
function updateAuthUI() {
  $("#auth-nav").classList.toggle("hidden", Boolean(currentUser));
  $("#logout-button").classList.toggle("hidden", !currentUser);
  const isCustomer = currentUser?.role === "CUSTOMER";
  $("#customer-parcels-nav").classList.toggle("hidden", Boolean(currentUser) && !isCustomer);
  $("#my-parcels").classList.toggle("hidden", Boolean(currentUser) && !isCustomer);
  $("#booking-gate").classList.toggle("hidden", isCustomer);
  $("#booking-form").classList.toggle("hidden", !isCustomer);
  $("#parcels-gate").classList.toggle("hidden", isCustomer);
  const bookingTitle = $("#booking-gate h3");
  const bookingCopy = $("#booking-gate p");
  const bookingSignIn = $("#booking-gate button");
  if (currentUser && !isCustomer) {
    bookingTitle.textContent = "Customer access required";
    bookingCopy.textContent = "Parcel bookings are available to customer accounts. Use your role dashboard above.";
    bookingSignIn.classList.add("hidden");
  } else {
    bookingTitle.textContent = "Sign in to book a parcel";
    bookingCopy.textContent = "Your bookings stay connected to your account, so you can find them again anytime.";
    bookingSignIn.classList.remove("hidden");
  }
  $("#staff-nav").classList.toggle("hidden", !["STAFF", "ADMIN"].includes(currentUser?.role));
  $("#staff-dashboard").classList.toggle("hidden", !["STAFF", "ADMIN"].includes(currentUser?.role));
  $("#admin-nav").classList.toggle("hidden", currentUser?.role !== "ADMIN");
  $("#admin-dashboard").classList.toggle("hidden", currentUser?.role !== "ADMIN");
  if (!currentUser) $("#parcel-list").replaceChildren();
}

async function loadCurrentUser() {
  try {
    currentUser = await apiRequest("/auth/me");
    $("#account").classList.add("hidden");
    updateAuthUI();
    await loadRoleData();
  } catch {
    currentUser = null;
    updateAuthUI();
  }
}

async function loadRoleData() {
  if (currentUser?.role === "CUSTOMER") await loadParcels();
  if (["STAFF", "ADMIN"].includes(currentUser?.role)) await loadStaffParcels();
  if (currentUser?.role === "ADMIN") await loadAdminData();
}

function element(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

async function loadParcels() {
  if (!currentUser) return;
  const list = $("#parcel-list");
  list.replaceChildren(element("p", "muted", "Loading your parcel bookings…"));
  try {
    const parcels = await apiRequest("/parcels/my");
    list.replaceChildren();
    if (!parcels.length) {
      list.append(element("div", "notice-card", "No parcels yet. Your confirmed bookings will show up here."));
      return;
    }
    parcels.forEach((parcel) => {
      const card = element("article", "parcel-card");
      const idBlock = element("div");
      idBlock.append(element("strong", "", parcel.trackingNumber), element("small", "", parcel.description));
      const addressBlock = element("div");
      addressBlock.append(element("strong", "", parcel.deliveryAddress), element("small", "", `Booked ${formatDate(parcel.createdAt)}`));
      const statusBlock = element("div");
      statusBlock.append(element("span", "status-pill", String(parcel.status).replaceAll("_", " ")));
      const trackButton = element("button", "button button-outline", "Track →");
      trackButton.type = "button";
      trackButton.addEventListener("click", () => {
        $("#tracking-number").value = parcel.trackingNumber;
        location.hash = "track";
        $("#tracking-form").requestSubmit();
      });
      const mapButton = element("button", "button button-outline", "Map ↗");
      mapButton.type = "button";
      mapButton.addEventListener("click", () => window.quickTrackMaps.showParcelMap(parcel.id, parcel.trackingNumber));
      const actions = element("div", "management-actions");
      actions.append(trackButton, mapButton);
      card.append(idBlock, addressBlock, statusBlock, actions);
      list.append(card);
    });
  } catch (error) {
    list.replaceChildren(element("p", "form-message error", error.message));
  }
}

const nextStatuses = {
  BOOKED: ["PICKUP_SCHEDULED", "PICKED_UP", "CANCELLED"],
  PICKUP_SCHEDULED: ["PICKED_UP", "CANCELLED"],
  PICKED_UP: ["IN_TRANSIT", "DELIVERY_FAILED"],
  IN_TRANSIT: ["ARRIVED_AT_HUB", "OUT_FOR_DELIVERY", "DELIVERY_FAILED", "RETURN_IN_TRANSIT"],
  ARRIVED_AT_HUB: ["IN_TRANSIT", "OUT_FOR_DELIVERY", "RETURN_IN_TRANSIT"],
  OUT_FOR_DELIVERY: ["DELIVERED", "DELIVERY_FAILED"],
  DELIVERY_FAILED: ["OUT_FOR_DELIVERY", "RETURN_IN_TRANSIT", "RETURNED"],
  RETURN_IN_TRANSIT: ["ARRIVED_AT_HUB", "RETURNED"],
  DELIVERED: [], RETURNED: [], CANCELLED: []
};

function managementCard(parcel, options = {}) {
  const card = element("article", "management-card");
  const header = element("header");
  const title = element("div");
  title.append(element("h4", "", `${parcel.trackingNumber} · ${parcel.description}`),
    element("p", "", `${parcel.deliveryAddress} · ${String(parcel.status).replaceAll("_", " ")}`));
  if (options.customerName) title.append(element("small", "", `Customer: ${options.customerName}`));
  if (options.assignedStaffName) title.append(element("small", "", `Assigned: ${options.assignedStaffName}`));
  header.append(title, element("span", "status-pill", String(parcel.status).replaceAll("_", " ")));
  card.append(header);

  const actions = element("div", "management-actions");
  const mapButton = element("button", "button button-outline", "Parcel map");
  mapButton.type = "button";
  mapButton.addEventListener("click", () => window.quickTrackMaps.showParcelMap(parcel.id, parcel.trackingNumber));
  actions.append(mapButton);

  if (options.staffChoices) {
    const staffSelect = element("select");
    staffSelect.setAttribute("aria-label", `Assign staff to ${parcel.trackingNumber}`);
    staffSelect.append(new Option("Choose delivery staff…", ""));
    options.staffChoices.forEach((staff) => staffSelect.append(new Option(staff.fullName, staff.id, false, staff.id === parcel.assignedStaffId)));
    const assign = element("button", "button button-dark", "Assign");
    assign.type = "button";
    assign.addEventListener("click", async () => {
      try {
        if (!staffSelect.value) throw new Error("Choose a staff member first.");
        await apiRequest(`/admin/parcels/${encodeURIComponent(parcel.id)}/assign`, {
          method: "PATCH", body: JSON.stringify({ staffId: staffSelect.value })
        });
        toast("Parcel assigned to staff.");
        await loadAdminData();
      } catch (error) { toast(error.message); }
    });
    actions.append(staffSelect, assign);
  }

  if (options.canUpdateStatus) {
    const statusSelect = element("select");
    statusSelect.setAttribute("aria-label", `Next status for ${parcel.trackingNumber}`);
    statusSelect.append(new Option("Update status…", ""));
    (nextStatuses[parcel.status] || []).forEach((status) => statusSelect.append(new Option(status.replaceAll("_", " "), status)));
    const locationInput = element("input");
    locationInput.placeholder = "Scan location / hub";
    locationInput.maxLength = 160;
    locationInput.setAttribute("aria-label", "Scan location");
    const remarksInput = element("input");
    remarksInput.placeholder = "Remarks (optional)";
    remarksInput.maxLength = 500;
    remarksInput.setAttribute("aria-label", "Status remarks");
    const locationButton = element("button", "button button-outline", "Use device location");
    locationButton.type = "button";
    let coordinates = null;
    locationButton.addEventListener("click", () => {
      if (!navigator.geolocation) { toast("Geolocation is not available in this browser."); return; }
      locationButton.disabled = true;
      navigator.geolocation.getCurrentPosition((position) => {
        coordinates = { latitude: position.coords.latitude, longitude: position.coords.longitude };
        if (!locationInput.value.trim()) locationInput.value = "Staff scan location";
        locationButton.textContent = "Location captured ✓";
        locationButton.disabled = false;
      }, () => {
        toast("Location permission was denied or unavailable. You can still add a status update without coordinates.");
        locationButton.disabled = false;
      }, { enableHighAccuracy: true, timeout: 8000, maximumAge: 30000 });
    });
    const save = element("button", "button button-orange", "Save update");
    save.type = "button";
    const feedback = element("span", "inline-message");
    save.addEventListener("click", async () => {
      try {
        if (!statusSelect.value || !locationInput.value.trim()) throw new Error("Choose a next status and enter a scan location.");
        await apiRequest(`${options.staff ? "/staff" : "/admin"}/parcels/${encodeURIComponent(parcel.id)}/status`, {
          method: "PATCH",
          body: JSON.stringify({ status: statusSelect.value, location: locationInput.value.trim(), remarks: remarksInput.value.trim(), coordinates })
        });
        toast("Tracking history saved.");
        if (options.staff) await loadStaffParcels(); else await loadAdminData();
      } catch (error) {
        feedback.textContent = error.message;
        feedback.classList.add("error");
      }
    });
    actions.append(statusSelect, locationInput, remarksInput, locationButton, save, feedback);
  }
  card.append(actions);
  return card;
}

async function loadStaffParcels() {
  if (!currentUser || !["STAFF", "ADMIN"].includes(currentUser.role)) return;
  const list = $("#staff-parcel-list");
  list.replaceChildren(element("p", "muted", "Loading assigned parcels…"));
  try {
    const parcels = await apiRequest("/staff/parcels");
    list.replaceChildren();
    if (!parcels.length) { list.append(element("div", "notice-card", "No parcels are assigned to your staff account yet.")); return; }
    parcels.forEach((parcel) => list.append(managementCard(parcel, { canUpdateStatus: true, staff: true })));
  } catch (error) { list.replaceChildren(element("p", "form-message error", error.message)); }
}

async function loadAdminData() {
  if (currentUser?.role !== "ADMIN") return;
  const metrics = $("#admin-metrics");
  const parcelList = $("#admin-parcel-list");
  const userList = $("#admin-user-list");
  metrics.replaceChildren(element("p", "muted", "Loading current database totals…"));
  try {
    const [dashboard, parcels, users, staff] = await Promise.all([
      apiRequest("/admin/dashboard"), apiRequest("/admin/parcels"), apiRequest("/admin/users"), apiRequest("/admin/staff")
    ]);
    metrics.replaceChildren();
    const counts = dashboard.statusCounts || {};
    [["All parcels", dashboard.totalParcels], ["Booked", counts.BOOKED || 0], ["In transit", counts.IN_TRANSIT || 0],
      ["Out for delivery", counts.OUT_FOR_DELIVERY || 0], ["Delivered", counts.DELIVERED || 0],
      ["Cancelled", counts.CANCELLED || 0], ["Customers", dashboard.totalCustomers], ["Active staff", dashboard.activeStaff]]
      .forEach(([label, count]) => {
        const metric = element("article", "metric-card");
        metric.append(element("strong", "", String(count)), element("span", "", label));
        metrics.append(metric);
      });

    parcelList.replaceChildren();
    if (!parcels.length) parcelList.append(element("p", "muted", "No parcel bookings yet."));
    parcels.forEach((item) => parcelList.append(managementCard(item.parcel, {
      customerName: item.customerName, assignedStaffName: item.assignedStaffName,
      staffChoices: staff, canUpdateStatus: true
    })));

    userList.replaceChildren();
    if (!users.length) userList.append(element("p", "muted", "No user accounts yet."));
    users.forEach((user) => {
      const card = element("article", "management-card");
      const header = element("header");
      const identity = element("div");
      identity.append(element("h4", "", user.fullName), element("p", "", user.email), element("small", "", user.phone || "No phone"));
      header.append(identity, element("span", "status-pill", user.active ? "ACTIVE" : "INACTIVE"));
      const actions = element("div", "management-actions");
      const role = element("select");
      role.setAttribute("aria-label", `Role for ${user.email}`);
      ["CUSTOMER", "STAFF", "ADMIN"].forEach((name) => role.append(new Option(name, name, false, name === user.role)));
      role.addEventListener("change", async () => {
        try {
          await apiRequest(`/admin/users/${encodeURIComponent(user.id)}/role`, { method: "PATCH", body: JSON.stringify({ role: role.value }) });
          toast("User role updated.");
          await loadAdminData();
        } catch (error) { toast(error.message); await loadAdminData(); }
      });
      const active = element("button", "button button-outline", user.active ? "Deactivate" : "Activate");
      active.type = "button";
      active.addEventListener("click", async () => {
        try {
          await apiRequest(`/admin/users/${encodeURIComponent(user.id)}/active`, { method: "PATCH", body: JSON.stringify({ active: !user.active }) });
          toast("Account status updated.");
          await loadAdminData();
        } catch (error) { toast(error.message); }
      });
      actions.append(role, active);
      card.append(header, actions);
      userList.append(card);
    });
  } catch (error) {
    metrics.replaceChildren(element("p", "form-message error", error.message));
    parcelList.replaceChildren();
    userList.replaceChildren();
  }
}

function renderTracking(data) {
  const target = $("#tracking-result");
  const card = element("article", "tracking-card");
  const head = element("div", "tracking-top");
  const summary = element("div");
  summary.append(element("h3", "", data.trackingNumber), element("p", "", `Booked ${formatDate(data.createdAt)}`));
  head.append(summary, element("span", "status-pill", String(data.status).replaceAll("_", " ")));
  const timeline = element("div", "timeline");
  [...(data.trackingHistory || [])].reverse().forEach((event) => {
    const row = element("div", "timeline-item");
    row.append(element("b", "", String(event.status).replaceAll("_", " ")),
      element("small", "", `${event.location || "Location not provided"} · ${formatDate(event.timestamp)}`));
    if (event.remarks) row.append(element("small", "", event.remarks));
    timeline.append(row);
  });
  card.append(head, timeline);
  target.replaceChildren(card);
}

$("#tracking-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const number = $("#tracking-number").value.trim();
  const button = $("#tracking-form button");
  button.disabled = true;
  button.textContent = "Looking…";
  try {
    const data = await apiRequest(`/tracking/${encodeURIComponent(number)}`);
    renderTracking(data);
  } catch (error) {
    $("#tracking-result").replaceChildren(element("p", "form-message error", error.message));
  } finally {
    button.disabled = false;
    button.textContent = "Track parcel →";
  }
});

$("#login-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const message = $("#login-message");
  try {
    currentUser = await apiRequest("/auth/login", { method: "POST", body: JSON.stringify(Object.fromEntries(new FormData(form))) });
    form.reset();
    $("#account").classList.add("hidden");
    updateAuthUI();
    await loadRoleData();
    toast(`Welcome back, ${currentUser.fullName}.`);
  } catch (error) { setMessage(message, error.message, true); }
});

$("#register-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const message = $("#register-message");
  try {
    await apiRequest("/auth/register", { method: "POST", body: JSON.stringify(Object.fromEntries(new FormData(form))) });
    form.reset();
    setAuthTab("login");
    setMessage($("#login-message"), "Account created. Sign in to book and manage parcels.");
  } catch (error) { setMessage(message, error.message, true); }
});

$("#booking-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const values = Object.fromEntries(new FormData(form));
  const request = {
    sender: { name: values.senderName, phone: values.senderPhone, address: values.pickupAddress },
    receiver: { name: values.receiverName, phone: values.receiverPhone, address: values.deliveryAddress },
    pickupAddress: values.pickupAddress,
    deliveryAddress: values.deliveryAddress,
    description: values.description,
    weightKg: Number(values.weightKg),
    parcelType: values.parcelType,
    declaredValue: values.declaredValue ? Number(values.declaredValue) : null
  };
  const message = $("#booking-message");
  try {
    let mapNote = "";
    if (window.QUICKTRACK_MAPS_KEY?.trim() && window.quickTrackMaps) {
      try {
        [request.pickupCoordinates, request.deliveryCoordinates] = await Promise.all([
          window.quickTrackMaps.geocode(values.pickupAddress), window.quickTrackMaps.geocode(values.deliveryAddress)
        ]);
      } catch (mapError) { mapNote = ` Booking saved without map pins: ${mapError.message}`; }
    }
    const parcel = await apiRequest("/parcels", { method: "POST", body: JSON.stringify(request) });
    form.reset();
    setMessage(message, `Booking confirmed. Your tracking number is ${parcel.trackingNumber}.${mapNote}`);
    await loadRoleData();
    toast("Parcel booking confirmed.");
  } catch (error) { setMessage(message, error.message, true); }
});

$("#auth-nav").addEventListener("click", () => showAuth("login"));
$$("[data-open-auth]").forEach((button) => button.addEventListener("click", () => showAuth(button.dataset.openAuth)));
$$("[data-auth-tab]").forEach((button) => button.addEventListener("click", () => setAuthTab(button.dataset.authTab)));
$("#logout-button").addEventListener("click", async () => {
  try { await apiRequest("/auth/logout", { method: "POST" }); } catch { /* clear local UI even if the server session expired */ }
  currentUser = null;
  updateAuthUI();
  $("#staff-parcel-list").replaceChildren();
  $("#admin-metrics").replaceChildren();
  $("#admin-parcel-list").replaceChildren();
  $("#admin-user-list").replaceChildren();
  $("#account").classList.add("hidden");
  toast("You are signed out.");
});
$("#refresh-parcels").addEventListener("click", loadParcels);
$("#refresh-staff").addEventListener("click", loadStaffParcels);
$("#refresh-admin").addEventListener("click", loadAdminData);
$("#menu-toggle").addEventListener("click", () => {
  const nav = $("#main-nav");
  nav.classList.toggle("open");
  $("#menu-toggle").setAttribute("aria-expanded", String(nav.classList.contains("open")));
});
$$("#main-nav a").forEach((link) => link.addEventListener("click", () => $("#main-nav").classList.remove("open")));
$("#year").textContent = new Date().getFullYear();
updateAuthUI();
loadCurrentUser();
