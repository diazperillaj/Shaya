import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import App from './App.tsx'
import { TableViewsProvider } from './features/preferences/TableViewsProvider'
import { AuthProvider } from './features/auth/AuthContext'


createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <AuthProvider>
      <TableViewsProvider>
        <App />
      </TableViewsProvider>
    </AuthProvider>
  </StrictMode>,
)
