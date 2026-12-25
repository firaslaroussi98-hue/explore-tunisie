export type LanguageCode = 'EN' | 'FR' | 'AR' | 'DE' | 'IT' | 'ES';
export type ActivityStatus =
  | 'DRAFT'
  | 'PENDING_REVIEW'
  | 'PUBLISHED'
  | 'REJECTED'
  | 'SUSPENDED'
  | 'ARCHIVED';

export interface ActivityMedia {
  id: string;
  objectKey: string;
  mediaType: 'IMAGE' | 'VIDEO';
  mimeType: string;
  sortOrder: number;
  visibility: 'PUBLIC' | 'PRIVATE';
}

export interface ActivitySummary {
  id: string;
  providerId: string;
  slug: string;
  title: string;
  summary?: string;
  status: ActivityStatus;
  categoryId: string;
  destinationId: string;
  durationMinutes: number;
  minParticipants: number;
  maxParticipants: number;
  priceAmount: number;
  priceCurrency: string;
  latitude?: number;
  longitude?: number;
  languages: LanguageCode[];
  tags: string[];
}

export interface ActivityDetail extends ActivitySummary {
  description?: string;
  meetingPoint?: string;
  cancellationPolicyCode?: string;
  includedItems?: string;
  excludedItems?: string;
  requirements?: string;
  publishedAt?: string;
  media: ActivityMedia[];
}

export interface Category {
  id: string;
  code: string;
  nameEn: string;
  nameFr: string;
  nameAr: string;
  sortOrder: number;
}

export interface Destination {
  id: string;
  slug: string;
  nameEn: string;
  nameFr: string;
  nameAr: string;
  countryCode: string;
  region?: string;
  latitude?: number;
  longitude?: number;
}

export interface ActivitySearchParams {
  q?: string;
  categoryId?: string;
  destinationId?: string;
  minPrice?: number;
  maxPrice?: number;
  minParticipants?: number;
  language?: LanguageCode;
  page?: number;
  size?: number;
}
