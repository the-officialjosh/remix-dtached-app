import { describe, it, expect, vi, beforeEach } from 'vitest';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';

const { mockUseAuth, mockFetch } = vi.hoisted(() => ({
  mockUseAuth: vi.fn(),
  mockFetch: vi.fn(),
}));

vi.mock('@/lib/AuthContext', () => ({
  useAuth: mockUseAuth,
}));

vi.mock('@/lib/LanguageContext', () => ({
  useLanguage: () => ({ t: (key: string) => key, language: 'en' }),
}));

vi.mock('@/lib/onboarding/useOnboarding', () => ({
  useOnboarding: () => ({
    state: { status: 'completed', currentStep: 0, role: 'COACH', completedAt: null, skippedAt: null },
    isActive: false,
    currentStepDef: null,
    totalSteps: 0,
    startTour: vi.fn(),
    nextStep: vi.fn(),
    prevStep: vi.fn(),
    skipTour: vi.fn(),
    finishTour: vi.fn(),
    replayTour: vi.fn(),
    dismissWelcome: vi.fn(),
    showWelcome: false,
    setUserRole: vi.fn(),
  }),
}));

vi.mock('@/lib/api', async (importOriginal) => {
  const actual = await importOriginal<Record<string, unknown>>();
  return { ...actual, API_URL: 'http://localhost:8080/api' };
});

vi.mock('@/lib/utils', () => ({
  formatRole: (r: string) => r || 'COACH',
  cn: (...args: unknown[]) => args.filter(Boolean).join(' '),
}));

vi.mock('@/lib/timeAgo', () => ({
  timeAgo: () => '2h ago',
}));

// Mock all tab imports
vi.mock('@/components/coach/tabs/OverviewTab', () => ({
  default: (props: { team: unknown }) => <div data-testid="overview-tab">Overview</div>,
}));
vi.mock('@/components/coach/tabs/TeamTab', () => ({
  default: () => <div data-testid="team-tab">Team</div>,
}));
vi.mock('@/components/coach/tabs/RosterTab', () => ({
  default: () => <div data-testid="roster-tab">Roster</div>,
}));
vi.mock('@/components/coach/tabs/RequestsTab', () => ({
  default: () => <div data-testid="requests-tab">Requests</div>,
}));
vi.mock('@/components/coach/tabs/FreeAgentsTab', () => ({
  default: () => <div data-testid="free-agents-tab">FreeAgents</div>,
}));
vi.mock('@/components/coach/tabs/EventsTab', () => ({
  default: () => <div data-testid="events-tab">Events</div>,
}));
vi.mock('@/components/coach/tabs/PaymentsTab', () => ({
  default: () => <div data-testid="payments-tab">Payments</div>,
}));
vi.mock('@/components/coach/tabs/SettingsTab', () => ({
  default: () => <div data-testid="settings-tab">Settings</div>,
}));
vi.mock('@/components/coach/approvals/MembershipApprovals', () => ({
  default: () => <div data-testid="memberships">Memberships</div>,
}));
vi.mock('@/components/coach/divisions/DivisionManager', () => ({
  default: () => <div data-testid="divisions">Divisions</div>,
}));

import CoachDashboard from '@/components/coach/dashboard/CoachDashboard';

describe('CoachDashboard', () => {
  const onUpdate = vi.fn();

  beforeEach(() => {
    vi.clearAllMocks();
    mockUseAuth.mockReturnValue({
      user: { firstName: 'Coach', lastName: 'Jones', role: 'COACH' },
      token: 'test-token',
    });
    // Unread notifications and team detail load concurrently.
    mockFetch.mockReset().mockImplementation(async (url: string) => {
      if (url.endsWith('/my/teams')) return Response.json([{ id: 1, name: 'Lions', role: 'HEAD_COACH' }]);
      if (url.endsWith('/my/team/1')) return Response.json({ id: 1, name: 'Lions' });
      if (url.includes('/notifications')) return Response.json({ count: 0 });
      return Response.json([]);
    });
    global.fetch = mockFetch;
  });

  it('should show loading spinner initially', () => {
    // Fetch never resolves → stays loading
    mockFetch.mockReturnValue(new Promise(() => {}));

    render(<CoachDashboard onUpdate={onUpdate} />);
    // The spinner has animate-spin class
    const spinner = document.querySelector('.animate-spin');
    expect(spinner).toBeTruthy();
  });

  it('should show no team message when no teams found', async () => {
    mockFetch.mockResolvedValueOnce({ ok: false, status: 404 })  // /my/teams
              .mockResolvedValueOnce({ ok: false, status: 404 }); // /my/team fallback

    render(<CoachDashboard onUpdate={onUpdate} />);

    await waitFor(() => {
      expect(screen.getByText('coach.no_team')).toBeTruthy();
    });
  });

  it('should render overview tab by default when team loaded', async () => {
    render(<CoachDashboard onUpdate={onUpdate} />);

    await waitFor(() => {
      expect(screen.getByTestId('overview-tab')).toBeTruthy();
    });
  });

  it('should render sidebar nav items', async () => {
    render(<CoachDashboard onUpdate={onUpdate} />);

    await waitFor(() => {
      expect(screen.getAllByText('coach.overview').length).toBeGreaterThan(0);
      expect(screen.getAllByText('coach.roster').length).toBeGreaterThan(0);
    }, { timeout: 3000 });
  });

  it('keeps a failed team load recoverable without showing a different team', async () => {
    let attempts = 0;
    mockFetch.mockImplementation(async (url: string) => {
      if (url.endsWith('/my/teams')) return Response.json([{ id: 1, name: 'Lions', role: 'HEAD_COACH' }]);
      if (url.endsWith('/my/team/1')) {
        if (++attempts === 1) return Response.json({ message: 'offline' }, { status: 503 });
        return Response.json({ id: 1, name: 'Lions' });
      }
      if (url.includes('/notifications')) return Response.json({ count: 0 });
      return Response.json([]);
    });
    render(<CoachDashboard onUpdate={onUpdate} />);
    expect(await screen.findByRole('alert')).toHaveTextContent('coach.dashboard.load_error');
    expect(screen.queryByTestId('overview-tab')).toBeNull();
    fireEvent.click(screen.getByText('common.retry'));
    expect(await screen.findByTestId('overview-tab')).toBeInTheDocument();
    expect(attempts).toBe(2);
  });

  it('waits for the selected team before mounting its manager overview', async () => {
    let release!: (response: Response) => void;
    const pending = new Promise<Response>(resolve => { release = resolve; });
    mockFetch.mockImplementation(async (url: string) => {
      if (url.endsWith('/my/teams')) return Response.json([
        { id: 1, name: 'Lions', role: 'HEAD_COACH' },
        { id: 2, name: 'Tigers', role: 'TEAM_MANAGER' },
      ]);
      if (url.endsWith('/my/team/1')) return Response.json({ id: 1, name: 'Lions' });
      if (url.endsWith('/my/team/2')) return pending;
      if (url.includes('/payment-summary?teamId=2')) {
        return Response.json({ teamId: 2, totalPaidCents: 1050, totalOutstandingCents: 425 });
      }
      if (url.includes('/notifications')) return Response.json({ count: 0 });
      return Response.json([]);
    });
    render(<CoachDashboard onUpdate={onUpdate} />);
    await screen.findByTestId('overview-tab');
    const selector = screen.getByLabelText('coach.dashboard.team_selector_label');
    fireEvent.change(selector, { target: { value: '1' } });
    expect(screen.getByTestId('overview-tab')).toBeInTheDocument();
    fireEvent.change(selector, { target: { value: '2' } });
    expect(screen.queryByTestId('overview-tab')).toBeNull();
    expect(screen.getByText('common.loading')).toBeInTheDocument();
    release(Response.json({ id: 2, name: 'Tigers' }));
    expect(await screen.findByText('$10.50')).toBeInTheDocument();
    expect(screen.getByText('$4.25')).toBeInTheDocument();
  });

  it('should display user name and role', async () => {
    render(<CoachDashboard onUpdate={onUpdate} />);

    await waitFor(() => {
      expect(screen.getByText('Coach Jones')).toBeTruthy();
      expect(screen.getByText('COACH')).toBeTruthy();
    });
  });
});
