import { useState, useCallback } from 'react';

type ToastType = 'success' | 'error';

interface Toast {
  message: string;
  type: ToastType;
}

/**
 * Shared toast notification hook.
 * Replaces the duplicated pattern across 11+ components:
 *   const [toast, setToast] = useState<...>(null);
 *   const showToast = (msg, type) => { setToast({...}); setTimeout(...) };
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
      className={`fixed top-6 right-6 z-[9999] px-4 py-2 rounded-lg text-sm font-bold shadow-lg transition-all ${
        toast.type === 'success'
          ? 'bg-green-500 text-black'
          : 'bg-red-500 text-white'
      }`}
    >
      {toast.message}
    </div>
  ) : null;

  return { toast, showToast, ToastOverlay } as const;
}
