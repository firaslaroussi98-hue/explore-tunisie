import { Navigate, type RouteObject } from 'react-router';
import { preferredLanguage } from '@shared/languages';
import { Shell } from './Shell';
import { Start } from './pages/Start';
import { ActivitiesPage } from './pages/ActivitiesPage';
import { ApplicationPage } from './pages/ApplicationPage';
import { BookingsPage } from './pages/BookingsPage';
import { ProfilePage } from './pages/ProfilePage';
import { ReviewApplicationPage } from './pages/ReviewApplicationPage';
import { ReviewsPage } from './pages/ReviewsPage';
import { StaffApplicationsPage } from './pages/StaffApplicationsPage';
import { Allowed } from './components/Allowed';

const PROVIDER = ['PROVIDER'];
const MODERATION = ['MODERATOR', 'ADMIN'];

/** The roles only decide what is shown. The services check every call again. */
export const routes: RouteObject[] = [
  {
    path: '/:lang',
    element: <Shell />,
    children: [
      { index: true, element: <Start /> },
      { path: 'application', element: <ApplicationPage /> },
      {
        element: <Allowed roles={PROVIDER} />,
        children: [
          { path: 'activities', element: <ActivitiesPage /> },
          { path: 'bookings', element: <BookingsPage /> },
          { path: 'profile', element: <ProfilePage /> },
        ],
      },
      {
        path: 'staff',
        element: <Allowed roles={MODERATION} />,
        children: [
          { path: 'applications', element: <StaffApplicationsPage /> },
          { path: 'applications/:id', element: <ReviewApplicationPage /> },
          { path: 'reviews', element: <ReviewsPage /> },
        ],
      },
      { path: '*', element: <Navigate to=".." relative="path" replace /> },
    ],
  },
  { path: '*', element: <Navigate to={`/${preferredLanguage(navigator.languages.join(','))}`} replace /> },
];
