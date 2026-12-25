import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Link, useParams, useNavigate } from 'react-router-dom';
import { useActivity } from '../hooks/useActivities';
import { useSchedules } from '@/features/bookings/hooks/useSchedules';
import { useReviews } from '@/features/reviews/hooks/useReviews';
import { Button } from '@/components/ui/Button';
import { Modal } from '@/components/ui/Modal';
import { Card } from '@/components/ui/Card';
import { Badge } from '@/components/ui/Badge';
import { Rating } from '@/components/ui/Rating';
import { PriceDisplay } from '@/components/ui/PriceDisplay';
import { Pagination } from '@/components/ui/Pagination';
import { Skeleton } from '@/components/ui/LoadingSkeleton';
import type { Review } from '@/features/reviews/types';
import type { Schedule } from '@/features/bookings/types';

export function ActivityDetailPage() {
  const { t } = useTranslation();
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [selectedImageIndex, setSelectedImageIndex] = useState(0);
  const [showGallery, setShowGallery] = useState(false);
  const [selectedScheduleId, setSelectedScheduleId] = useState<string>('');
  const [participantsCount, setParticipantsCount] = useState(1);
  const [reviewPage, setReviewPage] = useState(0);

  const { data: activity, isPending, isError } = useActivity(id);
  const { data: schedules, isLoading: schedulesLoading } = useSchedules(id);
  const { data: reviews } = useReviews({ activityId: id, page: reviewPage, size: 5 });

  if (isPending) {
    return (
      <div className="container mx-auto max-w-6xl px-4 py-8">
        <Skeleton className="w-full h-96 mb-6" />
        <Skeleton variant="text" className="w-3/4 h-8 mb-4" />
        <Skeleton variant="text" className="w-1/2 h-6" />
      </div>
    );
  }

  if (isError || !activity) {
    return (
      <div className="container mx-auto max-w-4xl px-4 py-16 text-center">
        <div className="bg-white rounded-xl shadow-sm p-12">
          <div className="w-16 h-16 bg-red-100 rounded-full flex items-center justify-center mx-auto mb-4">
            <svg className="w-8 h-8 text-red-600" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
            </svg>
          </div>
          <h1 className="text-2xl font-bold text-slate-900 mb-2">{t('activity.notFound')}</h1>
          <p className="text-slate-600 mb-6">{t('activity.notFoundDescription')}</p>
          <Link to="/activities">
            <Button>{t('activity.back')}</Button>
          </Link>
        </div>
      </div>
    );
  }

  const handleBookNow = () => {
    if (!selectedScheduleId) {
      alert(t('booking.selectSchedule', 'Please select a date first'));
      return;
    }
    navigate('/booking/checkout', {
      state: {
        scheduleId: selectedScheduleId,
        activityId: id,
        participantsCount,
      },
    });
  };

  const totalPrice = activity.priceAmount * participantsCount;
  const images = activity.media?.filter((m) => m.mediaType === 'IMAGE') || [];

  return (
    <div className="min-h-screen bg-slate-50">
      {/* Back Navigation */}
      <div className="bg-white border-b border-slate-200">
        <div className="container mx-auto max-w-6xl px-4 py-4">
          <Link
            to="/activities"
            className="inline-flex items-center text-slate-600 hover:text-slate-900"
          >
            <svg className="w-5 h-5 mr-2" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M15 19l-7-7 7-7" />
            </svg>
            {t('activity.back', 'Back to Activities')}
          </Link>
        </div>
      </div>

      <div className="container mx-auto max-w-6xl px-4 py-8">
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
          {/* Main Content */}
          <div className="lg:col-span-2 space-y-6">
            {/* Photo Gallery */}
            <Card padding="none">
              {images.length > 0 ? (
                <div>
                  <div
                    className="relative h-96 cursor-pointer"
                    onClick={() => setShowGallery(true)}
                  >
                    <img
                      src={`https://via.placeholder.com/800x600?text=${encodeURIComponent(activity.title)}`}
                      alt={activity.title}
                      className="w-full h-full object-cover rounded-t-xl"
                    />
                    <div className="absolute bottom-4 right-4 bg-black/70 text-white px-3 py-1.5 rounded-lg text-sm">
                      {images.length} photos
                    </div>
                  </div>
                  {images.length > 1 && (
                    <div className="grid grid-cols-4 gap-2 p-4">
                      {images.slice(0, 4).map((img, idx) => (
                        <div
                          key={img.id}
                          className="h-20 cursor-pointer rounded-lg overflow-hidden hover:opacity-75"
                          onClick={() => {
                            setSelectedImageIndex(idx);
                            setShowGallery(true);
                          }}
                        >
                          <img
                            src={`https://via.placeholder.com/200x150?text=${idx + 1}`}
                            alt={`${activity.title} ${idx + 1}`}
                            className="w-full h-full object-cover"
                          />
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              ) : (
                <div className="h-96 bg-slate-100 flex items-center justify-center rounded-xl">
                  <span className="text-slate-400">No images available</span>
                </div>
              )}
            </Card>

            {/* Activity Details */}
            <Card>
              <h1 className="text-3xl font-bold text-slate-900 mb-4">{activity.title}</h1>

              {/* Tags */}
              <div className="flex flex-wrap gap-2 mb-6">
                {activity.tags?.map((tag) => (
                  <Badge key={tag} variant="default">
                    {tag}
                  </Badge>
                ))}
              </div>

              {/* Key Info */}
              <div className="grid grid-cols-2 md:grid-cols-4 gap-4 py-6 border-y border-slate-200">
                <div>
                  <div className="text-slate-500 text-sm mb-1">{t('activity.duration')}</div>
                  <div className="font-semibold text-slate-900">
                    {Math.floor(activity.durationMinutes / 60)}h{' '}
                    {activity.durationMinutes % 60 > 0 && `${activity.durationMinutes % 60}m`}
                  </div>
                </div>
                <div>
                  <div className="text-slate-500 text-sm mb-1">{t('activity.groupSize')}</div>
                  <div className="font-semibold text-slate-900">
                    {activity.minParticipants}-{activity.maxParticipants}
                  </div>
                </div>
                <div>
                  <div className="text-slate-500 text-sm mb-1">{t('activity.languages')}</div>
                  <div className="font-semibold text-slate-900">
                    {activity.languages.join(', ')}
                  </div>
                </div>
                <div>
                  <div className="text-slate-500 text-sm mb-1">{t('activity.cancellation')}</div>
                  <div className="font-semibold text-emerald-600 text-sm">
                    {t('activity.freeCancellation')}
                  </div>
                </div>
              </div>

              {/* Description */}
              {activity.description && (
                <div className="py-6">
                  <h2 className="text-xl font-semibold text-slate-900 mb-3">
                    {t('activity.description')}
                  </h2>
                  <p className="text-slate-700 leading-relaxed whitespace-pre-line">
                    {activity.description}
                  </p>
                </div>
              )}

              {/* Included/Excluded */}
              <div className="grid md:grid-cols-2 gap-6 py-6 border-t border-slate-200">
                {activity.includedItems && (
                  <div>
                    <h3 className="font-semibold text-slate-900 mb-3 flex items-center">
                      <svg className="w-5 h-5 text-emerald-600 mr-2" fill="currentColor" viewBox="0 0 20 20">
                        <path fillRule="evenodd" d="M10 18a8 8 0 100-16 8 8 0 000 16zm3.707-9.293a1 1 0 00-1.414-1.414L9 10.586 7.707 9.293a1 1 0 00-1.414 1.414l2 2a1 1 0 001.414 0l4-4z" clipRule="evenodd" />
                      </svg>
                      {t('activity.included')}
                    </h3>
                    <ul className="space-y-2 text-slate-600">
                      {activity.includedItems.split('\n').map((item, i) => (
                        <li key={i} className="flex items-start">
                          <span className="text-emerald-600 mr-2">✓</span>
                          {item}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
                {activity.excludedItems && (
                  <div>
                    <h3 className="font-semibold text-slate-900 mb-3 flex items-center">
                      <svg className="w-5 h-5 text-slate-400 mr-2" fill="currentColor" viewBox="0 0 20 20">
                        <path fillRule="evenodd" d="M10 18a8 8 0 100-16 8 8 0 000 16zM8.707 7.293a1 1 0 00-1.414 1.414L8.586 10l-1.293 1.293a1 1 0 101.414 1.414L10 11.414l1.293 1.293a1 1 0 001.414-1.414L11.414 10l1.293-1.293a1 1 0 00-1.414-1.414L10 8.586 8.707 7.293z" clipRule="evenodd" />
                      </svg>
                      {t('activity.notIncluded')}
                    </h3>
                    <ul className="space-y-2 text-slate-600">
                      {activity.excludedItems.split('\n').map((item, i) => (
                        <li key={i} className="flex items-start">
                          <span className="text-slate-400 mr-2">✗</span>
                          {item}
                        </li>
                      ))}
                    </ul>
                  </div>
                )}
              </div>

              {/* Meeting Point */}
              {activity.meetingPoint && (
                <div className="py-6 border-t border-slate-200">
                  <h3 className="font-semibold text-slate-900 mb-3">
                    {t('activity.meetingPoint')}
                  </h3>
                  <p className="text-slate-700">{activity.meetingPoint}</p>
                </div>
              )}
            </Card>

            {/* Reviews Section */}
            <Card>
              <h2 className="text-2xl font-bold text-slate-900 mb-6">
                {t('reviews.title', 'Reviews')}
              </h2>
              {reviews && reviews.totalElements > 0 ? (
                <>
                  <div className="space-y-6">
                    {reviews.items.map((review: Review) => (
                      <div key={review.id} className="border-b border-slate-100 last:border-0 pb-6 last:pb-0">
                        <div className="flex items-start gap-4">
                          <div className="w-10 h-10 bg-emerald-100 rounded-full flex items-center justify-center text-emerald-600 font-semibold flex-shrink-0">
                            {review.userName[0]}
                          </div>
                          <div className="flex-1">
                            <div className="flex items-center justify-between mb-2">
                              <div>
                                <h4 className="font-medium text-slate-900">{review.userName}</h4>
                                <div className="flex items-center gap-2 mt-1">
                                  <Rating rating={review.rating} size="sm" />
                                  {review.verifiedBooking && (
                                    <Badge variant="success" size="sm">
                                      {t('reviews.verified')}
                                    </Badge>
                                  )}
                                </div>
                              </div>
                              <span className="text-sm text-slate-500">
                                {new Date(review.createdAt).toLocaleDateString()}
                              </span>
                            </div>
                            <p className="text-slate-700">{review.comment}</p>
                          </div>
                        </div>
                      </div>
                    ))}
                  </div>
                  <Pagination
                    currentPage={reviewPage}
                    totalPages={reviews.totalPages}
                    onPageChange={setReviewPage}
                  />
                </>
              ) : (
                <p className="text-slate-500 text-center py-8">
                  {t('reviews.noReviews', 'No reviews yet')}
                </p>
              )}
            </Card>
          </div>

          {/* Booking Sidebar */}
          <div className="lg:col-span-1">
            <div className="sticky top-4">
              <Card>
                <div className="mb-6">
                  <div className="text-sm text-slate-600 mb-1">{t('booking.priceFrom')}</div>
                  <PriceDisplay amount={activity.priceAmount} currency={activity.priceCurrency} size="lg" />
                  <div className="text-sm text-slate-500">{t('booking.perPerson')}</div>
                </div>

                {/* Schedule Selector */}
                <div className="mb-6">
                  <label className="block text-sm font-medium text-slate-700 mb-2">
                    {t('booking.selectDate')}
                  </label>
                  {schedulesLoading ? (
                    <Skeleton className="w-full h-10" />
                  ) : schedules && schedules.length > 0 ? (
                    <select
                      value={selectedScheduleId}
                      onChange={(e) => setSelectedScheduleId(e.target.value)}
                      className="w-full px-3 py-2 border border-slate-300 rounded-lg"
                    >
                      <option value="">{t('booking.chooseDate')}</option>
                      {schedules.map((schedule: Schedule) => (
                        <option key={schedule.id} value={schedule.id}>
                          {new Date(schedule.startTime).toLocaleDateString()} -{' '}
                          {schedule.remainingCapacity} {t('booking.spotsLeft')}
                        </option>
                      ))}
                    </select>
                  ) : (
                    <p className="text-sm text-slate-500">{t('booking.noSchedules')}</p>
                  )}
                </div>

                {/* Participants Selector */}
                <div className="mb-6">
                  <label className="block text-sm font-medium text-slate-700 mb-2">
                    {t('booking.participants')}
                  </label>
                  <div className="flex items-center justify-between border border-slate-300 rounded-lg p-3">
                    <button
                      onClick={() => setParticipantsCount(Math.max(1, participantsCount - 1))}
                      disabled={participantsCount <= 1}
                      className="w-8 h-8 rounded-full bg-slate-100 hover:bg-slate-200 disabled:opacity-50"
                    >
                      -
                    </button>
                    <span className="font-semibold text-slate-900">{participantsCount}</span>
                    <button
                      onClick={() =>
                        setParticipantsCount(Math.min(activity.maxParticipants, participantsCount + 1))
                      }
                      disabled={participantsCount >= activity.maxParticipants}
                      className="w-8 h-8 rounded-full bg-slate-100 hover:bg-slate-200 disabled:opacity-50"
                    >
                      +
                    </button>
                  </div>
                </div>

                {/* Total Price */}
                <div className="border-t border-slate-200 pt-4 mb-6">
                  <div className="flex justify-between items-center">
                    <span className="text-slate-700">{t('booking.total')}</span>
                    <PriceDisplay amount={totalPrice} currency={activity.priceCurrency} size="md" />
                  </div>
                </div>

                <Button
                  className="w-full"
                  size="lg"
                  onClick={handleBookNow}
                  disabled={!selectedScheduleId}
                >
                  {t('booking.bookNow')}
                </Button>

                <p className="text-xs text-slate-500 text-center mt-4">
                  {t('booking.noChargeYet')}
                </p>
              </Card>
            </div>
          </div>
        </div>
      </div>

      {/* Gallery Modal */}
      <Modal
        isOpen={showGallery}
        onClose={() => setShowGallery(false)}
        size="xl"
        title={activity.title}
      >
        <div className="space-y-4">
          <img
            src={`https://via.placeholder.com/800x600?text=${selectedImageIndex + 1}`}
            alt={`${activity.title} ${selectedImageIndex + 1}`}
            className="w-full h-96 object-cover rounded-lg"
          />
          {images.length > 1 && (
            <div className="flex justify-center gap-2">
              {images.map((_, idx) => (
                <button
                  key={idx}
                  onClick={() => setSelectedImageIndex(idx)}
                  className={`w-3 h-3 rounded-full ${
                    idx === selectedImageIndex ? 'bg-emerald-600' : 'bg-slate-300'
                  }`}
                />
              ))}
            </div>
          )}
        </div>
      </Modal>
    </div>
  );
}
