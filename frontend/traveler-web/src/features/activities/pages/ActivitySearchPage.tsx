import { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ActivityCard } from '../components/ActivityCard';
import { useActivities } from '../hooks/useActivities';
import { Button } from '@/components/ui/Button';

export function ActivitySearchPage() {
  const { t } = useTranslation();
  const [text, setText] = useState('');
  const [submitted, setSubmitted] = useState('');
  const { data, isPending, isError, refetch } = useActivities({ q: submitted, page: 0, size: 12 });

  const handleSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    setSubmitted(text.trim());
  };

  return (
    <div className="min-h-screen bg-slate-50">
      {/* Search Hero */}
      <section className="relative bg-gradient-to-br from-slate-900 via-slate-800 to-primary-900 text-white py-16 lg:py-24">
        <div className="absolute inset-0 bg-black/20" />
        <div className="relative container mx-auto max-w-6xl px-4">
          <div className="max-w-3xl mx-auto text-center">
            <h1 className="text-3xl md:text-4xl lg:text-5xl font-bold mb-4">
              {t('search.title', 'Find Your Experience')}
            </h1>
            <p className="text-lg md:text-xl text-slate-300 mb-8">
              {t('search.subtitle', 'Search through thousands of authentic Tunisian experiences')}
            </p>

            <form onSubmit={handleSubmit} className="relative">
              <div className="relative">
                <svg
                  className="absolute left-4 top-1/2 -translate-y-1/2 w-6 h-6 text-slate-400"
                  fill="none"
                  viewBox="0 0 24 24"
                  stroke="currentColor"
                  aria-hidden="true"
                >
                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
                </svg>
                <input
                  type="search"
                  value={text}
                  onChange={(event) => setText(event.target.value)}
                  placeholder={t('search.placeholder')}
                  aria-label={t('search.placeholder')}
                  className="w-full px-16 py-4 pl-12 text-lg bg-white/10 backdrop-blur-sm border border-white/20 rounded-2xl text-white placeholder-slate-400 focus:outline-none focus:ring-2 focus:ring-primary-400 focus:border-transparent transition-all"
                />
                {text && (
                  <button
                    type="button"
                    onClick={() => setText('')}
                    className="absolute right-4 top-1/2 -translate-y-1/2 p-1 rounded-lg hover:bg-white/20 transition-colors"
                    aria-label="Clear search"
                  >
                    <svg className="w-5 h-5 text-slate-300" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                      <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M6 18L18 6M6 6l12 12" />
                    </svg>
                  </button>
                )}
              </div>
              <div className="mt-4 flex flex-wrap justify-center gap-3 text-sm text-slate-400">
                <span>{t('search.suggestions', 'Popular:')}</span>
                {['Sahara', 'Tunis', 'Djerba', 'Cooking', 'Hiking'].map((suggestion) => (
                  <button
                    key={suggestion}
                    type="button"
                    onClick={() => { setText(suggestion); setSubmitted(suggestion); }}
                    className="px-3 py-1.5 bg-white/10 hover:bg-white/20 rounded-full transition-colors"
                  >
                    {suggestion}
                  </button>
                ))}
              </div>
            </form>
          </div>
        </div>
      </section>

      {/* Results */}
      <section className="container mx-auto max-w-6xl px-4 py-12 -mt-8 relative z-10">
        {/* Results header */}
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 mb-8">
          <div>
            <h2 className="text-2xl font-bold text-slate-900">
              {data ? (
                <>
                  {t('search.results', 'Results')}
                  <span className="text-slate-500 font-normal ml-2">({data.totalElements})</span>
                </>
              ) : (
                t('search.results', 'Results')
              )}
            </h2>
            <p className="text-slate-500 mt-1">
              {submitted
                ? t('search.filteredBy', `Showing results for "${submitted}"`, { query: submitted })
                : t('search.allExperiences', 'All available experiences')
              }
            </p>
          </div>
          <div className="flex items-center gap-3">
            <label htmlFor="sort" className="text-sm text-slate-500">{t('search.sortBy', 'Sort by:')}</label>
            <select
              id="sort"
              className="px-4 py-2 border border-slate-200 rounded-xl bg-white text-slate-700 focus:outline-none focus:ring-2 focus:ring-primary-500 focus:border-transparent"
              aria-label={t('search.sortBy', 'Sort by:')}
            >
              <option value="relevance">{t('search.sort.relevance', 'Relevance')}</option>
              <option value="price_asc">{t('search.sort.priceAsc', 'Price: Low to High')}</option>
              <option value="price_desc">{t('search.sort.priceDesc', 'Price: High to Low')}</option>
              <option value="rating">{t('search.sort.rating', 'Highest Rated')}</option>
              <option value="newest">{t('search.sort.newest', 'Newest')}</option>
            </select>
          </div>
        </div>

        {/* Loading state */}
        {isPending && (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {Array.from({ length: 6 }).map((_, i) => (
              <ActivityCardSkeleton key={i} />
            ))}
          </div>
        )}

        {/* Error state */}
        {isError && (
          <div className="text-center py-16">
            <div className="w-16 h-16 mx-auto mb-4 rounded-full bg-red-100 flex items-center justify-center">
              <svg className="w-8 h-8 text-red-600" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 9v2m0 4h.01m-6.938 4h13.856c1.54 0 2.502-1.667 1.732-3L13.732 4c-.77-1.333-2.694-1.333-3.464 0L3.34 16c-.77 1.333.192 3 1.732 3z" />
              </svg>
            </div>
            <h3 className="text-xl font-semibold text-slate-900 mb-2">{t('search.error', 'Something went wrong')}</h3>
            <p className="text-slate-500 mb-6">{t('search.errorDescription', 'We couldn\'t load the experiences. Please try again.')}</p>
            <Button variant="primary" onClick={() => refetch()}>
              {t('common.retry', 'Retry')}
            </Button>
          </div>
        )}

        {/* Empty state */}
        {data && data.items.length === 0 && !isPending && (
          <div className="text-center py-16">
            <div className="w-20 h-20 mx-auto mb-4 rounded-full bg-slate-100 flex items-center justify-center">
              <svg className="w-10 h-10 text-slate-400" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.5} d="M9.172 16.172a4 4 0 015.656 0M9 10h.01M15 10h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
              </svg>
            </div>
            <h3 className="text-xl font-semibold text-slate-900 mb-2">{t('search.empty', 'No experiences found')}</h3>
            <p className="text-slate-500 mb-6 max-w-md mx-auto">
              {submitted
                ? t('search.emptyWithQuery', `No experiences match "${submitted}". Try adjusting your search.`, { query: submitted })
                : t('search.emptyAll', 'No experiences available at the moment. Check back soon!')
              }
            </p>
            {submitted && (
              <Button variant="secondary" onClick={() => { setText(''); setSubmitted(''); }}>
                {t('search.clearFilters', 'Clear search')}
              </Button>
            )}
          </div>
        )}

        {/* Results grid */}
        {data && data.items.length > 0 && !isPending && (
          <>
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
              {data.items.map((activity) => (
                <ActivityCard key={activity.id} activity={activity} />
              ))}
            </div>

            {/* Pagination */}
            {data.totalPages > 1 && (
              <div className="mt-10 flex items-center justify-center gap-2">
                <button
                  className="px-4 py-2 border border-slate-200 rounded-xl text-slate-600 hover:bg-slate-50 transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
                  disabled={data.page === 0}
                  onClick={() => { /* TODO: implement pagination */ }}
                >
                  <svg className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M15 19l-7-7 7-7" />
                  </svg>
                </button>
                {Array.from({ length: Math.min(data.totalPages, 5) }, (_, i) => i).map((pageNum) => (
                  <button
                    key={pageNum}
                    className={`w-10 h-10 rounded-xl font-medium transition-colors ${
                      pageNum === data.page
                        ? 'bg-primary-600 text-white'
                        : 'text-slate-600 hover:bg-slate-100'
                    }`}
                    onClick={() => { /* TODO: implement pagination */ }}
                  >
                    {pageNum + 1}
                  </button>
                ))}
                <button
                  className="px-4 py-2 border border-slate-200 rounded-xl text-slate-600 hover:bg-slate-50 transition-colors disabled:opacity-50 disabled:cursor-not-allowed"
                  disabled={data.page === data.totalPages - 1}
                  onClick={() => { /* TODO: implement pagination */ }}
                >
                  <svg className="w-5 h-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M9 5l7 7-7 7" />
                  </svg>
                </button>
              </div>
            )}
          </>
        )}
      </section>
    </div>
  );
}

// Skeleton component for loading state
function ActivityCardSkeleton() {
  return (
    <article className="bg-white rounded-2xl border border-slate-200 overflow-hidden shadow-soft animate-pulse">
      <div className="h-48 bg-slate-200" />
      <div className="p-5 space-y-4">
        <div className="h-5 bg-slate-200 rounded w-3/4" />
        <div className="h-4 bg-slate-200 rounded w-full" />
        <div className="h-4 bg-slate-200 rounded w-5/6" />
        <div className="h-6 bg-slate-200 rounded w-full border-t border-slate-100 pt-3" />
        <div className="flex items-center justify-between border-t border-slate-100 pt-3">
          <div className="space-y-1">
            <div className="h-3 bg-slate-200 rounded w-16" />
            <div className="h-6 bg-slate-200 rounded w-24" />
          </div>
          <div className="h-10 bg-slate-200 rounded-xl w-32" />
        </div>
      </div>
    </article>
  );
}