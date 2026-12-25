// Core domain types
export interface User {
  id: string;
  email: string;
  firstName: string;
  lastName: string;
  role: 'ADMIN' | 'SUPPORT' | 'MODERATOR';
  status: 'ACTIVE' | 'SUSPENDED' | 'BANNED';
  createdAt: string;
  lastLoginAt?: string;
}

export interface Provider {
  id: string;
  name: string;
  email: string;
  phone: string;
  businessName: string;
  businessType: string;
  taxId?: string;
  verificationStatus: 'PENDING' | 'APPROVED' | 'REJECTED' | 'SUSPENDED';
  documents: ProviderDocument[];
  submittedAt: string;
  reviewedAt?: string;
  reviewedBy?: string;
  rejectionReason?: string;
  createdAt: string;
}

export interface ProviderDocument {
  id: string;
  type: 'BUSINESS_LICENSE' | 'TAX_CERTIFICATE' | 'ID_CARD' | 'OTHER';
  url: string;
  uploadedAt: string;
  status: 'PENDING' | 'VERIFIED' | 'REJECTED';
}

export interface Activity {
  id: string;
  providerId: string;
  providerName: string;
  title: string;
  description: string;
  category: string;
  destination: string;
  price: number;
  duration: number;
  maxGroupSize: number;
  moderationStatus: 'PENDING' | 'APPROVED' | 'REJECTED' | 'SUSPENDED';
  publishStatus: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';
  images: string[];
  submittedAt: string;
  reviewedAt?: string;
  reviewedBy?: string;
  rejectionReason?: string;
  createdAt: string;
  updatedAt: string;
}

export interface Booking {
  id: string;
  activityId: string;
  activityTitle: string;
  providerId: string;
  providerName: string;
  userId: string;
  userEmail: string;
  status: 'PENDING' | 'CONFIRMED' | 'CANCELLED' | 'COMPLETED' | 'REFUNDED';
  date: string;
  participants: number;
  totalAmount: number;
  paymentStatus: 'PENDING' | 'PAID' | 'REFUNDED' | 'FAILED';
  cancellationReason?: string;
  refundAmount?: number;
  refundStatus?: 'PENDING' | 'APPROVED' | 'REJECTED' | 'PROCESSED';
  createdAt: string;
  updatedAt: string;
}

export interface Review {
  id: string;
  activityId: string;
  activityTitle: string;
  userId: string;
  userEmail: string;
  rating: number;
  comment: string;
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'FLAGGED';
  reportReason?: string;
  moderatedBy?: string;
  moderatedAt?: string;
  createdAt: string;
}

export interface Report {
  id: string;
  type: 'REVIEW' | 'ACTIVITY' | 'PROVIDER' | 'USER' | 'PAYMENT';
  targetId: string;
  targetType: string;
  reportedBy: string;
  reason: string;
  description: string;
  status: 'OPEN' | 'IN_PROGRESS' | 'RESOLVED' | 'DISMISSED';
  priority: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  assignedTo?: string;
  resolution?: string;
  createdAt: string;
  resolvedAt?: string;
}

export interface Category {
  id: string;
  nameEn: string;
  nameAr: string;
  nameFr: string;
  slug: string;
  icon?: string;
  active: boolean;
  displayOrder: number;
  createdAt: string;
  updatedAt: string;
}

export interface Destination {
  id: string;
  nameEn: string;
  nameAr: string;
  nameFr: string;
  slug: string;
  region: string;
  latitude: number;
  longitude: number;
  active: boolean;
  displayOrder: number;
  createdAt: string;
  updatedAt: string;
}

export interface AuditLog {
  id: string;
  userId: string;
  userEmail: string;
  action: string;
  resourceType: string;
  resourceId: string;
  details: Record<string, unknown>;
  ipAddress: string;
  userAgent: string;
  timestamp: string;
}

export interface DashboardMetrics {
  totalUsers: number;
  totalProviders: number;
  totalActivities: number;
  totalBookings: number;
  pendingVerifications: number;
  pendingModerations: number;
  pendingReviews: number;
  openReports: number;
  revenueToday: number;
  revenueThisMonth: number;
  bookingsToday: number;
  bookingsThisMonth: number;
  activeUsers: number;
  newUsersThisWeek: number;
}

export interface AnalyticsData {
  bookingTrends: TimeSeriesData[];
  revenueTrends: TimeSeriesData[];
  userGrowth: TimeSeriesData[];
  topCategories: CategoryStats[];
  topDestinations: DestinationStats[];
  providerPerformance: ProviderStats[];
}

export interface TimeSeriesData {
  date: string;
  value: number;
}

export interface CategoryStats {
  category: string;
  count: number;
  revenue: number;
}

export interface DestinationStats {
  destination: string;
  bookings: number;
  revenue: number;
}

export interface ProviderStats {
  providerId: string;
  providerName: string;
  activities: number;
  bookings: number;
  revenue: number;
  rating: number;
}

// API Request/Response types
export interface PaginatedResponse<T> {
  data: T[];
  total: number;
  page: number;
  pageSize: number;
  totalPages: number;
}

export interface ApiError {
  message: string;
  code: string;
  details?: Record<string, unknown>;
}

export interface VerificationDecision {
  providerId: string;
  approved: boolean;
  reason?: string;
  notes?: string;
}

export interface ModerationDecision {
  activityId: string;
  approved: boolean;
  reason?: string;
  notes?: string;
}

export interface ReviewModerationDecision {
  reviewId: string;
  approved: boolean;
  reason?: string;
}

export interface RefundDecision {
  bookingId: string;
  approved: boolean;
  amount: number;
  reason?: string;
}

export interface SuspensionAction {
  targetId: string;
  targetType: 'USER' | 'PROVIDER' | 'ACTIVITY';
  suspended: boolean;
  reason?: string;
  duration?: number; // days
}

// Filter types
export interface ProviderFilters {
  status?: string;
  businessType?: string;
  search?: string;
  sortBy?: string;
  sortOrder?: 'asc' | 'desc';
  page?: number;
  pageSize?: number;
}

export interface ActivityFilters {
  status?: string;
  category?: string;
  destination?: string;
  providerId?: string;
  search?: string;
  sortBy?: string;
  sortOrder?: 'asc' | 'desc';
  page?: number;
  pageSize?: number;
}

export interface BookingFilters {
  status?: string;
  paymentStatus?: string;
  providerId?: string;
  userId?: string;
  dateFrom?: string;
  dateTo?: string;
  search?: string;
  sortBy?: string;
  sortOrder?: 'asc' | 'desc';
  page?: number;
  pageSize?: number;
}

export interface UserFilters {
  role?: string;
  status?: string;
  search?: string;
  sortBy?: string;
  sortOrder?: 'asc' | 'desc';
  page?: number;
  pageSize?: number;
}

export interface ReportFilters {
  type?: string;
  status?: string;
  priority?: string;
  assignedTo?: string;
  search?: string;
  sortBy?: string;
  sortOrder?: 'asc' | 'desc';
  page?: number;
  pageSize?: number;
}
