/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      fontFamily: {
        sans: ['Inter', 'system-ui', 'sans-serif'],
        display: ['"Plus Jakarta Sans"', 'Inter', 'sans-serif'],
        manrope: ['Manrope', 'Inter', 'sans-serif']
      },
      colors: {
        offwhite: '#E6EEF6',
        surface: '#F7FAFD',
        ink: '#1E293B',
        muted: '#64748B',
        emeraldBrand: '#1E293B',
        pastel: {
          purple: '#DCE8F7',
          purpleStrong: '#1E293B',
          cyan: '#E0F2FE',
          orange: '#E2E8F0',
          yellow: '#EFF6FF'
        }
      },
      boxShadow: {
        soft: '0 12px 32px -8px rgba(17, 17, 17, 0.08)'
      }
    }
  },
  plugins: []
};
