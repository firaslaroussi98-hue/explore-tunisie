import { useTranslation } from 'react-i18next';
import { Link } from 'react-router-dom';
import { formatMoney } from '@/lib/format';
import type { ActivitySummary } from '../types';

interface ActivityCardProps {
  activity: ActivitySummary;
}

export function ActivityCard({ activity }: ActivityCardProps) {
  const { t, i18n } = useTranslation();

  return (
    <article
      className="group bg-white rounded-2xl border border-slate-200 overflow-hidden shadow-soft transition-all duration-300 hover:shadow-card-hover hover:-translate-y-1"
      data-testid="activity-card"
    >
      {/* Image placeholder with gradient */}
      <div className="relative h-48 bg-gradient-to-br from-primary-600 to-teal-500">
        {/* Category badge */}
        <span className="absolute top-3 left-3 px-2.5 py-1 text-xs font-medium rounded-full bg-white/90 backdrop-blur-sm text-slate-700">
          {activity.categoryId}
        </span>
      </div>

      <div className="p-5 flex flex-col gap-3">
        <h3 className="text-lg font-semibold text-slate-900 line-clamp-2 group-hover:text-primary-600 transition-colors">
          {activity.title}
        </h3>

        {activity.summary && (
          <p className="text-sm text-slate-500 line-clamp-2 flex-1">
            {activity.summary}
          </p>
        )}

        {/* Meta info */}
        <div className="flex flex-wrap items-center gap-4 text-sm text-slate-500 border-t border-slate-100 pt-3">
          <div className="flex items-center gap-1.5">
            <svg className="w-4 h-4 text-slate-400" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" />
            </svg>
            <span>{t('activity.minutes', { count: activity.durationMinutes })}</span>
          </div>
          <div className="flex items-center gap-1.5">
            <svg className="w-4 h-4 text-slate-400" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M17 20h5v-2a3 3 0 00-5.356-1.857M17 20H7m10 0v-2c0-.656-.126-1.283-.356-1.857M7 20H2v-2a3 3 0 015.356-1.857M7 20v-2c0-.656.126-1.283.356-1.857m0 0a5.002 5.002 0 019.288 0M15 7a3 3 0 11-6 0 3 3 0 016 0zm6 3a2 2 0 11-4 0 2 2 0 014 0zM7 10a2 2 0 11-4 0 2 2 0 014 0z" />
            </svg>
            <span>{activity.maxParticipants} {t('activity.maxParticipants')}</span>
          </div>
          <div className="flex items-center gap-1.5">
            <svg className="w-4 h-4 text-slate-400" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M8 12h.01M12 12h.01M16 12h.01M21 12c0 4.418-4.03 8-9 8a9.863 9.863 0 01-4.255-.949L3 20l1.395-3.72C3.512 15.042 3 13.574 3 12c0-4.418 4.03-8 9-8s9 3.582 9 8z" />
            </svg>
            <span>{activity.languages.join(', ')}</span>
          </div>
        </div>

        {/* Footer with price and CTA */}
        <div className="flex items-center justify-between gap-3 border-t border-slate-100 pt-3">
          <div>
            <span className="text-sm text-slate-500">{t('activity.from')}</span>
            <span className="text-2xl font-bold text-slate-900">
              {formatMoney(activity.priceAmount, activity.priceCurrency, i18n.language)}
            </span>
          </div>
          <Link
            to={`/activities/${activity.id}`}
            className="inline-flex items-center justify-center px-5 py-2.5 text-sm font-medium text-white bg-primary-600 rounded-xl hover:bg-primary-700 transition-all duration-200 focus:outline-none focus:ring-2 focus:ring-primary-500 focus:ring-offset-2 group"
          >
            {t('activity.viewDetails')}
            <svg className="ml-2 w-4 h-4 transition-transform group-hover:translate-x-1" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M17 8l4 4m0 0l-4 4m4-4H3" />
            </svg>
          </Link>
        </div>
      </div>
    </article>
  );
}