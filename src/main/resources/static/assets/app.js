const $ = (selector, root = document) => root.querySelector(selector);
const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];
const tokenKey = "hms.token";
const userKey = "hms.user";
const state = { user: readUser(), page: "dashboard", doctors: [], departments: [], slots: [], selectedSlot: null };
const content = $("#page-content");
let toastTimer;

function readUser() {
  try { return JSON.parse(sessionStorage.getItem(userKey) || "null"); }
  catch { return null; }
}

function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, char => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
  })[char]);
}

function money(value) {
  return new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 2 }).format(Number(value || 0));
}

function dateLabel(value) {
  return value ? new Date(`${value}T00:00:00`).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" }) : "—";
}

function timeLabel(value) {
  return value ? new Date(`1970-01-01T${value}`).toLocaleTimeString("en-IN", { hour: "numeric", minute: "2-digit" }) : "—";
}

function notify(message, error = false) {
  const toast = $("#toast");
  toast.textContent = message;
  toast.classList.toggle("error", error);
  toast.classList.add("show");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toast.classList.remove("show"), 3200);
}

async function api(path, options = {}) {
  const headers = { ...(options.body ? { "Content-Type": "application/json" } : {}), ...options.headers };
  const token = sessionStorage.getItem(tokenKey);
  if (token) headers.Authorization = `Bearer ${token}`;
  const response = await fetch(path, { ...options, headers });
  const text = await response.text();
  let data;
  try { data = text ? JSON.parse(text) : null; } catch { data = text; }
  if (!response.ok) {
    if (response.status === 401 && token) logout();
    throw new Error(data?.message || `Request failed (${response.status})`);
  }
  return data;
}

function showAuth(register = false) {
  $("#auth-view").classList.remove("hidden");
  $("#app-view").classList.add("hidden");
  $("#login-form").classList.toggle("hidden", register);
  $("#register-form").classList.toggle("hidden", !register);
  $("#auth-kicker").textContent = register ? "GET STARTED" : "WELCOME BACK";
  $("#auth-title").textContent = register ? "Create your patient account" : "Sign in to your account";
  $("#auth-subtitle").textContent = register
    ? "Join MediCare to book and manage appointments."
    : "Enter your details to continue to your secure portal.";
  $("#switch-copy").textContent = register ? "Already have an account?" : "New to MediCare?";
  $("#switch-auth").textContent = register ? "Sign in" : "Create an account";
  $("#auth-error").textContent = "";
}

function logout() {
  sessionStorage.removeItem(tokenKey);
  sessionStorage.removeItem(userKey);
  state.user = null;
  showAuth();
}

const navigationByRole = {
  ADMIN: [
    ["dashboard", "◫", "Overview"], ["patients", "♙", "Patients"],
    ["doctors", "✚", "Doctors"], ["departments", "▦", "Departments"],
    ["appointments", "▤", "Appointments"], ["billing", "＄", "Billing"]
  ],
  DOCTOR: [
    ["dashboard", "◫", "Overview"], ["appointments", "▤", "My appointments"]
  ],
  PATIENT: [
    ["dashboard", "◫", "Overview"], ["booking", "＋", "Book a visit"],
    ["appointments", "▤", "Appointments"], ["doctors", "✚", "Find a doctor"],
    ["prescriptions", "▧", "Prescriptions"], ["billing", "＄", "My bills"],
    ["profile", "♙", "My profile"]
  ]
};

const pageTitles = {
  dashboard: "Overview", booking: "Book an appointment", appointments: "Appointments",
  patients: "Patient directory", doctors: "Care team", departments: "Departments",
  prescriptions: "Prescriptions", billing: "Billing", profile: "My profile"
};

function enterApp(user) {
  state.user = user;
  sessionStorage.setItem(userKey, JSON.stringify(user));
  $("#auth-view").classList.add("hidden");
  $("#app-view").classList.remove("hidden");
  const initial = user.role === "DOCTOR" ? "appointments" : "dashboard";
  state.page = initial;
  $("#user-name").textContent = user.name;
  $("#user-role").textContent = user.role[0] + user.role.slice(1).toLowerCase();
  $("#header-email").textContent = user.email;
  const initialLetter = user.name.trim().charAt(0).toUpperCase() || "M";
  $("#avatar").textContent = initialLetter;
  $("#header-avatar").textContent = initialLetter;
  $("#navigation").innerHTML = navigationByRole[user.role].map(([key, icon, label]) =>
    `<button class="nav-link ${key === initial ? "active" : ""}" type="button" data-page="${key}"><span class="nav-icon">${icon}</span>${label}</button>`
  ).join("");
  renderPage(initial);
}

function pageHeading(title, description, action = "") {
  return `<div class="page-heading"><div><h2>${escapeHtml(title)}</h2><p>${escapeHtml(description)}</p></div>${action}</div>`;
}

function statCard(label, value, note = "") {
  return `<article class="stat-card"><div class="stat-label">${escapeHtml(label)}</div><div class="stat-value">${escapeHtml(value)}</div><div class="stat-note">${escapeHtml(note)}</div></article>`;
}

function emptyState(title, message) {
  return `<div class="empty-state"><strong>${escapeHtml(title)}</strong>${escapeHtml(message)}</div>`;
}

function statusBadge(status) {
  return `<span class="badge badge-${escapeHtml(status)}">${escapeHtml(status)}</span>`;
}

function appointmentRows(items, role, billIds = new Set()) {
  if (!items.length) return `<tr><td class="table-empty" colspan="7">No appointments to display.</td></tr>`;
  return items.map(item => {
    let actions = "";
    if (role === "PATIENT" && item.status !== "CANCELLED" && item.status !== "COMPLETED") {
      actions = `<button class="button button-danger button-small" data-action="cancel-appointment" data-id="${item.id}">Cancel</button>`;
    } else if (role === "DOCTOR" && item.status !== "CANCELLED" && item.status !== "COMPLETED") {
      const next = item.status === "PENDING" ? "CONFIRMED" : "COMPLETED";
      const text = item.status === "PENDING" ? "Confirm" : "Complete";
      actions = `<div class="action-group"><button class="button button-secondary button-small" data-action="appointment-status" data-status="${next}" data-id="${item.id}">${text}</button><button class="button button-quiet button-small" data-action="prescribe-toggle" data-id="${item.id}">Prescription</button></div>
        <form class="prescription-form hidden" data-appointment="${item.id}"><label>Diagnosis<input name="diagnosis" required maxlength="255"></label><label>Medicines and dosage<textarea name="medicines" required maxlength="4000" placeholder="Medicine, dosage, frequency, duration"></textarea></label><label>Notes<textarea name="notes" maxlength="500"></textarea></label><button class="button button-primary button-small" type="submit">Save prescription</button></form>`;
    } else if (role === "ADMIN") {
      actions = billIds.has(item.id) ? `<span class="field-hint">Invoice created</span>` :
        `<button class="button button-secondary button-small" data-action="create-bill" data-id="${item.id}">Create bill</button>`;
    }
    return `<tr><td>#${item.id}</td><td>${escapeHtml(role === "DOCTOR" ? item.patient : item.doctor)}</td><td>${escapeHtml(item.department)}</td><td>${dateLabel(item.date)}</td><td>${timeLabel(item.timeSlot)}</td><td>${statusBadge(item.status)}</td><td>${actions || "—"}</td></tr>`;
  }).join("");
}

function appointmentTable(items, role, billIds) {
  const firstHeading = role === "DOCTOR" ? "Patient" : "Doctor";
  return `<div class="table-wrap"><table><thead><tr><th>Reference</th><th>${firstHeading}</th><th>Department</th><th>Date</th><th>Time</th><th>Status</th><th>Action</th></tr></thead><tbody>${appointmentRows(items, role, billIds)}</tbody></table></div>`;
}

async function renderPage(page) {
  state.page = page;
  $$("#navigation .nav-link").forEach(link => link.classList.toggle("active", link.dataset.page === page));
  $("#page-title").textContent = pageTitles[page] || "Overview";
  $("#top-kicker").textContent = `${state.user.role} PORTAL`;
  content.innerHTML = `<div class="empty-state">Loading your information…</div>`;
  content.focus({ preventScroll: true });
  try {
    if (page === "dashboard") await renderDashboard();
    else if (page === "booking") await renderBooking();
    else if (page === "appointments") await renderAppointments();
    else if (page === "patients") await renderPatients();
    else if (page === "doctors") await renderDoctors();
    else if (page === "departments") await renderDepartments();
    else if (page === "prescriptions") await renderPrescriptions();
    else if (page === "billing") await renderBilling();
    else if (page === "profile") await renderProfile();
  } catch (error) {
    content.innerHTML = `<div class="panel panel-body">${emptyState("We couldn't load this page", error.message)}</div>`;
  }
}

async function renderDashboard() {
  if (state.user.role === "ADMIN") {
    const [stats, items] = await Promise.all([api("/api/admin/dashboard"), api("/api/admin/appointments")]);
    content.innerHTML = `${pageHeading("Good day, " + state.user.name.split(" ")[0], "Here is your hospital at a glance.")}<div class="card-grid">
      ${statCard("TOTAL PATIENTS", stats.patients, "Registered patient accounts")}
      ${statCard("DOCTORS", stats.doctors, "Active care providers")}
      ${statCard("TODAY'S VISITS", stats.appointmentsToday, "Scheduled appointments")}
      ${statCard("PAID REVENUE · MONTH", money(stats.monthlyRevenue), "Recorded payments")}
    </div>    <div class="content-grid"><section class="panel"><div class="panel-header"><div><h3>Recent appointments</h3><p>Latest activity across the hospital</p></div></div>${appointmentTable(items.slice(0, 7), "ADMIN_READONLY")}</section>
      <section class="panel"><div class="panel-header"><div><h3>Operations</h3><p>Appointment status overview</p></div></div><div class="panel-body"><div class="quick-list">
      <div class="quick-item"><div class="quick-icon">◷</div><div><strong>${stats.pendingAppointments} awaiting attention</strong><small>Pending appointments</small></div></div>
      <div class="quick-item"><div class="quick-icon">✓</div><div><strong>${stats.completedAppointments} completed</strong><small>Appointments completed</small></div></div>
      <div class="quick-item"><div class="quick-icon">＋</div><div><strong>${stats.doctors} care providers</strong><small>Across your departments</small></div></div></div></div></section></div>`;
    return;
  }
  const appointments = await api("/api/appointments/mine");
  const future = appointments.filter(item => item.date >= new Date().toISOString().slice(0, 10) && item.status !== "CANCELLED");
  if (state.user.role === "DOCTOR") {
    content.innerHTML = `${pageHeading("Welcome, " + state.user.name, "Your schedule and patient visits are ready.")}<div class="card-grid">
      ${statCard("TODAY", appointments.filter(item => item.date === new Date().toISOString().slice(0, 10)).length, "Visits on your schedule")}
      ${statCard("UPCOMING", future.length, "Scheduled patient visits")}
      ${statCard("PENDING", appointments.filter(item => item.status === "PENDING").length, "Awaiting confirmation")}
      ${statCard("COMPLETED", appointments.filter(item => item.status === "COMPLETED").length, "Visits completed")}
    </div><section class="panel"><div class="panel-header"><div><h3>Your upcoming visits</h3><p>Appointments assigned to your account</p></div><button class="button button-secondary button-small" data-page="appointments">Open schedule</button></div>${appointmentTable(future.slice(0, 8), "DOCTOR")}</section>`;
    return;
  }
  const [prescriptions, bills] = await Promise.all([api("/api/prescriptions/mine"), api("/api/bills/mine")]);
  content.innerHTML = `${pageHeading("Good day, " + state.user.name.split(" ")[0], "Your health journey, organized in one place.", `<button class="button button-primary" data-page="booking">＋ Book an appointment</button>`)}
    <div class="card-grid">${statCard("UPCOMING VISITS", future.length, "Your next steps in care")}${statCard("PRESCRIPTIONS", prescriptions.length, "Saved by your doctors")}${statCard("OPEN BILLS", bills.filter(b => b.paymentStatus === "UNPAID").length, "Please settle at the clinic")}${statCard("CARE TEAM", new Set(appointments.map(a => a.doctor)).size, "Doctors you have visited")}</div>
    <div class="content-grid"><section class="panel"><div class="panel-header"><div><h3>Upcoming appointments</h3><p>Your next scheduled visits</p></div></div>${appointmentTable(future.slice(0, 6), "PATIENT")}</section>
    <section class="panel"><div class="panel-header"><div><h3>Your care essentials</h3><p>Quick access to your records</p></div></div><div class="panel-body"><div class="quick-list">
      <div class="quick-item"><div class="quick-icon">▧</div><div><strong>${prescriptions.length} prescriptions</strong><small>Review your treatment details</small></div></div>
      <div class="quick-item"><div class="quick-icon">＄</div><div><strong>${bills.filter(b => b.paymentStatus === "UNPAID").length} bills to review</strong><small>Billing and visit summaries</small></div></div>
      <div class="quick-item"><div class="quick-icon">✚</div><div><strong>Find a specialist</strong><small>Browse our doctors and departments</small></div></div></div></div></section></div>`;
}

async function renderAppointments() {
  const role = state.user.role;
  const items = role === "ADMIN" ? await api("/api/admin/appointments") : await api("/api/appointments/mine");
  let billIds = new Set();
  if (role === "ADMIN") {
    const bills = await api("/api/admin/bills");
    billIds = new Set(bills.map(bill => bill.appointmentId));
  }
  content.innerHTML = `${pageHeading(role === "DOCTOR" ? "Your patient schedule" : role === "ADMIN" ? "Hospital appointments" : "Your appointments",
    role === "DOCTOR" ? "Review visits and manage your patient appointments." : "Review appointment dates, times, and status.",
    role === "PATIENT" ? `<button class="button button-primary" data-page="booking">＋ Book a visit</button>` : "")}
    <section class="panel"><div class="panel-header"><div><h3>${items.length} appointment${items.length === 1 ? "" : "s"}</h3><p>All times shown in your clinic's local time</p></div></div>${appointmentTable(items, role, billIds)}</section>`;
}

async function renderBooking() {
  const [departments, doctors] = await Promise.all([api("/api/departments"), api("/api/doctors")]);
  state.departments = departments;
  state.doctors = doctors;
  state.selectedSlot = null;
  content.innerHTML = `${pageHeading("Plan your visit", "Choose a care team member, date, and available time.")}
    <div class="content-grid"><section class="panel"><div class="panel-header"><div><h3>Appointment details</h3><p>All fields marked required must be completed.</p></div></div>
      <div class="panel-body"><form id="booking-form" class="inline-form">
        <div class="form-row"><label>Department<select id="booking-department"><option value="">All departments</option>${departments.map(d => `<option value="${d.id}">${escapeHtml(d.name)}</option>`).join("")}</select></label>
        <label>Doctor<select name="doctorId" id="booking-doctor" required><option value="">Choose a doctor</option>${doctors.map(d => `<option value="${d.id}">${escapeHtml(d.name)} · ${escapeHtml(d.department)}</option>`).join("")}</select></label>
        <label>Appointment date<input name="date" id="booking-date" type="date" min="${new Date().toISOString().slice(0, 10)}" required></label>
        <label>Reason for visit<input name="reason" maxlength="255" placeholder="Briefly describe your concern"></label>
        <div class="span-2"><label>Available time slots</label><div id="slot-list" class="slot-list"><p class="field-hint">Choose a doctor and date to see available times.</p></div><input name="timeSlot" id="selected-slot" type="hidden" required></div>
        <div class="span-2 callout" id="booking-fee">Consultation fees are shown with each doctor in the directory.</div>
        <div class="span-2"><button class="button button-primary" type="submit">Confirm appointment <span aria-hidden="true">→</span></button></div>
      </div></form></div></section>
      <section class="panel"><div class="panel-header"><div><h3>Before your visit</h3><p>A few helpful reminders</p></div></div><div class="panel-body"><div class="quick-list">
      <div class="quick-item"><div class="quick-icon">◷</div><div><strong>Arrive a little early</strong><small>Check in 10 minutes before your appointment.</small></div></div>
      <div class="quick-item"><div class="quick-icon">▤</div><div><strong>Bring relevant records</strong><small>Share any current prescriptions with your doctor.</small></div></div>
      <div class="quick-item"><div class="quick-icon">✓</div><div><strong>Need to reschedule?</strong><small>Cancel an upcoming visit from Appointments.</small></div></div></div></div></section></div>`;
}

async function renderPatients(query = "") {
  const patients = await api(`/api/admin/patients?q=${encodeURIComponent(query)}`);
  content.innerHTML = `${pageHeading("Patient directory", "Search and manage patient accounts registered with your hospital.",
    `<button class="button button-primary" data-action="show-patient-create">＋ Add patient</button>`)}
    <section id="patient-create-panel" class="panel hidden"><div class="panel-header"><div><h3>Register a patient</h3><p>Create a patient account for the hospital.</p></div></div><div class="panel-body"><form id="patient-create-form" class="inline-form"><div class="form-row">
    <label>Full name<input name="name" required maxlength="100"></label><label>Email<input name="email" type="email" required maxlength="120"></label>
    <label>Temporary password<input name="password" type="password" required minlength="8" maxlength="72"></label><label>Phone<input name="phone" maxlength="15"></label>
    <label>Date of birth<input name="dob" type="date"></label><label>Gender<input name="gender" maxlength="10"></label>
    <label>Blood group<input name="bloodGroup" maxlength="5"></label><label>Address<input name="address" maxlength="255"></label>
    <div><button class="button button-primary" type="submit">Create patient</button></div></div></form></div></section>
    <section id="patient-edit-panel" class="panel hidden"><div class="panel-header"><div><h3>Edit patient record</h3><p>Update demographic and contact details.</p></div></div><div class="panel-body"><form id="patient-edit-form" class="inline-form"><div class="form-row">
    <label>Full name<input name="name" required maxlength="100"></label><label>Phone<input name="phone" maxlength="15"></label>
    <label>Date of birth<input name="dob" type="date"></label><label>Gender<input name="gender" maxlength="10"></label>
    <label>Blood group<input name="bloodGroup" maxlength="5"></label><label>Address<input name="address" maxlength="255"></label>
    <div><button class="button button-primary" type="submit">Save changes</button></div></div></form></div></section>
    <section class="panel"><div class="panel-header"><div><h3>${patients.length} patient${patients.length === 1 ? "" : "s"}</h3><p>Search by name, phone, or email.</p></div>
      <label class="search-label">Search<input id="patient-search" type="search" value="${escapeHtml(query)}" placeholder="Name, phone, email"></label></div>
      <div class="table-wrap"><table><thead><tr><th>Patient ID</th><th>Name</th><th>Email</th><th>Phone</th><th>Date of birth</th><th>Blood group</th><th>Status</th><th>Actions</th></tr></thead><tbody>
      ${patients.length ? patients.map(p => `<tr><td>P-${p.id}</td><td>${escapeHtml(p.name)}</td><td>${escapeHtml(p.email)}</td><td>${escapeHtml(p.phone || "—")}</td><td>${dateLabel(p.dob)}</td><td>${escapeHtml(p.bloodGroup || "—")}</td><td><span class="badge badge-${p.active ? "ACTIVE" : "INACTIVE"}">${p.active ? "ACTIVE" : "INACTIVE"}</span></td><td><div class="action-group">
      <button class="button button-quiet button-small" data-action="edit-patient" data-id="${p.id}" data-name="${escapeHtml(p.name)}" data-phone="${escapeHtml(p.phone || "")}" data-dob="${escapeHtml(p.dob || "")}" data-gender="${escapeHtml(p.gender || "")}" data-blood-group="${escapeHtml(p.bloodGroup || "")}" data-address="${escapeHtml(p.address || "")}">Edit</button>
      <button class="button ${p.active ? "button-danger" : "button-secondary"} button-small" data-action="patient-active" data-id="${p.id}" data-active="${p.active}">${p.active ? "Deactivate" : "Activate"}</button></div></td></tr>`).join("") : `<tr><td colspan="8" class="table-empty">No patients found.</td></tr>`}
      </tbody></table></div></section>`;
}

async function renderDoctors() {
  const [departments, doctors] = await Promise.all([api("/api/departments"),
    api(state.user.role === "ADMIN" ? "/api/admin/doctors" : "/api/doctors")]);
  state.departments = departments;
  state.doctors = doctors;
  const adminForm = state.user.role === "ADMIN" ? `<section class="panel"><div class="panel-header"><div><h3>Add a doctor</h3><p>Create a secure doctor account linked to a department.</p></div></div><div class="panel-body">
    <form id="doctor-form" class="inline-form"><div class="form-row">
    <label>Full name<input name="name" required maxlength="100"></label><label>Email<input name="email" type="email" required maxlength="120"></label>
    <label>Temporary password<input name="password" type="password" required minlength="12" maxlength="72"></label>
    <label>Department<select name="departmentId" required><option value="">Choose department</option>${departments.map(d => `<option value="${d.id}">${escapeHtml(d.name)}</option>`).join("")}</select></label>
    <label>Qualification<input name="qualification" maxlength="100" placeholder="e.g. MBBS, MD"></label>
    <label>Years of experience<input name="experienceYears" type="number" min="0" max="70" value="0" required></label>
    <label>Consultation fee (INR)<input name="consultationFee" type="number" min="0" step="0.01" required></label>
    <div><button class="button button-primary" type="submit">Add doctor</button></div></div></form></div></section>` : "";
  const editForm = state.user.role === "ADMIN" ? `<section id="doctor-edit-panel" class="panel hidden"><div class="panel-header"><div><h3>Edit doctor details</h3><p>Update specialty, experience, and consultation fee.</p></div></div><div class="panel-body"><form id="doctor-edit-form" class="inline-form"><div class="form-row">
    <label>Full name<input name="name" required maxlength="100"></label><label>Department<select name="departmentId" required>${departments.map(d => `<option value="${d.id}">${escapeHtml(d.name)}</option>`).join("")}</select></label>
    <label>Qualification<input name="qualification" maxlength="100"></label><label>Years of experience<input name="experienceYears" type="number" min="0" max="70" required></label>
    <label>Consultation fee (INR)<input name="consultationFee" type="number" min="0" step="0.01" required></label><div><button class="button button-primary" type="submit">Save changes</button></div>
    </div></form></div></section>` : "";
  const cards = doctors.map(d => `<article class="doctor-card"><div class="doctor-top"><div class="avatar">${escapeHtml(d.name.split(/\s+/).map(part => part[0]).slice(0, 2).join("").toUpperCase())}</div><div><h3>${escapeHtml(d.name)}</h3><p>${escapeHtml(d.department)} · ${d.active ? "Active" : "Inactive"}</p></div></div>
      <div class="doctor-meta"><span>${escapeHtml(d.qualification || "Care provider")} · ${d.experienceYears} yrs</span><strong>${money(d.consultationFee)}</strong></div>
      ${state.user.role === "ADMIN" ? `<div class="doctor-actions"><button class="button button-quiet button-small" data-action="edit-doctor" data-id="${d.id}" data-name="${escapeHtml(d.name)}" data-department-id="${d.departmentId}" data-qualification="${escapeHtml(d.qualification || "")}" data-experience="${d.experienceYears}" data-fee="${d.consultationFee}">Edit</button><button class="button ${d.active ? "button-danger" : "button-secondary"} button-small" data-action="doctor-active" data-id="${d.id}" data-active="${d.active}">${d.active ? "Deactivate" : "Activate"}</button></div>` : ""}</article>`).join("");
  content.innerHTML = `${pageHeading(state.user.role === "ADMIN" ? "Manage the care team" : "Find your care team", "Explore doctors and their areas of expertise.")}${adminForm}
    ${editForm}<div class="doctor-grid">${cards || emptyState("No doctors yet", "Your administrator can add doctors to the directory.")}</div>`;
}

async function renderDepartments() {
  const departments = await api("/api/departments");
  content.innerHTML = `${pageHeading("Hospital departments", "Organize specialists into the right areas of care.")}
    <div class="content-grid"><section class="panel"><div class="panel-header"><div><h3>${departments.length} departments</h3><p>Available in the doctor directory</p></div></div><div class="panel-body"><div class="quick-list">
    ${departments.map(d => `<div class="quick-item"><div class="quick-icon">✚</div><div><strong>${escapeHtml(d.name)}</strong><small>${escapeHtml(d.description || "Department")}</small></div></div>`).join("")}</div></div></section>
    <section class="panel"><div class="panel-header"><div><h3>Add a department</h3><p>Make a new specialty available.</p></div></div><div class="panel-body"><form id="department-form" class="inline-form">
      <label>Department name<input name="name" required maxlength="80" placeholder="e.g. Dermatology"></label>
      <label>Description<textarea name="description" maxlength="255"></textarea></label>
      <button class="button button-primary" type="submit">Create department</button></form></div></section></div>`;
}

async function renderPrescriptions() {
  const prescriptions = await api("/api/prescriptions/mine");
  content.innerHTML = `${pageHeading("Your prescriptions", "Treatment details shared by your doctors.")}
    ${prescriptions.length ? `<div class="content-grid">${prescriptions.map(p => `<section class="panel"><div class="panel-header"><div><h3>${escapeHtml(p.diagnosis)}</h3><p>${escapeHtml(p.doctor)} · ${dateLabel(p.appointmentDate)}</p></div></div><div class="panel-body"><p><strong>Medicines and instructions</strong></p><p class="field-hint">${escapeHtml(p.medicines).replace(/\n/g, "<br>")}</p>${p.notes ? `<p class="callout">${escapeHtml(p.notes)}</p>` : ""}<button class="button button-quiet button-small" data-action="print-prescription" data-id="${p.id}">Print details</button></div></section>`).join("")}</div>` : `<section class="panel">${emptyState("No prescriptions yet", "Prescriptions from your appointments will appear here.")}</section>`}`;
}

async function renderBilling() {
  if (state.user.role === "ADMIN") {
    const [items, bills] = await Promise.all([api("/api/admin/appointments"), api("/api/admin/bills")]);
    const billRows = bills.length ? bills.map(b => `<tr><td>#${b.id}</td><td>#${b.appointmentId}</td><td>${escapeHtml(b.patient)}</td><td>${dateLabel(b.billDate)}</td><td>${money(b.totalAmount)}</td><td>${statusBadge(b.paymentStatus)}</td><td>${b.paymentStatus === "UNPAID" ? `<button class="button button-secondary button-small" data-action="mark-paid" data-id="${b.id}">Mark paid</button>` : "—"}</td></tr>`).join("") : `<tr><td colspan="7" class="table-empty">No bills have been created.</td></tr>`;
    const billIds = new Set(bills.map(b => b.appointmentId));
    content.innerHTML = `${pageHeading("Billing and invoices", "Create itemised appointment bills and record payments.")}
      <section class="panel"><div class="panel-header"><div><h3>Invoices</h3><p>Payment is recorded manually at the hospital.</p></div></div><div class="table-wrap"><table><thead><tr><th>Bill</th><th>Appointment</th><th>Patient</th><th>Bill date</th><th>Total</th><th>Payment</th><th>Action</th></tr></thead><tbody>${billRows}</tbody></table></div></section>
      <section class="panel"><div class="panel-header"><div><h3>Appointments ready for billing</h3><p>Choose an appointment to generate its invoice.</p></div></div>${appointmentTable(items.filter(item => item.status !== "CANCELLED"), "ADMIN", billIds)}</section>`;
    return;
  }
  const bills = await api("/api/bills/mine");
  const rows = bills.length ? bills.map(b => `<tr><td>#${b.id}</td><td>#${b.appointmentId}</td><td>${escapeHtml(b.doctor)}</td><td>${dateLabel(b.billDate)}</td><td>${money(b.consultationFee)}</td><td>${money(b.otherCharges)}</td><td>${money(b.tax)}</td><td>${money(b.totalAmount)}</td><td>${statusBadge(b.paymentStatus)}</td></tr>`).join("") : `<tr><td colspan="9" class="table-empty">No bills are linked to your account yet.</td></tr>`;
  content.innerHTML = `${pageHeading("Your bills", "Review itemised invoices associated with your visits.")}
    <section class="panel"><div class="panel-header"><div><h3>${bills.length} invoice${bills.length === 1 ? "" : "s"}</h3><p>Payment is handled at the hospital counter.</p></div></div><div class="table-wrap"><table><thead><tr><th>Bill</th><th>Appointment</th><th>Doctor</th><th>Date</th><th>Consultation</th><th>Other</th><th>Tax</th><th>Total</th><th>Status</th></tr></thead><tbody>${rows}</tbody></table></div></section>`;
}

async function renderProfile() {
  const profile = await api("/api/patients/me");
  content.innerHTML = `${pageHeading("Your profile", "Keep your contact and personal details up to date.")}
    <section class="panel"><div class="panel-header"><div><h3>Personal information</h3><p>${escapeHtml(profile.email)} · Patient ID P-${profile.id}</p></div></div>
    <div class="panel-body"><form id="profile-form" class="inline-form"><div class="form-row">
    <label>Full name<input name="name" required maxlength="100" value="${escapeHtml(profile.name)}"></label>
    <label>Phone<input name="phone" maxlength="15" value="${escapeHtml(profile.phone || "")}"></label>
    <label>Date of birth<input name="dob" type="date" value="${escapeHtml(profile.dob || "")}"></label>
    <label>Gender<input name="gender" maxlength="10" value="${escapeHtml(profile.gender || "")}"></label>
    <label>Blood group<input name="bloodGroup" maxlength="5" value="${escapeHtml(profile.bloodGroup || "")}"></label>
    <label>Address<input name="address" maxlength="255" value="${escapeHtml(profile.address || "")}"></label>
    <div><button class="button button-primary" type="submit">Save profile</button></div></div></form></div></section>`;
}

function formData(form) {
  return Object.fromEntries(new FormData(form).entries());
}

async function handleAuthSubmit(event) {
  event.preventDefault();
  const form = event.currentTarget;
  const values = formData(form);
  const isRegister = form.id === "register-form";
  $("#auth-error").textContent = "";
  if (isRegister && values.password !== values.confirmPassword) {
    $("#auth-error").textContent = "The passwords do not match.";
    return;
  }
  delete values.confirmPassword;
  if (isRegister && values.dob === "") values.dob = null;
  try {
    const user = await api(isRegister ? "/api/auth/register" : "/api/auth/login", {
      method: "POST", body: JSON.stringify(values)
    });
    sessionStorage.setItem(tokenKey, user.token);
    enterApp(user);
    notify(isRegister ? "Your account is ready. Welcome to MediCare!" : `Welcome back, ${user.name}.`);
  } catch (error) {
    $("#auth-error").textContent = error.message;
  }
}

async function handleContentSubmit(event) {
  const form = event.target.closest("form");
  if (!form) return;
  if (form.id === "booking-form") {
    event.preventDefault();
    const values = formData(form);
    if (!values.timeSlot) return notify("Choose an available time slot first.", true);
    values.doctorId = Number(values.doctorId);
    try {
      await api("/api/appointments", { method: "POST", body: JSON.stringify(values) });
      notify("Appointment booked successfully.");
      await renderPage("appointments");
    } catch (error) { notify(error.message, true); }
  } else if (form.id === "doctor-form") {
    event.preventDefault();
    const values = formData(form);
    values.departmentId = Number(values.departmentId);
    values.experienceYears = Number(values.experienceYears);
    values.consultationFee = Number(values.consultationFee);
    try {
      await api("/api/admin/doctors", { method: "POST", body: JSON.stringify(values) });
      notify("Doctor account created.");
      await renderPage("doctors");
    } catch (error) { notify(error.message, true); }
  } else if (form.id === "patient-create-form") {
    event.preventDefault();
    const values = formData(form);
    if (!values.dob) values.dob = null;
    try {
      await api("/api/admin/patients", { method: "POST", body: JSON.stringify(values) });
      notify("Patient account created.");
      await renderPatients();
    } catch (error) { notify(error.message, true); }
  } else if (form.id === "patient-edit-form") {
    event.preventDefault();
    const values = formData(form);
    if (!values.dob) values.dob = null;
    try {
      await api(`/api/admin/patients/${form.dataset.id}`, { method: "PUT", body: JSON.stringify(values) });
      notify("Patient record updated.");
      await renderPatients($("#patient-search")?.value || "");
    } catch (error) { notify(error.message, true); }
  } else if (form.id === "doctor-edit-form") {
    event.preventDefault();
    const values = formData(form);
    values.departmentId = Number(values.departmentId);
    values.experienceYears = Number(values.experienceYears);
    values.consultationFee = Number(values.consultationFee);
    try {
      await api(`/api/admin/doctors/${form.dataset.id}`, { method: "PUT", body: JSON.stringify(values) });
      notify("Doctor record updated.");
      await renderDoctors();
    } catch (error) { notify(error.message, true); }
  } else if (form.id === "profile-form") {
    event.preventDefault();
    const values = formData(form);
    if (!values.dob) values.dob = null;
    try {
      await api("/api/patients/me", { method: "PUT", body: JSON.stringify(values) });
      notify("Your profile was updated.");
      await renderProfile();
    } catch (error) { notify(error.message, true); }
  } else if (form.id === "department-form") {
    event.preventDefault();
    try {
      await api("/api/admin/departments", { method: "POST", body: JSON.stringify(formData(form)) });
      notify("Department created.");
      await renderPage("departments");
    } catch (error) { notify(error.message, true); }
  } else if (form.matches(".prescription-form")) {
    event.preventDefault();
    try {
      await api(`/api/appointments/${form.dataset.appointment}/prescription`, {
        method: "POST", body: JSON.stringify(formData(form))
      });
      notify("Prescription saved and shared with the patient.");
      await renderPage("appointments");
    } catch (error) { notify(error.message, true); }
  }
}

async function handleContentClick(event) {
  const pageButton = event.target.closest("[data-page]");
  if (pageButton) {
    await renderPage(pageButton.dataset.page);
    return;
  }
  const action = event.target.closest("[data-action]");
  if (!action) return;
  const { action: type, id } = action.dataset;
  try {
    if (type === "cancel-appointment") {
      if (!confirm("Cancel this upcoming appointment?")) return;
      await api(`/api/appointments/${id}/status`, { method: "PATCH", body: JSON.stringify({ status: "CANCELLED" }) });
      notify("Appointment cancelled.");
      await renderPage(state.page);
    } else if (type === "appointment-status") {
      await api(`/api/appointments/${id}/status`, { method: "PATCH", body: JSON.stringify({ status: action.dataset.status }) });
      notify(`Appointment ${action.dataset.status.toLowerCase()}.`);
      await renderPage(state.page);
    } else if (type === "prescribe-toggle") {
      const row = action.closest("tr");
      const form = row?.querySelector(".prescription-form");
      form?.classList.toggle("hidden");
    } else if (type === "create-bill") {
      const other = prompt("Enter additional charges (INR). Use 0 if none.", "0");
      if (other === null) return;
      const taxPercent = prompt("Enter tax percentage.", "5");
      if (taxPercent === null) return;
      await api(`/api/admin/appointments/${id}/bill`, {
        method: "POST", body: JSON.stringify({ otherCharges: Number(other), taxPercent: Number(taxPercent) })
      });
      notify("Invoice created.");
      await renderPage("billing");
    } else if (type === "mark-paid") {
      await api(`/api/admin/bills/${id}/payment`, { method: "PUT", body: JSON.stringify({ status: "PAID" }) });
      notify("Payment recorded.");
      await renderPage("billing");
    } else if (type === "show-patient-create") {
      $("#patient-create-panel")?.classList.toggle("hidden");
    } else if (type === "edit-patient") {
      const form = $("#patient-edit-form");
      form.dataset.id = id;
      for (const [field, dataName] of [["name", "name"], ["phone", "phone"], ["dob", "dob"],
        ["gender", "gender"], ["bloodGroup", "bloodGroup"], ["address", "address"]]) {
        form.elements[field].value = action.dataset[dataName] || "";
      }
      $("#patient-edit-panel")?.classList.remove("hidden");
      $("#patient-edit-panel")?.scrollIntoView({ behavior: "smooth", block: "center" });
    } else if (type === "patient-active") {
      const active = action.dataset.active === "true";
      if (!confirm(`${active ? "Deactivate" : "Activate"} this patient account?`)) return;
      await api(`/api/admin/patients/${id}/status`, { method: "PATCH", body: JSON.stringify({ active: !active }) });
      notify(`Patient account ${active ? "deactivated" : "activated"}.`);
      await renderPatients($("#patient-search")?.value || "");
    } else if (type === "edit-doctor") {
      const form = $("#doctor-edit-form");
      form.dataset.id = id;
      form.elements.name.value = action.dataset.name;
      form.elements.departmentId.value = action.dataset.departmentId;
      form.elements.qualification.value = action.dataset.qualification;
      form.elements.experienceYears.value = action.dataset.experience;
      form.elements.consultationFee.value = action.dataset.fee;
      $("#doctor-edit-panel")?.classList.remove("hidden");
      $("#doctor-edit-panel")?.scrollIntoView({ behavior: "smooth", block: "center" });
    } else if (type === "doctor-active") {
      const active = action.dataset.active === "true";
      if (!confirm(`${active ? "Deactivate" : "Activate"} this doctor account?`)) return;
      await api(`/api/admin/doctors/${id}/status`, { method: "PATCH", body: JSON.stringify({ active: !active }) });
      notify(`Doctor account ${active ? "deactivated" : "activated"}.`);
      await renderDoctors();
    } else if (type === "print-prescription") {
      window.print();
    }
  } catch (error) { notify(error.message, true); }
}

async function handleContentChange(event) {
  if (event.target.id === "booking-department") {
    const departmentId = event.target.value;
    const doctors = departmentId ? await api(`/api/doctors?departmentId=${encodeURIComponent(departmentId)}`) : state.doctors;
    const doctorSelect = $("#booking-doctor");
    doctorSelect.innerHTML = `<option value="">Choose a doctor</option>${doctors.map(d => `<option value="${d.id}">${escapeHtml(d.name)} · ${escapeHtml(d.department)}</option>`).join("")}`;
    $("#booking-fee").textContent = "Select a doctor to view consultation details.";
  } else if (event.target.id === "booking-doctor") {
    const doctor = state.doctors.find(d => String(d.id) === event.target.value);
    $("#booking-fee").textContent = doctor
      ? `${doctor.name} · ${doctor.qualification || doctor.department} · Consultation fee ${money(doctor.consultationFee)}`
      : "Consultation fees are shown with each doctor in the directory.";
    await loadSlots();
  } else if (event.target.id === "booking-date") {
    await loadSlots();
  }
}

async function loadSlots() {
  const doctorId = $("#booking-doctor")?.value;
  const date = $("#booking-date")?.value;
  const slotList = $("#slot-list");
  state.selectedSlot = null;
  if ($("#selected-slot")) $("#selected-slot").value = "";
  if (!doctorId || !date) {
    if (slotList) slotList.innerHTML = `<p class="field-hint">Choose a doctor and date to see available times.</p>`;
    return;
  }
  slotList.innerHTML = `<p class="field-hint">Checking available times…</p>`;
  try {
    const available = await api(`/api/doctors/${doctorId}/slots?date=${encodeURIComponent(date)}`);
    const allSlots = ["09:00", "09:30", "10:00", "10:30", "11:00", "11:30", "12:00", "12:30", "14:00", "14:30", "15:00", "15:30", "16:00", "16:30"];
    const availableSet = new Set(available.map(slot => slot.slice(0, 5)));
    slotList.innerHTML = allSlots.map(slot => `<button class="slot-button" type="button" data-slot="${slot}" ${availableSet.has(slot) ? "" : "disabled"}>${timeLabel(slot)}</button>`).join("");
    if (!available.length) slotList.innerHTML += `<p class="field-hint">No times are available for this date. Try another date.</p>`;
  } catch (error) {
    slotList.innerHTML = `<p class="field-hint">${escapeHtml(error.message)}</p>`;
  }
}

function init() {
  $("#switch-auth").addEventListener("click", () => showAuth(!$("#register-form").classList.contains("hidden")));
  $("#login-form").addEventListener("submit", handleAuthSubmit);
  $("#register-form").addEventListener("submit", handleAuthSubmit);
  $("#logout").addEventListener("click", logout);
  $("#navigation").addEventListener("click", event => {
    const link = event.target.closest("[data-page]");
    if (link) renderPage(link.dataset.page);
  });
  content.addEventListener("click", handleContentClick);
  content.addEventListener("submit", handleContentSubmit);
  content.addEventListener("change", handleContentChange);
  content.addEventListener("click", event => {
    const slot = event.target.closest("[data-slot]");
    if (!slot || slot.disabled) return;
    $$(".slot-button", content).forEach(button => button.classList.toggle("selected", button === slot));
    state.selectedSlot = slot.dataset.slot;
    $("#selected-slot").value = state.selectedSlot;
  });
  content.addEventListener("change", event => {
    if (event.target.id === "patient-search") renderPatients(event.target.value);
  });
  const savedUser = readUser();
  const savedToken = sessionStorage.getItem(tokenKey);
  if (savedUser && savedToken) enterApp(savedUser);
  else showAuth();
}

init();
