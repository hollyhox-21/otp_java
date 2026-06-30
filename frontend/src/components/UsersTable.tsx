import { useEffect, useState } from 'react'
import { api, ApiError } from '../api'
import type { User } from '../types'

export function UsersTable() {
  const [users, setUsers] = useState<User[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [deletingId, setDeletingId] = useState<number | null>(null)

  async function load() {
    setLoading(true)
    setError(null)
    try {
      setUsers(await api.listUsers())
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Не удалось загрузить пользователей')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void load()
  }, [])

  async function onDelete(user: User) {
    if (!confirm(`Удалить пользователя «${user.login}» и все его OTP-коды?`)) return
    setDeletingId(user.id)
    setError(null)
    try {
      await api.deleteUser(user.id)
      setUsers((prev) => prev.filter((u) => u.id !== user.id))
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Не удалось удалить пользователя')
    } finally {
      setDeletingId(null)
    }
  }

  function fmt(iso: string): string {
    const d = new Date(iso)
    return isNaN(d.getTime()) ? iso : d.toLocaleString()
  }

  return (
    <section className="card">
      <div className="section-head">
        <h2>Пользователи</h2>
        <button className="ghost" onClick={load} disabled={loading}>
          Обновить
        </button>
      </div>
      <p className="muted">Список не включает администраторов.</p>

      {error && <div className="alert error">{error}</div>}

      {loading ? (
        <div className="muted">Загрузка…</div>
      ) : users.length === 0 ? (
        <div className="muted empty">Пользователей пока нет.</div>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>ID</th>
                <th>Логин</th>
                <th>Роль</th>
                <th>Создан</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id}>
                  <td>{u.id}</td>
                  <td>{u.login}</td>
                  <td>
                    <span className="badge">{u.role}</span>
                  </td>
                  <td className="muted">{fmt(u.createdAt)}</td>
                  <td className="row-actions">
                    <button
                      className="danger"
                      onClick={() => onDelete(u)}
                      disabled={deletingId === u.id}
                    >
                      {deletingId === u.id ? 'Удаление…' : 'Удалить'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
