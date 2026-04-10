# SecuritySettings

**File**: `frontend/src/components/shared/SecuritySettings.tsx`
**Section**: Account Settings

## Purpose

Account security panel for password and two-factor authentication controls.

## Features

- Start two-factor authentication setup
- Display QR code and manual setup secret
- Verify a TOTP code to enable protection
- Disable two-factor authentication when needed

## Notes

- The QR code container uses the platform’s dark-first token system while keeping the code itself scannable.
- Password changes and forced resets now invalidate older sessions on the backend.
