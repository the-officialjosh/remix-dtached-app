import type { PeopleSegment } from './segments';
import { SEGMENTS } from './segments';

/**
 * URL state helpers for the People hub segment.
 * Keeps the tab selection in the URL so back/forward navigation and
 * deep links work without state-management boilerplate.
 */

export function readSegmentFromUrl(): PeopleSegment {
  const params = new URLSearchParams(window.location.search);
  const segment = params.get('segment') as PeopleSegment | null;
  return segment && SEGMENTS.includes(segment) ? segment : 'all';
}

export function writeSegmentToUrl(segment: PeopleSegment): void {
  const params = new URLSearchParams(window.location.search);
  params.set('segment', segment);
  window.history.replaceState({}, '', `?${params.toString()}`);
}
