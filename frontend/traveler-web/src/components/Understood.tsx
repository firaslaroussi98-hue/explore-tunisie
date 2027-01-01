import { useTranslation } from 'react-i18next';
import { Link } from 'react-router';
import { filterNames, type Choices, type Filters } from '@/lib/searchFilters';
import { formatDay, formatMoney } from '@shared/format';
import { nameOf } from '@shared/names';
import { useLanguage } from '@shared/useLanguage';

/** What the assistant made of a message, in words: on a phone most filters are outside the screen. */
export function Understood({ filters, choices: { categories, regions, destinations } }: { filters: Filters; choices: Choices }) {
  const { t } = useTranslation();
  const language = useLanguage();
  const named = (one: Parameters<typeof nameOf>[0] | undefined) => one && nameOf(one, language);
  const words: Partial<Filters> = {
    ...filters,
    date: filters.date && formatDay(filters.date, language),
    category: named(categories.find(({ code }) => code === filters.category)),
    region: named(regions.find(({ slug }) => slug === filters.region)),
    destination: named(destinations.find(({ slug }) => slug === filters.destination)),
    price: filters.price && t('activities.upTo', { price: formatMoney(Number(filters.price) * 1000, 'TND', language) }),
  };
  return (
    <div className="mb-8 border-s-4 border-sun bg-surf p-4">
      <p>{t('assistant.understood')}</p>
      <dl className="my-3 flex flex-wrap gap-x-6 gap-y-1">
        {filterNames.filter((name) => words[name]).map((name) => (
          <div key={name} className="flex gap-2"><dt className="text-muted">{name === 'q' ? t('activities.search') : t(`activities.filter.${name}`)}</dt><dd className="font-medium"><bdi>{words[name]}</bdi></dd></div>
        ))}
      </dl>
      <Link className="text-sea underline underline-offset-4" to={`/${language}/activities`}>{t('activities.showAll')}</Link>
    </div>
  );
}
