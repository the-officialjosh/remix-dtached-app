import type { ReactNode } from 'react';
import { useEffect, useRef, useState } from 'react';
import { useReducedMotion } from '../../lib/useReducedMotion';

interface SponsorFadeProps {
  /** Children to render inside the cross-fading container. */
  children: ReactNode;
  /**
   * A stable key that changes whenever the content should cross-fade to a new
   * frame — typically the current rotation offset or a hash of visible items.
   */
  windowKey: string | number;
  /** Optional wrapper className. */
  className?: string;
}

const FADE_DURATION_MS = 300;

/**
 * Minimal cross-fade wrapper: when `windowKey` changes, fades out the current
 * children, swaps them, and fades back in. Total duration ~300ms.
 *
 * If the user has requested reduced motion, the swap is instantaneous and no
 * opacity transition is applied.
 *
 * Kept intentionally tiny — no framer-motion dependency for a single fade.
 */
export function SponsorFade({ children, windowKey, className = '' }: SponsorFadeProps) {
  const reduceMotion = useReducedMotion();
  const [rendered, setRendered] = useState<ReactNode>(children);
  const [visible, setVisible] = useState(true);
  const previousKey = useRef(windowKey);

  useEffect(() => {
    if (previousKey.current === windowKey) return;
    previousKey.current = windowKey;

    if (reduceMotion) {
      setRendered(children);
      setVisible(true);
      return;
    }

    // Fade out → swap children → fade in.
    setVisible(false);
    const swapTimer = window.setTimeout(() => {
      setRendered(children);
      setVisible(true);
    }, FADE_DURATION_MS);

    return () => {
      window.clearTimeout(swapTimer);
    };
  }, [windowKey, children, reduceMotion]);

  // Keep `rendered` in sync with `children` when the key is unchanged (e.g.
  // translations toggle, sponsor list refreshed in place with same key).
  useEffect(() => {
    if (previousKey.current === windowKey) {
      setRendered(children);
    }
  }, [children, windowKey]);

  const transitionClass = reduceMotion
    ? ''
    : 'transition-opacity duration-300 ease-in-out';
  const opacityClass = reduceMotion ? '' : visible ? 'opacity-100' : 'opacity-0';

  return (
    <div className={`${transitionClass} ${opacityClass} ${className}`.trim()}>
      {rendered}
    </div>
  );
}

export default SponsorFade;
