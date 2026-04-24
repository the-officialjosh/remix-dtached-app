import { useEffect, useState } from 'react';

/**
 * Tracks the browser's online/offline status in real time.
 *
 * Returns `true` while `navigator.onLine` reports connectivity, `false` when
 * the device drops to airplane mode / network loss. Used by the public pages
 * (L.9, #853) to surface an offline banner so read-only content doesn't look
 * silently broken when the user is behind a tunnel or captive portal.
 *
 * SSR-safe: when `navigator` is undefined (during a server render or very
 * early hydration step) the hook defaults to `true` and starts listening
 * after mount.
 */
export function useOnlineStatus(): boolean {
  const initial = typeof navigator !== 'undefined' ? navigator.onLine : true;
  const [isOnline, setIsOnline] = useState<boolean>(initial);

  useEffect(() => {
    const handleOnline = () => setIsOnline(true);
    const handleOffline = () => setIsOnline(false);
    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);
    // Sync once in case the state changed between SSR and mount.
    setIsOnline(navigator.onLine);
    return () => {
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
    };
  }, []);

  return isOnline;
}
