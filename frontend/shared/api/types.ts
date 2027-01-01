import type { TextLanguage } from '../activity';
import type { CancellationStep } from '../cancellation';
import type { components as Assist } from './schema/assistant';
import type { components as Booking } from './schema/booking';
import type { components as Catalog } from './schema/catalog';
import type { components as Identity } from './schema/identity';
import type { components as Notification } from './schema/notification';
import type { components as Pay } from './schema/payment';
import type { components as Review } from './schema/review';

/** Fields the services always send. The generated types cannot know this and mark all as optional. */
type With<T, Always extends keyof T> = T & Required<Pick<T, Always>>;

/** With what its licence asks to show. */
export type DestinationPhoto = With<Catalog['schemas']['DestinationPhotoResponse'],
  'id' | 'small' | 'medium' | 'large' | 'altFr' | 'altAr' | 'altEn' | 'author' | 'licence' | 'sortOrder' | 'version'>;
export type Destination = Omit<With<Catalog['schemas']['DestinationResponse'],
  'id' | 'slug' | 'nameFr' | 'nameAr' | 'nameEn' | 'summaryFr' | 'summaryAr' | 'summaryEn'>, 'photos'> & { photos: DestinationPhoto[] };
export type Region = Required<Catalog['schemas']['RegionResponse']>;
export type ActivityPosition = With<Catalog['schemas']['ActivityPosition'], 'id' | 'latitude' | 'longitude'>;
export type Category = With<Catalog['schemas']['CategoryResponse'], 'id' | 'code' | 'nameFr' | 'nameAr' | 'nameEn'>;
export type Photo = Required<Catalog['schemas']['PhotoResponse']>;
/** Missing when nobody has reviewed it yet. */
export type Rating = Required<Catalog['schemas']['Rating']>;
export type ActivitySummary = Omit<With<Catalog['schemas']['ActivitySummaryResponse'],
  'id' | 'originalLanguage' | 'durationMinutes' | 'priceAmount' | 'priceCurrency'>, 'texts' | 'photo' | 'rating'>
  & { texts: Partial<Record<TextLanguage, { title: string; summary: string }>>; photo?: Photo; rating?: Rating };
/** Of a trip with nights: what is served on each day. */
export type Trip = Required<Catalog['schemas']['Trip']>;
export type Meal = Trip['meals'][number][number];
export type PickupPlace = Required<Catalog['schemas']['PickupPlace']>;
export type ActivityText = Catalog['schemas']['ActivityText'];
export type ActivityDetail = Omit<With<Catalog['schemas']['ActivityDetailResponse'],
  'id' | 'title' | 'originalLanguage' | 'durationMinutes' | 'minParticipants' | 'maxParticipants' | 'priceAmount' | 'priceCurrency'>,
  'texts' | 'photos' | 'rating' | 'trip' | 'pickup'>
  & { texts: Partial<Record<TextLanguage, ActivityText>>; photos: Photo[]; rating?: Rating; trip?: Trip; pickup: PickupPlace[] };
/** One version, as its provider writes it. In a draft anything else may still be missing. */
export type ActivityContent = Omit<With<Catalog['schemas']['ActivityContent'],
  'categoryId' | 'destinationId' | 'originalLanguage' | 'languages' | 'photos'>, 'texts' | 'trip' | 'pickup'>
  & { texts: Partial<Record<TextLanguage, ActivityText>>; trip?: Trip; pickup?: PickupPlace[] };
export type SaveActivity = Catalog['schemas']['SaveActivityRequest'];
export type ActivityWork = Omit<With<Catalog['schemas']['ActivityWorkResponse'], 'id' | 'providerId' | 'status' | 'version'>,
  'live' | 'open' | 'photos' | 'history'> & {
    live?: ActivityContent;
    open?: Omit<With<Catalog['schemas']['Open'], 'status'>, 'content'> & { content: ActivityContent };
    photos: Photo[];
    history: With<Catalog['schemas']['Event'], 'action' | 'at'>[];
  };
export type ActivityLine = Omit<With<Catalog['schemas']['ActivityWorkSummary'], 'id' | 'status' | 'priceCurrency'>, 'photo'> & { photo?: Photo };
export type PhotoUpload = Required<Catalog['schemas']['PhotoUploadResponse']>;
export type Schedule = With<Booking['schemas']['ScheduleResponse'], 'id' | 'startAt' | 'endAt' | 'remainingCapacity' | 'priceAmount' | 'priceCurrency'>;
/** The address is gone once the traveler is erased. */
export type Pickup = With<Booking['schemas']['PickupResponse'], 'place' | 'at'>;
export type MyBooking = Omit<With<Booking['schemas']['BookingResponse'],
  'id' | 'activityId' | 'activityTitle' | 'status' | 'sessionStartAt' | 'adults' | 'children' | 'participantsCount' | 'totalAmount' | 'totalCurrency'>, 'cancellationSteps' | 'pickup' | 'pickupPlaces'>
  & { cancellationSteps?: CancellationStep[]; pickup?: Pickup; pickupPlaces?: PickupPlace[] };
export type CreateBooking = Booking['schemas']['CreateBookingRequest'];
export type ProviderSession = With<Booking['schemas']['ProviderScheduleResponse'],
  'id' | 'activityId' | 'activityTitle' | 'startAt' | 'endAt' | 'bookingClosesAt' | 'status' | 'capacity' | 'reserved' | 'priceAmount'
  | 'priceCurrency' | 'maxParticipants' | 'activityAvailable'>;
export type CreateSession = Booking['schemas']['CreateScheduleRequest'];
export type ProviderBooking = Omit<With<Booking['schemas']['ProviderBookingResponse'],
  'id' | 'scheduleId' | 'activityTitle' | 'status' | 'sessionStartAt' | 'sessionEndAt' | 'adults' | 'children' | 'participantsCount'
  | 'totalAmount' | 'totalCurrency' | 'createdAt'>, 'pickup'> & { pickup?: Pickup };
/** What a provider sees first. */
export type BookingsOverview = { next: ProviderSession[]; attendance: Required<Booking['schemas']['Unmarked']>[] };
export type ReviewsOverview = With<Review['schemas']['ReviewOverviewResponse'], 'unanswered' | 'totalReviews'>;
/** By the month of the outing. A month without anything is left out. */
export type BookingMonth = Required<Booking['schemas']['Month']>;
export type EarningsMonth = Required<Pay['schemas']['Month']>;
export type ReviewMonth = Required<Review['schemas']['Month']>;
/** Support only: people paid for a date whose activity or provider is suspended, or that lost its licence. */
export type SuspendedDate = Required<Booking['schemas']['Endangered']>;
export type Payment = Omit<With<Pay['schemas']['PaymentResponse'], 'id' | 'amount' | 'currency' | 'status' | 'available'>, 'refunds'>
  & { refunds: With<Pay['schemas']['Returned'], 'amount' | 'currency' | 'reason' | 'requestedAt'>[] };
/** The code is there once the hotel was accepted. */
export type Partner = With<Identity['schemas']['PartnerResponse'],
  'id' | 'name' | 'contactEmail' | 'phone' | 'address' | 'registrationNumber' | 'status' | 'submittedAt' | 'version'>;
export type SavePartner = Identity['schemas']['PartnerApplicationRequest'];
export type PublicPartner = Required<Identity['schemas']['PartnerPublicResponse']>;
export type EuroRate = Pay['schemas']['EuroRateResponse'];
/** Finance only. Neither says who paid. */
export type PaymentToCheck = With<Pay['schemas']['AttemptResponse'], 'id' | 'bookingId' | 'amount' | 'currency' | 'provider' | 'createdAt'>;
export type Refund = With<Pay['schemas']['RefundResponse'],
  'id' | 'bookingId' | 'amount' | 'paidAmount' | 'currency' | 'provider' | 'status' | 'reason' | 'requestedAt'>;
/** What the site owes one provider. */
export type Earnings = With<Pay['schemas']['AccountResponse'], 'id' | 'balance' | 'currency'>;
/** What the site owes one hotel. */
export type PartnerEarnings = With<Pay['schemas']['PartnerAccountResponse'], 'id' | 'balance' | 'currency'>;
/** For finance: a provider has a businessName, a hotel a name. */
export type Owed = Earnings & PartnerEarnings;
/** Only finance gets the booking, and when a share was written down. */
export type PartnerLine = With<Pay['schemas']['PartnerEntryResponse'], 'id' | 'type' | 'amount' | 'currency'>;
export type PartnerMonths = { currency: string; months: Required<Pay['schemas']['PartnerMonth']>[] };
/** Where the money goes. The provider sees the last digits, and finance opens the rest. */
export type PayoutAccount = With<Pay['schemas']['PayoutAccountResponse'], 'freshLogin'>;
export type OpenedPayoutAccount = Required<Pay['schemas']['OpenedPayoutAccountResponse']>;
export type EarningsLine = With<Pay['schemas']['LedgerEntryResponse'], 'id' | 'type' | 'amount' | 'currency' | 'occurredAt'>;
/** Support only. It does not say who booked. */
export type SupportBooking = Omit<With<Booking['schemas']['SupportBookingResponse'],
  'id' | 'scheduleId' | 'activityTitle' | 'status' | 'sessionStartAt' | 'participantsCount' | 'totalAmount' | 'totalCurrency' | 'createdAt'
  | 'sessionPaidBookings'>, 'cancellationSteps'> & { cancellationSteps?: CancellationStep[] };
export type PublicReview = With<Review['schemas']['PublicReviewResponse'], 'id' | 'activityId' | 'rating'>;
export type ReviewSummary = Required<Review['schemas']['ReviewSummaryResponse']>;
export type MyReview = With<Review['schemas']['MyReviewResponse'], 'id' | 'activityId' | 'rating' | 'status' | 'createdAt'>;
/** Of a completed booking: whether it can be reviewed, and what was written. */
export type BookingReview = Omit<With<Review['schemas']['BookingReviewResponse'], 'activityId' | 'open'>, 'review'> & { review?: MyReview };
type Reply = Required<Review['schemas']['ReplyResponse']>;
export type ReportTarget = NonNullable<Review['schemas']['ReportReviewRequest']['target']>;
export type ProviderReview = Omit<With<Review['schemas']['ProviderReviewResponse'], 'id' | 'activityId' | 'rating'>, 'reply'> & { reply?: Reply };
/** Staff only. It does not say who wrote or reported it. */
export type StaffReview = Omit<With<Review['schemas']['StaffReviewResponse'], 'id' | 'activityId' | 'createdAt'>, 'reply' | 'reports'>
  & { reply?: Reply; reports: Required<Review['schemas']['Report']>[] };
export type AppNotification = With<Notification['schemas']['NotificationResponse'],
  'id' | 'type' | 'details' | 'isRead' | 'createdAt'>;
/** Where a message is read: the public site or the back office. */
export type Audience = 'TRAVELER' | 'PROVIDER';

export type PublicProvider = With<Identity['schemas']['ProviderPublicResponse'], 'id' | 'businessName' | 'memberSince'>;
export type ProviderProfile = With<Identity['schemas']['ProviderProfileResponse'],
  'id' | 'businessName' | 'contactEmail' | 'status'>;
export type ProviderDocument = With<Identity['schemas']['DocumentResponse'],
  'id' | 'type' | 'status' | 'sizeBytes' | 'createdAt'>;
export type ProviderApplication =
  Omit<With<Identity['schemas']['ApplicationResponse'], 'id' | 'version' | 'status' | 'offersSeaActivities' | 'requiredDocuments'>,
    'provider' | 'documents'> & { provider: ProviderProfile; documents: ProviderDocument[] };
export type SaveApplication = Identity['schemas']['SaveApplicationRequest'];
export type DocumentUpload = Required<Identity['schemas']['UploadResponse']> & { document: ProviderDocument };

/** Moderators only: a new business name that waits for a decision. */
export type NameProposal = Required<Identity['schemas']['NameProposalResponse']>;
/** Administrators only. */
export type AuditEntry = With<Identity['schemas']['Entry'], 'id' | 'occurredAt' | 'action' | 'targetType' | 'targetId'>;
export type FailedEvent = With<Identity['schemas']['FailedEvent'], 'id' | 'topic' | 'payload' | 'error' | 'attempts' | 'failedAt'>;
export type FailedEmail = With<Notification['schemas']['FailedEmailResponse'], 'id' | 'recipientId' | 'type' | 'attempts' | 'createdAt'>;
export type ManagedCategory = With<Catalog['schemas']['AdminCategoryResponse'], 'id' | 'code' | 'nameFr' | 'nameAr' | 'nameEn' | 'sortOrder'
  | 'validFrom' | 'publishedActivities' | 'version'>;
export type ManagedRegion = With<Catalog['schemas']['AdminRegionResponse'], 'id' | 'slug' | 'nameFr' | 'nameAr' | 'nameEn'
  | 'summaryFr' | 'summaryAr' | 'summaryEn' | 'sortOrder' | 'validFrom' | 'shown' | 'version'>;
export type ManagedDestination = With<Catalog['schemas']['AdminDestinationResponse'], 'id' | 'slug' | 'nameFr' | 'nameAr' | 'nameEn'
  | 'summaryFr' | 'summaryAr' | 'summaryEn' | 'sortOrder' | 'validFrom' | 'publishedActivities' | 'version'>;
export type Account = Omit<With<Identity['schemas']['AccountResponse'], 'id' | 'emailVerified' | 'roles' | 'staff' | 'blocked' | 'closed' | 'changing'>, 'provider' | 'partner'>
  & { provider?: Required<Identity['schemas']['Provider']>; partner?: Required<Identity['schemas']['Hotel']> };

/** Super administrators only: what has ended, and every earlier version of a record. */
export type ArchivedAccount = With<Identity['schemas']['ArchivedAccountResponse'], 'id' | 'validTo' | 'restorableUntil'>;
export type ArchivedReview = With<Review['schemas']['ArchivedReviewResponse'], 'id' | 'activityId' | 'rating' | 'endedBy' | 'validTo' | 'restorableUntil'>;
export type ArchivedChoice = Required<Catalog['schemas']['ArchivedResponse']>;
export type RecordVersion = With<Identity['schemas']['Version'], 'table' | 'recordId' | 'operation' | 'validTo' | 'changed' | 'data'>;

export type Profile = With<Identity['schemas']['UserProfileResponse'], 'id'>;
export type Closure = With<Identity['schemas']['ClosureResponse'], 'obstacles' | 'freshLogin' | 'restorableUntil'>;

export interface Page<T> {
  items: T[];
  page: number;
  totalPages: number;
  totalElements: number;
}

export interface Session {
  authenticated: boolean;
  name: string | null;
  roles: string[];
}

/** How our AI sorted a message. It never comes with a text of its own. */
export type AssistantReply = Assist['schemas']['AssistantReplyResponse'];
export type AssistantSearch = Assist['schemas']['AssistantSearch'];
export type AssistantAnswer = NonNullable<AssistantReply['answer']>;
