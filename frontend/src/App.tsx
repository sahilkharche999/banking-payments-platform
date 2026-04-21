import { BrowserRouter, NavLink, Route, Routes, useNavigate } from 'react-router-dom'
import Dashboard from './pages/Dashboard'
import Accounts from './pages/Accounts'
import Transactions from './pages/Transactions'
import ScheduledTransfers from './pages/ScheduledTransfers'
import Login from './pages/Login'
import Register from './pages/Register'
import ProtectedRoute from './components/ProtectedRoute'
import { AuthProvider, useAuth } from './context/AuthContext'

function NavBar() {
  const { isAuthenticated, email, logout } = useAuth()
  const navigate = useNavigate()

  if (!isAuthenticated) return null

  return (
    <nav className="bg-blue-700 text-white px-6 py-4 shadow-lg">
      <div className="max-w-7xl mx-auto flex items-center gap-8">
        <span className="text-xl font-bold tracking-tight">PayLedger</span>
        <NavLink to="/" end className={({ isActive }) =>
          `text-sm font-medium transition-opacity ${isActive ? 'opacity-100 underline underline-offset-4' : 'opacity-75 hover:opacity-100'}`}>
          Dashboard
        </NavLink>
        <NavLink to="/accounts" className={({ isActive }) =>
          `text-sm font-medium transition-opacity ${isActive ? 'opacity-100 underline underline-offset-4' : 'opacity-75 hover:opacity-100'}`}>
          Accounts
        </NavLink>
        <NavLink to="/transactions" className={({ isActive }) =>
          `text-sm font-medium transition-opacity ${isActive ? 'opacity-100 underline underline-offset-4' : 'opacity-75 hover:opacity-100'}`}>
          Transactions
        </NavLink>
        <NavLink to="/scheduled" className={({ isActive }) =>
          `text-sm font-medium transition-opacity ${isActive ? 'opacity-100 underline underline-offset-4' : 'opacity-75 hover:opacity-100'}`}>
          Scheduled
        </NavLink>
        <div className="ml-auto flex items-center gap-4">
          <span className="text-sm opacity-75">{email}</span>
          <button
            onClick={() => { logout(); navigate('/login') }}
            className="text-sm bg-white/10 hover:bg-white/20 px-3 py-1 rounded-lg transition-colors"
          >
            Sign out
          </button>
        </div>
      </div>
    </nav>
  )
}

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <div className="min-h-screen flex flex-col">
          <NavBar />
          <main className="flex-1 max-w-7xl mx-auto w-full px-6 py-8">
            <Routes>
              <Route path="/login" element={<Login />} />
              <Route path="/register" element={<Register />} />
              <Route path="/" element={<ProtectedRoute><Dashboard /></ProtectedRoute>} />
              <Route path="/accounts" element={<ProtectedRoute><Accounts /></ProtectedRoute>} />
              <Route path="/transactions" element={<ProtectedRoute><Transactions /></ProtectedRoute>} />
              <Route path="/scheduled" element={<ProtectedRoute><ScheduledTransfers /></ProtectedRoute>} />
            </Routes>
          </main>
        </div>
      </AuthProvider>
    </BrowserRouter>
  )
}
