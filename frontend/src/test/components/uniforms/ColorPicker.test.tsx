import { describe, it, expect, vi } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { ColorPicker } from '../../../components/coach/uniforms/ColorPicker';

describe('ColorPicker', () => {
  it('renders 24 swatches', () => {
    render(<ColorPicker value={null} onChange={() => {}} ariaLabel="Primary" />);
    expect(screen.getAllByRole('radio')).toHaveLength(24);
  });
  it('calls onChange on swatch click', () => {
    const onChange = vi.fn();
    render(<ColorPicker value={null} onChange={onChange} ariaLabel="Primary" />);
    fireEvent.click(screen.getAllByRole('radio')[0]);
    expect(onChange).toHaveBeenCalledWith('WHITE');
  });
});
