/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      fontFamily: {
        sans: ['Inter', 'system-ui', 'sans-serif'],
        display: ['"Plus Jakarta Sans"', 'Inter', 'sans-serif'],
        manrope: ['Manrope', 'Inter', 'sans-serif'],
      },
      colors: {
        canvas: 'var(--bg-canvas)',
        surface: 'var(--bg-surface)',
        well: 'var(--bg-well)',
        obsidian: {
          DEFAULT: '#363D4E',
          hover: '#252B38',
        },
        ink: {
          DEFAULT: '#1E2432',
          secondary: '#525E72',
          muted: '#5E6B80',
        },
        subtlePill: '#DFE5EF',
      },
      boxShadow: {
        frame: 'var(--shadow-frame)',
        soft: 'var(--shadow-card)',
        lift: 'var(--shadow-lift)',
      },
      borderRadius: {
        frame: 'var(--radius-frame)',
        panel: 'var(--radius-panel)',
        card: 'var(--radius-card)',
      },
    },
  },
  plugins: [],
};
