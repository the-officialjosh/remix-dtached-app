# CoachDashboardTabs

**Files**: `frontend/src/components/coach/tabs/EventsTab.tsx`, `RosterTab.tsx`, `RequestsTab.tsx`, `TeamTab.tsx`
**Section**: Coach Dashboard

## Purpose

These tabs handle the day-to-day team workflows for coaches and team managers:

- **Roster** — View players, lock the roster, and review division placement details
- **Requests** — Approve or reject pending join requests for the team
- **Events** — Register the team for events, choose a division, reserve slots, and assign players
- **Team** — Manage staff roles and transfer leadership when needed

## Current Behavior

- Team actions depend on the authenticated user’s actual team assignment
- Division and roster actions respect the team/division access returned by the backend
- Event registration tracks selected division, covered players, assigned players, and reserved slots separately
- Leadership transfer remains a protected action with inline confirmation in the Team tab

## Related APIs

| Action | API Call |
|--------|---------|
| Load coach registrations | `GET /api/events/registrations/my-team` |
| Register team for event | `POST /api/events/{eventId}/register/team` |
| Approve roster request | `PUT /api/membership/players/{id}/approve` |
| Reject roster request | `PUT /api/membership/players/{id}/reject` |
| Reassign division | `PUT /api/membership/players/{id}/division/{divisionId}` |
| Update staff role | `PUT /api/teams/staff/{id}/role` |

## Notes

- The frontend assumes backend authorization is the source of truth for team-scoped actions.
- If a team action fails, the UI should surface the backend message instead of guessing permissions locally.
