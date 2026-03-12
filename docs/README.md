# Dtached Documentation

This folder is the **centralized documentation** for the Dtached platform. It serves as both developer reference and the basis for the future in-app Help system.

## Structure

```
docs/
├── API_REFERENCE.md          # Full backend API endpoint catalog
├── CHANGELOG.md              # Production release notes (user-facing)
├── DESIGN_TOKENS.md          # Visual design system reference
├── EXPO_ARCHITECTURE.md      # Mobile app (Expo) architecture plan
├── FLOW_AUDIT.md             # Web ↔ Expo sharing matrix
├── components/               # Component documentation (built incrementally)
│   └── README.md             # Component docs index
└── README.md                 # This file
```

## Component Documentation

The `components/` folder contains documentation for each major UI component.
These are written as we work on each component — they are **not** auto-generated.

Each component doc should cover:
- **What it does** — purpose and user-facing description
- **Where it lives** — file path and parent component
- **Props / Data** — what data it receives and from where
- **User actions** — what the user can do on this screen
- **Related components** — links to related docs
- **Screenshots** — added as available

> These docs will power the in-app Help section in a future release.

## Key References

| Document | Description |
|----------|-------------|
| [API Reference](./API_REFERENCE.md) | All backend REST endpoints |
| [Changelog](./CHANGELOG.md) | Bug fixes and feature releases |
| [Design Tokens](./DESIGN_TOKENS.md) | Colors, typography, spacing |
| [Expo Architecture](./EXPO_ARCHITECTURE.md) | Mobile app plan |
| [Flow Audit](./FLOW_AUDIT.md) | Web vs Expo feature matrix |
