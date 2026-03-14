import { FileText, Scale, AlertTriangle, CreditCard, Ban, RefreshCw, Gavel, Mail } from 'lucide-react';
import { motion } from 'motion/react';
import { useLanguage } from '../../lib/LanguageContext';

const sections = {
  en: [
    {
      icon: FileText,
      title: 'Acceptance of Terms',
      content: [
        'By accessing or using the Dtached platform (dtached.ca), you agree to be bound by these Terms of Service.',
        'If you do not agree to these terms, you may not use the platform.',
        'These terms apply to all users, including players, coaches, team managers, and administrators.',
        'We reserve the right to update these terms at any time. Continued use after changes constitutes acceptance.',
      ],
    },
    {
      icon: Scale,
      title: 'User Accounts & Responsibilities',
      content: [
        'You must be at least 13 years old to create an account. Users under 18 must have parental consent.',
        'You are responsible for maintaining the confidentiality of your login credentials.',
        'All information provided during registration must be accurate and up to date.',
        'You may not create multiple accounts or share your account with others.',
        'You are responsible for all activity that occurs under your account.',
      ],
    },
    {
      icon: AlertTriangle,
      title: 'Acceptable Use',
      content: [
        'You may not use the platform for any unlawful or unauthorized purpose.',
        'Harassment, abuse, or threatening behavior toward other users is strictly prohibited.',
        'You may not upload content that is offensive, defamatory, or infringes on intellectual property rights.',
        'Attempting to hack, exploit, or compromise the security of the platform is prohibited.',
        'Automated scraping, bots, or data harvesting without permission is not allowed.',
      ],
    },
    {
      icon: CreditCard,
      title: 'Payments & Registrations',
      content: [
        'Event registrations may require payment. All fees are displayed before confirmation.',
        'Payments are processed securely through Stripe. Dtached does not store credit card numbers.',
        'Applicable taxes (GST/QST for Quebec, HST for Ontario) are calculated and displayed at checkout.',
        'Registration is confirmed only after successful payment and admin approval (if applicable).',
        'Dtached is not responsible for any third-party payment processing issues.',
      ],
    },
    {
      icon: RefreshCw,
      title: 'Refunds & Cancellations',
      content: [
        'Refund policies are determined per event and will be clearly stated on the event registration page.',
        'If an event is cancelled by Dtached, registered participants will receive a full refund.',
        'Requests for refunds due to personal reasons must be submitted to **support@dtachedsports.com** before the event\'s registration deadline.',
        'No refunds will be issued after the registration deadline unless the event is cancelled.',
      ],
    },
    {
      icon: Ban,
      title: 'Termination & Suspension',
      content: [
        'We reserve the right to suspend or terminate accounts that violate these terms.',
        'Violation of sportsmanship standards or community guidelines may result in a ban.',
        'If your account is terminated, you may lose access to event history, stats, and profile data.',
        'You may request account deletion at any time by contacting support.',
      ],
    },
    {
      icon: Gavel,
      title: 'Limitation of Liability',
      content: [
        'Dtached provides the platform "as is" without warranties of any kind.',
        'We are not liable for injuries, damages, or losses that occur during events registered through our platform.',
        'Dtached is not responsible for the actions or conduct of other users, teams, or event organizers.',
        'Our total liability shall not exceed the amount you paid for the specific service in question.',
        'These terms are governed by the laws of the Province of Quebec, Canada.',
      ],
    },
    {
      icon: Mail,
      title: 'Contact',
      content: [
        'For questions about these terms, contact us at **legal@dtachedsports.com**.',
        'For general support, reach us at **support@dtachedsports.com**.',
        'These terms were last updated on **March 13, 2026**.',
      ],
    },
  ],
  fr: [
    {
      icon: FileText,
      title: 'Acceptation des conditions',
      content: [
        'En accédant ou en utilisant la plateforme Dtached (dtached.ca), vous acceptez d\'être lié par ces Conditions d\'utilisation.',
        'Si vous n\'acceptez pas ces conditions, vous ne pouvez pas utiliser la plateforme.',
        'Ces conditions s\'appliquent à tous les utilisateurs, y compris les joueurs, entraîneurs, gestionnaires d\'équipe et administrateurs.',
        'Nous nous réservons le droit de mettre à jour ces conditions à tout moment. L\'utilisation continue après les modifications constitue une acceptation.',
      ],
    },
    {
      icon: Scale,
      title: 'Comptes utilisateurs et responsabilités',
      content: [
        'Vous devez avoir au moins 13 ans pour créer un compte. Les utilisateurs de moins de 18 ans doivent avoir le consentement parental.',
        'Vous êtes responsable du maintien de la confidentialité de vos identifiants de connexion.',
        'Toutes les informations fournies lors de l\'inscription doivent être exactes et à jour.',
        'Vous ne pouvez pas créer plusieurs comptes ou partager votre compte avec d\'autres personnes.',
        'Vous êtes responsable de toute activité qui se produit sous votre compte.',
      ],
    },
    {
      icon: AlertTriangle,
      title: 'Utilisation acceptable',
      content: [
        'Vous ne pouvez pas utiliser la plateforme à des fins illégales ou non autorisées.',
        'Le harcèlement, les abus ou les comportements menaçants envers d\'autres utilisateurs sont strictement interdits.',
        'Vous ne pouvez pas télécharger du contenu offensant, diffamatoire ou qui enfreint les droits de propriété intellectuelle.',
        'Toute tentative de piratage, d\'exploitation ou de compromission de la sécurité de la plateforme est interdite.',
        'Le scraping automatisé, les bots ou la collecte de données sans permission ne sont pas autorisés.',
      ],
    },
    {
      icon: CreditCard,
      title: 'Paiements et inscriptions',
      content: [
        'Les inscriptions aux événements peuvent nécessiter un paiement. Tous les frais sont affichés avant la confirmation.',
        'Les paiements sont traités de manière sécurisée par Stripe. Dtached ne stocke pas les numéros de carte de crédit.',
        'Les taxes applicables (TPS/TVQ pour le Québec, TVH pour l\'Ontario) sont calculées et affichées à la caisse.',
        'L\'inscription est confirmée uniquement après un paiement réussi et l\'approbation de l\'administrateur (le cas échéant).',
        'Dtached n\'est pas responsable des problèmes de traitement de paiement tiers.',
      ],
    },
    {
      icon: RefreshCw,
      title: 'Remboursements et annulations',
      content: [
        'Les politiques de remboursement sont déterminées par événement et seront clairement indiquées sur la page d\'inscription à l\'événement.',
        'Si un événement est annulé par Dtached, les participants inscrits recevront un remboursement complet.',
        'Les demandes de remboursement pour des raisons personnelles doivent être soumises à **support@dtachedsports.com** avant la date limite d\'inscription de l\'événement.',
        'Aucun remboursement ne sera émis après la date limite d\'inscription, sauf si l\'événement est annulé.',
      ],
    },
    {
      icon: Ban,
      title: 'Résiliation et suspension',
      content: [
        'Nous nous réservons le droit de suspendre ou de résilier les comptes qui violent ces conditions.',
        'La violation des normes de sportivité ou des directives communautaires peut entraîner un bannissement.',
        'Si votre compte est résilié, vous pouvez perdre l\'accès à l\'historique des événements, aux statistiques et aux données de profil.',
        'Vous pouvez demander la suppression de votre compte à tout moment en contactant le support.',
      ],
    },
    {
      icon: Gavel,
      title: 'Limitation de responsabilité',
      content: [
        'Dtached fournit la plateforme « telle quelle » sans garantie d\'aucune sorte.',
        'Nous ne sommes pas responsables des blessures, dommages ou pertes survenant lors d\'événements inscrits via notre plateforme.',
        'Dtached n\'est pas responsable des actions ou de la conduite des autres utilisateurs, équipes ou organisateurs d\'événements.',
        'Notre responsabilité totale ne dépassera pas le montant que vous avez payé pour le service spécifique en question.',
        'Ces conditions sont régies par les lois de la Province de Québec, Canada.',
      ],
    },
    {
      icon: Mail,
      title: 'Contact',
      content: [
        'Pour des questions sur ces conditions, contactez-nous à **legal@dtachedsports.com**.',
        'Pour le support général, contactez-nous à **support@dtachedsports.com**.',
        'Ces conditions ont été mises à jour pour la dernière fois le **13 mars 2026**.',
      ],
    },
  ],
};

export default function TermsPage() {
  const { language } = useLanguage();
  const lang = language === 'fr' ? 'fr' : 'en';
  const data = sections[lang];

  return (
    <div className="max-w-4xl mx-auto px-6 py-16 space-y-12">
      <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }} className="text-center space-y-4">
        <div className="inline-flex items-center justify-center w-16 h-16 rounded-2xl bg-yellow-500/10 border border-yellow-500/20 mb-4">
          <Scale className="w-8 h-8 text-yellow-500" />
        </div>
        <h1 className="text-4xl md:text-5xl font-black text-white uppercase tracking-tighter italic">
          {lang === 'fr' ? 'Conditions d\'Utilisation' : 'Terms of Service'}
        </h1>
        <p className="text-zinc-500 text-lg max-w-2xl mx-auto">
          {lang === 'fr'
            ? 'Ces conditions régissent votre utilisation de la plateforme Dtached. Veuillez les lire attentivement.'
            : 'These terms govern your use of the Dtached platform. Please read them carefully.'}
        </p>
      </motion.div>

      <div className="space-y-8">
        {data.map((section, idx) => (
          <motion.div
            key={idx}
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: idx * 0.05 }}
            className="bg-zinc-900/50 border border-zinc-800/50 rounded-2xl p-6 md:p-8"
          >
            <div className="flex items-center gap-3 mb-4">
              <div className="w-10 h-10 rounded-xl bg-yellow-500/10 flex items-center justify-center">
                <section.icon className="w-5 h-5 text-yellow-500" />
              </div>
              <h2 className="text-xl font-black text-white uppercase tracking-tight">{section.title}</h2>
            </div>
            <ul className="space-y-3">
              {section.content.map((item, i) => (
                <li key={i} className="flex gap-3 text-zinc-400 text-sm leading-relaxed">
                  <span className="text-yellow-500/40 mt-1 shrink-0">•</span>
                  <span dangerouslySetInnerHTML={{ __html: item.replace(/\*\*(.*?)\*\*/g, '<strong class="text-white font-bold">$1</strong>') }} />
                </li>
              ))}
            </ul>
          </motion.div>
        ))}
      </div>
    </div>
  );
}
