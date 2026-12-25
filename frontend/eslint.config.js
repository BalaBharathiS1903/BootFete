import hooks from 'eslint-plugin-react-hooks';
import js from '@eslint/js';
import react from 'eslint-plugin-react';
import globals from 'globals';
export default [{
  files: ['src/**/*.{js,jsx}', 'otp-ui/Login.jsx'],
  languageOptions: { globals: {...globals.browser, ...globals.serviceworker}, parserOptions: {ecmaFeatures:{jsx:true}} },
  plugins: { react, 'react-hooks':hooks },
  rules: {...js.configs.recommended.rules, ...hooks.configs.recommended.rules, 'react/jsx-uses-vars':'error', 'react/jsx-no-undef':'error',
    'no-unused-vars':['warn',{args:'none',caughtErrors:'none'}]}
}];
