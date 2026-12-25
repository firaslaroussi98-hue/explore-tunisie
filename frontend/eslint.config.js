import js from '@eslint/js';
import reactHooks from 'eslint-plugin-react-hooks';
import { defineConfig, globalIgnores } from 'eslint/config';
import tseslint from 'typescript-eslint';

export default defineConfig(
  globalIgnores(['**/build', '**/dist', '**/.react-router', 'shared/api/schema', 'playwright-report', 'test-results']),
  { files: ['**/*.{ts,tsx}'], extends: [js.configs.recommended, tseslint.configs.recommended, reactHooks.configs.flat.recommended] },
  {
    files: ['**/*.{ts,tsx}'],
    rules: {
      'no-undef': 'off', // TypeScript checks this
      '@typescript-eslint/no-unused-vars': ['error', { argsIgnorePattern: '^_' }],
      // Personal data and tokens never belong in browser storage. The UI language is the one exception.
      'no-restricted-globals': ['error', 'localStorage', 'sessionStorage'],
    },
  },
  { files: ['e2e/**'], rules: { 'no-restricted-globals': 'off' } }, // the tests check that storage is empty
);
