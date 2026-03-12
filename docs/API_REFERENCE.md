# Dtached API Reference

> All endpoints are relative to `{BASE_URL}/api`.  
> Auth endpoints are public; all others require `Authorization: Bearer {token}` unless marked `[PUBLIC]`.

## Auth
| Method | Endpoint | Body / Params | Notes |
|--------|----------|---------------|-------|
| POST | `/auth/register` | `{ email, password, firstName, lastName }` | Returns `{ token, user }` |
| POST | `/auth/login` | `{ email, password }` | Returns `{ token, user }` |
| GET | `/auth/me` | — | Current user |
| GET | `/auth/confirm?token=...` | [PUBLIC] | Email confirmation |
| POST | `/auth/select-role` | `{ role }` | After registration |
| POST | `/auth/resend-confirmation` | `{ email }` | [PUBLIC] |
| POST | `/auth/forgot-password` | `{ email }` | [PUBLIC] |
| POST | `/auth/reset-password` | `{ token, newPassword }` | [PUBLIC] |
| POST | `/auth/force-reset-password` | `{ currentPassword, newPassword }` | Admin-provisioned reset |
| POST | `/auth/change-password` | `{ currentPassword, newPassword }` | Self-service |

## Profile
| Method | Endpoint | Body / Params |
|--------|----------|---------------|
| GET | `/my/profile` | — |
| PUT | `/my/profile` | `{ firstName, lastName, photoUrl, playerPhotoUrl, ... }` |

## Players
| Method | Endpoint | Body / Params | Notes |
|--------|----------|---------------|-------|
| POST | `/players/register` | Player registration data | — |
| GET | `/players/me` | — | Current player profile |
| GET | `/players/by-tag/{tag}` | — | Public lookup |
| GET | `/free-agents?position=...` | [PUBLIC] | Optional filter |
| POST | `/players/verify` | Verification data | — |
| PUT | `/players/me/free-agent` | `{ openToOffers }` | — |

## Teams
| Method | Endpoint | Body / Params | Notes |
|--------|----------|---------------|-------|
| GET | `/teams?type=...` | [PUBLIC] | List by type |
| POST | `/teams/join-by-tag` | `{ teamTag }` | Coach joins team |

## Coach / Team Management
| Method | Endpoint | Body / Params | Notes |
|--------|----------|---------------|-------|
| GET | `/my/team` | — | Primary team |
| GET | `/my/team/{teamId}` | — | Specific team |
| GET | `/my/teams` | — | All teams (multi-team) |
| PUT | `/my/team` | `{ name, bio, city, division, logoUrl }` | Update team |
| PUT | `/my/team/roster/lock` | — | — |
| PUT | `/my/team/roster/unlock` | — | — |
| POST | `/players/confirm-jersey` | `{ playerId }` | — |
| POST | `/team-requests/{playerId}` | — | Send recruitment request |
| GET | `/my/team/requests` | — | Pending join requests |
| PUT | `/my/team/requests/{id}/approve` | — | — |
| PUT | `/my/team/requests/{id}/reject` | — | — |
| DELETE | `/my/team/players/{playerId}` | — | Release player |
| PUT | `/my/team/players/{playerId}/football-profile` | `{ position, height, weight, ... }` | — |
| POST | `/my/team/regenerate-invite-code` | — | Returns `{ inviteCode }` |
| GET | `/my/team/staff` | — | List team staff |
| PUT | `/my/team/staff/{staffId}/role` | `{ role }` | Change staff role |
| DELETE | `/my/team/staff/{staffId}` | — | Remove staff |
| PUT | `/my/team/staff/{staffId}/promote-head-coach` | — | Transfer leadership |
| PUT | `/my/team/archive` | — | Soft-delete (HEAD_COACH only) |

## Events
| Method | Endpoint | Body / Params | Notes |
|--------|----------|---------------|-------|
| GET | `/events/published` | [PUBLIC] | All published events |
| GET | `/events/{eventId}` | — | Event detail |
| GET | `/events/{eventId}/packages` | — | Event packages |
| GET | `/events/my-registrations` | — | Player's registrations |
| POST | `/events/{eventId}/register` | Registration body | Team registration |
| PUT | `/events/{eventId}/register` | Update body | Update registration |
| POST | `/events/{eventId}/register/player` | Player body | Individual registration |
| GET | `/events/team/{teamId}/registrations` | — | Team's registrations |

## Payments
| Method | Endpoint | Body / Params | Notes |
|--------|----------|---------------|-------|
| GET | `/payments/tiers` | [PUBLIC] | Pricing tiers |
| POST | `/payments/checkout/player-card` | — | Stripe checkout |
| POST | `/payments/checkout/player-card-by-coach` | `{ playerIds, registrationId? }` | Bulk |
| POST | `/payments/checkout/team-entry` | `{ eventId, teamId, registrationId }` | — |
| GET | `/payments/my` | — | Payment history |

## Notifications
| Method | Endpoint | Notes |
|--------|----------|-------|
| GET | `/notifications` | All notifications |
| GET | `/notifications/unread-count` | Returns `{ count }` |
| PUT | `/notifications/{id}/read` | Mark one read |
| PUT | `/notifications/read-all` | Mark all read |

## Uploads
| Method | Endpoint | Body | Notes |
|--------|----------|------|-------|
| POST | `/uploads/image` | `FormData` with `file` field | Returns `{ url }` |

## Matching (Interests)
| Method | Endpoint | Notes |
|--------|----------|-------|
| POST | `/interests/team/{teamId}/player/{playerId}` | Team → Player |
| POST | `/interests/player/team/{teamId}` | Player → Team |
| GET | `/interests/my` | Player's interests |
| GET | `/interests/team/{teamId}` | Team's interests |

## Invites
| Method | Endpoint | Notes |
|--------|----------|-------|
| POST | `/teams/{teamId}/invite` | Create invite |
| GET | `/invites/{code}/accept` | Accept invite |
| GET | `/teams/{teamId}/invites` | List invites |
| PUT | `/teams/{teamId}/invites/{inviteId}/revoke` | Revoke |

## Transfers
| Method | Endpoint | Body |
|--------|----------|------|
| POST | `/transfers` | `{ inviteCode }` |

## Contact (Public)
| Method | Endpoint | Body | Notes |
|--------|----------|------|-------|
| POST | `/contact/team-interest` | Form data | [PUBLIC] Rate-limited |
| POST | `/contact/support` | Form data | [PUBLIC] Rate-limited |

## Admin
| Method | Endpoint | Body / Params | Notes |
|--------|----------|---------------|-------|
| GET | `/admin/dashboard` | — | Stats |
| GET | `/admin/teams` | — | All teams |
| POST | `/admin/teams` | Team creation data | Provision team |
| PUT | `/admin/teams/{id}/approve` | — | — |
| PUT | `/admin/teams/{id}/reject` | — | — |
| PUT | `/admin/teams/{id}` | Update data | — |
| PUT | `/admin/teams/{id}/restore` | — | Restore archived team |
| DELETE | `/admin/teams/{id}` | — | Hard delete |
| POST | `/admin/teams/{id}/regenerate-tag` | — | Returns `{ teamTag }` |
| GET | `/admin/players` | `?status=...&position=...` | Optional filters |
| POST | `/admin/players` | Player data | — |
| PUT | `/admin/players/{id}` | Update data | — |
| DELETE | `/admin/players/{id}` | — | — |
| POST | `/admin/players/{id}/verify` | — | Grace verify |
| GET | `/admin/users` | `?role=...&search=...` | — |
| GET | `/admin/users/{id}` | — | User detail |
| PUT | `/admin/users/{id}` | `{ firstName, lastName }` | — |
| PUT | `/admin/users/{id}/role` | `{ role }` | — |
| PUT | `/admin/users/{id}/deactivate` | — | — |
| PUT | `/admin/users/{id}/activate` | — | — |
| DELETE | `/admin/users/{id}` | — | — |
| GET | `/admin/settings` | — | Platform settings |
| PUT | `/admin/settings` | `{ key: value, ... }` | Upsert settings |
| GET | `/admin/roster-movements` | — | Audit trail |
| POST | `/admin/teams/onboard` | Onboarding DTO | Provision team + coach |
| GET | `/admin/onboarding-requests` | — | — |
| PUT | `/admin/onboarding-requests/{id}/reject` | `{ notes? }` | — |

## Public Data
| Method | Endpoint | Params | Notes |
|--------|----------|--------|-------|
| GET | `/leaderboard` | `?type=...` | [PUBLIC] |
| GET | `/games` | `?type=...` | [PUBLIC] |
| GET | `/media` | — | [PUBLIC] |
| GET | `/settings/features` | — | [PUBLIC] Feature flags |
