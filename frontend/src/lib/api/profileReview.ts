import { request } from './client';

/**
 * Admin scouting profile review queue (issue #790, F.10).
 *
 * <p>Mirrors the {@code livestream.ts} client shape — a single object per
 * surface (admin vs player-self) and types co-located with the calls.
 */

export type ProfileReviewStatus =
  | 'PENDING'
  | 'APPROVED'
  | 'REJECTED'
  | 'CHANGES_REQUESTED';

export interface ProfileReviewItem {
  id: number;
  playerId: number;
  playerName: string;
  position: string | null;
  schoolClub: string | null;
  photoUrl: string | null;
  teamName: string | null;
  status: ProfileReviewStatus;
  submittedAt: string;
  reviewedAt: string | null;
  reviewedByEmail: string | null;
  reason: string | null;
}

export interface ProfileReviewPage {
  content: ProfileReviewItem[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export const adminProfileReviewApi = {
  list: (status: ProfileReviewStatus | 'ALL' = 'PENDING', page = 0, size = 20) =>
    request<ProfileReviewPage>(
      'GET',
      `/v1/admin/profile-reviews?status=${status}&page=${page}&size=${size}`,
    ),
  get: (playerId: number) =>
    request<ProfileReviewItem>('GET', `/v1/admin/profile-reviews/${playerId}`),
  approve: (playerId: number) =>
    request<ProfileReviewItem>(
      'POST',
      `/v1/admin/profile-reviews/${playerId}/approve`,
    ),
  reject: (playerId: number, reason: string) =>
    request<ProfileReviewItem>(
      'POST',
      `/v1/admin/profile-reviews/${playerId}/reject`,
      { body: { reason } },
    ),
  requestChanges: (playerId: number, reason: string) =>
    request<ProfileReviewItem>(
      'POST',
      `/v1/admin/profile-reviews/${playerId}/request-changes`,
      { body: { reason } },
    ),
};

export const playerProfileReviewApi = {
  myStatus: (playerId: number) =>
    request<ProfileReviewItem>('GET', `/v1/players/${playerId}/review-status`),
};
