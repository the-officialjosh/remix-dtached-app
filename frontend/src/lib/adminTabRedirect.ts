export type AdminTab =
  | 'overview' | 'teams' | 'people' | 'games' | 'schedule' | 'events' | 'media'
  | 'revenue' | 'reconciliation' | 'support' | 'email' | 'uniforms' | 'sponsors'
  | 'venues' | 'fields'
  | 'profile-reviews'
  | 'settings' | 'profile' | 'audit';

export const VALID_ADMIN_TABS: AdminTab[] = [
  'overview', 'teams', 'people', 'games', 'schedule', 'events', 'media',
  'revenue', 'reconciliation', 'support', 'email', 'uniforms', 'sponsors',
  'venues', 'fields',
  'profile-reviews',
  'settings', 'profile', 'audit',
];

export const LEGACY_TAB_REDIRECTS: Record<string, { tab: AdminTab; segment: string }> = {
  users: { tab: 'people', segment: 'all' },
  players: { tab: 'people', segment: 'players' },
};

/**
 * Resolves the admin tab from the current URL, applying the legacy redirect
 * for old `?tab=users` / `?tab=players` bookmarks. When a redirect is applied
 * the URL is rewritten in place via `history.replaceState`.
 */
export function resolveAdminTabFromUrl(): AdminTab {
  const params = new URLSearchParams(window.location.search);
  const rawTab = params.get('tab');
  const redirect = rawTab ? LEGACY_TAB_REDIRECTS[rawTab] : undefined;
  if (redirect) {
    params.set('tab', redirect.tab);
    if (!params.get('segment')) params.set('segment', redirect.segment);
    window.history.replaceState({}, '', `?${params.toString()}`);
    return redirect.tab;
  }
  const tab = rawTab as AdminTab | null;
  return tab && VALID_ADMIN_TABS.includes(tab) ? tab : 'overview';
}
