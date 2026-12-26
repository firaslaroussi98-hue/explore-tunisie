import type { components as Booking } from './schema/booking';
import type { components as Catalog } from './schema/catalog';
import type { components as Identity } from './schema/identity';
import type { components as Notification } from './schema/notification';
import type { components as Review } from './schema/review';

/** Fields the services always send. The generated types cannot know this and mark all as optional. */
type With<T, Always extends keyof T> = T & Required<Pick<T, Always>>;

export type Destination = With<Catalog['schemas']['DestinationResponse'],
  'id' | 'slug' | 'nameFr' | 'nameAr' | 'nameEn' | 'summaryFr' | 'summaryAr' | 'summaryEn'>;
export type Category = With<Catalog['schemas']['CategoryResponse'], 'id' | 'code' | 'nameFr' | 'nameAr' | 'nameEn'>;
export type ActivitySummary = With<Catalog['schemas']['ActivitySummaryResponse'],
  'id' | 'title' | 'durationMinutes' | 'priceAmount' | 'priceCurrency'>;
/** A provider also sees drafts, where the title and the price may still be missing. */
export type ProviderActivity = With<Catalog['schemas']['ActivitySummaryResponse'], 'id' | 'slug' | 'status'>;
export type ActivityDetail = With<Catalog['schemas']['ActivityDetailResponse'],
  'id' | 'title' | 'durationMinutes' | 'minParticipants' | 'maxParticipants' | 'priceAmount' | 'priceCurrency'>;
export type Schedule = With<Booking['schemas']['ScheduleResponse'], 'id' | 'startAt' | 'remainingCapacity'>;
export type BookingSummary = With<Booking['schemas']['BookingResponse'],
  'id' | 'activityTitle' | 'status' | 'participantsCount' | 'totalAmount' | 'totalCurrency'>;
export type PublicReview = With<Review['schemas']['PublicReviewResponse'], 'id' | 'rating' | 'createdAt'>;
/** Staff only: includes the author and the moderation fields. */
export type ModeratedReview = With<Review['schemas']['ReviewResponse'], 'id' | 'activityId' | 'rating' | 'createdAt'>;
export type NotificationSummary = With<Notification['schemas']['NotificationSummaryResponse'],
  'id' | 'subject' | 'createdAt'>;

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
