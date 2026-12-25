import { BrowserRouter } from 'react-router';
import { Portal } from '@shared/Portal';
import { I18nProvider } from './providers/I18nProvider';
import { AppRouter } from './router/AppRouter';

export function App() {
  return (
    <Portal roles={['ADMIN', 'MODERATOR']}>
      <I18nProvider>
        <BrowserRouter basename="/admin"><AppRouter /></BrowserRouter>
      </I18nProvider>
    </Portal>
  );
}
