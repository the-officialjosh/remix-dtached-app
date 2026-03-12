# MatchApprovals

**File**: `frontend/src/components/admin/MatchApprovals.tsx`
**Section**: Admin Panel → Matches tab

## Purpose

Displays mutual interest matches between players and teams. When both a player and a team express interest in each other, it appears here for admin review and approval.

## Features

- **Summary stats** — Pending count, total players involved, total teams involved
- **Match cards** — Shows player photo, player name, team name, and status
- **Confirmation dialog** — Approve or reject actions require confirmation before executing
- **Empty state** — Clean "All Clear!" message when no pending matches

## Data Flow
- Receives `matches` array as props from parent admin component
- Each match contains: player info (name, photo), team info (name), status

## User Actions
| Action | Result |
|--------|--------|
| Approve match | Player is added to team roster |
| Reject match | Match is dismissed |

Both actions show a confirmation overlay before executing.
