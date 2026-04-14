import { useState, useCallback } from 'react';

type ToastType = 'success' | 'error' | 'info';

interface Toast {
  message: string;
  type: ToastType;
}

const TOAST_STYLES: Record<ToastType, string> = {
  success:
    'border-yellow-500/30 bg-yellow-500/10 text-yellow-300 shadow-yellow-500/10',
  error:
    'border-red-500/30 bg-red-500/10 text-red-300 shadow-red-500/10',
  info:
    'border-zinc-500/30 bg-zinc-800/80 text-zinc-300 shadow-zinc-500/10',
};

const TOAST_ICONS: Record<ToastType, string> = {
  success: '\u2713',
  error: '\u2717',
  info: '\u2139',
};

/**
 * Shared toast notification hook.
 *
 * Usage:
 *   const { toast, showToast, ToastOverlay } = useToast();
 *   showToast('Saved!');           // success (default)
 *   showToast('Failed', 'error');  // error
 *   return <>{ToastOverlay}</>     // render once in JSX
 */
export function useToast(duration = 3000) {
  const [toast, setToast] = useState<Toast | null>(null);

  const showToast = useCallback(
    (message: string, type: ToastType = 'success') => {
      setToast({ message, type });
      setTimeout(() => setToast(null), duration);
    },
    [duration]
  );

  const ToastOverlay = toast ? (
    <div
      className={`fixed top-6 right-6 z-[9999] flex items-center gap-2.5 px-4 py-3 rounded-xl text-sm font-medium border backdrop-blur-md shadow-lg animate-[slideIn_0.2s_ease-out] ${TOAST_STYLES[toast.type]}`}
    >
      <span className="text-base leading-none">{TOAST_ICONS[toast.type]}</span>
      {toast.message}
    </div>
  ) : null;

  return { toast, showToast, ToastOverlay } as const;
}
