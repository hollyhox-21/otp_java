import { useState } from 'react'
import { useAuth } from '../auth'
import { api, ApiError } from '../api'

type Mode = 'login' | 'register'

export function Login() {
  const { login, error } = useAuth()
  const [mode, setMode] = useState<Mode>('login')
  const [loginName, setLoginName] = useState('')
  const [password, setPassword] = useState('')
  const [localError, setLocalError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function onSubmit(e: React.FormEvent) {
    e.preventDefault()
    setLocalError(null)
    setBusy(true)
    try {
      if (mode === 'register') {
        // Self-service registration creates a regular USER account.
        await api.register(loginName, password, 'USER')
      }
      await login(loginName, password)
    } catch (err) {
      setLocalError(err instanceof ApiError ? err.message : 'Ошибка соединения с сервером')
    } finally {
      setBusy(false)
    }
  }

  function switchMode(next: Mode) {
    setMode(next)
    setLocalError(null)
  }

  return (
    <div className="centered">
      <form className="card login-card" onSubmit={onSubmit}>
        <h1>OTP Admin</h1>
        <p className="muted">
          {mode === 'login' ? 'Вход в систему' : 'Регистрация пользователя'}
        </p>

        <div className="switch">
          <button
            type="button"
            className={mode === 'login' ? 'switch-btn active' : 'switch-btn'}
            onClick={() => switchMode('login')}
          >
            Вход
          </button>
          <button
            type="button"
            className={mode === 'register' ? 'switch-btn active' : 'switch-btn'}
            onClick={() => switchMode('register')}
          >
            Регистрация
          </button>
        </div>

        <label>
          Логин
          <input
            value={loginName}
            onChange={(e) => setLoginName(e.target.value)}
            autoFocus
            autoComplete="username"
          />
        </label>

        <label>
          Пароль
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
          />
        </label>

        {(localError || error) && <div className="alert error">{localError || error}</div>}

        <button type="submit" disabled={busy || !loginName || !password}>
          {busy
            ? mode === 'login'
              ? 'Вход…'
              : 'Регистрация…'
            : mode === 'login'
              ? 'Войти'
              : 'Зарегистрироваться'}
        </button>

        {mode === 'register' && (
          <p className="muted hint">Регистрируется обычный пользователь (роль USER).</p>
        )}
      </form>
    </div>
  )
}
