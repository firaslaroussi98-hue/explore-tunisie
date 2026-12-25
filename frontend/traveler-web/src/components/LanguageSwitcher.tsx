import { useTranslation } from 'react-i18next';
import { supportedLanguages } from '@/i18n';

const labels: Record<string, string> = { en: 'English', fr: 'Français', ar: 'العربية' };

export function LanguageSwitcher() {
  const { i18n } = useTranslation();

  return (
    <select
      aria-label="Language"
      className="language-switcher"
      value={i18n.language}
      onChange={(event) => void i18n.changeLanguage(event.target.value)}
    >
      {supportedLanguages.map((language) => (
        <option key={language} value={language}>
          {labels[language]}
        </option>
      ))}
    </select>
  );
}
