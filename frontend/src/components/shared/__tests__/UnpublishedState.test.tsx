import { describe, it, expect, vi } from 'vitest';
import { render, screen } from '@testing-library/react';

vi.mock('motion/react', () => ({
  motion: {
    div: (props: Record<string, unknown>) => {
      const { initial: _i, animate: _a, transition: _t, ...rest } = props;
      return <div {...(rest as Record<string, unknown>)} />;
    },
  },
}));

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (k: string) => k }),
}));

import { UnpublishedState } from '@/components/shared/UnpublishedState';
import { NotFoundState } from '@/components/shared/NotFoundState';

/**
 * D.14 (#850) — Render tests for UnpublishedState and NotFoundState.
 */
describe('UnpublishedState', () => {
  it('renders the unpublished title key', () => {
    render(<UnpublishedState />);
    expect(screen.getByText('public.unpublished.title')).toBeTruthy();
  });

  it('renders the body copy key', () => {
    render(<UnpublishedState />);
    expect(screen.getByText('public.unpublished.body')).toBeTruthy();
  });

  it('renders a back-home link pointing to "/"', () => {
    render(<UnpublishedState />);
    const link = screen.getByRole('link');
    expect(link.getAttribute('href')).toBe('/');
  });
});

describe('NotFoundState', () => {
  it('renders the not-found title key', () => {
    render(<NotFoundState />);
    expect(screen.getByText('public.notFound.title')).toBeTruthy();
  });

  it('renders the body copy key', () => {
    render(<NotFoundState />);
    expect(screen.getByText('public.notFound.body')).toBeTruthy();
  });

  it('renders a back-home link pointing to "/"', () => {
    render(<NotFoundState />);
    const link = screen.getByRole('link');
    expect(link.getAttribute('href')).toBe('/');
  });
});
