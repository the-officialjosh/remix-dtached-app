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

import { PeopleTable, type PeopleColumn } from '@/components/admin/people/PeopleTable';

interface Row { id: number; name: string; role: string; }

const columns: PeopleColumn<Row>[] = [
  { key: 'name', header: 'Name', render: r => r.name },
  { key: 'role', header: 'Role', render: r => r.role },
];

const rows: Row[] = [
  { id: 1, name: 'Ada Lovelace', role: 'ADMIN' },
  { id: 2, name: 'Grace Hopper', role: 'PLAYER' },
];

describe('PeopleTable', () => {
  it('renders provided columns as headers', () => {
    render(<PeopleTable rows={rows} columns={columns} getRowKey={r => r.id} />);
    expect(screen.getByText('Name')).toBeTruthy();
    expect(screen.getByText('Role')).toBeTruthy();
  });

  it('renders each row using the column render functions', () => {
    render(<PeopleTable rows={rows} columns={columns} getRowKey={r => r.id} />);
    expect(screen.getByText('Ada Lovelace')).toBeTruthy();
    expect(screen.getByText('Grace Hopper')).toBeTruthy();
    expect(screen.getByText('ADMIN')).toBeTruthy();
    expect(screen.getByText('PLAYER')).toBeTruthy();
  });

  it('invokes onRowClick with the clicked row', () => {
    const onRowClick = vi.fn();
    render(<PeopleTable rows={rows} columns={columns} getRowKey={r => r.id} onRowClick={onRowClick} />);
    fireEvent.click(screen.getByText('Ada Lovelace'));
    expect(onRowClick).toHaveBeenCalledTimes(1);
    expect(onRowClick).toHaveBeenCalledWith(rows[0]);
  });

  it('shows empty state when rows are empty', () => {
    render(
      <PeopleTable
        rows={[]}
        columns={columns}
        getRowKey={r => r.id}
        emptyLabel="Nothing here"
      />,
    );
    expect(screen.getByText('Nothing here')).toBeTruthy();
  });

  it('shows loading spinner when loading', () => {
    render(<PeopleTable rows={[]} columns={columns} getRowKey={r => r.id} loading />);
    expect(screen.getByRole('status')).toBeTruthy();
  });
});
