import { useState } from 'react'
import { api, ApiError } from '../api'

type Outcome = { ok: true } | { ok: false; message: string } | null

export function OtpValidate() {
  const [operationId, setOperationId] = useState('')
  const [code, setCode] = useState('')
  const [busy, setBusy] = useState(false)
  const [outcome, setOutcome] = useState<Outcome>(null)

  async function onSubmit(e: React.FormEvent) {
    e.preventDefault()
    setOutcome(null)
    setBusy(true)
    try {
      await api.validateOtp(operationId, code)
      setOutcome({ ok: true })
    } catch (err) {
      setOutcome({
        ok: false,
        message: err instanceof ApiError ? err.message : 'Не удалось проверить код',
      })
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="card">
      <h2>Проверка кода</h2>
      <p className="muted">Введите код, полученный по одному из каналов.</p>

      <form className="config-form" onSubmit={onSubmit}>
        <label>
          Идентификатор операции
          <input
            value={operationId}
            onChange={(e) => setOperationId(e.target.value)}
            placeholder="например, payment-42"
          />
          <small className="muted">
            необязательно (если код выпускался с операцией — укажите ту же)
          </small>
        </label>

        <label>
          Код
          <input value={code} onChange={(e) => setCode(e.target.value)} placeholder="123456" />
          <small className="muted">&nbsp;</small>
        </label>

        <div className="form-actions">
          <button type="submit" disabled={busy || !code}>
            {busy ? 'Проверка…' : 'Проверить'}
          </button>
        </div>
      </form>

      {outcome?.ok && <div className="alert success">✓ Код подтверждён (VALID)</div>}
      {outcome && !outcome.ok && <div className="alert error">{outcome.message}</div>}
    </section>
  )
}
