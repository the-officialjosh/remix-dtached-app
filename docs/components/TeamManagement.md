# TeamManagement

**File**: `frontend/src/components/admin/TeamManagement.tsx`
**Section**: Admin Panel → Teams tab

## Purpose

Central admin interface for managing all teams in the platform. Combines three sub-sections:

1. **Manage** — View, edit, approve/reject, and delete teams. Provision new teams.
2. **Team Requests** — Review team interest/onboarding submissions from the Contact page.
3. **Coach Applications** — Review and approve/reject coach role applications.

## Sub-Sections

### Manage (Teams)
- View all teams with status badges (Approved/Pending/Rejected)
- Edit team name, type, division, city, province, bio
- Approve/reject pending teams
- Delete teams (with confirmation)
- **Provision New Team** — Create a team with coach email, generates invite codes + credentials
- **Staff Inspection** — Expand a team card to see coaches/managers and remove them

### Team Requests (Onboarding)
- Summary stats: Total, Pending, Approved, Rejected
- Filter by status (All, Pending, Approved, Rejected)
- Each card shows: team name, type, division, location, coach contact info
- Reject with optional notes

### Coach Applications
- Filter by status
- Shows applicant name, email, phone, team, city, notes
- Approve (assigns coach role) or reject with notes

## Data Flow
- Fetches from `/api/admin/teams`, `/api/admin/onboarding-requests`, `/api/admin/coach-applications`
- Uses `localStorage` token directly for auth (legacy — should migrate to `useAuth()`)

## User Actions
| Action | API Call |
|--------|---------|
| Approve team | `PUT /api/admin/teams/{id}/approve` |
| Reject team | `PUT /api/admin/teams/{id}/reject` |
| Delete team | `DELETE /api/admin/teams/{id}` |
| Edit team | `PUT /api/admin/teams/{id}` |
| Provision team | `POST /api/admin/teams/onboard` |
| Reject onboarding | `PUT /api/admin/onboarding-requests/{id}/reject` |
| Approve coach app | `PUT /api/admin/coach-applications/{id}/approve` |
| Reject coach app | `PUT /api/admin/coach-applications/{id}/reject` |
