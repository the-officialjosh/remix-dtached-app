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

import { PeopleFilters, type FilterField } from '@/components/admin/people/PeopleFilters';

describe('PeopleFilters', () => {
  it('emits search changes and submit on Enter', () => {
    const onSearchChange = vi.fn();
    const onSearchSubmit = vi.fn();
    render(
      <PeopleFilters
        searchValue=""
        onSearchChange={onSearchChange}
        onSearchSubmit={onSearchSubmit}
        fields={[]}
      />,
    );
    const input = screen.getByPlaceholderText('Search by name or email...');
    fireEvent.change(input, { target: { value: 'ada' } });
    expect(onSearchChange).toHaveBeenCalledWith('ada');
    fireEvent.keyDown(input, { key: 'Enter' });
    expect(onSearchSubmit).toHaveBeenCalled();
  });

  it('renders dynamic select fields and emits their onChange', () => {
    const onStatusChange = vi.fn();
    const onPositionChange = vi.fn();
    const fields: FilterField[] = [
      {
        type: 'select',
        key: 'status',
        label: 'Status',
        value: '',
        onChange: onStatusChange,
        options: [
          { value: '', label: 'All statuses' },
          { value: 'ON_TEAM', label: 'On Team' },
        ],
      },
      {
        type: 'select',
        key: 'position',
        label: 'Position',
        value: '',
        onChange: onPositionChange,
        options: [
          { value: '', label: 'All positions' },
          { value: 'QB', label: 'QB' },
        ],
      },
    ];
    render(
      <PeopleFilters searchValue="" onSearchChange={() => {}} fields={fields} />,
    );
    const statusSelect = screen.getByLabelText('Status');
    const positionSelect = screen.getByLabelText('Position');
    fireEvent.change(statusSelect, { target: { value: 'ON_TEAM' } });
    fireEvent.change(positionSelect, { target: { value: 'QB' } });
    expect(onStatusChange).toHaveBeenCalledWith('ON_TEAM');
    expect(onPositionChange).toHaveBeenCalledWith('QB');
  });

  it('fires onRefresh when the refresh button is clicked', () => {
    const onRefresh = vi.fn();
    render(
      <PeopleFilters
        searchValue=""
        onSearchChange={() => {}}
        fields={[]}
        onRefresh={onRefresh}
      />,
    );
    fireEvent.click(screen.getByLabelText('Refresh'));
    expect(onRefresh).toHaveBeenCalled();
  });
});
