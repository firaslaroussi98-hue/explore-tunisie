import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { RouterProvider } from 'react-router/dom';
import { Portal } from '@shared/Portal';
import { router } from '@/app/router';
import './index.css';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <Portal roles={['PROVIDER']}><RouterProvider router={router} /></Portal>
  </StrictMode>,
);
