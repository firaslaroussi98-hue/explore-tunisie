import { Routes, Route, Navigate } from 'react-router-dom';
import { AdminLayout } from '../layouts/AdminLayout';
import { DashboardPage } from '@/features/dashboard/pages/DashboardPage';
import { ProvidersPage } from '@/features/providers/pages/ProvidersPage';
import { ProviderDetailsPage } from '@/features/providers/pages/ProviderDetailsPage';
import { VerificationQueuePage } from '@/features/providers/pages/VerificationQueuePage';
import { ActivitiesPage } from '@/features/activities/pages/ActivitiesPage';
import { ActivityDetailsPage } from '@/features/activities/pages/ActivityDetailsPage';
import { ModerationQueuePage } from '@/features/activities/pages/ModerationQueuePage';
import { BookingsPage } from '@/features/bookings/pages/BookingsPage';
import { BookingDetailsPage } from '@/features/bookings/pages/BookingDetailsPage';
import { UsersPage } from '@/features/users/pages/UsersPage';
import { UserDetailsPage } from '@/features/users/pages/UserDetailsPage';
import { ReviewsPage } from '@/features/reviews/pages/ReviewsPage';
import { ReportsPage } from '@/features/reports/pages/ReportsPage';
import { ReportDetailsPage } from '@/features/reports/pages/ReportDetailsPage';
import { CategoriesPage } from '@/features/config/pages/CategoriesPage';
import { DestinationsPage } from '@/features/config/pages/DestinationsPage';
import { AuditLogPage } from '@/features/audit/pages/AuditLogPage';
import { AnalyticsPage } from '@/features/analytics/pages/AnalyticsPage';

export function AppRouter() {
  return (
    <Routes>
      <Route path="/" element={<AdminLayout />}>
        <Route index element={<Navigate to="/dashboard" replace />} />
        <Route path="dashboard" element={<DashboardPage />} />

        {/* Provider Management */}
        <Route path="providers" element={<ProvidersPage />} />
        <Route path="providers/:id" element={<ProviderDetailsPage />} />
        <Route path="providers/verification-queue" element={<VerificationQueuePage />} />

        {/* Activity Moderation */}
        <Route path="activities" element={<ActivitiesPage />} />
        <Route path="activities/:id" element={<ActivityDetailsPage />} />
        <Route path="activities/moderation-queue" element={<ModerationQueuePage />} />

        {/* Bookings */}
        <Route path="bookings" element={<BookingsPage />} />
        <Route path="bookings/:id" element={<BookingDetailsPage />} />

        {/* Users */}
        <Route path="users" element={<UsersPage />} />
        <Route path="users/:id" element={<UserDetailsPage />} />

        {/* Reviews */}
        <Route path="reviews" element={<ReviewsPage />} />

        {/* Reports */}
        <Route path="reports" element={<ReportsPage />} />
        <Route path="reports/:id" element={<ReportDetailsPage />} />

        {/* Configuration */}
        <Route path="config/categories" element={<CategoriesPage />} />
        <Route path="config/destinations" element={<DestinationsPage />} />

        {/* Audit */}
        <Route path="audit" element={<AuditLogPage />} />

        {/* Analytics */}
        <Route path="analytics" element={<AnalyticsPage />} />
      </Route>
    </Routes>
  );
}
