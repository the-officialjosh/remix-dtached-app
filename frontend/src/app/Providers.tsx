import React from 'react';
import { ThemeProvider } from '../lib/ThemeContext';
import { LanguageProvider } from '../lib/LanguageContext';
import { AuthProvider } from '../lib/AuthContext';

interface ProvidersProps {
  children: React.ReactNode;
}

/**
 * Composes all context providers in the correct order.
 * Provider nesting order MUST NOT be changed — downstream hooks depend on it.
 *   ThemeProvider → LanguageProvider → AuthProvider
 */
export default function Providers({ children }: ProvidersProps) {
  return (
    <ThemeProvider>
      <LanguageProvider>
        <AuthProvider>
          {children}
        </AuthProvider>
      </LanguageProvider>
    </ThemeProvider>
  );
}
