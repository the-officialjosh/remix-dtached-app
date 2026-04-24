import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { translations } from '@/lib/translations';

function testTranslate(key: string): string {
  const entry = translations[key];
  if (entry) return entry.en || key;
  const last = key.split('.').pop() ?? key;
  return last.replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
}

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: testTranslate }),
}));

import { FieldSection, type FieldFormState } from '@/components/admin/events/FieldSection';
import type { TournamentEvent } from '@/components/admin/events/EventListItem';

const baseEvent: TournamentEvent = {
  id: 1,
  name: 'Test Event',
  status: 'DRAFT',
  fields: [],
} as unknown as TournamentEvent;

const baseForm: FieldFormState = { name: '', location: '', capacity: '', surfaceType: 'GRASS' };

describe('FieldSection', () => {
  it('renders the Add-field trigger by default (no add-card visible)', () => {
    render(
      <FieldSection
        event={baseEvent}
        fieldForm={baseForm}
        setFieldForm={vi.fn()}
        onAdd={vi.fn()}
        onDelete={vi.fn()}
      />,
    );
    expect(screen.getByRole('button', { name: /add field/i })).toBeTruthy();
    // Add-card save button should not be visible yet
    expect(screen.queryByRole('button', { name: /^save$/i })).toBeNull();
  });

  it('toggles the add-card open when trigger is clicked', () => {
    render(
      <FieldSection
        event={baseEvent}
        fieldForm={baseForm}
        setFieldForm={vi.fn()}
        onAdd={vi.fn()}
        onDelete={vi.fn()}
      />,
    );
    fireEvent.click(screen.getByRole('button', { name: /add field/i }));
    expect(screen.getByRole('button', { name: /^save$/i })).toBeTruthy();
    // Two "Cancel" buttons: the text button and the X close icon (aria-label)
    expect(screen.getAllByRole('button', { name: /^cancel$/i }).length).toBeGreaterThanOrEqual(1);
  });

  it('closes the add-card when Cancel is clicked', () => {
    render(
      <FieldSection
        event={baseEvent}
        fieldForm={baseForm}
        setFieldForm={vi.fn()}
        onAdd={vi.fn()}
        onDelete={vi.fn()}
      />,
    );
    fireEvent.click(screen.getByRole('button', { name: /add field/i }));
    // Click the text "Cancel" (last match; first is the X icon aria-label)
    const cancels = screen.getAllByRole('button', { name: /^cancel$/i });
    fireEvent.click(cancels[cancels.length - 1]);
    // The "Add field" trigger should re-appear after the add-card is dismissed
    expect(screen.getAllByRole('button', { name: /add field/i }).length).toBeGreaterThan(0);
  });

  it('disables Save when the name is empty and calls onAdd when valid', () => {
    const onAdd = vi.fn();
    const { rerender } = render(
      <FieldSection
        event={baseEvent}
        fieldForm={baseForm}
        setFieldForm={vi.fn()}
        onAdd={onAdd}
        onDelete={vi.fn()}
      />,
    );
    fireEvent.click(screen.getByRole('button', { name: /add field/i }));
    const save = screen.getByRole('button', { name: /^save$/i });
    expect((save as HTMLButtonElement).disabled).toBe(true);

    rerender(
      <FieldSection
        event={baseEvent}
        fieldForm={{ ...baseForm, name: 'Main Field' }}
        setFieldForm={vi.fn()}
        onAdd={onAdd}
        onDelete={vi.fn()}
      />,
    );
    const save2 = screen.getByRole('button', { name: /^save$/i });
    expect((save2 as HTMLButtonElement).disabled).toBe(false);
    fireEvent.click(save2);
    expect(onAdd).toHaveBeenCalledWith(1);
  });
});
