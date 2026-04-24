# Sponsor slot integration — D-group checklist

J.4 ships the eight sponsor slot components and a single renderer. D-group is
responsible for wiring them into the public event pages (D-group tickets own
those files — J.4 deliberately does not touch them).

## The only import you need

```tsx
import { SponsorSlotRenderer } from '@/components/sponsors';
```

The renderer:

- fetches `/api/public/events/{slug}/sponsors` once per page via a shared
  5-minute cache, so drop as many of these on a page as you need;
- filters to the slot you pass in;
- returns `null` on loading, error, or empty — never renders a loader or an
  empty frame;
- wraps the variant in a `<section>` with your optional `className`.

Props:

```ts
interface Props {
  slot: SponsorSlot;   // the slot enum value
  eventSlug: string;   // the event's public slug
  className?: string;  // applied to the outer <section>
}
```

## Per-slot wiring

Paste the snippet into the matching D-group page/section. One line each.

- [ ] **HERO** — full-width band near the top of the event page.
  ```tsx
  <SponsorSlotRenderer slot="HERO" eventSlug={event.slug} />
  ```

- [ ] **SCHEDULE_BANNER** — narrow strip above or below the schedule view.
  ```tsx
  <SponsorSlotRenderer slot="SCHEDULE_BANNER" eventSlug={event.slug} />
  ```

- [ ] **STANDINGS_BANNER** — narrow strip above or below the standings table.
  ```tsx
  <SponsorSlotRenderer slot="STANDINGS_BANNER" eventSlug={event.slug} />
  ```

- [ ] **LIVESTREAM_PANEL** — vertical sidebar tile next to the video player.
  ```tsx
  <SponsorSlotRenderer slot="LIVESTREAM_PANEL" eventSlug={event.slug} />
  ```

- [ ] **RECAP_SECTION** — inline row between recap paragraphs.
  ```tsx
  <SponsorSlotRenderer slot="RECAP_SECTION" eventSlug={event.slug} />
  ```

- [ ] **MEDIA_GALLERY** — a square tile slotted into the media gallery grid.
  ```tsx
  <SponsorSlotRenderer slot="MEDIA_GALLERY" eventSlug={event.slug} />
  ```

- [ ] **FOOTER** — full-width row of logos at the event page footer.
  ```tsx
  <SponsorSlotRenderer slot="FOOTER" eventSlug={event.slug} />
  ```

- [ ] **TEAM_PAGE** — small card in the team sidebar on `/teams/:id`.
  ```tsx
  <SponsorSlotRenderer slot="TEAM_PAGE" eventSlug={event.slug} />
  ```

## Follow-up work owned by other tickets

- **J.5** — density rules, rotation, banner-fatigue polish.
- **J.6** — server-side active-date filtering (J.4 just renders whatever the
  public endpoint returns).
- **J.7** — landed. Logo anchors now point at
  `GET /api/public/sponsors/placements/{id}/click`; the backend sanitizes the
  stored `website_url`, rate-limits counting per IP, and 302-redirects.
- **J.9** — component tests for the slot variants.
- **J.10** — a11y polish + `prefers-reduced-motion` handling.
