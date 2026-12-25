/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        primary: {
          50: '#e8f5fa',
          100: '#d1ebf5',
          200: '#a3d7eb',
          300: '#69bcdf',
          400: '#3a9cd1',
          500: '#1a85c1',
          600: '#0b6e99',
          700: '#0a5677',
          800: '#0c4963',
          900: '#0d3d52',
          950: '#082735',
        },
        slate: {
          50: '#f7f9fb',
          100: '#eef2f6',
          200: '#dce3ec',
          300: '#b8c5d6',
          400: '#8b9ab0',
          500: '#5a6b86',
          600: '#445672',
          700: '#384860',
          800: '#303e52',
          900: '#2a3446',
          950: '#14203a',
        },
      },
      fontFamily: {
        sans: ['system-ui', '-apple-system', 'Segoe UI', 'Roboto', 'Helvetica Neue', 'Arial', 'sans-serif'],
      },
      borderRadius: {
        'xl': '12px',
        '2xl': '16px',
      },
      boxShadow: {
        'soft': '0 1px 3px rgba(16, 24, 40, 0.08), 0 1px 2px rgba(16, 24, 40, 0.04)',
        'card': '0 2px 8px rgba(16, 24, 40, 0.06), 0 1px 3px rgba(16, 24, 40, 0.04)',
        'card-hover': '0 8px 24px rgba(16, 24, 40, 0.1), 0 4px 12px rgba(16, 24, 40, 0.06)',
      },
      spacing: {
        'space': '16px',
      },
      maxWidth: {
        'container': '1120px',
      },
    },
  },
  plugins: [],
}