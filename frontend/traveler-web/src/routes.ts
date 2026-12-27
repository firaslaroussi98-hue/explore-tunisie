import { index, route, type RouteConfig } from '@react-router/dev/routes';

export default [
  index('routes/choose-language.ts'),
  route('sitemap.xml', 'routes/sitemap.ts'),
  route('robots.txt', 'routes/robots.ts'),
  route('assets/*', 'routes/missing-file.ts'),
  route(':lang', 'routes/language-layout.tsx', [
    index('routes/home.tsx'),
    route('destinations/:slug', 'routes/destination.tsx'),
    route('categories/:code', 'routes/category.tsx'),
    route('activities', 'routes/activities.tsx'),
    route('activities/:id', 'routes/activity.tsx'),
    route('activities/:id/reviews', 'routes/reviews.tsx', { id: 'activity-reviews' }),
    route('activities/:id/book/:session', 'routes/book.tsx'),
    route('providers/:id', 'routes/provider.tsx'),
    route('providers/:id/reviews', 'routes/reviews.tsx', { id: 'provider-reviews' }),
    route('credits', 'routes/credits.tsx'),
    route('bookings', 'routes/bookings.tsx'),
    route('bookings/:id', 'routes/booking.tsx'),
    route('bookings/:id/review', 'routes/review.tsx'),
    route('account', 'routes/account.tsx'),
    route('account/close', 'routes/close-account.tsx'),
    route('notifications', 'routes/notifications.tsx'),
    route('*', 'routes/not-found.tsx'),
  ]),
] satisfies RouteConfig;
