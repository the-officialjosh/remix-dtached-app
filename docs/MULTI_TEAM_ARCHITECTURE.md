# Multi-Team Architecture — Stakeholder Specification

> Source: Stakeholder briefing, 2026-03-14

## Core Concepts

### One Account, One Persona
- One real person = one account = one email
- Account type is fixed: **PLAYER** or **COACH/STAFF**
- Cannot be both — dashboards, workflows, and permissions are fundamentally different
- No need to create a second email to join another team

### Teams as Separate Environments
- An account can belong to **multiple teams**
- Each team manages its own roster, divisions, events, and permissions
- The platform always operates within a **team context** (active team)
- Switching teams changes the entire environment the user sees

---

## Player Model

### Player Cards
- Joining a team creates a **player card** (like an ID card issued by the team)
- **One player card per player per team**
- The card represents the player's official registration with that team
- Multiple divisions within the same team = same player card

### Division Assignments
- Within a team, a player can belong to **multiple divisions** (e.g., 16U + Elite)
- Divisions are assignments under the same player card
- They indicate where the player is eligible to play within the team

### Multi-Team
- Joining another team = **new player card** = separate team registration
- Player can have multiple cards overall, but only one per team
- Example: one card for Titan, another for Originals

---

## Coach Model

### Team Roles
- Coach accounts can belong to multiple teams
- Inside each team, the coach has a role: **Head Coach**, **Assistant Coach**, or **Team Manager**
- Head coaches have full team control

### Division Scope
- Assistant coaches and team managers may only manage **certain divisions**
- Example: Coach manages only the 18U division; another coach manages 16U + 18U
- The system **scopes access** based on assigned divisions
- Coaches cannot manage players or operations outside their assigned divisions

---

## Invite & Approval Flow

### Invitations
- Invite code/link specifies: team + target divisions
- Redeeming an invite creates a **pending membership** (not immediate access)
- Head coach or admin must **approve** before membership becomes active
- Prevents unauthorized access if link is shared with wrong person

### Approval
- Team leadership controls who joins roster or staff
- Once approved → membership becomes active → user gains access per their permissions

---

## Payments

- Payment is tied to **team registration** (player card creation)
- Payment occurs when joining a **new team**
- Adding divisions within the same team ≠ new player card ≠ new payment
- Payment is per-team, not per-division

---

## Events

- Events are associated with a specific team
- Within each event, multiple divisions may participate
- Player registration must correspond to a **division they belong to within that team**
- Ensures consistency: team structure → divisions → event participation

---

## Dashboard & Team Switching

### Player Dashboard (scoped to active team)
- Player card for active team
- Divisions assigned within that team
- Events hosted by that team
- Registrations for those events

### Coach Dashboard (scoped to active team + division scope)
- Roster for managed divisions
- Division management
- Invites and approvals within scope
- Event management

### Switching Teams
- Changes the entire environment
- Information from different teams never mixes
- Each team's data remains independent and structured

---

## Terminology

| Players | Coaches |
|---|---|
| My Teams | My Teams |
| Active Team | Active Team |
| Player Card | Managed Divisions |
| Divisions | Roster |
| Events | Invites |
| Registrations | Pending Approvals |
