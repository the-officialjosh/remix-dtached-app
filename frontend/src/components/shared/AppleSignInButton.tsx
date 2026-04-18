import { useState } from 'react';
import { useAuth } from '../../lib/AuthContext';
import { useLanguage } from '../../lib/LanguageContext';

interface AppleSignInButtonProps {
  mode?: 'signin' | 'signup';
  disabled?: boolean;
  onError?: (msg: string) => void;
}

/**
 * Sign in / Sign up with Apple button.
 *
 * Renders nothing (null) when VITE_APPLE_CLIENT_ID is not set at build time,
 * so environments without Apple credentials simply omit the option.
 */
export default function AppleSignInButton({
  mode = 'signin',
  disabled = false,
  onError,
}: AppleSignInButtonProps) {
  const { socialLogin } = useAuth();
  const { t } = useLanguage();
  const [loading, setLoading] = useState(false);

  if (!import.meta.env.VITE_APPLE_CLIENT_ID) return null;

  const handleClick = async () => {
    if (loading || disabled) return;
    setLoading(true);
    try {
      await socialLogin('apple');
    } catch (err) {
      const message = err instanceof Error ? err.message : String(err);
      // User cancelled the popup — stay silent.
      if (message === 'APPLE_CANCELLED') return;
      if (!onError) return;
      const lower = message.toLowerCase();
      if (lower.includes('popup') || lower.includes('blocked')) {
        onError(t('auth.apple.errors.popupBlocked'));
      } else if (lower.includes('configured')) {
        onError(t('auth.apple.errors.configMissing'));
      } else {
        onError(t('auth.apple.errors.generic'));
      }
    } finally {
      setLoading(false);
    }
  };

  const label = mode === 'signup' ? t('auth.apple.signup') : t('auth.apple.signin');

  return (
    <button
      type="button"
      onClick={handleClick}
      disabled={loading || disabled}
      className="w-full py-3 bg-black text-white font-bold uppercase tracking-widest rounded-xl hover:bg-zinc-900 transition-all flex items-center justify-center gap-3 disabled:opacity-50 border border-zinc-700"
    >
      <svg className="w-5 h-5" viewBox="0 0 384 512" aria-hidden="true" fill="currentColor">
        <path d="M318.7 268.7c-.2-36.7 16.4-64.4 50-84.8-18.8-26.9-47.2-41.7-84.7-44.6-35.5-2.8-74.3 20.7-88.5 20.7-15 0-49.4-19.7-76.4-19.7C63.3 141.2 4 184.8 4 273.5q0 39.3 14.4 81.2c12.8 36.7 59 126.7 107.2 125.2 25.2-.6 43-17.9 75.8-17.9 31.8 0 48.3 17.9 76.4 17.9 48.6-.7 90.4-82.5 102.6-119.3-65.2-30.7-61.7-90-61.7-91.9zM256.5 110.4c22.3-26.5 20.3-50.6 19.7-59.3-19.8 1.1-42.7 13.4-55.7 28.6-14.3 16.3-22.8 36.4-21 58.9 21.4 1.7 40.9-9.4 57-28.2z" />
      </svg>
      {loading ? t('auth.apple.link.linking') : label}
    </button>
  );
}
