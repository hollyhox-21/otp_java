import { useState } from 'react'
import { useAuth } from '../auth'
import { ConfigPanel } from './ConfigPanel'
import { UsersTable } from './UsersTable'
import { OtpGenerate } from './OtpGenerate'
import { OtpValidate } from './OtpValidate'

type Tab = 'admin' | 'otp'

export function Dashboard() {
  const { principal, logout } = useAuth()
  const isAdmin = principal?.role === 'ADMIN'
  // Non-admins land directly on OTP operations and never see the admin tab.
  const [tab, setTab] = useState<Tab>(isAdmin ? 'admin' : 'otp')

  return (
    <div className="app">
      <header className="topbar">
        <div className="brand">{isAdmin ? 'OTP Admin' : 'OTP'}</div>
        <div className="topbar-right">
          <span className="muted">
            {principal?.login} · <span className="badge">{principal?.role}</span>
          </span>
          <button className="ghost" onClick={logout}>
            Выйти
          </button>
        </div>
      </header>

      {isAdmin && (
        <nav className="tabs">
          <button
            className={tab === 'admin' ? 'tab active' : 'tab'}
            onClick={() => setTab('admin')}
          >
            Администрирование
          </button>
          <button className={tab === 'otp' ? 'tab active' : 'tab'} onClick={() => setTab('otp')}>
            OTP-операции
          </button>
        </nav>
      )}

      <main className="content">
        {isAdmin && tab === 'admin' ? (
          <>
            <ConfigPanel />
            <UsersTable />
          </>
        ) : (
          <>
            <OtpGenerate />
            <OtpValidate />
          </>
        )}
      </main>
    </div>
  )
}
