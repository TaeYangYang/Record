/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{vue,ts}'],
  theme: {
    extend: {
      colors: {
        // 메인 색상: 우윳빛이 도는 연한 연두색
        leaf: {
          50: '#f7fbf1',
          100: '#eef6e2',
          200: '#dcedc4',
          300: '#c6e1a0',
          400: '#aacf78',
          500: '#8cb956',
          600: '#6e9a3e',
          700: '#557832',
          800: '#445f2b',
          900: '#3a5027'
        }
      }
    }
  },
  plugins: []
}
