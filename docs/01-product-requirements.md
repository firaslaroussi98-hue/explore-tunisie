# Product requirements

## Vision

Build a tourism experience marketplace that connects travelers with verified local
activity providers and lets users discover, evaluate and book authentic experiences —
initially around El Haouaria, Tunisia, but architected to expand to other destinations.

The product answers: *What can I do here? What is available on my date? What does it cost
for my group? Is the provider trustworthy? Can I book and manage it online?*

## Experience categories (examples)

Boat trips, kayaking and water activities, hiking and nature, camping, guided tours,
cultural and culinary experiences, local workshops, family and group activities. Categories
are reference data (`category` table) and are **not** claims that every activity exists or
is authorized; only reviewed, published activities appear publicly.

## Differentiation

Discovery quality, reliable availability and booking, verified providers, transparent
pricing and cancellation terms, reviews tied to real bookings, a simple provider interface,
responsive multilingual (EN/FR/AR) UX, and recommendations grounded in real inventory.

## Roles and capabilities

### Public visitor
Browse and search published activities, view destinations/categories, open activity
details, view public provider info, ratings and reviews, explore media, register/log in.

### Traveler (authenticated)
Manage profile and preferences; search; select a schedule and participants; see a full
price breakdown; create and manage bookings; complete supported payment flows; view booking
status/history; request cancellation per policy; view refund status; receive notifications;
submit reviews for eligible completed bookings; report content. **Never access another
user's bookings or personal data.**

### Activity provider
Manage business profile; submit verification documents; create/edit activities; upload
media; set category/destination; define meeting points, duration, languages, age and
participation conditions, capacity, schedules, pricing/currency and cancellation policy
(within platform rules); submit activities for moderation; manage bookings and participant
counts; mark eligible bookings completed; view reviews, statistics and payout status.
**Only manage their own resources.**

### Administrator / support
Verify and approve providers; review, publish and suspend activities; manage users; support
bookings; administer cancellations and refunds; moderate reviews and content; handle
reports; manage categories/destinations and platform configuration; view audit history and
operational metrics. Permissions are granular; not every staff member gets every operation.

## Marketplace integrity requirements (non-negotiable)

- Capacity can never be oversold (see ADR-0006).
- Booking, payment and refund status are distinct; a booking may be cancelled while its
  refund is pending.
- Payment success is based only on **verified** provider confirmation; webhooks are
  authenticated and duplicates are safe.
- Reviews require booking eligibility; duplicate reviews are prevented.
- Providers can only modify their own resources; verification documents stay private.
- Administrative actions are auditable; notifications never determine booking truth.
- Commercial history is snapshotted at booking time and never rewritten by later catalog
  edits.

## Out of scope for the first increment

Social feed, short video, AI itinerary planning, loyalty, coupons, group bookings, and
payments integration against a specific live provider. These are designed for but not built
(see [roadmap.md](roadmap.md)).
