import { Link, useLocation } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import {
  LayoutDashboard,
  Building2,
  Activity,
  Calendar,
  Users,
  Star,
  AlertTriangle,
  Settings,
  FileText,
  BarChart3,
  ChevronDown,
} from 'lucide-react';
import { useState } from 'react';

const navItems = [
  { path: '/dashboard', icon: LayoutDashboard, label: 'nav.dashboard' },
  {
    label: 'nav.providers',
    icon: Building2,
    children: [
      { path: '/providers', label: 'providers.title' },
      { path: '/providers/verification-queue', label: 'providers.verificationQueue' },
    ],
  },
  {
    label: 'nav.activities',
    icon: Activity,
    children: [
      { path: '/activities', label: 'activities.title' },
      { path: '/activities/moderation-queue', label: 'activities.moderationQueue' },
    ],
  },
  { path: '/bookings', icon: Calendar, label: 'nav.bookings' },
  { path: '/users', icon: Users, label: 'nav.users' },
  { path: '/reviews', icon: Star, label: 'nav.reviews' },
  { path: '/reports', icon: AlertTriangle, label: 'nav.reports' },
  {
    label: 'nav.config',
    icon: Settings,
    children: [
      { path: '/config/categories', label: 'nav.categories' },
      { path: '/config/destinations', label: 'nav.destinations' },
    ],
  },
  { path: '/audit', icon: FileText, label: 'nav.audit' },
  { path: '/analytics', icon: BarChart3, label: 'nav.analytics' },
];

export function Sidebar() {
  const { t } = useTranslation();
  const location = useLocation();
  const [expandedItems, setExpandedItems] = useState<string[]>([]);

  const toggleExpanded = (label: string) => {
    setExpandedItems((prev) =>
      prev.includes(label)
        ? prev.filter((item) => item !== label)
        : [...prev, label]
    );
  };

  const isActive = (path: string) => location.pathname === path;
  const isChildActive = (children: { path: string }[] | undefined) =>
    children?.some((child) => location.pathname === child.path);

  return (
    <aside
      style={{
        width: '260px',
        backgroundColor: 'var(--color-bg)',
        borderRight: '1px solid var(--color-border)',
        padding: '24px 0',
        display: 'flex',
        flexDirection: 'column',
      }}
    >
      <div style={{ padding: '0 24px', marginBottom: '32px' }}>
        <h1 style={{ fontSize: '20px', fontWeight: '600' }}>
          Explore Tunisia
        </h1>
        <p style={{ fontSize: '14px', color: 'var(--color-text-secondary)', marginTop: '4px' }}>
          Admin Portal
        </p>
      </div>

      <nav style={{ flex: 1, overflowY: 'auto' }}>
        {navItems.map((item) => {
          if ('children' in item && item.children) {
            const expanded = expandedItems.includes(item.label);
            const childActive = isChildActive(item.children);
            const Icon = item.icon;

            return (
              <div key={item.label}>
                <button
                  onClick={() => toggleExpanded(item.label)}
                  style={{
                    width: '100%',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    padding: '10px 24px',
                    border: 'none',
                    background: childActive
                      ? 'var(--color-bg-tertiary)'
                      : 'transparent',
                    color: 'var(--color-text)',
                    fontSize: '14px',
                    fontWeight: childActive ? '500' : '400',
                    cursor: 'pointer',
                    textAlign: 'left',
                  }}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
                    <Icon size={18} />
                    <span>{t(item.label)}</span>
                  </div>
                  <ChevronDown
                    size={16}
                    style={{
                      transform: expanded ? 'rotate(180deg)' : 'rotate(0deg)',
                      transition: 'transform 0.2s',
                    }}
                  />
                </button>
                {expanded && (
                  <div>
                    {item.children.map((child) => (
                      <Link
                        key={child.path}
                        to={child.path}
                        style={{
                          display: 'block',
                          padding: '8px 24px 8px 54px',
                          fontSize: '14px',
                          color: isActive(child.path)
                            ? 'var(--color-primary)'
                            : 'var(--color-text-secondary)',
                          textDecoration: 'none',
                          backgroundColor: isActive(child.path)
                            ? 'var(--color-bg-tertiary)'
                            : 'transparent',
                          fontWeight: isActive(child.path) ? '500' : '400',
                        }}
                      >
                        {t(child.label)}
                      </Link>
                    ))}
                  </div>
                )}
              </div>
            );
          }

          const Icon = item.icon;
          return (
            <Link
              key={item.path}
              to={item.path}
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: '12px',
                padding: '10px 24px',
                fontSize: '14px',
                color: isActive(item.path)
                  ? 'var(--color-primary)'
                  : 'var(--color-text)',
                textDecoration: 'none',
                backgroundColor: isActive(item.path)
                  ? 'var(--color-bg-tertiary)'
                  : 'transparent',
                fontWeight: isActive(item.path) ? '500' : '400',
              }}
            >
              <Icon size={18} />
              <span>{t(item.label)}</span>
            </Link>
          );
        })}
      </nav>
    </aside>
  );
}
