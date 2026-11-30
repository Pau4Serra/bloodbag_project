# Bloodbag database schema

This document describes the Cloud Firestore database. The [referrals and exports guide](REFERRALS_AND_EXPORTS.md) covers the new collections and deployment prerequisites.

Authentication persists and refreshes its session. Only confirmed absence of a profile authorizes registration, whose transaction first checks that neither the profile nor the member already exists. The v1.1 rollout computes team totals from existing balances. Emulator configuration is confined to a separate integration-test APK.

## Document layout

```text
Firebase Authentication                 Identity, verified email, admin custom claim
Firestore
├── profiles/{uid}                       Private student profile
│   └── donations/{campaignId}           Immutable donation receipt
├── members/{uid}                        Individual scores and donation counters
├── leagueTeams/{yearKey}                  Shared team aggregates
├── degrees/{degreeId}                   Degree catalogue and official census
├── campaigns/{campaignId}               Campaign schedule and publication
├── reservations/{uid}                   Student's current reservation
└── donationCodes/{sha256}               Single-use donation authorization
```

IDs in fields are strings, not Firestore `DocumentReference` values. Relationships are logical; Firestore does not provide SQL foreign keys or cascading deletion. Client-write integrity is enforced by security rules and atomic writes. Trusted administrative tools bypass those rules and must preserve the same invariants.

## Entity relationships

```mermaid
erDiagram
    AUTH_USER ||--o| PROFILE : "uid"
    AUTH_USER ||--o{ DONATION_CODE : "issuedBy (admin)"
    DEGREE ||--o{ PROFILE : "degreeId"
    PROFILE ||--|| MEMBER : "same uid; atomic creation"
    DEGREE ||--o{ MEMBER : "degreeId"
    AUTH_USER ||--o| RESERVATION : "uid"
    PROFILE ||--o{ DONATION : "nested under uid"
    PROFILE ||--o{ DONATION_CODE : "uid recipient"
    CAMPAIGN ||--o{ RESERVATION : "campaignId"
    CAMPAIGN ||--o{ DONATION : "campaignId"
    CAMPAIGN ||--o{ DONATION_CODE : "campaignId"
    DONATION_CODE ||--o| DONATION : "claimId"
```

`AUTH_USER` is external to Firestore. Administrators need no student profile. Reservations are keyed by authenticated user ID; the reservation rules do not explicitly require a profile to exist.

## Field dictionary

All fields listed below are required in normal app-created documents except `consumedAt`, which is added on redemption. Document IDs are not duplicated as fields unless listed. Times are Firestore timestamps, with `createdAt`, `updatedAt` and `consumedAt` written using server timestamps.

### `profiles/{uid}` — private student data

| Field | Type | Constraint / meaning |
| --- | --- | --- |
| `name` | string | 1–60 characters |
| `email` | string | Must equal the authenticated user's email |
| `degreeId` | string | Existing `degrees/{degreeId}` |
| `year` | integer | 1–4 |
| `yearKey` | string | Exactly `{degreeId}-{year}`, e.g. `info-4` |
| `createdAt` | timestamp | Server time at creation |

The document ID is the Firebase Authentication UID. Client updates and deletes are denied, including for administrators; corrections require trusted administrative tooling. Profiles and initial member counters are created atomically.

### `members/{uid}` - individual scores

| Field | Type | Initial value / meaning |
| --- | --- | --- |
| `degreeId` | string | Must match the profile on creation |
| `year` | integer | 1–4; must match the profile on creation |
| `yearKey` | string | Must match the profile on creation; `{degreeId}-{year}` |
| `points` | integer | `0`; increases with donation and referral points |
| `donationCount` | integer | `0`; increases by one per redemption |
| `referralPoints` | integer | Optional; increases by five when another student uses a referral |
| `lastClaimId` | string | Initially `""`; then a 64-character lowercase SHA-256 hash |
| `updatedAt` | timestamp | Server time of creation or redemption |

Team identifiers cannot be changed by the client. The current Android application updates `leagueTeams/{yearKey}` atomically with donation and referral points. All students in the same degree and year share a team regardless of their former A/B group. Degree rankings use the official degree census when available. Year rankings use total points without a year census.

### `degrees/{degreeId}` — degree catalogue

| Field | Type | Constraint / meaning |
| --- | --- | --- |
| `name` | string | 1–160 characters |
| `enrolled` | integer | 0–100000; `0` means official census pending |

### `campaigns/{campaignId}` — donation campaign

| Field | Type | Constraint / meaning |
| --- | --- | --- |
| `title` | string | 1–100 characters |
| `location` | string | 1–160 characters |
| `startAt` | timestamp | Campaign start |
| `endAt` | timestamp | Must be later than `startAt` |
| `slots` | array of strings | App writes `HH:mm` labels; rules enforce a nonempty list of at most 24 items, not element format or uniqueness |
| `published` | boolean | `false` for draft; `true` for student visibility |

Slots are embedded labels, not separate documents. There is no capacity field or atomic slot-capacity enforcement. The app displays dates in the Madrid timezone; timestamps represent absolute instants.

### `reservations/{uid}` — one current reservation per account

| Field | Type | Constraint / meaning |
| --- | --- | --- |
| `campaignId` | string | Published campaign whose end is in the future when booking |
| `slot` | string | Must belong to the campaign's `slots` when booking |
| `status` | string | `reserved`, `cancelled` or `attended` |
| `updatedAt` | timestamp | Server time of the transition |

The UID document key permits at most one reservation document per account, not one per campaign. A `reserved` document can become `cancelled`, or `attended` during donation redemption. A non-reserved document can be overwritten with a new booking. Reservation history is therefore not retained here. Changing the campaign or slot of an active reservation requires cancellation and rebooking.

### `donationCodes/{sha256}` — single-use authorization

| Field | Type | Constraint / meaning |
| --- | --- | --- |
| `uid` | string | Recipient; profile must exist when issued through the app |
| `campaignId` | string | Published, not-ended campaign when issued through the app |
| `points` | integer | One of `100`, `115`, `150`, `165` |
| `status` | string | `issued` initially; `used` after redemption |
| `expiresAt` | timestamp | Future time, at most seven days after issuance under client rules |
| `issuedBy` | string | Issuing administrator's Auth UID for app issuance |
| `createdAt` | timestamp | Server time of issuance |
| `consumedAt` | timestamp | Present only after redemption; server time |

The document ID is the lowercase, 64-character SHA-256 hash of the random token. The plaintext token is not stored in Firestore. Expiration is checked on redemption, not represented by an `expired` status. No automatic TTL policy is defined in the checked-in index configuration.

The app caps expiry at the earlier of campaign end or seven days; rules enforce the seven-day limit but do not require expiry before campaign end. Point values represent 100 base points, optionally +50 for a first donation and +15 for a matching reservation. Rules validate the allowed total and atomic accounting, but trust the authorized issuer to choose the correct bonuses.

### `profiles/{uid}/donations/{campaignId}` — immutable receipt

| Field | Type | Constraint / meaning |
| --- | --- | --- |
| `campaignId` | string | Must equal the receipt document ID and the code's campaign |
| `claimId` | string | Hash identifying the consumed donation code |
| `points` | integer | Must equal the code's authorized points |
| `createdAt` | timestamp | Server time of redemption |

The nested path makes `(uid, campaignId)` unique: one credited donation per student per campaign, even if multiple codes are issued. Client updates and deletes are denied.

## Atomic integrity

1. **Registration:** create `profiles/{uid}` and `members/{uid}` together, with zero points and donations.
2. **Redemption:** check recipient, `issued` status, future expiry, allowed points and absence of a receipt for that campaign. In one transaction, mark the code `used`, set `consumedAt`, increment member counters, set `lastClaimId` and create the receipt.
3. **Attendance:** if the student has a `reserved` booking for that campaign, the app also marks it `attended` in the redemption transaction. Rules require a matching new receipt and counter increment to authorize that transition; they do not require every redemption to update a reservation.

Redemption rules do not recheck campaign publication or campaign end: code expiry controls validity after issuance. A code cannot be consumed without its matching balance and receipt writes.

## Access control

“Campus user” means authenticated, email verified, with an exact `@edu.tecnocampus.cat` or `@tecnocampus.cat` domain. “Admin” means authenticated, email verified, with the server-issued `admin: true` custom claim; an email address alone grants no role.

| Collection | Read access | Client write access |
| --- | --- | --- |
| Profiles | Owner: individual get; admin: get/list | Owner: atomic creation only |
| Donation receipts | Owner and admin: get/list | Owner: valid atomic redemption only |
| Members | Owner: individual get; admin: get/list | Owner: initial creation and valid redemption only |
| League teams | Verified campus users and admins | Server only |
| Degrees | Campus users and admins | Admin: validated create/update |
| Campaigns | Campus users: published only; admin: all | Admin: validated create/update |
| Reservations | Owner: individual get; admin: get/list | Owner: validated booking, cancellation or attendance |
| Donation codes | Recipient campus user or admin: individual get; no list | Admin: validated issuance; recipient: atomic consumption |
| Export audits | No client reads | Verified admin: create own `uid`, `scope` and server timestamp only; complete exports require recent authentication; no updates/deletes |

All client deletes and unspecified paths are denied. Passwords and custom claims belong to Firebase Authentication, not profile documents. No cloud blood group or clinical history is stored.

## Queries and indexes

`firebase/firestore.indexes.json` declares no composite indexes or single-field overrides. Current queries use document lookups, collection reads, `campaigns.whereEqualTo("published", true)` and `reservations.whereEqualTo("campaignId", id)`, supported by default single-field indexes. Student campaign queries must include the publication filter because security rules are not result filters.

## Migration from class-based teams

The former profile `group` and `classKey` fields and member `classKey` field are removed. Profiles retain their existing `year` and gain `yearKey`; members gain both `year` and `yearKey`. No points are transferred between documents: the UI sums the existing member counters by the new year key. For example, `inf-2-A` and `inf-2-B` both become `inf-2`.

The former JavaScript migration helper has been removed from the repository. Any administrative migration must validate profile/member pairs, back up the original documents, preserve balances, timestamps, receipts, reservations and codes, and use document-version preconditions to avoid overwriting concurrent changes. The rules reject old grouping fields on registration and disallow client changes to degree/year affiliation. Existing installations must update to register new students.

See [Firebase operations](FIREBASE.md) for the migration/deployment order, setup and emulator tests.
