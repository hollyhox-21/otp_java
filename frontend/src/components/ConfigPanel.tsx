import { useEffect, useState } from 'react'
import { api, ApiError } from '../api'

export function ConfigPanel() {
  const [codeLength, setCodeLength] = useState('')
  const [ttlSeconds, setTtlSeconds] = useState('')
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [saved, setSaved] = useState(false)

  async function load() {
    setLoading(true)
    setError(null)
    try {
      const cfg = await api.getConfig()
      setCodeLength(String(cfg.codeLength))
      setTtlSeconds(String(cfg.ttlSeconds))
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Не удалось загрузить конфигурацию')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    void load()
  }, [])

  async function onSave(e: React.FormEvent) {
    e.preventDefault()
    setSaving(true)
    setError(null)
    setSaved(false)
    try {
      const cfg = await api.updateConfig(Number(codeLength), Number(ttlSeconds))
      setCodeLength(String(cfg.codeLength))
      setTtlSeconds(String(cfg.ttlSeconds))
      setSaved(true)
      setTimeout(() => setSaved(false), 2500)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Не удалось сохранить')
    } finally {
      setSaving(false)
    }
  }

  return (
    <section className="card">
      <h2>Конфигурация OTP</h2>
      <p className="muted">Длина кода и время жизни применяются ко всем новым кодам.</p>

      {loading ? (
        <div className="muted">Загрузка…</div>
      ) : (
        <form className="config-form" onSubmit={onSave}>
          <label>
            Длина кода (цифр)
            <input
              type="number"
              min={4}
              max={10}
              value={codeLength}
              onChange={(e) => setCodeLength(e.target.value)}
            />
            <small className="muted">от 4 до 10</small>
          </label>

          <label>
            Время жизни (секунд)
            <input
              type="number"
              min={1}
              value={ttlSeconds}
              onChange={(e) => setTtlSeconds(e.target.value)}
            />
            <small className="muted">больше 0</small>
          </label>

          <div className="form-actions">
            <button type="submit" disabled={saving || !codeLength || !ttlSeconds}>
              {saving ? 'Сохранение…' : 'Сохранить'}
            </button>
            <button type="button" className="ghost" onClick={load} disabled={saving}>
              Сбросить
            </button>
            {saved && <span className="alert success inline">Сохранено</span>}
          </div>
        </form>
      )}

      {error && <div className="alert error">{error}</div>}
    </section>
  )
}
