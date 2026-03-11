# Dtached API Reference — Expo Ready

> Complete API contract reference for building the Expo (React Native) client.  
> All endpoints are served from `{BACKEND_URL}/api/...`

## Authentication

All authenticated requests require `Authorization: Bearer {token}` header.  
Token is obtained from `POST /auth/login` → `{ token, user }`.

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/auth/register` | ❌ | Create account |
| POST | `/auth/login` | ❌ | Login → `{ token, user }` |
| GET | `/auth/me` | ✅ | Get current user |
| GET | `/auth/confirm?token=...` | ❌ | Confirm email |
| POST | `/auth/select-role` | ✅ | Set role (PLAYER/COACH) |
| POST | `/auth/resend-confirmation` | ❌ | Resend confirmation email |
| POST | `/auth/forgot-password` | ❌ | Request password reset |
| POST | `/auth/reset-password` | ❌ | Reset with token |
| POST | `/auth/force-reset-password` | ✅ | First-login password reset |
| POST | `/auth/change-password` | ✅ | Change password |

## Profile

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/my/profile` | ✅ | Get full profile |
| PUT | `/my/profile` | ✅ | Update profile fields |

## Players

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/players/register` | ✅ | Register as player |
| GET | `/players/me` | ✅ | Get my player data + stats |
| GET | `/players/by-tag/{tag}` | ❌ | Lookup by player tag |
| GET | `/free-agents` | ❌ | List free agents |
| POST | `/players/verify` | ✅ | Submit verification |
| PUT | `/players/me/free-agent` | ✅ | Toggle free agent status |

## Coach / Team Management

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/my/team` | ✅ | Get my team(s) |
| GET | `/my/team/{teamId}` | ✅ | Get specific team |
| PUT | `/my/team` | ✅ | Update team info |
| GET | `/my/team/payment-summary` | ✅ | Payment overview |
| PUT | `/my/team/roster/lock` | ✅ | Lock roster |
| PUT | `/my/team/roster/unlock` | ✅ | Unlock roster |
| POST | `/team-requests/{playerId}` | ✅ | Send offer to player |
| GET | `/my/requests` | ✅ | My pending requests |
| PUT | `/team-requests/{id}/accept` | ✅ | Accept request |
| PUT | `/team-requests/{id}/reject` | ✅ | Reject request |
| DELETE | `/my/team/players/{playerId}` | ✅ | Remove player |
| POST | `/teams/join-by-tag` | ✅ | Join team via tag |
| POST | `/my/team/regenerate-invite-code` | ✅ | New invite code |
| GET | `/my/team/staff` | ✅ | List team staff |

## Events

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/events/published` | ❌ | Published events |
| GET | `/events/{id}` | ❌ | Event details |
| GET | `/events/{id}/packages` | ❌ | Event packages |
| GET | `/events/my-registrations` | ✅ | My registrations |
| POST | `/events/{id}/register` | ✅ | Register team |
| PUT | `/events/{id}/register` | ✅ | Update team reg |
| POST | `/events/{id}/register/player` | ✅ | Register as player |
| GET | `/events/team/{teamId}/registrations` | ✅ | Team's registrations |

## Payments (Stripe)

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/payments/tiers` | ❌ | Pricing tiers |
| POST | `/payments/checkout/player-card` | ✅ | Player card checkout → `{ url }` |
| POST | `/payments/checkout/player-card-by-coach` | ✅ | Coach pays for player cards |
| POST | `/payments/checkout/team-entry` | ✅ | Team entry checkout |
| GET | `/payments/my` | ✅ | My payment history |

## Notifications

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/notifications` | ✅ | All notifications |
| GET | `/notifications/unread-count` | ✅ | Unread count |
| PUT | `/notifications/{id}/read` | ✅ | Mark read |
| PUT | `/notifications/read-all` | ✅ | Mark all read |

## Uploads

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/uploads/image` | ✅ | Upload image (multipart) |
| GET | `/files/**` | ❌ | Serve uploaded file |

## Public Data

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| GET | `/leaderboard?type=7v7\|Flag` | ❌ | Player stats |
| GET | `/games?type=7v7\|Flag` | ❌ | Game results |
| GET | `/teams?type=7v7\|Flag` | ❌ | Team standings |
| GET | `/media` | ❌ | Media gallery |
| GET | `/settings/features` | ❌ | Feature flags |

## Matching System

| Method | Endpoint | Auth | Description |
|--------|----------|------|-------------|
| POST | `/interests/team/{teamId}/player/{playerId}` | ✅ | Team → player interest |
| POST | `/interests/player/team/{teamId}` | ✅ | Player → team interest |
| GET | `/interests/my` | ✅ | My interests |
| GET | `/interests/team/{teamId}` | ✅ | Team's interests |

## Expo Integration Notes

### Token Storage
```typescript
// In Expo, override the default localStorage provider:
import { setTokenProvider } from './apiService';
import AsyncStorage from '@react-native-async-storage/async-storage';

let cachedToken: string | null = null;
AsyncStorage.getItem('dtached_token').then(t => cachedToken = t);

setTokenProvider(() => cachedToken);
```

### Stripe Payments
Stripe checkout URLs redirect to `{FRONTEND_URL}/dashboard?payment=success`. In Expo, use an in-app WebView for Stripe checkout, then handle the redirect URL to close the WebView.

### Image Uploads
The upload endpoint accepts `multipart/form-data` — works identically in React Native using `FormData`.

### Web-Specific Assumptions
- `window.location` — used only for Stripe redirect, not in API layer
- `localStorage` — replaced via `setTokenProvider()` for Expo
- `import.meta.env.VITE_API_URL` — Expo uses its own env config (`expo-constants`)
