import { redirect } from 'react-router';
import { preferredLanguage } from '@shared/languages';
import type { Route } from './+types/choose-language';

export function loader({ request }: Route.LoaderArgs) {
  return redirect(`/${preferredLanguage(request.headers.get('Accept-Language'))}`, {
    headers: { Vary: 'Accept-Language', 'Cache-Control': 'no-cache' },
  });
}
