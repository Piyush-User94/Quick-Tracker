function resolveApiBaseUrl() {
  const queryOverride = new URLSearchParams(window.location.search).get("apiBase");
  const savedOverride = window.localStorage.getItem("quicktrack.apiBaseUrl");
  const override = queryOverride || savedOverride;
  if (override) {
    if (queryOverride) window.localStorage.setItem("quicktrack.apiBaseUrl", queryOverride);
    return `${override.replace(/\/+$/, "")}${override.replace(/\/+$/, "").endsWith("/api") ? "" : "/api"}`;
  }

  const { hostname, protocol, port } = window.location;
  const forwardedHost = hostname
    .replace(/^(5500|5501)-/, "8080-")
    .replace(/-(5500|5501)(\.)/, "-8080$2");
  if (forwardedHost !== hostname) return `${protocol}//${forwardedHost}/api`;
  if (hostname === "localhost" || hostname === "127.0.0.1" || hostname === "[::1]") {
    return `${protocol}//${hostname}:8080/api`;
  }
  if (port === "8080") return `${window.location.origin}/api`;
  return `${protocol}//${hostname}:8080/api`;
}

const API_BASE_URL = resolveApiBaseUrl();

async function apiRequest(path, options = {}) {
  const method = (options.method || "GET").toUpperCase();
  const headers = { ...(options.headers || {}) };
  if (options.body && !headers["Content-Type"]) headers["Content-Type"] = "application/json";

  if (!["GET", "HEAD", "OPTIONS"].includes(method)) {
    let csrfResponse;
    try {
      csrfResponse = await fetch(`${API_BASE_URL}/auth/csrf`, { credentials: "include" });
    } catch {
      throw new Error(`Could not fetch ${API_BASE_URL}/auth/csrf from page origin ${window.location.origin}. Confirm port 8080 is forwarded, the API URL is correct, and the backend allows this exact frontend origin in CORS.`);
    }
    if (!csrfResponse.ok) throw new Error("Could not establish a secure session. Check that the API is running.");
    const { token } = await csrfResponse.json();
    headers["X-XSRF-TOKEN"] = token;
  }

  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, { ...options, method, headers, credentials: "include" });
  } catch {
    throw new Error(`Could not fetch ${API_BASE_URL}${path} from page origin ${window.location.origin}. Confirm port 8080 is forwarded, the API URL is correct, and the backend allows this exact frontend origin in CORS.`);
  }
  const contentType = response.headers.get("content-type") || "";
  const data = contentType.includes("application/json") ? await response.json() : null;
  if (!response.ok) {
    const statusMessage = {
      401: "Please sign in to continue.",
      403: "Your account does not have permission for this action.",
      404: "The requested record could not be found.",
      409: "This action conflicts with the current parcel or account state. Refresh and try again."
    }[response.status] || "Something went wrong. Please try again.";
    const message = data?.message || data?.detail || statusMessage;
    throw new Error(message);
  }
  return data;
}
