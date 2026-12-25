import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { useLocation, useNavigate } from 'react-router-dom';
import { useCreateBooking } from '../hooks/useBookings';
import { useActivity } from '@/features/activities/hooks/useActivities';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { Select } from '@/components/ui/Select';
import { Card } from '@/components/ui/Card';
import { PriceDisplay } from '@/components/ui/PriceDisplay';
import { useToast } from '@/components/ui/Toast';
import type { Participant, AgeGroup } from '../types';

interface LocationState {
  scheduleId: string;
  activityId: string;
  participantsCount: number;
}

interface ParticipantForm {
  fullName: string;
  ageGroup: AgeGroup;
}

export function BookingCheckoutPage() {
  const { t } = useTranslation();
  const location = useLocation();
  const navigate = useNavigate();
  const { showToast } = useToast();
  const state = location.state as LocationState;

  const [participants, setParticipants] = useState<ParticipantForm[]>(
    Array.from({ length: state?.participantsCount || 1 }, () => ({
      fullName: '',
      ageGroup: 'ADULT' as AgeGroup,
    }))
  );

  const { data: activity } = useActivity(state?.activityId);
  const createBooking = useCreateBooking();

  if (!state?.scheduleId || !state?.activityId) {
    navigate('/activities');
    return null;
  }

  const handleParticipantChange = (
    index: number,
    field: keyof ParticipantForm,
    value: string
  ) => {
    const updated = [...participants];
    updated[index] = { ...updated[index], [field]: value };
    setParticipants(updated);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();

    // Validate all participants have names
    if (participants.some((p) => !p.fullName.trim())) {
      showToast(t('booking.fillAllParticipants', 'Please fill all participant names'), 'error');
      return;
    }

    try {
      const booking = await createBooking.mutateAsync({
        scheduleId: state.scheduleId,
        participantsCount: state.participantsCount,
        participants: participants as Participant[],
      });

      showToast(t('booking.created', 'Booking created successfully'), 'success');
      navigate(`/bookings/${booking.id}/payment`);
    } catch (error: any) {
      showToast(
        error.response?.data?.message || t('booking.error', 'Failed to create booking'),
        'error'
      );
    }
  };

  const totalAmount = activity ? activity.priceAmount * state.participantsCount : 0;

  return (
    <div className="min-h-screen bg-slate-50 py-8">
      <div className="container mx-auto max-w-4xl px-4">
        <div className="mb-6">
          <h1 className="text-3xl font-bold text-slate-900 mb-2">
            {t('booking.checkout', 'Complete Your Booking')}
          </h1>
          <p className="text-slate-600">
            {t('booking.checkoutSubtitle', 'Please provide participant details')}
          </p>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Participant Details Form */}
          <div className="lg:col-span-2">
            <Card>
              <h2 className="text-xl font-semibold text-slate-900 mb-6">
                {t('booking.participantDetails', 'Participant Details')}
              </h2>
              <form onSubmit={handleSubmit} className="space-y-6">
                {participants.map((participant, index) => (
                  <div
                    key={index}
                    className="p-4 bg-slate-50 rounded-lg border border-slate-200 space-y-4"
                  >
                    <h3 className="font-medium text-slate-900">
                      {t('booking.participant', 'Participant')} {index + 1}
                    </h3>
                    <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                      <Input
                        label={t('booking.fullName', 'Full Name')}
                        value={participant.fullName}
                        onChange={(e) =>
                          handleParticipantChange(index, 'fullName', e.target.value)
                        }
                        required
                        placeholder={t('booking.enterName', 'Enter full name')}
                      />
                      <Select
                        label={t('booking.ageGroup', 'Age Group')}
                        options={[
                          { value: 'ADULT', label: t('ageGroup.adult', 'Adult (18+)') },
                          { value: 'CHILD', label: t('ageGroup.child', 'Child (3-17)') },
                          { value: 'INFANT', label: t('ageGroup.infant', 'Infant (0-2)') },
                        ]}
                        value={participant.ageGroup}
                        onChange={(e) =>
                          handleParticipantChange(index, 'ageGroup', e.target.value)
                        }
                      />
                    </div>
                  </div>
                ))}

                <div className="flex gap-4 pt-4">
                  <Button
                    type="button"
                    variant="outline"
                    onClick={() => navigate(-1)}
                    className="flex-1"
                  >
                    {t('common.back', 'Back')}
                  </Button>
                  <Button
                    type="submit"
                    isLoading={createBooking.isPending}
                    disabled={createBooking.isPending}
                    className="flex-1"
                  >
                    {t('booking.continue', 'Continue to Payment')}
                  </Button>
                </div>
              </form>
            </Card>
          </div>

          {/* Booking Summary */}
          <div className="lg:col-span-1">
            <div className="sticky top-4">
              <Card>
                <h2 className="text-lg font-semibold text-slate-900 mb-4">
                  {t('booking.summary', 'Booking Summary')}
                </h2>

                {activity && (
                  <div className="space-y-4">
                    <div>
                      <h3 className="font-medium text-slate-900 mb-1">{activity.title}</h3>
                      <p className="text-sm text-slate-600">
                        {Math.floor(activity.durationMinutes / 60)}h{' '}
                        {activity.durationMinutes % 60 > 0 && `${activity.durationMinutes % 60}m`}
                      </p>
                    </div>

                    <div className="py-4 border-t border-slate-200 space-y-2">
                      <div className="flex justify-between text-sm">
                        <span className="text-slate-600">
                          {t('booking.pricePerPerson', 'Price per person')}
                        </span>
                        <PriceDisplay
                          amount={activity.priceAmount}
                          currency={activity.priceCurrency}
                          size="sm"
                        />
                      </div>
                      <div className="flex justify-between text-sm">
                        <span className="text-slate-600">
                          {t('booking.participants', 'Participants')}
                        </span>
                        <span className="font-medium text-slate-900">
                          {state.participantsCount}
                        </span>
                      </div>
                    </div>

                    <div className="pt-4 border-t border-slate-200">
                      <div className="flex justify-between items-center">
                        <span className="font-semibold text-slate-900">
                          {t('booking.total', 'Total')}
                        </span>
                        <PriceDisplay
                          amount={totalAmount}
                          currency={activity.priceCurrency}
                          size="md"
                        />
                      </div>
                    </div>

                    <div className="pt-4 border-t border-slate-200">
                      <div className="flex items-start gap-2 text-sm text-slate-600">
                        <svg
                          className="w-5 h-5 text-emerald-600 flex-shrink-0 mt-0.5"
                          fill="currentColor"
                          viewBox="0 0 20 20"
                        >
                          <path
                            fillRule="evenodd"
                            d="M10 18a8 8 0 100-16 8 8 0 000 16zm3.707-9.293a1 1 0 00-1.414-1.414L9 10.586 7.707 9.293a1 1 0 00-1.414 1.414l2 2a1 1 0 001.414 0l4-4z"
                            clipRule="evenodd"
                          />
                        </svg>
                        <span>{t('booking.freeCancellation', 'Free cancellation up to 24 hours before')}</span>
                      </div>
                    </div>
                  </div>
                )}
              </Card>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
