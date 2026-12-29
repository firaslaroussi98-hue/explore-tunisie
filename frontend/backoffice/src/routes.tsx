import { Navigate, type RouteObject } from 'react-router';
import { preferredLanguage } from '@shared/languages';
import { Shell } from './Shell';
import { Start } from './pages/Start';
import { ActivitiesPage } from './pages/ActivitiesPage';
import { ActivityPage, NewActivityPage } from './pages/ActivityPage';
import { ApplicationPage } from './pages/ApplicationPage';
import { ArchivePage } from './pages/ArchivePage';
import { AuditPage } from './pages/AuditPage';
import { BookingsPage } from './pages/BookingsPage';
import { EarningsPage } from './pages/EarningsPage';
import { FailuresPage } from './pages/FailuresPage';
import { HistoryPage } from './pages/HistoryPage';
import { CategoriesPage, DestinationsPage, RegionsPage } from './pages/ManagedPage';
import { DestinationPhotosPage } from './pages/DestinationPhotosPage';
import { NamesPage } from './pages/NamesPage';
import { NewSessionPage } from './pages/NewSessionPage';
import { NotificationsPage } from './pages/NotificationsPage';
import { OverviewPage } from './pages/OverviewPage';
import { EuroRatePage } from './pages/EuroRatePage';
import { PaymentsPage } from './pages/PaymentsPage';
import { PayoutPage } from './pages/PayoutPage';
import { PayoutsPage } from './pages/PayoutsPage';
import { ProfilePage } from './pages/ProfilePage';
import { ProviderReviewsPage } from './pages/ProviderReviewsPage';
import { RefundsPage } from './pages/RefundsPage';
import { ReviewActivityPage } from './pages/ReviewActivityPage';
import { ReviewApplicationPage } from './pages/ReviewApplicationPage';
import { ReviewsPage } from './pages/ReviewsPage';
import { SessionPage } from './pages/SessionPage';
import { SessionsPage } from './pages/SessionsPage';
import { StaffActivitiesPage } from './pages/StaffActivitiesPage';
import { StaffApplicationsPage } from './pages/StaffApplicationsPage';
import { SupportPage } from './pages/SupportPage';
import { StaysPage } from './pages/StaysPage';
import { SuspendedDatesPage } from './pages/SuspendedDatesPage';
import { UsersPage } from './pages/UsersPage';
import { Allowed } from './components/Allowed';

const PROVIDER = ['PROVIDER'];
const MODERATION = ['MODERATOR', 'ADMIN'];
const FINANCE = ['FINANCE', 'ADMIN'];
const SUPPORT = ['SUPPORT', 'ADMIN'];
const ADMIN = ['ADMIN'];
const SUPER_ADMIN = ['SUPER_ADMIN'];

/** The roles only decide what is shown. The services check every call again. */
export const routes: RouteObject[] = [
  {
    path: '/:lang',
    element: <Shell />,
    children: [
      { index: true, element: <Start /> },
      { path: 'application', element: <ApplicationPage /> },
      // Also for applicants and suspended providers, who have no role.
      { path: 'notifications', element: <NotificationsPage /> },
      {
        element: <Allowed roles={PROVIDER} />,
        children: [
          { path: 'overview', element: <OverviewPage /> },
          { path: 'activities', element: <ActivitiesPage /> },
          { path: 'activities/new', element: <NewActivityPage /> },
          { path: 'activities/:id', element: <ActivityPage /> },
          { path: 'sessions', element: <SessionsPage /> },
          { path: 'sessions/new', element: <NewSessionPage /> },
          { path: 'sessions/:id', element: <SessionPage /> },
          { path: 'bookings', element: <BookingsPage /> },
          { path: 'reviews', element: <ProviderReviewsPage /> },
          { path: 'earnings', element: <EarningsPage /> },
          { path: 'profile', element: <ProfilePage /> },
          { path: 'stays', element: <StaysPage /> },
        ],
      },
      {
        path: 'staff',
        element: <Allowed roles={MODERATION} />,
        children: [
          { path: 'applications', element: <StaffApplicationsPage /> },
          { path: 'applications/:id', element: <ReviewApplicationPage /> },
          { path: 'activities', element: <StaffActivitiesPage /> },
          { path: 'activities/:id', element: <ReviewActivityPage /> },
          { path: 'reviews', element: <ReviewsPage /> },
          { path: 'names', element: <NamesPage /> },
        ],
      },
      {
        path: 'finance',
        element: <Allowed roles={FINANCE} />,
        children: [
          { path: 'payments', element: <PaymentsPage /> },
          { path: 'euro', element: <EuroRatePage /> },
          { path: 'refunds', element: <RefundsPage /> },
          { path: 'earnings', element: <PayoutsPage /> },
          { path: 'earnings/:id', element: <PayoutPage /> },
        ],
      },
      {
        path: 'support',
        element: <Allowed roles={SUPPORT} />,
        children: [
          { path: 'bookings', element: <SupportPage /> },
          { path: 'suspended', element: <SuspendedDatesPage /> },
        ],
      },
      {
        path: 'admin',
        element: <Allowed roles={ADMIN} />,
        children: [
          { path: 'users', element: <UsersPage /> },
          { path: 'categories', element: <CategoriesPage /> },
          { path: 'regions', element: <RegionsPage /> },
          { path: 'destinations', element: <DestinationsPage /> },
          { path: 'destinations/:id/photos', element: <DestinationPhotosPage /> },
          { path: 'failures', element: <FailuresPage /> },
          { path: 'audit', element: <AuditPage /> },
        ],
      },
      {
        path: 'super',
        element: <Allowed roles={SUPER_ADMIN} />,
        children: [
          { path: 'archive', element: <ArchivePage /> },
          { path: 'history', element: <HistoryPage /> },
        ],
      },
      { path: '*', element: <Navigate to=".." relative="path" replace /> },
    ],
  },
  { path: '*', element: <Navigate to={`/${preferredLanguage(navigator.languages.join(','))}`} replace /> },
];
