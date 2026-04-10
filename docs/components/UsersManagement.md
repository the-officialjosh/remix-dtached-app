# UsersManagement

**File**: `frontend/src/components/admin/UsersManagement.tsx`
**Section**: Admin Panel → Users tab

## Purpose

Admin interface for managing all platform users. Supports searching, filtering, inspecting user details, and performing admin actions like role changes, deactivation, and password resets.

## Features

- **Search** — Filter users by name or email
- **Role filter** — Filter by role (All, Player, Coach, Admin, etc.)
- **User list** — Shows name, email, role badge, and status
- **User inspect drawer** — Click a user to see full details:
  - Name, email, role, user tag
  - Account status (active/deactivated)
  - Created date
  - Edit name, change role, deactivate/activate, delete
  - **Reset Password** — Set a temporary password; user must change it on next login

## Data Flow
- Fetches from `/api/admin/users` with optional `role` and `search` params
- Uses `localStorage` token directly (legacy — should migrate to `useAuth()`)

## User Actions
| Action | API Call |
|--------|---------|
| Search users | `GET /api/admin/users?search=...` |
| Filter by role | `GET /api/admin/users?role=...` |
| Edit user name | `PUT /api/admin/users/{id}` |
| Change role | `PUT /api/admin/users/{id}/role` |
| Deactivate | `PUT /api/admin/users/{id}/deactivate` |
| Activate | `PUT /api/admin/users/{id}/activate` |
| Delete user | `DELETE /api/admin/users/{id}` |
| Reset password | `PUT /api/admin/users/{id}/reset-password` |

## Password Reset Flow
1. Admin clicks "Reset Password" in the user inspect drawer
2. Admin enters a temporary password (min 8 characters)
3. Backend encodes the password and sets `mustResetPassword = true`
4. Existing refresh sessions are revoked immediately so older logins stop working
5. User logs in with the temp password and is forced to set a new one
