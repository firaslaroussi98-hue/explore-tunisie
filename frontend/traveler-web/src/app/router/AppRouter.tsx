import { Route, Routes } from 'react-router-dom';
import { RootLayout } from '../layouts/RootLayout';
import { NotFoundPage } from '../pages/NotFoundPage';
import { HomePage } from '@/features/home/pages/HomePage';
import { ActivitySearchPage } from '@/features/activities/pages/ActivitySearchPage';
import { ActivityDetailPage } from '@/features/activities/pages/ActivityDetailPage';
import { BookingCheckoutPage } from '@/features/bookings/pages/BookingCheckoutPage';
import { MyBookingsPage } from '@/features/bookings/pages/MyBookingsPage';
import {
  PaymentSuccessPage,
  PaymentFailurePage,
} from '@/features/payments/pages/PaymentResultPages';
import { ProfilePage } from '@/features/profile/pages/ProfilePage';
import { NotificationsPage } from '@/features/notifications/pages/NotificationsPage';

export function AppRouter() {
  return (
    <Routes>
      <Route element={<RootLayout />}>
        <Route index element={<HomePage />} />
        <Route path="activities" element={<ActivitySearchPage />} />
        <Route path="activities/:id" element={<ActivityDetailPage />} />
        <Route path="booking/checkout" element={<BookingCheckoutPage />} />
        <Route path="bookings" element={<MyBookingsPage />} />
        <Route path="payment/success" element={<PaymentSuccessPage />} />
        <Route path="payment/failure" element={<PaymentFailurePage />} />
        <Route path="profile" element={<ProfilePage />} />
        <Route path="notifications" element={<NotificationsPage />} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
