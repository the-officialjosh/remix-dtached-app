/**
 * Dtached API Service Layer
 *
 * Shared API client for both web and Expo (React Native) frontends.
 * All API calls go through this layer instead of raw fetch() scattered across components.
 *
 * Usage:
 *   import { api } from '../lib/api';
 *   const player = await api.players.getMe();
 *   const events = await api.events.getPublished();
 */

export { setTokenProvider, setRefreshHandler, invalidateCache, clearCache } from './client';

import { authApi, twoFactorApi, passkeysApi, docusignApi } from './auth';
import { profileApi, playersApi, meApi, membershipApi, matchingApi, transfersApi, contactApi, scoutingApi } from './player';
import { teamsApi, divisionsApi, coachApi, coachApplicationsApi, invitesApi } from './team';
import { eventsApi, gameStatsApi, awardsApi } from './event';
import { paymentsApi } from './payment';
import { notificationsApi } from './notification';
import { adminApi, auditApi, staffApi } from './admin';
import { mediaApi, publicApi, uploadsApi } from './media';
import { standingsApi } from './standings';
import { scheduleApi } from './schedule';
import { uniformsApi } from './uniform';
import { livestreamsApi, adminLivestreamsApi } from './livestream';
import { gamesApi, adminGamesApi } from './game';
import { adminVenuesApi, adminFieldsApi } from './venues';

export const api = {
  auth: authApi,
  me: meApi,
  profile: profileApi,
  players: playersApi,
  teams: teamsApi,
  divisions: divisionsApi,
  membership: membershipApi,
  coach: coachApi,
  coachApplications: coachApplicationsApi,
  events: eventsApi,
  gameStats: gameStatsApi,
  awards: awardsApi,
  payments: paymentsApi,
  notifications: notificationsApi,
  uploads: uploadsApi,
  matching: matchingApi,
  invites: invitesApi,
  public: publicApi,
  admin: adminApi,
  media: mediaApi,
  staff: staffApi,
  transfers: transfersApi,
  contact: contactApi,
  docusign: docusignApi,
  twoFactor: twoFactorApi,
  passkeys: passkeysApi,
  audit: auditApi,
  uniforms: uniformsApi,
  scouting: scoutingApi,
  standings: standingsApi,
  schedule: scheduleApi,
  livestreams: livestreamsApi,
  adminLivestreams: adminLivestreamsApi,
  games: gamesApi,
  adminGames: adminGamesApi,
  adminVenues: adminVenuesApi,
  adminFields: adminFieldsApi,
};
