# QuickTrack Manual Test Checklist

| Test                                                                      | Expected result                                                                         | Actual |
| ------------------------------------------------------------------------- | --------------------------------------------------------------------------------------- | ------ |
| Register with valid details                                               | Customer account created; password is BCrypt-hashed                                     |        |
| Register duplicate/malformed account                                      | Duplicate returns conflict; validation failures do not save account                     |        |
| Sign in with valid credentials                                            | Session created; safe profile shown                                                     |        |
| Sign in with incorrect password                                           | Generic authentication error                                                            |        |
| Book with missing sender/receiver details                                 | Browser/server validation rejects submission                                            |        |
| Book with valid details                                                   | Saved parcel and server-generated tracking number returned                              |        |
| Open My parcels while signed in                                           | Only current account's bookings appear                                                  |        |
| Read another user's parcel ID                                             | API denies access                                                                       |        |
| Track a valid tracking number without signing in                          | Status and event timeline appear; no personal contacts are returned                     |        |
| Track an unknown number                                                   | Clear not-found response                                                                |        |
| Sign out, then open My parcels                                            | Private list is unavailable until sign-in                                               |        |
| Use narrow mobile viewport                                                | Navigation, forms, and parcel cards remain usable                                       |        |
| Stop MongoDB/API during a request                                         | UI presents an actionable connection/error message                                      |        |
| Deactivate/role-change a logged-in user as admin                          | Next authenticated request uses current Mongo role/active state                         |        |
| Customer books a parcel with valid details                                | Parcel persisted with generated tracking number and `BOOKED` history event              |        |
| Customer sends invalid weight/parcel type/partial coordinates             | Backend validation rejects request                                                      |        |
| Customer views My parcels                                                 | Only own bookings are listed                                                            |        |
| Customer requests another customer's detail/map                           | `403`; no PII/coordinates returned                                                      |        |
| Assigned staff opens staff dashboard                                      | Only assigned parcel records are listed                                                 |        |
| Unassigned staff attempts update/map                                      | `403`; parcel is unchanged                                                              |        |
| Assigned staff updates `BOOKED` to `PICKED_UP`                            | Status and server-timestamped actor/location event are persisted                        |        |
| Attempt a disallowed status transition                                    | `409`; status/history are unchanged                                                     |        |
| Admin assigns parcel to inactive/non-staff user                           | `400`; assignment not changed                                                           |        |
| Admin assigns active staff                                                | `assignedStaffId` saved and assignment event appended                                   |        |
| Admin checks dashboard                                                    | Counts/status totals/recent bookings are read from MongoDB                              |        |
| Admin changes role or active flag                                         | Safe response; last-active-admin/self-lockout safeguards apply                          |        |
| Public tracking with valid ID                                             | Status/timeline shown; no exact addresses, contacts, user IDs, or precise coordinates   |        |
| Public tracking with invalid ID                                           | `404` and useful client message                                                         |        |
| Owner/staff/admin map opens with valid key                                | Pins, planned route (when Directions API works), and distinct last recorded scan appear |        |
| Maps key absent/invalid, API denied/quota exceeded, or coordinates absent | Friendly message; app and parcel booking remain usable                                  |        |
| Staff device location denied/unavailable                                  | Staff can still enter scan location and save without coordinates                        |        |
| Responsive navigation/forms/dashboards                                    | Usable on phone and desktop                                                             |        |

## Automated tests

Run `mvn test` from `backend` for Java service tests. The MongoDB repository check is conditional; set `MONGODB_TEST_URI` to a disposable database before running `mvn -Dtest=ParcelMongoRepositoryTest test`. API security and browser integration need the app, MongoDB, and accounts of each role running together; these checks have not been claimed as executed in this environment.

Automated service tests and a MongoDB repository integration test are present in the backend test tree. Run `mvn test` for service tests; the repository integration test requires `MONGODB_TEST_URI`. Run this manual checklist against a local MongoDB/API instance for end-to-end coverage.

## Multi-page website acceptance checks (23 pages)

Open each page through the configured static server, not with `file://`. Confirm shared navigation/footer links work, the current link is marked, the mobile menu opens/closes, and the footer year is current.

| Page                               | Acceptance check                                                                                                       |
| ---------------------------------- | ---------------------------------------------------------------------------------------------------------------------- |
| `frontend/index.html`              | Landing page loads; tracking form navigates to tracking results; booking link respects sign-in and role access.        |
| `frontend/about.html`              | About content and navigation links render without requiring an account.                                                |
| `frontend/contact.html`            | Valid message is stored; invalid email/required fields show validation; confirmation states it was saved, not emailed. |
| `frontend/login.html`              | Valid sign-in redirects to a role-specific home; invalid credentials show an error.                                    |
| `frontend/register.html`           | Valid customer is created; duplicate email shows a useful error.                                                       |
| `frontend/track.html`              | Existing tracking number displays only public-safe data and timeline; unknown number shows not-found feedback.         |
| `frontend/customer-dashboard.html` | Customer-only guard works; metrics and recent parcels load from the customer API.                                      |
| `frontend/book-parcel.html`        | Customer-only guard works; valid booking saves and displays server tracking number; invalid fields are rejected.       |
| `frontend/my-parcels.html`         | Search, status filter, reset, and pagination query only the signed-in customer's parcels.                              |
| `frontend/parcel-details.html`     | Requires a session and parcel id; backend rejects records outside the user's authorization.                            |
| `frontend/profile.html`            | Safe profile loads; name/phone update persists; email remains read-only.                                               |
| `frontend/staff-dashboard.html`    | Staff/admin access is enforced; assigned counts and recent work come from API data.                                    |
| `frontend/staff-parcels.html`      | Search, status filter, pagination, and map/details actions operate on assigned parcels only.                           |
| `frontend/update-tracking.html`    | Only assigned parcel transitions are offered; valid event is appended and invalid transitions surface API errors.      |
| `frontend/admin-dashboard.html`    | Admin-only guard works; displayed counts and recent activity come from MongoDB-backed endpoint.                        |
| `frontend/admin-parcels.html`      | Search/status filter/page navigation work; assignment and valid status update persist.                                 |
| `frontend/admin-users.html`        | Search/role/active filters and pagination work; role and active changes persist with self/last-admin safeguards.       |
| `frontend/admin-reports.html`      | Status chart is based on live status counts; zero-data state remains usable.                                           |
| `frontend/admin-map.html`          | Admin parcel search returns records; authorized map loads when a valid restricted Maps key is configured.              |
| `frontend/help.html`               | Help links navigate to actual pages and describe implemented behavior accurately.                                      |
| `frontend/faq.html`                | FAQ disclosures open/close and clarify public tracking, maps, and contact behavior.                                    |
| `frontend/privacy.html`            | Privacy text reflects session, database, public-tracking, contact, and Maps behavior.                                  |
| `frontend/terms.html`              | Service notes make no live GPS, delivery guarantee, or email-delivery claims.                                          |

Responsive smoke-test each page at desktop and mobile widths. This checklist documents required tests; these browser checks have not been executed in this workspace.
