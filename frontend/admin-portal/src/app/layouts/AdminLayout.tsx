import { Outlet, useLocation } from 'react-router';
import { SectionBoundary } from '@shared/Portal';
import { Sidebar } from '@/components/ui/Sidebar';
import { Header } from '@/components/ui/Header';

export function AdminLayout() {
  const { pathname } = useLocation();
  return (
    <div style={{ display: 'flex', minHeight: '100vh' }}>
      <Sidebar />
      <div style={{ flex: 1, display: 'flex', flexDirection: 'column' }}>
        <Header />
        <main style={{ flex: 1, padding: '24px', overflow: 'auto' }}>
          <SectionBoundary key={pathname}><Outlet /></SectionBoundary>
        </main>
      </div>
    </div>
  );
}
