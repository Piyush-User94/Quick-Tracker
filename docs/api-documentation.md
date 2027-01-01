# QuickTrack API

Base URL: `http://127.0.0.1:8080/api`. Requests/responses use JSON. Browser mutations require a session CSRF token: first call `GET /auth/csrf` with cookies enabled; send the returned `token` as `X-XSRF-TOKEN` and include cookies on subsequent requests.

## Authentication

### `GET /auth/csrf` — public

Returns `{ "token": "..." }` and sets the CSRF cookie.

### `POST /auth/register` — public

```json
{
  "fullName": "Demo Customer",
  "email": "customer@example.com",
  "phone": "555-0101",
  "password": "a-long-demo-password"
}
```

Creates a customer. Name is required, email must be valid and unique, phone accepts 7–20 common phone characters, and password must contain at least 10 characters. Success: `200` with a confirmation message. Duplicate email: `409`.

### `POST /auth/login` — public

```json
{ "email": "customer@example.com", "password": "a-long-demo-password" }
```

Success starts a server-side session and returns safe profile fields (`id`, `fullName`, `email`, `role`). Invalid credentials: `401`.

### `GET /auth/me` — authenticated

Returns the safe current-user profile. No password hash is returned.

### `POST /auth/logout` — authenticated

Invalidates the current session; CSRF token required.

## Parcels

### `POST /parcels` — authenticated customer

```json
{
  "sender": {
    "name": "Sender",
    "phone": "555-0101",
    "address": "10 Pickup Road"
  },
  "receiver": {
    "name": "Recipient",
    "phone": "555-0102",
    "address": "22 Delivery Lane"
  },
  "pickupAddress": "10 Pickup Road, Demo City",
  "deliveryAddress": "22 Delivery Lane, Demo City",
  "description": "Books",
  "weightKg": 2.5,
  "parcelType": "PARCEL",
  "declaredValue": 25.0
}
```

`weightKg` must be positive; address/name/phone/description are validated. `declaredValue` may be omitted or null. Optional `pickupCoordinates` and `deliveryCoordinates` objects use `{ "latitude": 37.7, "longitude": -122.4 }`; both values must be supplied together and within geographic ranges. Server creates the tracking number and `BOOKED` event. Success: `200` with the saved parcel.

### `GET /parcels/my` — authenticated customer

Lists only parcels belonging to the current account, newest first.

### `GET /parcels/my/search?q=&status=&page=0&size=10` — authenticated customer

Returns the current customer's records in a `PageResponse` (`content`, `page`, `size`, `totalElements`, `totalPages`). Search matches tracking number, description, pickup address, or delivery address. Page size is capped at 100.

### `GET /parcels/my/summary` — authenticated customer

Returns MongoDB-backed total parcel and per-status counts for the current customer.

### `GET /parcels/{id}` — owner, assigned staff, or admin

Returns a parcel only to its owner, assigned staff, or an admin. Other principals receive `403`; missing ID returns `404`.

### `GET /parcels/{id}/map` — owner, assigned staff, or admin

Returns authorized pickup/destination coordinates and the last recorded scan coordinate and timestamp. This may contain exact addresses; it is not public tracking data.

### `GET /tracking/{trackingNumber}` — public

Returns tracking number, status, booking time, and public history events only. Exact pickup/delivery addresses, customer IDs, contacts, and account details are not part of this response. Unknown tracking numbers return `404`.

## Staff operations

### `GET /staff/parcels` — staff

Staff sees only assigned parcels; admins use the separate admin list. Each parcel contains assignment and existing tracking history.

### `GET /staff/parcels/search?q=&status=&page=0&size=10` — staff

Returns a paginated search constrained to parcels assigned to the signed-in staff account.

### `PATCH /staff/parcels/{id}/status` — assigned staff

```json
{
  "status": "PICKED_UP",
  "location": "North depot",
  "remarks": "Collected from sender",
  "coordinates": { "latitude": 37.7, "longitude": -122.4 }
}
```

`coordinates` may be null or omitted. If supplied, both values must be valid latitude/longitude. Actor ID and timestamp are taken from the authenticated user/server. Only allowed state transitions are accepted; history is appended to the MongoDB parcel document. Unassigned staff receive `403`; invalid transitions receive `409`.

## Admin operations

| Method | Endpoint                     | Purpose                                                                                                                                  |
| ------ | ---------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------- |
| GET    | `/admin/dashboard`           | Real MongoDB counts by status, total parcels/customers/active staff, and recent bookings                                                 |
| GET    | `/admin/parcels`             | All parcels with safe customer/staff names for management                                                                                |
| GET    | `/admin/parcels/search`      | Paginated search by tracking number, description, address, status, customer, and booking date range (`from`, `to`; ISO dates, inclusive) |
| GET    | `/admin/users`               | User list without password hashes                                                                                                        |
| GET    | `/admin/users/search`        | Paginated user search with optional role and active-state filters                                                                        |
| GET    | `/admin/staff`               | Active staff accounts for assignment                                                                                                     |
| PATCH  | `/admin/parcels/{id}/assign` | Assign parcel to an active staff account                                                                                                 |
| PATCH  | `/admin/parcels/{id}/status` | Admin status update with appended scan history                                                                                           |
| PATCH  | `/admin/users/{id}/role`     | Set role to `CUSTOMER`, `STAFF`, or `ADMIN`                                                                                              |
| PATCH  | `/admin/users/{id}/active`   | Activate or deactivate a user                                                                                                            |

## Profile and contact

- `GET /users/me` returns the authenticated user's safe profile. `PATCH /users/me` updates only full name and phone; email and password are not changed by this endpoint.
- `POST /contact` validates and stores the submitted name, email, subject, and message. A successful response means it was stored; no email delivery is implemented.

Assignment body: `{ "staffId": "MongoDB user id" }`. Role body: `{ "role": "STAFF" }`. Active body: `{ "active": false }`. Admin protections prevent removing/deactivating the last active admin or changing one's own admin role/deactivating one's own account.

## Parcel status transitions

The backend rejects transitions not in this graph:

- `BOOKED` → `PICKUP_SCHEDULED`, `PICKED_UP`, `CANCELLED`
- `PICKUP_SCHEDULED` → `PICKED_UP`, `CANCELLED`
- `PICKED_UP` → `IN_TRANSIT`, `DELIVERY_FAILED`
- `IN_TRANSIT` → `ARRIVED_AT_HUB`, `OUT_FOR_DELIVERY`, `DELIVERY_FAILED`, `RETURN_IN_TRANSIT`
- `ARRIVED_AT_HUB` → `IN_TRANSIT`, `OUT_FOR_DELIVERY`, `RETURN_IN_TRANSIT`
- `OUT_FOR_DELIVERY` → `DELIVERED`, `DELIVERY_FAILED`
- `DELIVERY_FAILED` → `OUT_FOR_DELIVERY`, `RETURN_IN_TRANSIT`, `RETURNED`
- `RETURN_IN_TRANSIT` → `ARRIVED_AT_HUB`, `RETURNED`
- `DELIVERED`, `RETURNED`, and `CANCELLED` are terminal.

## Error format

```json
{
  "timestamp": "2027-01-01T10:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "...",
  "path": "/api/parcels"
}
```

Implemented errors include validation (`400`), authentication (`401`), ownership (`403`), missing parcel (`404`), and duplicate values (`409`). Staff/admin endpoints and status updates are implemented and protected by role checks.
