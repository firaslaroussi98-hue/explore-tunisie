import { useTranslation } from 'react-i18next';
import { useSearchParams, Link } from 'react-router-dom';
import { Button } from '@/components/ui/Button';
import { Card } from '@/components/ui/Card';

export function PaymentSuccessPage() {
  const { t } = useTranslation();
  const [searchParams] = useSearchParams();
  const bookingId = searchParams.get('bookingId');

  return (
    <div className="min-h-screen bg-slate-50 flex items-center justify-center py-12 px-4">
      <Card className="max-w-md w-full text-center p-8">
        <div className="w-16 h-16 bg-emerald-100 rounded-full flex items-center justify-center mx-auto mb-4">
          <svg
            className="w-8 h-8 text-emerald-600"
            fill="none"
            viewBox="0 0 24 24"
            stroke="currentColor"
          >
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth={2}
              d="M5 13l4 4L19 7"
            />
          </svg>
        </div>

        <h1 className="text-2xl font-bold text-slate-900 mb-2">
          {t('payment.success.title', 'Payment Successful!')}
        </h1>
        <p className="text-slate-600 mb-6">
          {t(
            'payment.success.message',
            'Your booking has been confirmed. We have sent the confirmation details to your email.'
          )}
        </p>

        <div className="space-y-3">
          {bookingId && (
            <Link to={`/bookings/${bookingId}`}>
              <Button className="w-full">
                {t('payment.success.viewBooking', 'View Booking Details')}
              </Button>
            </Link>
          )}
          <Link to="/activities">
            <Button variant="outline" className="w-full">
              {t('payment.success.exploreMore', 'Explore More Activities')}
            </Button>
          </Link>
        </div>
      </Card>
    </div>
  );
}

export function PaymentFailurePage() {
  const { t } = useTranslation();
  const [searchParams] = useSearchParams();
  const bookingId = searchParams.get('bookingId');
  const error = searchParams.get('error');

  return (
    <div className="min-h-screen bg-slate-50 flex items-center justify-center py-12 px-4">
      <Card className="max-w-md w-full text-center p-8">
        <div className="w-16 h-16 bg-red-100 rounded-full flex items-center justify-center mx-auto mb-4">
          <svg
            className="w-8 h-8 text-red-600"
            fill="none"
            viewBox="0 0 24 24"
            stroke="currentColor"
          >
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth={2}
              d="M6 18L18 6M6 6l12 12"
            />
          </svg>
        </div>

        <h1 className="text-2xl font-bold text-slate-900 mb-2">
          {t('payment.failure.title', 'Payment Failed')}
        </h1>
        <p className="text-slate-600 mb-6">
          {error ||
            t(
              'payment.failure.message',
              'We were unable to process your payment. Please try again or use a different payment method.'
            )}
        </p>

        <div className="space-y-3">
          {bookingId && (
            <Link to={`/bookings/${bookingId}/payment`}>
              <Button className="w-full">
                {t('payment.failure.tryAgain', 'Try Again')}
              </Button>
            </Link>
          )}
          <Link to="/activities">
            <Button variant="outline" className="w-full">
              {t('payment.failure.backToActivities', 'Back to Activities')}
            </Button>
          </Link>
        </div>
      </Card>
    </div>
  );
}
