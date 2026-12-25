import { Link, useLocation } from 'react-router';
import { clsx } from '@/lib/utils';
import {
  LayoutDashboard,
  User,
  Package,
  Calendar,
  BookOpen,
  Star,
  BarChart3,
} from 'lucide-react';
import { SignOut } from '@shared/Portal';

const navigation = [
  { name: 'Activities', href: '/activities', icon: Package, ready: true },
  { name: 'Bookings', href: '/bookings', icon: BookOpen, ready: true },
  { name: 'Dashboard', href: '/dashboard', icon: LayoutDashboard },
  { name: 'Profile', href: '/profile', icon: User },
  { name: 'Schedules', href: '/schedules', icon: Calendar },
  { name: 'Reviews', href: '/reviews', icon: Star },
  { name: 'Analytics', href: '/analytics', icon: BarChart3 },
];

export const Sidebar = () => {
  const location = useLocation();

  return (
    <div className="flex flex-col bg-gray-900 md:min-h-screen md:w-64">
      <div className="flex items-center justify-center h-16 px-4 bg-gray-800">
        <h1 className="text-xl font-bold text-white">Provider Portal</h1>
      </div>

      <nav className="flex-1 px-2 py-4 space-y-1 overflow-y-auto">
        {navigation.map((item) => {
          const isActive = location.pathname === item.href;
          return (
            <Link
              key={item.name}
              to={item.href}
              className={clsx(
                'flex items-center px-4 py-3 text-sm font-medium rounded-lg transition-colors',
                isActive
                  ? 'bg-gray-800 text-white'
                  : 'text-gray-300 hover:bg-gray-800 hover:text-white'
              )}
            >
              <item.icon className="w-5 h-5 me-3" />
              {item.name}{!item.ready && <span className="ms-2 text-xs text-gray-400">not built</span>}
            </Link>
          );
        })}
      </nav>

      <div className="p-4 border-t border-gray-800">
        <SignOut className="w-full rounded-lg px-4 py-3 text-start text-sm font-medium text-gray-300 hover:bg-gray-800 hover:text-white" />
      </div>
    </div>
  );
};
