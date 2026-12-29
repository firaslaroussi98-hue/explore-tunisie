import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import type { EarningsLine, PartnerLine } from '@shared/api/types';
import { formatDateTime, formatMoney, formatMonth } from '@shared/format';
import { useLanguage } from '@shared/useLanguage';
import { useList } from '../lib/useList';
import { List } from './List';

/** Of a provider, or of a hotel: its shares have the month of the outing and never the date. */
type Line = Omit<EarningsLine, 'type' | 'occurredAt'> & Omit<PartnerLine, 'type'> & { type: EarningsLine['type'] | PartnerLine['type'] };

/** How the amount came about, the newest first. Nothing here is ever changed: a mistake gets a line of its own. */
export function EarningsLines({ path, action }: { path: string; action?: (line: Line) => ReactNode }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const query = useList<Line>(path);
  return (
    <section className="mt-12">
      <h2 className="mb-4 text-2xl">{t('earnings.lines')}</h2>
      <List query={query} empty={t('earnings.empty')}>
        {(line) => (
          <div className="space-y-1">
            <p className="flex flex-wrap justify-between gap-x-6 text-lg">
              <span>{t(`earnings.type.${line.type}`, { percent: line.percent })}</span>
              <span className="font-medium tabular-nums">{formatMoney(line.amount, line.currency, language)}</span>
            </p>
            {line.activityAt && <p>{t('earnings.outing', { date: formatDateTime(line.activityAt, language) })}</p>}
            {line.month && <p><bdi>{line.activityTitle}</bdi> · {formatMonth(line.month, language)}</p>}
            {line.bookingId && <p className="text-sm text-muted">{t('finance.booking')} <span dir="ltr" className="break-all">{line.bookingId}</span></p>}
            {line.accountDigits && <p>{t('earnings.sentTo')} <span dir="ltr">•••• {line.accountDigits}</span></p>}
            {line.note && <p><bdi>{line.note}</bdi></p>}
            {line.occurredAt && <p className="text-sm text-muted">{formatDateTime(line.occurredAt, language)}</p>}
            {action?.(line)}
          </div>
        )}
      </List>
    </section>
  );
}
