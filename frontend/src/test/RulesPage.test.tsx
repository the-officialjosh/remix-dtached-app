import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen } from '@testing-library/react';
import type { ReactNode } from 'react';

const { mockLanguageState } = vi.hoisted(() => ({
  mockLanguageState: { value: 'fr' as 'fr' | 'en' },
}));

const chromeTranslations = {
  'rules.badge': { fr: 'Reglements', en: 'Rules & Regulations' },
  'rules.key_rules': { fr: '3 regles cles', en: '3 key rules' },
  'rules.title': { fr: 'Competition, plaisir et respect', en: 'Compete, Fun & Respect' },
  'rules.subtitle': {
    fr: "Regles officielles pour le jeu, la conduite, l admissibilite et les operations de l evenement.",
    en: 'Official event rules for gameplay, conduct, eligibility, and event operations.',
  },
  'rules.jump_to': { fr: 'Acces rapide', en: 'Quick jump' },
} satisfies Record<string, { fr: string; en: string }>;

vi.mock('../lib/LanguageContext', () => ({
  useLanguage: () => ({
    language: mockLanguageState.value,
    t: (key: string) => chromeTranslations[key]?.[mockLanguageState.value] ?? key,
  }),
}));

vi.mock('motion/react', () => ({
  motion: {
    section: (props: Record<string, unknown>) => {
      const { initial, animate, transition, ...rest } = props;
      return <section {...rest} />;
    },
  },
}));

import RulesPage from '../components/pages/RulesPage';

describe('RulesPage', () => {
  beforeEach(() => {
    mockLanguageState.value = 'fr';
  });

  it('renders the full rules content in French', () => {
    render(<RulesPage />);

    expect(screen.getByRole('heading', { name: 'Competition, plaisir et respect' })).toBeInTheDocument();
    expect(screen.getByText('Chaque possession commence a la ligne de 40 verges, vers la zone des buts.')).toBeInTheDocument();
    expect(screen.getAllByText('BRIS D EGALITE / PROLONGATION')).toHaveLength(2);
  });

  it('renders the full rules content in English', () => {
    mockLanguageState.value = 'en';

    render(<RulesPage />);

    expect(screen.getByRole('heading', { name: 'Compete, Fun & Respect' })).toBeInTheDocument();
    expect(screen.getByText('Each possession starts on the 40-yard line going in.')).toBeInTheDocument();
    expect(screen.getAllByText('TIE BREAKER / OVERTIME RULES')).toHaveLength(2);
  });

  it('does not render the organizer note pill', () => {
    render(<RulesPage />);

    expect(screen.queryByText('Official text shown as provided by the organizers.')).not.toBeInTheDocument();
  });
});
