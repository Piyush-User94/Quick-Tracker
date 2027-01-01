# QuickTrack MongoDB Design

Database: `quicktrack_db`. Spring Data MongoDB creates the `users`, `parcels`, and `contact_messages` collections as they are first used. Index creation is enabled in local application configuration.

## users

- `_id`: MongoDB ObjectId/string ID
- `fullName`: required display name
- `email`: normalized lowercase email; unique index
- `phone`: contact phone
- `passwordHash`: BCrypt hash only; never returned from API
- `role`: `CUSTOMER`, `STAFF`, or `ADMIN`
- `active`: account availability flag; current database state is checked for existing sessions
- `createdAt`: UTC instant

## parcels

- `_id`: MongoDB ObjectId/string ID
- `trackingNumber`: unique server-generated number (`QT` + year + random uppercase characters)
- `customerId`: owner user ID; indexed
- `assignedStaffId`: optional delivery staff ID; indexed
- `sender`, `receiver`: embedded name/phone/address contact documents
- `pickupAddress`, `deliveryAddress`: exact address values, returned only on authorized parcel details
- `pickupPoint`, `destinationPoint`: embedded `GeoPoint` (`address`, nullable `latitude`, nullable `longitude`)
- `description`, `weightKg`, `parcelType`, optional `declaredValue`
- `status`: `ParcelStatus` enum
- `createdAt`, `updatedAt`: UTC instants
- `trackingHistory`: embedded list of events (`status`, `location`, `remarks`, `updatedBy`, `timestamp`, optional `latitude`, `longitude`)

Each staff/admin update or assignment appends a history event in the parcel document and updates `updatedAt`; coordinates are stored only when supplied and are range-validated. Event `updatedBy` is derived from the authenticated account. Service rules constrain transitions. Report counts use repository counts rather than frontend constants.

## Public vs authorized data

Public tracking returns tracking number, status, booking timestamp, and public history text only. It never returns precise coordinates, exact pickup/delivery addresses, sender/receiver contacts, customer ID, or staff identity. `/api/parcels/{id}/map` returns pickup/destination and last recorded scan coordinates only to the owner, assigned staff, or admin. A Google Maps planned route is a route calculation, not proof of actual travel; the marker is labelled last recorded scan, not live GPS.

`ParcelMongoRepositoryTest` runs when `MONGODB_TEST_URI` points to a disposable database; it writes and deletes a uniquely named fixture. See README for the command.
