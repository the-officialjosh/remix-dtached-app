import { useEffect, useRef } from 'react';

/**
 * Drawer / dialog a11y kit for issue #889.
 *
 * - Closes on `Escape`.
 * - Traps `Tab` cycling between the first and last focusable element inside
 *   the dialog.
 * - On open, stores the previously-focused element and moves focus into the
 *   dialog (first focusable). On close, restores focus to the opener.
 *
 * The hook is `open`-aware: pass `open=false` while the drawer is unmounted
 * or transitioning out and the listeners + side effects stay clean.
 */
export interface UseDrawerA11yOptions {
  open: boolean;
  onClose: () => void;
}

const FOCUSABLE_SELECTOR = [
  'a[href]',
  'button:not([disabled])',
  'textarea:not([disabled])',
  'input:not([disabled])',
  'select:not([disabled])',
  '[tabindex]:not([tabindex="-1"])',
].join(',');

export function useDrawerA11y<T extends HTMLElement = HTMLElement>({ open, onClose }: UseDrawerA11yOptions) {
  const ref = useRef<T | null>(null);
  const openerRef = useRef<HTMLElement | null>(null);

  useEffect(() => {
    if (!open) return;

    // Remember the trigger so we can restore focus on close.
    openerRef.current = (document.activeElement as HTMLElement) ?? null;

    // Move focus into the dialog after the next paint so children are mounted.
    const focusFirst = () => {
      const node = ref.current;
      if (!node) return;
      const focusable = node.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR);
      const target = focusable[0] ?? node;
      target.focus();
    };
    const raf = requestAnimationFrame(focusFirst);

    const handleKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.stopPropagation();
        onClose();
        return;
      }
      if (e.key !== 'Tab') return;
      const node = ref.current;
      if (!node) return;
      const focusable = Array.from(node.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR))
        .filter((el) => !el.hasAttribute('disabled') && el.offsetParent !== null);
      if (focusable.length === 0) {
        e.preventDefault();
        return;
      }
      const first = focusable[0];
      const last = focusable[focusable.length - 1];
      const active = document.activeElement as HTMLElement | null;
      if (e.shiftKey) {
        if (active === first || !node.contains(active)) {
          e.preventDefault();
          last.focus();
        }
      } else {
        if (active === last) {
          e.preventDefault();
          first.focus();
        }
      }
    };

    document.addEventListener('keydown', handleKey);

    return () => {
      cancelAnimationFrame(raf);
      document.removeEventListener('keydown', handleKey);
      // Restore focus to the trigger.
      const opener = openerRef.current;
      if (opener && typeof opener.focus === 'function') {
        opener.focus();
      }
    };
  }, [open, onClose]);

  return ref;
}
