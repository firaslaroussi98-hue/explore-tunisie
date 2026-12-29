import { redirect } from 'react-router';
import { isCode } from '@/lib/hotel';
import { preferredLanguage } from '@shared/languages';
import type { Route } from './+types/hotel';

/** The short address on the QR code of a hotel. */
export function loader({ params, request }: Route.LoaderArgs) {
  const code = params.code.toLowerCase();
  return redirect(`/${preferredLanguage(request.headers.get('Accept-Language'))}${isCode(code) ? `?hotel=${code}` : ''}`, {
    headers: { Vary: 'Accept-Language', 'Cache-Control': 'no-cache', 'X-Robots-Tag': 'noindex' },
  });
}
