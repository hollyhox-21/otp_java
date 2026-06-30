import { useAuth } from './auth'
import { Login } from './components/Login'
import { Dashboard } from './components/Dashboard'

export default function App() {
  const { principal } = useAuth()
  return principal ? <Dashboard /> : <Login />
}
