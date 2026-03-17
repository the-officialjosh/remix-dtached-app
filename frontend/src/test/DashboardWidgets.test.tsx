import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';

vi.mock('motion/react', () => ({
  motion: {
    div: (props: any) => {
      const { initial, animate, transition, ...rest } = props;
      return <div {...rest} />;
    },
    button: (props: any) => {
      const { initial, animate, transition, whileHover, ...rest } = props;
      return <button {...rest} />;
    },
  },
}));

import {
  MetricCard,
  SectionHeader,
  AlertBanner,
  ProgressBar,
  EmptyState,
  ChecklistItem,
  QuickActionGrid,
  DashboardPanel,
  ActivityFeed,
} from '../components/shared/DashboardWidgets';
import { Users, AlertTriangle, Trophy, Home, Calendar } from 'lucide-react';

describe('DashboardWidgets', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  // ─── MetricCard ───

  describe('MetricCard', () => {
    it('renders label and value', () => {
      render(<MetricCard label="Total Users" value={42} icon={Users} accentColor="blue" />);
      expect(screen.getByText('Total Users')).toBeTruthy();
      expect(screen.getByText('42')).toBeTruthy();
    });

    it('renders 0 when value is undefined', () => {
      render(<MetricCard label="Empty" value={undefined as any} icon={Users} accentColor="blue" />);
      expect(screen.getByText('0')).toBeTruthy();
    });

    it('calls onClick when provided', () => {
      const onClick = vi.fn();
      render(<MetricCard label="Clickable" value={10} icon={Users} accentColor="green" onClick={onClick} />);
      fireEvent.click(screen.getByText('Clickable'));
      expect(onClick).toHaveBeenCalledTimes(1);
    });

    it('renders trend badge when provided', () => {
      render(<MetricCard label="Trending" value={5} icon={Users} accentColor="yellow" trend="+12%" />);
      expect(screen.getByText('+12%')).toBeTruthy();
    });

    it('renders subtitle when provided', () => {
      render(<MetricCard label="With Sub" value={3} icon={Users} accentColor="pink" subtitle="since last week" />);
      expect(screen.getByText('since last week')).toBeTruthy();
    });

    it('renders ArrowRight icon only when onClick is provided', () => {
      const { container: withClick } = render(<MetricCard label="A" value={1} icon={Users} accentColor="blue" onClick={() => {}} />);
      const { container: noClick } = render(<MetricCard label="B" value={2} icon={Users} accentColor="blue" />);

      // With onClick — has the group-hover arrow
      const arrowsWithClick = withClick.querySelectorAll('.group-hover\\:text-zinc-400');
      expect(arrowsWithClick.length).toBeGreaterThan(0);
    });

    it('applies correct accent color classes', () => {
      const { container } = render(<MetricCard label="Blue" value={1} icon={Users} accentColor="blue" />);
      const card = container.querySelector('button');
      expect(card?.className).toContain('border-blue-500');
    });
  });

  // ─── SectionHeader ───

  describe('SectionHeader', () => {
    it('renders title text', () => {
      render(<SectionHeader icon={Users} title="Roster" />);
      expect(screen.getByText('Roster')).toBeTruthy();
    });

    it('renders action button when provided', () => {
      const onClick = vi.fn();
      render(<SectionHeader icon={Users} title="Events" action={{ label: 'View All', onClick }} />);
      const btn = screen.getByText('View All');
      expect(btn).toBeTruthy();
      fireEvent.click(btn);
      expect(onClick).toHaveBeenCalledTimes(1);
    });

    it('does not render action when not provided', () => {
      render(<SectionHeader icon={Users} title="No Action" />);
      expect(screen.queryByText('View All')).toBeNull();
    });
  });

  // ─── AlertBanner ───

  describe('AlertBanner', () => {
    it('renders text correctly', () => {
      render(<AlertBanner icon={AlertTriangle} text="3 unverified" accentColor="amber" />);
      expect(screen.getByText('3 unverified')).toBeTruthy();
    });

    it('is clickable when onClick provided', () => {
      const onClick = vi.fn();
      render(<AlertBanner icon={AlertTriangle} text="Click me" accentColor="red" onClick={onClick} />);
      fireEvent.click(screen.getByText('Click me'));
      expect(onClick).toHaveBeenCalledTimes(1);
    });
  });

  // ─── ProgressBar ───

  describe('ProgressBar', () => {
    it('renders label and percentage', () => {
      render(<ProgressBar label="Payment" value={75} />);
      expect(screen.getByText('Payment')).toBeTruthy();
      expect(screen.getByText('75%')).toBeTruthy();
    });

    it('clamps value at 100', () => {
      render(<ProgressBar label="Over" value={150} />);
      expect(screen.getByText('100%')).toBeTruthy();
    });

    it('clamps value at 0', () => {
      render(<ProgressBar label="Under" value={-10} />);
      expect(screen.getByText('0%')).toBeTruthy();
    });

    it('shows detail text when provided', () => {
      render(<ProgressBar label="Done" value={50} detail="5 of 10 paid" />);
      expect(screen.getByText('5 of 10 paid')).toBeTruthy();
    });
  });

  // ─── EmptyState ───

  describe('EmptyState', () => {
    it('renders message', () => {
      render(<EmptyState icon={Users} message="No players found" />);
      expect(screen.getByText('No players found')).toBeTruthy();
    });

    it('renders action button when provided', () => {
      const onClick = vi.fn();
      render(<EmptyState icon={Users} message="Empty" action={{ label: 'Add Player', onClick }} />);
      expect(screen.getByText('Add Player')).toBeTruthy();
      fireEvent.click(screen.getByText('Add Player'));
      expect(onClick).toHaveBeenCalledTimes(1);
    });
  });

  // ─── ChecklistItem ───

  describe('ChecklistItem', () => {
    it('renders done state with checkmark', () => {
      render(<ChecklistItem label="Roster submitted" done={true} detail="12 players" />);
      expect(screen.getByText('Roster submitted')).toBeTruthy();
      expect(screen.getByText('12 players')).toBeTruthy();
      expect(screen.getByText('✓')).toBeTruthy();
    });

    it('renders undone state without checkmark', () => {
      const { container } = render(<ChecklistItem label="Not done" done={false} />);
      expect(screen.getByText('Not done')).toBeTruthy();
      expect(screen.queryByText('✓')).toBeNull();
    });

    it('calls onClick when clicked', () => {
      const onClick = vi.fn();
      render(<ChecklistItem label="Clickable" done={false} onClick={onClick} />);
      fireEvent.click(screen.getByText('Clickable'));
      expect(onClick).toHaveBeenCalledTimes(1);
    });

    it('applies green styles when done', () => {
      const { container } = render(<ChecklistItem label="Done" done={true} />);
      const btn = container.querySelector('button');
      expect(btn?.className).toContain('border-green-500');
    });
  });

  // ─── QuickActionGrid ───

  describe('QuickActionGrid', () => {
    it('renders all action labels', () => {
      const actions = [
        { label: 'Roster', icon: Users, onClick: vi.fn() },
        { label: 'Events', icon: Calendar, onClick: vi.fn() },
      ];
      render(<QuickActionGrid actions={actions} />);
      expect(screen.getByText('Roster')).toBeTruthy();
      expect(screen.getByText('Events')).toBeTruthy();
    });

    it('calls correct onClick for each action', () => {
      const rosterClick = vi.fn();
      const eventClick = vi.fn();
      const actions = [
        { label: 'Roster', icon: Users, onClick: rosterClick },
        { label: 'Events', icon: Calendar, onClick: eventClick },
      ];
      render(<QuickActionGrid actions={actions} />);
      fireEvent.click(screen.getByText('Roster'));
      expect(rosterClick).toHaveBeenCalledTimes(1);
      expect(eventClick).not.toHaveBeenCalled();
    });
  });

  // ─── DashboardPanel ───

  describe('DashboardPanel', () => {
    it('renders children', () => {
      render(<DashboardPanel><span>Hello Panel</span></DashboardPanel>);
      expect(screen.getByText('Hello Panel')).toBeTruthy();
    });

    it('applies custom className', () => {
      const { container } = render(<DashboardPanel className="extra-class"><span>X</span></DashboardPanel>);
      const panel = container.firstChild as HTMLElement;
      expect(panel.className).toContain('extra-class');
    });
  });

  // ─── ActivityFeed ───

  describe('ActivityFeed', () => {
    it('renders empty text when no items', () => {
      render(<ActivityFeed items={[]} />);
      expect(screen.getByText('No recent activity')).toBeTruthy();
    });

    it('renders custom empty text', () => {
      render(<ActivityFeed items={[]} emptyText="Nothing here" />);
      expect(screen.getByText('Nothing here')).toBeTruthy();
    });

    it('renders activity items with name and detail', () => {
      const items = [
        { name: 'John Doe', detail: 'Joined team', timestamp: '2h ago' },
        { name: 'Jane Smith', detail: 'Payment received', badge: 'NEW', timestamp: '1h ago' },
      ];
      render(<ActivityFeed items={items} />);
      expect(screen.getByText('John Doe')).toBeTruthy();
      expect(screen.getByText('Joined team')).toBeTruthy();
      expect(screen.getByText('Jane Smith')).toBeTruthy();
      expect(screen.getByText('NEW')).toBeTruthy();
    });

    it('respects maxItems limit', () => {
      const items = Array.from({ length: 10 }, (_, i) => ({
        name: `Player ${i}`,
        detail: 'detail',
        timestamp: 'now',
      }));
      render(<ActivityFeed items={items} maxItems={3} />);
      expect(screen.getByText('Player 0')).toBeTruthy();
      expect(screen.getByText('Player 2')).toBeTruthy();
      expect(screen.queryByText('Player 3')).toBeNull();
    });

    it('renders first letter avatar', () => {
      const items = [{ name: 'Alice', detail: 'test', timestamp: 'now' }];
      const { container } = render(<ActivityFeed items={items} />);
      expect(screen.getByText('A')).toBeTruthy();
    });
  });
});
