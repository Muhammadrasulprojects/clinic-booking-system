import React from 'react'
import ReactDOM from 'react-dom/client'
import { BrowserRouter } from 'react-router-dom'
import { AuthProvider } from './auth/AuthContext.jsx'
import { LangProvider } from './i18n/LangContext.jsx'
import App from './App.jsx'
import { installErrorReporting } from './utils/errorReport.js'

export default function start() {
  installErrorReporting()
  ReactDOM.createRoot(document.getElementById('root')).render(
    <React.StrictMode>
      <BrowserRouter>
        <AuthProvider>
          <LangProvider>
            <App />
          </LangProvider>
        </AuthProvider>
      </BrowserRouter>
    </React.StrictMode>,
  )
}
