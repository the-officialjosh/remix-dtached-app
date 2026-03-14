# Security & Auth Roadmap

## 🔴 Priority 1 — Critical Security

- [x] **Rate Limiting** — Prevent brute-force attacks on login/registration
  - [x] Backend: `RateLimitFilter` (sliding window, 5 attempts/min per IP)
  - [x] Backend: Rate limit 2FA verify endpoint (3 attempts/min)
  - [x] Backend: Rate limit password reset endpoint (3 attempts/min)
- [x] **Account Lockout** — Lock accounts after repeated failed logins
  - [x] Add `failed_login_attempts` + `locked_until` + `token_version` columns (V30 migration)
  - [x] Lock for 15 min after 5 failed attempts
  - [x] Email notification on lockout (`sendAccountLockedEmail`)
- [x] **Password Strength Enforcement**
  - [x] Backend: `PasswordValidator` — Min 8 chars, 1 uppercase, 1 number
  - [x] Frontend: Real-time strength indicator on registration (`RegisterPage.tsx`)
- [x] **Session / Token Revocation**
  - [x] Frontend: "Log out everywhere" button in `SecuritySettings.tsx` (all dashboards)
  - [x] Token version in DB + JWT claims (`POST /api/auth/revoke-sessions`)
- [x] **Security Headers**
  - [x] `X-Frame-Options: DENY`
  - [x] `X-Content-Type-Options: nosniff`
  - [x] `Strict-Transport-Security` (HSTS, 1 year, includeSubDomains)
  - [x] Content Security Policy (CSP)

## 🟡 Priority 2 — OAuth2 Social Login

- [x] **Google Sign-In**
  - [ ] Create Google Cloud OAuth2 credentials (env var: `app.oauth.google.client-id`)
  - [x] Backend: Google token verification endpoint (`POST /api/auth/oauth/google`)
  - [x] Add `auth_provider` + `provider_id` columns to `users` (V31 migration)
  - [x] Frontend: Google sign-in button on LoginPage
  - [x] Auto-create user on first social login → role selection flow
- [ ] **Apple Sign-In**
  - [ ] Register app with Apple Developer
  - [ ] Backend: Apple ID token verification endpoint
  - [ ] Frontend: Apple sign-in button on LoginPage
  - [ ] Handle Apple's "private relay" email masking
- [ ] **Facebook Login** *(optional — lower priority)*
  - [ ] Create Meta/Facebook app
  - [ ] Backend: Facebook token verification endpoint
  - [ ] Frontend: Facebook login button

## 🟢 Priority 3 — Session Quality

- [ ] **Refresh Tokens**
  - [ ] Backend: Issue refresh token alongside JWT
  - [ ] Add `refresh_tokens` table (token, user_id, expires_at, revoked)
  - [ ] Backend: `/auth/refresh` endpoint
  - [ ] Frontend: Silent token refresh before expiry
- [ ] **Suspicious Login Alerts**
  - [ ] Track login IP + user agent
  - [ ] Email alert on login from new device/location
  - [ ] "Active sessions" view in settings
- [ ] **Data Encryption at Rest**
  - [ ] Encrypt `totp_secret` in DB (AES-256)
  - [ ] Encrypt passkey `public_key` data

## 🔵 Priority 4 — Future / Scale

- [ ] Fine-grained permission matrix (beyond role-based)
- [ ] API key management for third-party integrations
- [ ] PIPEDA compliance audit (Canadian data privacy)
- [ ] Professional penetration testing
- [ ] OAuth2 provider for third-party apps

---

## ✅ Already Implemented

- [x] JWT authentication + role-based access (5 roles)
- [x] Password hashing (BCrypt)
- [x] Email confirmation flow
- [x] Optional 2FA (TOTP with authenticator apps)
- [x] Passkey / WebAuthn sign-in (Face ID, Touch ID, Windows Hello)
- [x] Admin audit log + soft-delete recovery system
- [x] CORS configuration
- [x] SecuritySettings in all 4 dashboard types
- [x] Comprehensive security test suite (~93 tests)
