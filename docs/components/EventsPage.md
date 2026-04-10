# EventsPage

**File**: `frontend/src/components/pages/EventsPage.tsx`
**Section**: Public Events / Event Registration

## Purpose

Public discovery and registration experience for camps, tournaments, and other published events.

## Features

- Browse upcoming events with banners, dates, location, and format
- Open event detail view with divisions, packages, and registration timing
- Multi-step registration flow with package selection and confirmation states
- Success state that returns the user to the event list after completion

## Registration Flow

1. Select an event
2. Review details and packages
3. Complete the registration steps shown for that event type
4. Submit registration
5. Show processing and success states

## Notes

- The page supports localized event names, descriptions, and division labels.
- Team payment happens after team registration in the coach dashboard payment flow.
