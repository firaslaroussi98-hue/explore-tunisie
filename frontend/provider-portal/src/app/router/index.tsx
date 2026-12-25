import { createBrowserRouter, Navigate } from 'react-router';
import { MainLayout } from '@/app/layouts/MainLayout';
import { DashboardPage } from '@/features/dashboard/DashboardPage';
import { ProfilePage } from '@/features/profile/ProfilePage';
import { ActivitiesListPage } from '@/features/activities/ActivitiesListPage';
import { CreateActivityPage } from '@/features/activities/CreateActivityPage';
import { BookingsPage } from '@/features/bookings/BookingsPage';
import { ReviewsPage } from '@/features/reviews/ReviewsPage';
import { NotBuilt } from '@/components/ui/NotBuilt';
import { AnalyticsPage } from '@/features/analytics/AnalyticsPage';

export const router = createBrowserRouter([
  {
    path: '/',
    element: <MainLayout />,
    children: [
      {
        index: true,
        element: <Navigate to="/activities" replace />,
      },
      {
        path: 'dashboard',
        element: <DashboardPage />,
      },
      {
        path: 'profile',
        element: <ProfilePage />,
      },
      {
        path: 'activities',
        element: <ActivitiesListPage />,
      },
      {
        path: 'activities/new',
        element: <NotBuilt><CreateActivityPage /></NotBuilt>,
      },
      {
        path: 'bookings',
        element: <BookingsPage />,
      },
      {
        path: 'reviews',
        element: <ReviewsPage />,
      },
      {
        path: 'analytics',
        element: <AnalyticsPage />,
      },
      {
        path: 'schedules',
        element: <NotBuilt />,
      },
    ],
  },
  {
    path: '*',
    element: <Navigate to="/" replace />,
  },
], { basename: '/provider' });
