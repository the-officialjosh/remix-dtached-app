import tsPlugin from '@typescript-eslint/eslint-plugin';
import tsParser from '@typescript-eslint/parser';
import reactHooks from 'eslint-plugin-react-hooks';
import noHardcodedColors from '../eslint/rules/no-hardcoded-colors.js';
import noArbitraryDesignValues from '../eslint/rules/no-arbitrary-design-values.js';
import noReactRouter from '../eslint/rules/no-react-router.js';

// Custom Dtached plugin with our design system rules
const dtachedPlugin = {
  rules: {
    'no-hardcoded-colors': noHardcodedColors,
    'no-arbitrary-design-values': noArbitraryDesignValues,
    'no-react-router': noReactRouter,
  },
};

export default [
  {
    ignores: ['dist/**', 'node_modules/**', '*.config.*'],
  },

  // ─── TypeScript + React files ───
  {
    files: ['src/**/*.{ts,tsx}'],
    languageOptions: {
      parser: tsParser,
      parserOptions: {
        ecmaVersion: 'latest',
        sourceType: 'module',
        ecmaFeatures: { jsx: true },
      },
    },
    plugins: {
      '@typescript-eslint': tsPlugin,
      'react-hooks': reactHooks,
      dtached: dtachedPlugin,
    },
    rules: {
      // ── Code Quality (#code-standards) ──
      '@typescript-eslint/no-explicit-any': 'warn',   // warn for now (lots of legacy), upgrade to error later
      'no-console': ['warn', { allow: ['warn'] }],    // warn for now
      'no-var': 'error',
      eqeqeq: ['error', 'always'],

      // ── React Hooks (would have caught the #950 conditional-hooks blank-screen crash) ──
      'react-hooks/rules-of-hooks': 'error',
      'react-hooks/exhaustive-deps': 'warn',

      // ── Dtached Design System Rules ──
      'dtached/no-hardcoded-colors': 'error',
      'dtached/no-arbitrary-design-values': 'warn',
      'dtached/no-react-router': 'error',
    },
  },

  // ─── Relaxed rules for test files ───
  {
    files: ['src/**/*.test.{ts,tsx}', 'src/**/*.spec.{ts,tsx}'],
    rules: {
      '@typescript-eslint/no-explicit-any': 'off',
      'no-console': 'off',
    },
  },

  // ─── Relaxed for large files (legacy) ───
  {
    files: ['src/App.tsx', 'src/lib/translations.ts', 'src/lib/apiService.ts'],
    rules: {
      '@typescript-eslint/no-explicit-any': 'off',  // tech debt — tracked separately
    },
  },
];
