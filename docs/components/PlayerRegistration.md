# PlayerRegistration

**File**: `frontend/src/components/registration/PlayerRegistration.tsx`
**Section**: Player Signup / Registration Flow

## Purpose

Step-by-step onboarding flow for players joining Dtached events.

## Features

- Choose event type
- Enter player and profile details
- Select divisions
- Choose a package or confirm that the team already covered registration
- Show processing and completion states

## Data Expectations

- Package choice is required before submission
- Team-paid registrations may require an access code
- Completion state is shown only after the registration request succeeds

## Related UX Notes

- This flow uses visual selection cards and strong confirmation states to reduce incomplete signups.
- The design assumes dark-first tokens and typed form state throughout the flow.
