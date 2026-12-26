import { index, route, type RouteConfig } from '@react-router/dev/routes';

export default [
  index('routes/choose-language.ts'),
  route(':lang', 'routes/language-layout.tsx', [
    index('routes/home.tsx'),
    route('destinations/:slug', 'routes/destination.tsx'),
    route('activities', 'routes/activities.tsx'),
    route('activities/:id', 'routes/activity.tsx'),
    route('providers/:id', 'routes/provider.tsx'),
    route('bookings', 'routes/bookings.tsx'),
    route('notifications', 'routes/notifications.tsx'),
    route('*', 'routes/not-found.tsx'),
  ]),
] satisfies RouteConfig;
