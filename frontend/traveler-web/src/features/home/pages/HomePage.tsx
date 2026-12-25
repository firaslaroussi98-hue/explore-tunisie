import { useTranslation } from 'react-i18next';
import { Link } from 'react-router-dom';
import { useActivities } from '@/features/activities/hooks/useActivities';
import { ActivityCard } from '@/features/activities/components/ActivityCard';
import { Button } from '@/components/ui/Button';
import { CardSkeleton } from '@/components/ui/LoadingSkeleton';
import { Rating } from '@/components/ui/Rating';
import type { ActivitySummary } from '@/features/activities/types';

export function HomePage() {
  const { t } = useTranslation();
  const { data: activities, isLoading } = useActivities({ size: 6 });

  return (
    <div className="min-h-screen">
      {/* Hero Section */}
      <section className="relative bg-gradient-to-br from-emerald-600 to-teal-700 text-white py-20 px-4">
        <div className="container mx-auto max-w-6xl text-center">
          <h1 className="text-4xl md:text-5xl lg:text-6xl font-bold mb-6">
            {t('hero.title', 'Discover Tunisia')}
          </h1>
          <p className="text-lg md:text-xl text-emerald-50 mb-8 max-w-2xl mx-auto">
            {t('hero.subtitle', 'Explore authentic experiences across Tunisia with local guides')}
          </p>
          <div className="flex flex-col sm:flex-row gap-4 justify-center">
            <Link to="/activities">
              <Button size="lg" variant="secondary">
                {t('hero.cta', 'Browse Activities')}
              </Button>
            </Link>
            <Link to="/activities?category=tours">
              <Button size="lg" variant="outline" className="bg-transparent border-white text-white hover:bg-white hover:text-emerald-600">
                {t('hero.secondaryCta', 'View Tours')}
              </Button>
            </Link>
          </div>
        </div>
      </section>

      {/* Featured Activities */}
      <section className="py-16 px-4 bg-slate-50">
        <div className="container mx-auto max-w-6xl">
          <div className="flex items-center justify-between mb-8">
            <div>
              <h2 className="text-3xl font-bold text-slate-900 mb-2">
                {t('home.featured.title', 'Featured Activities')}
              </h2>
              <p className="text-slate-600">
                {t('home.featured.subtitle', 'Popular experiences handpicked for you')}
              </p>
            </div>
            <Link to="/activities">
              <Button variant="ghost">
                {t('home.viewAll', 'View All')}
              </Button>
            </Link>
          </div>
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {isLoading
              ? Array.from({ length: 6 }).map((_, i) => <CardSkeleton key={i} />)
              : activities?.items.map((activity: ActivitySummary) => (
                  <ActivityCard key={activity.id} activity={activity} />
                ))}
          </div>
        </div>
      </section>

      {/* Categories Grid */}
      <section className="py-16 px-4 bg-white">
        <div className="container mx-auto max-w-6xl">
          <h2 className="text-3xl font-bold text-slate-900 mb-8 text-center">
            {t('home.categories.title', 'Explore by Category')}
          </h2>
          <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-4 gap-4">
            {[
              { name: t('categories.cultural', 'Cultural Tours'), icon: '🏛️', slug: 'cultural' },
              { name: t('categories.adventure', 'Adventure'), icon: '🏔️', slug: 'adventure' },
              { name: t('categories.food', 'Food & Dining'), icon: '🍽️', slug: 'food' },
              { name: t('categories.beach', 'Beach & Coast'), icon: '🏖️', slug: 'beach' },
              { name: t('categories.desert', 'Desert Safari'), icon: '🐪', slug: 'desert' },
              { name: t('categories.historical', 'Historical Sites'), icon: '🏺', slug: 'historical' },
              { name: t('categories.nature', 'Nature & Wildlife'), icon: '🌿', slug: 'nature' },
              { name: t('categories.nightlife', 'Nightlife'), icon: '🌃', slug: 'nightlife' },
            ].map((category) => (
              <Link
                key={category.slug}
                to={`/activities?category=${category.slug}`}
                className="p-6 bg-white border-2 border-slate-200 rounded-xl hover:border-emerald-500 hover:shadow-md transition-all text-center group"
              >
                <div className="text-4xl mb-3">{category.icon}</div>
                <h3 className="font-medium text-slate-900 group-hover:text-emerald-600 transition-colors">
                  {category.name}
                </h3>
              </Link>
            ))}
          </div>
        </div>
      </section>

      {/* Destinations Showcase */}
      <section className="py-16 px-4 bg-slate-50">
        <div className="container mx-auto max-w-6xl">
          <h2 className="text-3xl font-bold text-slate-900 mb-8 text-center">
            {t('home.destinations.title', 'Popular Destinations')}
          </h2>
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {[
              {
                name: 'Tunis',
                image: 'https://images.unsplash.com/photo-1566073771259-6a8506099945',
                activities: 45,
              },
              {
                name: 'Sousse',
                image: 'https://images.unsplash.com/photo-1581974206064-2775e681ad25',
                activities: 32,
              },
              {
                name: 'Djerba',
                image: 'https://images.unsplash.com/photo-1502920514313-52581002a659',
                activities: 28,
              },
            ].map((dest) => (
              <Link
                key={dest.name}
                to={`/activities?destination=${dest.name.toLowerCase()}`}
                className="relative h-64 rounded-2xl overflow-hidden group"
              >
                <img
                  src={dest.image}
                  alt={dest.name}
                  className="w-full h-full object-cover group-hover:scale-110 transition-transform duration-300"
                />
                <div className="absolute inset-0 bg-gradient-to-t from-black/70 to-black/0 flex flex-col justify-end p-6">
                  <h3 className="text-2xl font-bold text-white mb-1">{dest.name}</h3>
                  <p className="text-emerald-300">{dest.activities} activities</p>
                </div>
              </Link>
            ))}
          </div>
        </div>
      </section>

      {/* Testimonials */}
      <section className="py-16 px-4 bg-white">
        <div className="container mx-auto max-w-6xl">
          <h2 className="text-3xl font-bold text-slate-900 mb-12 text-center">
            {t('home.testimonials.title', 'What Travelers Say')}
          </h2>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-8">
            {[
              {
                name: 'Sarah M.',
                rating: 5,
                comment:
                  'Amazing experience exploring the Sahara. Our guide was knowledgeable and made the trip unforgettable!',
                location: 'United Kingdom',
              },
              {
                name: 'Ahmed K.',
                rating: 5,
                comment:
                  'The food tour in Tunis was incredible. Authentic local cuisine and great atmosphere.',
                location: 'France',
              },
              {
                name: 'Lisa P.',
                rating: 4,
                comment:
                  'Beautiful coastal activities in Djerba. Well organized and professional service.',
                location: 'Germany',
              },
            ].map((testimonial, i) => (
              <div key={i} className="bg-slate-50 p-6 rounded-xl">
                <Rating rating={testimonial.rating} size="sm" />
                <p className="text-slate-700 my-4">{testimonial.comment}</p>
                <div className="flex items-center gap-3">
                  <div className="w-10 h-10 bg-emerald-100 rounded-full flex items-center justify-center text-emerald-600 font-semibold">
                    {testimonial.name[0]}
                  </div>
                  <div>
                    <p className="font-medium text-slate-900">{testimonial.name}</p>
                    <p className="text-sm text-slate-500">{testimonial.location}</p>
                  </div>
                </div>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Call to Action */}
      <section className="py-20 px-4 bg-gradient-to-r from-emerald-600 to-teal-600 text-white">
        <div className="container mx-auto max-w-4xl text-center">
          <h2 className="text-3xl md:text-4xl font-bold mb-4">
            {t('home.cta.title', 'Ready to Explore Tunisia?')}
          </h2>
          <p className="text-lg text-emerald-50 mb-8">
            {t(
              'home.cta.subtitle',
              'Join thousands of travelers discovering authentic Tunisian experiences'
            )}
          </p>
          <Link to="/activities">
            <Button size="lg" variant="secondary">
              {t('home.cta.button', 'Start Your Adventure')}
            </Button>
          </Link>
        </div>
      </section>
    </div>
  );
}
