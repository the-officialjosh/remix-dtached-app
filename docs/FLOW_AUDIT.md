# Frontend Flow Audit — Web ↔ Expo Sharing Matrix

> Which flows need Expo equivalents and what's shared vs platform-specific.

## Flow Priority for Expo v1

| Priority | Flow | Expo Needed | Notes |
|----------|------|:-----------:|-------|
| **P0** | Login / Register | ✅ | Core gate |
| **P0** | Role Selection | ✅ | Post-register |
| **P0** | Player Dashboard | ✅ | Primary user screen |
| **P0** | Digital Player Card | ✅ | Key feature, native feel |
| **P0** | Notifications | ✅ | Push notifications native |
| **P1** | Event Registration (Player) | ✅ | Multi-step form |
| **P1** | Coach Dashboard | ✅ | Roster, events, payments |
| **P1** | Events List (Public) | ✅ | Browse & register |
| **P1** | Profile / Settings | ✅ | Edit profile, photos |
| **P2** | Leaderboard | ✅ | Read-only, easy |
| **P2** | Standings | ✅ | Read-only |
| **P2** | Schedule | ✅ | Read-only |
| **P2** | Livestream | ⚠️ | WebView or deep link |
| **P2** | Media Gallery | ✅ | Read-only |
| **P3** | Admin Dashboard | ❌ | Web-only for now |
| **P3** | Staff Dashboard | ❌ | Web-only for now |
| **P3** | Coach Application | ⚠️ | Could be web-only |
| **P3** | Password Reset | ✅ | Deep link from email |

## Sharing Analysis by Component

### Fully Shared (via apiService.ts)
These are pure API calls — identical between web and Expo:
- Auth flow (register → confirm → login → role select)
- Profile CRUD
- Player data (me, free agents, verification)
- Team management (roster, requests, settings)
- Event browsing and registration
- Payment initiation (Stripe session creation)
- Notifications (list, mark read, unread count)
- Leaderboard, standings, schedule, media (read-only)

### Platform-Specific UI

| Component Group | Web Implementation | Expo Equivalent |
|----------------|-------------------|-----------------|
| **Auth screens** | `LoginPage`, `RegisterPage`, `RoleSelectionPage` | Native forms with React Navigation |
| **Player Dashboard** | `PlayerDashboard.tsx` (tabs: home, team, events, payments, notifications, settings) | Tab navigator with native screens |
| **Coach Dashboard** | `CoachDashboardRefactored.tsx` (8 tabs) | Tab navigator |
| **Player Card** | `DigitalPlayerCard.tsx` (CSS animations, glassmorphism) | React Native Reanimated + SVG |
| **Registration** | `PlayerRegistration.tsx` (multi-step wizard) | Multi-screen stack navigator |
| **Notifications** | `NotificationBell.tsx` (polling) | Expo Push Notifications (native) |
| **Image Upload** | `<input type="file">` + `uploadImage()` | `expo-image-picker` + same API |
| **Payments** | Stripe redirect URL | In-app WebView → deep link back |
| **Footer** | `Footer.tsx` | Not needed (native nav) |
| **Header** | `Header.tsx` (hamburger menu) | Not needed (native nav bar) |

### Business Logic — All on Backend
These require NO client-side sharing because logic is server-side:
- Player verification
- Team request approval/rejection
- Roster lock/unlock
- Payment processing (Stripe webhooks)
- Admin operations
- Event registration validation

## Existing Web Pages → Expo Screen Map

```
Web Page                    → Expo Screen
─────────────────────────────────────────────
HomePage.tsx                → HomeScreen (events + CTA)
LoginPage.tsx               → LoginScreen
RegisterPage.tsx            → RegisterScreen
RoleSelectionPage.tsx       → RoleSelectScreen
ForgotPasswordPage.tsx      → ForgotPasswordScreen
ResetPasswordPage.tsx       → (deep link handler)
ForceResetPasswordPage.tsx  → ForceResetScreen
PlayerDashboard.tsx         → PlayerTabNavigator
  ├ HomeTab                 →   OverviewScreen
  ├ TeamTab                 →   TeamScreen
  ├ EventsTab               →   EventsScreen
  ├ PaymentsTab             →   PaymentsScreen
  ├ NotificationsTab        →   NotificationsScreen
  └ SettingsTab             →   SettingsScreen
CoachDashboard              → CoachTabNavigator
  ├ OverviewTab             →   OverviewScreen
  ├ RosterTab               →   RosterScreen
  ├ EventsTab               →   EventsScreen
  ├ FreeAgentsTab           →   FreeAgentsScreen
  ├ RequestsTab             →   RequestsScreen
  ├ PaymentsTab             →   PaymentsScreen
  ├ SettingsTab             →   SettingsScreen
  └ TeamTab                 →   TeamSettingsScreen
EventsPage.tsx              → EventsListScreen
LeaderboardPage.tsx         → LeaderboardScreen
StandingsPage.tsx           → StandingsScreen
SchedulePage.tsx            → ScheduleScreen
MediaPage.tsx               → MediaScreen
LivePage.tsx                → LiveScreen (WebView)
AdminPage.tsx               → ❌ Web-only
StaffDashboard.tsx          → ❌ Web-only
CoachApplicationPage.tsx    → ❌ Web-only (for now)
```

## Key Takeaway

The **API layer is 100% reusable** via `apiService.ts`. The **UI is 100% platform-specific** — no React components are shared. The Expo app needs its own screens built with React Native primitives, but all data fetching and business logic flows through the same API contracts documented in `API_REFERENCE.md`.
