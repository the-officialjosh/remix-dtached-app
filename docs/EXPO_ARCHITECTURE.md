# Dtached — Expo Mobile App Architecture

> The Expo app is an **additional client** built on the same backend.  
> It extends the product — it does not replace the web platform.

## System Architecture

```
┌─────────────────────────────────────────────────┐
│                  BACKEND (Spring Boot)           │
│                                                   │
│  Auth · Players · Teams · Events · Payments       │
│  Notifications · Uploads · Matching · Admin       │
│                                                   │
│  PostgreSQL · Stripe · S3/Bucket · JWT            │
└─────────────────┬───────────────┬─────────────────┘
                  │               │
         REST API │      REST API │
        (same)    │      (same)   │
                  │               │
    ┌─────────────┴──┐  ┌─────────┴──────────┐
    │  WEB CLIENT    │  │  EXPO CLIENT       │
    │  (Vite/React)  │  │  (React Native)    │
    │                │  │                    │
    │  Browser       │  │  iOS + Android     │
    │  Desktop/Mobile│  │  Native feel       │
    └────────────────┘  └────────────────────┘
```

## Shared Layer

Both clients share:
- **`apiService.ts`** — typed API client with all endpoints
- **`setTokenProvider()`** — web uses `localStorage`, Expo uses `AsyncStorage`
- **Backend API contracts** — documented in `docs/API_REFERENCE.md`
- **Auth flow** — JWT-based, identical for both clients
- **Business logic** — all on backend, clients are thin

## What's NOT Shared

| Concern | Web | Expo |
|---------|-----|------|
| Routing | `activeTab` state | React Navigation |
| Storage | `localStorage` | `AsyncStorage` |
| Styling | CSS + Tailwind | StyleSheet / NativeWind |
| Payments | Stripe redirect URL | Stripe WebView → deep link |
| Push notifications | Browser API | Expo Notifications |
| File uploads | `<input type="file">` | `expo-image-picker` |

## Development Order

1. ✅ **Web platform** — current, production-ready
2. ✅ **Mobile web cleanup** — proper website feel (2.1–2.2)
3. ✅ **Shared API layer** — `apiService.ts` + API reference (2.3)
4. 🔜 **Expo app** — separate repo or `/mobile` directory
   - Uses same `apiService.ts` base client
   - Native navigation via React Navigation
   - Platform-specific UI via React Native components

## Expo App Directory Structure (Planned)

```
mobile/
├── app/                     # Expo Router screens
│   ├── (auth)/              # Login, Register, Role Select
│   ├── (player)/            # Player Dashboard, Card, Events
│   ├── (coach)/             # Coach Dashboard, Roster, Events
│   └── (public)/            # Leaderboard, Schedule, Media
├── components/              # Shared UI components
├── lib/
│   ├── apiService.ts        # Copied from web, same API layer
│   ├── authStore.ts         # Zustand store with AsyncStorage
│   └── theme.ts             # Design tokens
├── app.json
└── package.json
```

## Key Principles

1. **Backend is the source of truth** — no business logic in clients
2. **API contracts are stable** — web and Expo consume the same endpoints
3. **Web ships first** — Expo comes after web features are stable
4. **No web disruption** — Expo development never breaks the web platform
5. **Feature parity is gradual** — Expo v1 covers core flows, expands over time
