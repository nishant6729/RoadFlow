/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        navy: { DEFAULT: '#14243A', 800: '#1B3049', 900: '#0F1B2C' },
        slateblue: '#344B68',
        teal: { DEFAULT: '#14B8A6', dark: '#0D9488' },
        ink: '#F7F9FC',
      },
      fontFamily: {
        sans: ['Inter', 'ui-sans-serif', 'system-ui', 'sans-serif'],
      },
      boxShadow: {
        card: '0 1px 3px rgba(20,36,58,0.08), 0 1px 2px rgba(20,36,58,0.05)',
        pop: '0 10px 30px rgba(20,36,58,0.18)',
      },
    },
  },
  plugins: [],
}
