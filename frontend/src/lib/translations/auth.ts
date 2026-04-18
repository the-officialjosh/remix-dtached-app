export const authTranslations: Record<string, { fr: string; en: string }> = {

  // ─── Auth: Login ───
  'auth.welcome_back': { fr: 'Bon Retour', en: 'Welcome Back' },
  'auth.sign_in_subtitle': { fr: 'Connectez-vous à votre compte Dtached', en: 'Sign in to your Dtached account' },
  'auth.email_label': { fr: 'Courriel', en: 'Email' },
  'auth.password_label': { fr: 'Mot de passe', en: 'Password' },
  'auth.show_password': { fr: 'Afficher le mot de passe', en: 'Show password' },
  'auth.hide_password': { fr: 'Masquer le mot de passe', en: 'Hide password' },
  'auth.sign_in': { fr: 'Se connecter', en: 'Sign In' },
  'auth.signing_in': { fr: 'Connexion…', en: 'Signing in...' },
  'auth.forgot_password': { fr: 'Mot de passe oublié?', en: 'Forgot your password?' },
  'auth.no_account': { fr: "Pas de compte? S'inscrire", en: "Don't have an account? Register" },
  'auth.login_failed': { fr: 'Échec de la connexion', en: 'Login failed' },

  // ─── Auth: Register ───
  'auth.create_account': { fr: 'Créer un Compte', en: 'Create Account' },
  'auth.join_platform': { fr: 'Rejoignez la plateforme Dtached', en: 'Join the Dtached platform' },
  'auth.first_name': { fr: 'Prénom', en: 'First Name' },
  'auth.last_name': { fr: 'Nom', en: 'Last Name' },
  'auth.confirm_password': { fr: 'Confirmer le mot de passe', en: 'Confirm Password' },
  'auth.creating_account': { fr: 'Création du compte…', en: 'Creating Account...' },
  'auth.passwords_no_match': { fr: 'Les mots de passe ne correspondent pas', en: 'Passwords do not match' },
  'auth.registration_failed': { fr: "Échec de l'inscription", en: 'Registration failed' },
  'auth.have_account': { fr: 'Déjà un compte? Se connecter', en: 'Already have an account? Sign in' },
  'auth.min_chars': { fr: 'Min 6 caractères', en: 'Min 6 characters' },
  'auth.join_community': { fr: 'Rejoins la Communauté', en: 'Join the Community' },
  'auth.join_desc': { fr: 'Crée ton compte pour accéder aux classements, inscriptions et contenus exclusifs du tournoi.', en: 'Create your account to access leaderboards, event registrations, and exclusive tournament content.' },
  'auth.benefit_stats': { fr: 'Suivi de tes statistiques en temps réel', en: 'Track your stats in real-time across every game' },
  'auth.benefit_live': { fr: 'Mises à jour en direct et replays', en: 'Live updates, scores, and replay access' },
  'auth.benefit_team': { fr: 'Gestion complète de ton équipe', en: 'Full team management and roster tools' },
  'auth.athletes_joined': { fr: '200+ athlètes déjà inscrits', en: '200+ athletes already signed up' },

  // ─── Auth: Forgot Password ───
  'auth.reset_password': { fr: 'Réinitialiser le mot de passe', en: 'Reset Password' },
  'auth.reset_subtitle': { fr: 'Entrez votre courriel et nous vous enverrons un lien de réinitialisation', en: "Enter your email and we'll send you a reset link" },
  'auth.send_link': { fr: 'Envoyer le lien', en: 'Send Reset Link' },
  'auth.sending': { fr: 'Envoi…', en: 'Sending...' },
  'auth.reset_sent': { fr: "Si un compte existe avec ce courriel, un lien de réinitialisation a été envoyé. Vérifiez votre boîte de réception.", en: 'If an account exists with that email, a reset link has been sent. Check your inbox.' },
  'auth.back_to_login': { fr: 'Retour à la connexion', en: 'Back to Login' },

  // ─── Auth: Reset Password ───
  'auth.new_password': { fr: 'Nouveau mot de passe', en: 'New Password' },
  'auth.choose_new_password': { fr: 'Choisissez un nouveau mot de passe pour votre compte', en: 'Choose a new password for your account' },
  'auth.resetting': { fr: 'Réinitialisation…', en: 'Resetting...' },
  'auth.password_reset_success': { fr: 'Mot de passe réinitialisé avec succès! Vous pouvez maintenant vous connecter.', en: 'Password reset successfully! You can now log in.' },
  'auth.go_to_login': { fr: 'Aller à la connexion', en: 'Go to Login' },
  'auth.password_min_8': { fr: 'Le mot de passe doit contenir au moins 8 caractères', en: 'Password must be at least 8 characters' },

  // ─── Auth: Force Reset Password ───
  'auth.set_password': { fr: 'Définir votre mot de passe', en: 'Set Your Password' },
  'auth.reset_temp_password': { fr: 'réinitialisez votre mot de passe temporaire avant de continuer.', en: 'reset your temporary password before continuing.' },
  'auth.saving': { fr: 'Enregistrement…', en: 'Saving...' },
  'auth.update_password': { fr: 'Mettre à jour le mot de passe', en: 'Update Password' },
  'auth.sign_out': { fr: 'Se déconnecter', en: 'Sign Out' },
  'auth.password_reset_failed': { fr: 'Échec de la réinitialisation du mot de passe', en: 'Password reset failed' },

  // ─── Auth: OAuth Account Linking (#408) ───
  'auth.oauth.link-required': {
    fr: 'Ce courriel est déjà enregistré avec un mot de passe. Connectez-vous avec votre mot de passe, puis liez Google depuis Paramètres > Compte.',
    en: 'This email is already registered with a password. Sign in with your password, then link Google from Settings > Account.',
  },
  'auth.oauth.link.button': {
    fr: 'Lier le compte Google',
    en: 'Link Google account',
  },
  'auth.oauth.link.success': {
    fr: 'Compte Google lié avec succès.',
    en: 'Google account linked successfully.',
  },
  'auth.oauth.link.email-mismatch': {
    fr: "Le courriel du compte Google ne correspond pas à votre courriel Dtached.",
    en: "The Google account email does not match your Dtached account email.",
  },
  'auth.oauth.link.already-linked-elsewhere': {
    fr: 'Ce compte Google est déjà lié à un autre compte Dtached.',
    en: 'This Google account is already linked to a different Dtached account.',
  },
  'auth.oauth.link.generic-error': {
    fr: "Échec de la liaison du compte Google. Veuillez réessayer.",
    en: 'Failed to link Google account. Please try again.',
  },
  'auth.oauth.link.linking': {
    fr: 'Liaison en cours…',
    en: 'Linking...',
  },

  // ─── Auth: 2FA & Social Login ───
  'auth.2fa_title': { fr: 'Authentification à Deux Facteurs', en: 'Two-Factor Auth' },
  'auth.2fa_subtitle': { fr: 'Entrez le code à 6 chiffres de votre application d\'authentification', en: 'Enter the 6-digit code from your authenticator app' },
  'auth.2fa_verify': { fr: 'Vérifier', en: 'Verify' },
  'auth.2fa_verifying': { fr: 'Vérification…', en: 'Verifying...' },
  'auth.2fa_invalid': { fr: 'Code 2FA invalide', en: 'Invalid 2FA code' },
  'auth.2fa_back': { fr: 'Retour à la connexion', en: 'Back to login' },
  'auth.google_signin': { fr: 'Continuer avec Google', en: 'Continue with Google' },
  'auth.google_failed': { fr: 'Échec de la connexion Google', en: 'Google sign-in failed' },
  'auth.passkey_signin': { fr: 'Se connecter avec Passkey', en: 'Sign in with Passkey' },
  'auth.passkey_failed': { fr: 'Échec de la connexion Passkey', en: 'Passkey login failed' },
  'auth.or': { fr: 'ou', en: 'or' },
  'auth.invalid_credentials': { fr: 'Courriel ou mot de passe invalide', en: 'Invalid email or password' },
  'auth.login_failed_generic': { fr: 'Échec de la connexion', en: 'Login failed' },
  'auth.password_min_length': { fr: 'Le mot de passe doit contenir au moins 8 caractères', en: 'Password must be at least 8 characters' },

  // ─── Auth: Sign in with Apple (#574) ───
  'auth.apple.signin': { fr: 'Continuer avec Apple', en: 'Continue with Apple' },
  'auth.apple.signup': { fr: "S'inscrire avec Apple", en: 'Sign up with Apple' },
  'auth.apple.link.button': { fr: 'Lier le compte Apple', en: 'Link Apple account' },
  'auth.apple.link.linking': { fr: 'Liaison en cours…', en: 'Linking...' },
  'auth.apple.link.success': { fr: 'Compte Apple lié avec succès.', en: 'Apple account linked successfully.' },
  'auth.apple.errors.popupBlocked': { fr: "La fenêtre contextuelle a été bloquée. Veuillez l'autoriser et réessayer.", en: 'The popup was blocked. Please allow it and try again.' },
  'auth.apple.errors.configMissing': { fr: "La connexion Apple n'est pas configurée.", en: 'Sign in with Apple is not configured.' },
  'auth.apple.errors.generic': { fr: 'Échec de la connexion Apple. Veuillez réessayer.', en: 'Apple sign-in failed. Please try again.' },
  'auth.apple.errors.emailMismatch': { fr: "Le courriel du compte Apple ne correspond pas à votre courriel Dtached.", en: 'The Apple account email does not match your Dtached account email.' },
  'auth.apple.errors.subjectConflict': { fr: 'Ce compte Apple est déjà lié à un autre compte Dtached.', en: 'This Apple account is already linked to a different Dtached account.' },
  'auth.apple.errors.providerAlreadyLinked': { fr: "Un autre fournisseur OAuth est déjà lié à votre compte. Déliez-le d'abord.", en: 'Another OAuth provider is already linked to your account. Unlink it first.' },
  'auth.apple.errors.emailNotVerified': { fr: "L'adresse courriel Apple n'est pas vérifiée.", en: 'Your Apple email is not verified.' },
  'auth.apple.errors.accountLinkRequired': { fr: 'Connectez-vous avec votre mot de passe, puis liez Apple depuis Paramètres.', en: 'Sign in with your password, then link Apple from Settings.' },
};
