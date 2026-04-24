import { describe, it, expect } from 'vitest';
import { render, fireEvent } from '@testing-library/react';
import { PersonAvatar } from '@/components/admin/people/PersonAvatar';

describe('PersonAvatar', () => {
  it('renders an <img> when src is provided', () => {
    const { container } = render(
      <PersonAvatar src="https://example.com/ada.jpg" name="Ada Lovelace" />,
    );
    const img = container.querySelector('img');
    expect(img).not.toBeNull();
    expect(img?.getAttribute('src')).toBe('https://example.com/ada.jpg');
  });

  it('uses the name prop for the alt attribute', () => {
    const { container } = render(
      <PersonAvatar src="https://example.com/grace.jpg" name="Grace Hopper" />,
    );
    const img = container.querySelector('img');
    expect(img?.getAttribute('alt')).toBe('Grace Hopper');
  });

  it('falls back to empty alt when name is missing', () => {
    const { container } = render(<PersonAvatar src="https://example.com/x.jpg" />);
    const img = container.querySelector('img');
    expect(img?.getAttribute('alt')).toBe('');
  });

  it('lazy-loads the image', () => {
    const { container } = render(
      <PersonAvatar src="https://example.com/ada.jpg" name="Ada" />,
    );
    const img = container.querySelector('img');
    expect(img?.getAttribute('loading')).toBe('lazy');
  });

  it('renders the UserCircle fallback when src is null', () => {
    const { container } = render(<PersonAvatar src={null} name="Ada Lovelace" />);
    expect(container.querySelector('img')).toBeNull();
    // Lucide renders the icon as an <svg> inside the fallback div.
    expect(container.querySelector('svg')).not.toBeNull();
  });

  it('renders the fallback when src is omitted entirely', () => {
    const { container } = render(<PersonAvatar name="Ada Lovelace" />);
    expect(container.querySelector('img')).toBeNull();
    expect(container.querySelector('svg')).not.toBeNull();
  });

  it('applies the player tone class when tone="player"', () => {
    const { container } = render(<PersonAvatar name="Rick" tone="player" />);
    const fallback = container.firstElementChild as HTMLElement;
    expect(fallback.className).toContain('bg-blue-500/15');
    expect(fallback.className).toContain('text-blue-400');
  });

  it('applies the neutral tone class by default', () => {
    const { container } = render(<PersonAvatar name="Rick" />);
    const fallback = container.firstElementChild as HTMLElement;
    expect(fallback.className).toContain('bg-zinc-800');
    expect(fallback.className).toContain('text-zinc-400');
  });

  it('swaps to the UserCircle fallback when the <img> fails to load (#734)', () => {
    const { container } = render(
      <PersonAvatar src="https://example.com/broken.jpg" name="Broken" />,
    );
    const img = container.querySelector('img') as HTMLImageElement;
    expect(img).not.toBeNull();
    fireEvent.error(img);
    // After onError the img is unmounted and the tinted fallback div renders instead.
    expect(container.querySelector('img')).toBeNull();
    expect(container.querySelector('svg')).not.toBeNull();
  });
});
