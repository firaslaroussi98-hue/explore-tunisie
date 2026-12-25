import { Outlet, useLocation } from 'react-router';
import { SectionBoundary } from '@shared/Portal';
import { Sidebar } from '@/components/layout/Sidebar';

export function MainLayout() {
  const { pathname } = useLocation();
  return (
    <div className="min-h-screen md:flex">
      <Sidebar />
      <main className="min-w-0 flex-1 bg-gray-50 px-4 py-8 md:px-6">
        <SectionBoundary key={pathname}><Outlet /></SectionBoundary>
      </main>
    </div>
  );
}
