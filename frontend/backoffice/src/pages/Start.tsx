import { Navigate } from 'react-router';
import { useSession } from '@shared/useSession';

/** Everybody starts at their first task. Somebody without a role here may apply as a provider. */
export function Start() {
  const roles = useSession().data?.roles ?? [];
  if (roles.includes('MODERATOR') || roles.includes('ADMIN')) return <Navigate to="staff/applications" replace />;
  if (roles.includes('FINANCE')) return <Navigate to="finance/payments" replace />;
  if (roles.includes('SUPPORT')) return <Navigate to="support/bookings" replace />;
  if (roles.includes('PARTNER')) return <Navigate to="partner" replace />;
  return <Navigate to={roles.includes('PROVIDER') ? 'overview' : 'application'} replace />;
}
