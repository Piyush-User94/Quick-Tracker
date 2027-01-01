(() => {
  const page = document.body.dataset.page || "home";
  const filename = location.pathname.split("/").pop() || "index.html";
  const links = [
    ["Home", "index.html", "public"], ["Track parcel", "track.html", "public"],
    ["About", "about.html", "public"], ["Contact", "contact.html", "public"]
  ];
  const roleLinks = {
    CUSTOMER: [["Dashboard", "customer-dashboard.html"], ["Book parcel", "book-parcel.html"], ["My parcels", "my-parcels.html"], ["Profile", "profile.html"]],
    STAFF: [["Staff dashboard", "staff-dashboard.html"], ["Assigned parcels", "staff-parcels.html"], ["Update tracking", "update-tracking.html"], ["Profile", "profile.html"]],
    ADMIN: [["Admin dashboard", "admin-dashboard.html"], ["Manage parcels", "admin-parcels.html"], ["Manage users", "admin-users.html"], ["Reports", "admin-reports.html"], ["Parcel map", "admin-map.html"], ["Profile", "profile.html"]]
  };
  const auth = `<a class="nav-auth" href="login.html">Sign in</a><a class="nav-auth nav-join" href="register.html">Create account</a><button id="logout-button" class="nav-auth hidden" type="button">Sign out</button>`;
  const header = document.querySelector("#site-header");
  if (header) {
    header.innerHTML = `<header class="topbar"><a class="brand" href="index.html"><span class="brand-mark">Q</span><span>quicktrack<span class="brand-dot">.</span></span></a><button class="menu-toggle" id="menu-toggle" type="button" aria-label="Toggle navigation" aria-expanded="false">☰</button><nav id="main-nav" aria-label="Main navigation"><div class="public-links">${links.map(([label, href]) => `<a href="${href}"${filename === href ? ' aria-current="page"' : ""}>${label}</a>`).join("")}</div><div id="role-links" class="role-links"></div><div id="auth-links" class="auth-links">${auth}</div></nav></header>`;
    const toggle = header.querySelector("#menu-toggle");
    toggle.addEventListener("click", () => {
      const nav = header.querySelector("#main-nav");
      const open = nav.classList.toggle("open");
      toggle.setAttribute("aria-expanded", String(open));
    });
  }
  const footer = document.querySelector("#site-footer");
  if (footer) footer.innerHTML = `<footer class="footer"><a class="brand" href="index.html"><span class="brand-mark">Q</span><span>quicktrack<span class="brand-dot">.</span></span></a><p>Clear updates. Better deliveries.</p><div class="footer-links"><a href="help.html">Help</a><a href="faq.html">FAQ</a><a href="privacy.html">Privacy</a><a href="terms.html">Service notes</a><a href="contact.html">Contact</a></div><small>© ${new Date().getFullYear()} QuickTrack</small></footer>`;
  window.quickTrackShell = {
    page,
    renderUser(user) {
      const roleNav = document.querySelector("#role-links");
      const authNav = document.querySelector("#auth-links");
      if (roleNav) roleNav.innerHTML = (roleLinks[user?.role] || []).map(([label, href]) => `<a href="${href}"${filename === href ? ' aria-current="page"' : ""}>${label}</a>`).join("");
      const currentRoleLinks = roleLinks[user?.role] || [];
      document.body.classList.toggle("has-role-sidebar", Boolean(user && currentRoleLinks.length));
      let sidebar = document.querySelector("#role-sidebar");
      if (user && currentRoleLinks.length) {
        if (!sidebar) {
          sidebar = document.createElement("aside");
          sidebar.id = "role-sidebar";
          sidebar.className = "role-sidebar";
          sidebar.setAttribute("aria-label", "Workspace navigation");
          document.body.insertBefore(sidebar, document.querySelector("main"));
        }
        sidebar.replaceChildren();
        const label = document.createElement("span");
        label.className = "eyebrow";
        label.textContent = `${user.role} WORKSPACE`;
        const nav = document.createElement("nav");
        nav.setAttribute("aria-label", `${user.role.toLowerCase()} pages`);
        currentRoleLinks.forEach(([text, href]) => {
          const link = document.createElement("a");
          link.href = href;
          link.textContent = text;
          if (filename === href) link.setAttribute("aria-current", "page");
          nav.append(link);
        });
        sidebar.append(label, nav);
      } else if (sidebar) {
        sidebar.remove();
      }
      if (authNav) {
        authNav.querySelectorAll(".nav-auth").forEach((node) => node.classList.toggle("hidden", Boolean(user) !== node.id.includes("logout")));
        const logout = authNav.querySelector("#logout-button");
        if (logout) logout.classList.toggle("hidden", !user);
        authNav.querySelectorAll("a").forEach((node) => node.classList.toggle("hidden", Boolean(user)));
      }
    }
  };
})();
