// ESLint: React hook qoidalari (eng ko'p uchraydigan xatolar: hook shart ichida, useEffect bog'liqliklari)
// va ishlatilmagan o'zgaruvchilar. Ishga tushirish: npm run lint
import js from '@eslint/js'
import globals from 'globals'
import reactHooks from 'eslint-plugin-react-hooks'
import react from 'eslint-plugin-react'
import reactRefresh from 'eslint-plugin-react-refresh'

export default [
  { ignores: ['dist', 'node_modules', 'shots*', 'test-results', 'playwright-report'] },
  js.configs.recommended,
  {
    files: ['**/*.{js,jsx}'],
    languageOptions: {
      ecmaVersion: 'latest',
      sourceType: 'module',
      globals: globals.browser,
      parserOptions: { ecmaFeatures: { jsx: true } },
    },
    plugins: { react, 'react-hooks': reactHooks, 'react-refresh': reactRefresh },
    rules: {
      ...reactHooks.configs.recommended.rules,
      // JSX ichida ishlatilgan komponentlar ham "ishlatilgan" hisoblansin
      'react/jsx-uses-vars': 'error',
      'react/jsx-uses-react': 'off',
      'no-unused-vars': ['error', { argsIgnorePattern: '^_', caughtErrors: 'none' }],
      'react-refresh/only-export-components': 'off',
      // t() — tarjima funksiyasi. O'zgaruvchini ham "t" deb atash uni yopib qo'yadi va sahifa yiqiladi.
      'no-restricted-syntax': ['error',
        { selector: "VariableDeclarator > Identifier.id[name='t']", message: "'t' tarjima funksiyasi: o'zgaruvchiga boshqa nom bering" },
        { selector: ":function > Identifier.params[name='t']", message: "'t' tarjima funksiyasi: parametrga boshqa nom bering" }],
    },
  },
  {
    files: ['vite.config.js', 'eslint.config.js'],
    languageOptions: { globals: globals.node },
  },
  // Brauzer testlari Node'da ishlaydi (process, Buffer)
  { files: ['e2e/**/*.js', 'playwright.config.js'], languageOptions: { globals: { ...globals.node } } },
]
