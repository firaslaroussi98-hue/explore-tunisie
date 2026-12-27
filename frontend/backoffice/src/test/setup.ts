import '@testing-library/jest-dom/vitest';
import { configure } from '@testing-library/react';

// One second is too short on a busy computer.
configure({ asyncUtilTimeout: 4000 });
