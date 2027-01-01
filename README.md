# QuickTrack — Courier & Parcel Tracking

QuickTrack is a courier and parcel tracking system with a 23-page vanilla HTML/CSS/JavaScript site, shared responsive navigation, and session-aware role guards, backed by a Spring Boot/MongoDB API and server-side session cookies.

## Features implemented

- Customer registration/sign-in/sign-out with BCrypt passwords, CSRF, HttpOnly sessions, and current database role/active checks.
- Customer parcel booking and owner-scoped parcel listing/details.
- Staff dashboard: assigned parcels only, permitted status transitions, scan remarks, optional device coordinates, and automatic MongoDB event history.
- Admin dashboard: parcel/customer/staff/status counts queried from MongoDB, parcel list, staff assignment, admin status updates, and user role/active management.
- Separate public, customer, staff, and admin HTML pages; contact submissions are stored, profile name/phone can be updated, and role-specific records support server-side search and pagination.
- Role protections on API routes; customers cannot see other customer parcels, staff can update only assigned parcels, and admins manage system records.
- Public tracking omits account/contact/exact address/precise coordinates. Authorized owner, assigned staff, or admin map endpoint exposes pickup/destination and the last recorded scan coordinates.
- Google Maps UI: pickup/destination pins, a planned driving route, and a distinct last recorded scan marker (not live GPS). Addresses can be geocoded during booking when Maps is configured.

## Requirements

- JDK 17 or newer (the project compiles for Java 17; JDK 17 or 21 is the recommended runtime).
- Apache Maven 3.x.
- MongoDB Community Server running locally, or a MongoDB Atlas URI.
- Static frontend server at `http://127.0.0.1:5500` (for example, VS Code Live Server).

## Install Maven on Windows (PowerShell)

If Maven is not already installed, the official Apache binary ZIP can be installed under the current user's home and added to that user's PATH:

```powershell
$version = '3.10.3'
$installRoot = Join-Path $env:USERPROFILE 'Tools'
$archive = Join-Path $env:TEMP "apache-maven-$version-bin.zip"
New-Item -ItemType Directory -Force -Path $installRoot | Out-Null
Invoke-WebRequest "https://dlcdn.apache.org/maven/maven-3/$version/binaries/apache-maven-$version-bin.zip" -OutFile $archive
Expand-Archive -Path $archive -DestinationPath $installRoot -Force
$mavenHome = Join-Path $installRoot "apache-maven-$version"
[Environment]::SetEnvironmentVariable('MAVEN_HOME', $mavenHome, 'User')
$userPath = [Environment]::GetEnvironmentVariable('Path', 'User')
$mavenBin = Join-Path $mavenHome 'bin'
if (($userPath -split ';') -notcontains $mavenBin) {
  [Environment]::SetEnvironmentVariable('Path', "$userPath;$mavenBin", 'User')
}
$env:MAVEN_HOME = $mavenHome
$env:Path = "$mavenBin;$env:Path"
mvn --version
```

Open a new PowerShell terminal after installation, then verify `mvn --version` and `java -version`. For highest compatibility with this project, select JDK 17/21 as `JAVA_HOME` before Maven. The version above is Apache's current Maven release as of this document date; use the [Apache Maven download page](https://maven.apache.org/download.cgi) for later releases and verify official checksums where required.

## Start the application

1. Start MongoDB. The default database name is `quicktrack_db`.
2. In PowerShell, from the project root:

```powershell
  $env:MONGODB_URI = 'mongodb://localhost:27017/quicktrack_db'
  $env:FRONTEND_ORIGIN = 'http://127.0.0.1:5500'
  $env:APP_BOOTSTRAP_ADMIN_EMAIL = 'admin@example.test'
  $env:APP_BOOTSTRAP_ADMIN_PASSWORD = 'replace-with-a-unique-password-at-least-12-characters'
  Set-Location 'D:\Parcel Tracker\backend'
  mvn spring-boot:run
```

The admin account is created only when both bootstrap variables are set, its password has at least 12 characters, and that normalized email is not already registered. Keep the bootstrap password private and do not use demo credentials in production.

3. Copy `frontend\js\maps-config.example.js` to `frontend\js\maps-config.js`, set a restricted browser key in the copy, and enable billing plus Maps JavaScript API, Geocoding API, and Directions API. Restrict the key by localhost/production HTTP referrers and API. The actual config is git-ignored; never put a server key in it.
4. Serve the `frontend` folder at exactly `http://127.0.0.1:5500` and open its `index.html` through that server. Do not use `file://`.
5. Create customer accounts through the UI. Use the configured bootstrap admin account to assign `STAFF` roles. Sign in as staff accounts to see their assigned parcel queue.

The API listens at `http://127.0.0.1:8080`. The browser API base is centralized in `frontend/js/api.js`; the allowed CORS origin is configurable with `FRONTEND_ORIGIN`.

### Render with MongoDB Atlas

Set up a MongoDB Atlas cluster and a Render Web Service for the backend. Set the service root directory to `backend`, build command to `mvn -B clean package`, and start command to `java -jar target/quicktrack-backend-0.1.0.jar`. Add the Atlas connection URI as the web service's `MONGODB_URI` (include `/quicktrack_db`, or leave it out and the backend defaults to `MONGODB_DATABASE` / `quicktrack_db`). Allow Render's outbound IPs in Atlas **Network Access** (`0.0.0.0/0` if dynamic IPs are used). Also configure `FRONTEND_ORIGIN` and optional admin bootstrap variables in Render's environment settings. Keep the database URI private; never commit credentials.

### VS Code / remote port forwarding

Forward backend port **8080** and the frontend port. Open the frontend using its forwarded **HTTPS** URL (not `file://`). The client attempts to derive the API host by replacing the frontend port label (`5500`/`5501`) with `8080`. If your forwarding provider uses a different hostname pattern, set the API base explicitly by opening the frontend with `?apiBase=https://YOUR-FORWARDED-BACKEND/api`; that value is saved in this browser. The backend must also allow the frontend's exact origin. Restart it with `FRONTEND_ORIGIN` set to the frontend URL's origin (scheme + host, no path), for example `https://YOUR-FORWARDED-FRONTEND`; for multiple local origins, provide a comma-separated list. Do not use wildcard origins with credentialed sessions.

## Run backend tests (PowerShell)

Unit/service tests:

```powershell
Set-Location 'D:\Parcel Tracker\backend'
mvn test
```

MongoDB repository integration check (writes and deletes a uniquely named fixture; use a disposable test database):

```powershell
$env:MONGODB_TEST_URI = 'mongodb://localhost:27017/quicktrack_test'
mvn -Dtest=ParcelMongoRepositoryTest test
```

Run all tests:

```powershell
mvn test
```

## Configuration

| Variable                       | Default                                   | Purpose                                                          |
| ------------------------------ | ----------------------------------------- | ---------------------------------------------------------------- |
| `MONGODB_URI`                  | `mongodb://localhost:27017/quicktrack_db` | Application MongoDB URI (if no database name is in the URI path, defaults to `MONGODB_DATABASE`) |
| `MONGODB_DATABASE`             | `quicktrack_db`                           | Default database name used when `MONGODB_URI` omits a database path                              |
| `MONGODB_TEST_URI`             | Unset                                     | Optional disposable database URI for repository integration test |
| `FRONTEND_ORIGIN`              | Local dev origins on ports 5500/5501      | Optional comma-separated exact CORS origins                      |
| `PORT`                         | `8080`                                    | API port                                                         |
| `APP_BOOTSTRAP_ADMIN_EMAIL`    | Unset                                     | Optional first admin account email                               |
| `APP_BOOTSTRAP_ADMIN_PASSWORD` | Unset                                     | Optional first admin password (minimum 12 characters)            |

## Endpoint overview

- Auth: `/api/auth/{csrf,register,login,logout,me}`
- Customer: `POST /api/parcels`, `GET /api/parcels/my`, `GET /api/parcels/my/search`, `GET /api/parcels/my/summary`, `GET /api/parcels/{id}`, `GET/PATCH /api/users/me`
- Contact: `POST /api/contact` (stored for follow-up; no email is sent)
- Public limited tracking: `GET /api/tracking/{trackingNumber}`
- Authorized map data: `GET /api/parcels/{id}/map`
- Staff: `GET /api/staff/parcels`, `GET /api/staff/parcels/search`, `PATCH /api/staff/parcels/{id}/status`
- Admin: `/api/admin/dashboard`, `/api/admin/parcels/search`, `/api/admin/users/search`, `/api/admin/staff`, assignment and status/user PATCH routes.

See [docs/api-documentation.md](docs/api-documentation.md), [docs/database-design.md](docs/database-design.md), and [docs/testing-checklist.md](docs/testing-checklist.md).

## Test status in this workspace

- Java editor diagnostics: no errors reported after implementation.
- Frontend JavaScript syntax: all files passed Node's parser after the multi-page changes.
- Static frontend smoke test: all 23 HTML routes returned HTTP 200 from a local static server.
- Browser interactions/API workflows: not end-to-end tested; they require a running Spring Boot API, MongoDB, and accounts for each role.
- Maven tests: **passed** with 11 service tests; the MongoDB integration test is skipped unless `MONGODB_TEST_URI` is set.
- MongoDB integration/API behavior requires a configured MongoDB instance and test account data.
- Google Maps: source integration and failure handling are implemented, but live map/route behavior requires a valid restricted key, enabled APIs/billing, and a browser test; it has not been claimed as verified.

Frontend syntax checks (including the shared multi-page client):

```powershell
node --check 'D:\Parcel Tracker\frontend\js\api.js'
node --check 'D:\Parcel Tracker\frontend\js\app.js'
node --check 'D:\Parcel Tracker\frontend\js\maps.js'
node --check 'D:\Parcel Tracker\frontend\js\maps-config.example.js'
node --check 'D:\Parcel Tracker\frontend\js\portal-shell.js'
node --check 'D:\Parcel Tracker\frontend\js\portal.js'
```

## Security notes

Session cookies are HttpOnly and SameSite=Lax; browser mutations use CSRF tokens. Use HTTPS in deployment and set secure cookies at the HTTPS edge. Public tracking has reduced data; map details require parcel authorization. Apply production rate limits, audit retention, monitoring, CSP, quotas/billing alerts, and a formal security review before deployment.
