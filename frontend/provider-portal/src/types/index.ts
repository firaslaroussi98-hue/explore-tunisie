export interface Provider {
  id: string;
  userId: string;
  businessName: string;
  businessType: string;
  contactEmail: string;
  contactPhone: string;
  address: string;
  city: string;
  country: string;
  description: string;
  verificationStatus: 'PENDING' | 'VERIFIED' | 'REJECTED';
  documents: Document[];
  createdAt: string;
  updatedAt: string;
}

export interface Document {
  id: string;
  type: string;
  url: string;
  uploadedAt: string;
}

export interface Activity {
  id: string;
  providerId: string;
  title: string;
  description: string;
  category: string;
  destination: string;
  duration: number;
  durationUnit: 'HOURS' | 'DAYS';
  languages: string[];
  requirements: string;
  minCapacity: number;
  maxCapacity: number;
  price: number;
  currency: string;
  groupDiscounts: GroupDiscount[];
  cancellationPolicy: string;
  refundPolicy: string;
  images: ActivityImage[];
  status: 'DRAFT' | 'PENDING_REVIEW' | 'APPROVED' | 'REJECTED' | 'PUBLISHED';
  moderationNotes?: string;
  rating?: number;
  reviewCount?: number;
  createdAt: string;
  updatedAt: string;
}

export interface GroupDiscount {
  minParticipants: number;
  discountPercent: number;
}

export interface ActivityImage {
  id: string;
  url: string;
  order: number;
  caption?: string;
}

export interface Schedule {
  id: string;
  activityId: string;
  date: string;
  time: string;
  capacity: number;
  availableSpots: number;
  status: 'ACTIVE' | 'CANCELLED' | 'COMPLETED';
  createdAt: string;
}

export interface Booking {
  id: string;
  scheduleId: string;
  activityId: string;
  activityTitle: string;
  userId: string;
  userName: string;
  userEmail: string;
  scheduleDate: string;
  scheduleTime: string;
  participants: number;
  totalPrice: number;
  currency: string;
  status: 'CONFIRMED' | 'CANCELLED' | 'COMPLETED';
  participantDetails: Participant[];
  bookingReference: string;
  createdAt: string;
}

export interface Participant {
  firstName: string;
  lastName: string;
  age?: number;
  email?: string;
}

export interface Review {
  id: string;
  activityId: string;
  userId: string;
  userName: string;
  rating: number;
  comment: string;
  response?: string;
  createdAt: string;
  respondedAt?: string;
}

export interface DashboardStats {
  upcomingBookings: number;
  totalRevenue: number;
  averageRating: number;
  totalReviews: number;
  activeActivities: number;
  pendingActivities: number;
  currency: string;
}

export interface Analytics {
  bookingTrends: BookingTrend[];
  revenueByActivity: RevenueByActivity[];
  capacityUtilization: CapacityUtilization[];
  customerDemographics: CustomerDemographics;
}

export interface BookingTrend {
  date: string;
  bookings: number;
  revenue: number;
}

export interface RevenueByActivity {
  activityTitle: string;
  revenue: number;
  bookings: number;
}

export interface CapacityUtilization {
  activityTitle: string;
  utilization: number;
}

export interface CustomerDemographics {
  byCountry: { country: string; count: number }[];
  byAge: { ageGroup: string; count: number }[];
}

export interface CreateActivityDTO {
  title: string;
  description: string;
  category: string;
  destination: string;
  duration: number;
  durationUnit: 'HOURS' | 'DAYS';
  languages: string[];
  requirements: string;
  minCapacity: number;
  maxCapacity: number;
  price: number;
  currency: string;
  groupDiscounts: GroupDiscount[];
  cancellationPolicy: string;
  refundPolicy: string;
}

export interface CreateScheduleDTO {
  activityId: string;
  date: string;
  time: string;
  capacity: number;
}

export interface ApiError {
  message: string;
  code?: string;
  details?: Record<string, unknown>;
}
