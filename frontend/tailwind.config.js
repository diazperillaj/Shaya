/** @type {import('tailwindcss').Config} */
import plugin from 'tailwindcss/plugin'
import { themeColors, themeVariables } from './tailwind.theme.js'

export default {
  darkMode: 'class',
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    // Cada papel lee su variable: el modo oscuro cambia fondos, textos y bordes por separado
    colors: themeColors.base,
    backgroundColor: themeColors.bg,
    gradientColorStops: themeColors.bg,
    textColor: themeColors.text,
    placeholderColor: themeColors.text,
    borderColor: themeColors.border,
    ringColor: { ...themeColors.border, DEFAULT: 'rgb(var(--border-emerald-600) / 0.5)' },
    outlineColor: themeColors.border,
    extend: {
      fontFamily: {
        sans: ['Roboto', 'system-ui', '-apple-system', 'Segoe UI', 'sans-serif'],
      },
      transitionTimingFunction: {
        // Salida rápida: la respuesta se ve de inmediato
        out: 'cubic-bezier(0.23, 1, 0.32, 1)',
      },
      keyframes: {
        fadeIn: { from: { opacity: '0' }, to: { opacity: '1' } },
        // Barra de «actualizando»: un tramo que cruza de lado a lado
        progress: { from: { transform: 'translateX(-100%)' }, to: { transform: 'translateX(300%)' } },
        slideUp: {
          from: { opacity: '0', transform: 'translateY(8px) scale(0.98)' },
          to: { opacity: '1', transform: 'translateY(0) scale(1)' },
        },
        // Sin `to`: termina en el estado propio de la card
        cardIn: { from: { opacity: '0', transform: 'translateY(8px) scale(0.96)' } },
      },
      animation: {
        fadeIn: 'fadeIn 150ms cubic-bezier(0.23, 1, 0.32, 1)',
        progress: 'progress 1.1s cubic-bezier(0.65, 0, 0.35, 1) infinite',
        slideUp: 'slideUp 220ms cubic-bezier(0.23, 1, 0.32, 1)',
        // `backwards`: con retraso (entrada escalonada), espera ya invisible
        cardIn: 'cardIn 220ms cubic-bezier(0.23, 1, 0.32, 1) backwards',
      },
    },
  },
  plugins: [
    plugin(({ addBase }) => {
      addBase({
        ':root': themeVariables.light,
        '.dark': themeVariables.dark,
      })
    }),
  ],
}
