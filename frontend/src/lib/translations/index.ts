import { adminTranslations } from './admin';
import { coachTranslations } from './coach';
import { playerTranslations } from './player';
import { eventsTranslations } from './events';
import { authTranslations } from './auth';
import { contactTranslations } from './contact';
import { homeTranslations } from './home';
import { onboardingTranslations } from './onboarding';
import { regTranslations } from './reg';
import { staffTranslations } from './staff';
import { commonTranslations } from './common';
import { uniformTranslations } from './uniform';
import { publicPagesTranslations } from './publicPages';
import { checkinTranslations } from './checkin';
import { paymentsTranslations } from './payments';

export const translations: Record<string, { fr: string; en: string }> = {
  ...adminTranslations,
  ...coachTranslations,
  ...playerTranslations,
  ...eventsTranslations,
  ...authTranslations,
  ...contactTranslations,
  ...homeTranslations,
  ...onboardingTranslations,
  ...regTranslations,
  ...staffTranslations,
  ...commonTranslations,
  ...uniformTranslations,
  ...publicPagesTranslations,
  ...checkinTranslations,
  ...paymentsTranslations,
};
