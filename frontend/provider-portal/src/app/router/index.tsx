import React from 'react';
import { createBrowserRouter, Navigate } from 'react-router-dom';
import { MainLayout } from '@/app/layouts/MainLayout';
import { DashboardPage } from '@/features/dashboard/DashboardPage';
import { ProfilePage } from '@/features/profile/ProfilePage';
import { ActivitiesListPage } from '@/features/activities/ActivitiesListPage';
import { CreateActivityPage } from '@/features/activities/CreateActivityPage';
import { BookingsPage } from '@/features/bookings/BookingsPage';
import { ReviewsPage } from '@/features/reviews/ReviewsPage';
import { AnalyticsPage } from '@/features/analytics/AnalyticsPage';

export const router = createBrowserRouter([
  {
    path: '/',
    element: <MainLayout />,
    children: [
      {
        index: true,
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
        element: <CreateActivityPage />,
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
        element: <div>Schedules Page - Coming Soon</div>,
      },
    ],
  },
  {
    path: '*',
    element: <Navigate to="/" replace />,
  },
]);
