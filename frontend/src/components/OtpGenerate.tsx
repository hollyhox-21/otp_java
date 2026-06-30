import { useState } from 'react'
import { api, ApiError } from '../api'
import type { Channel, GenerateResult } from '../types'

const CHANNELS: Channel[] = ['FILE', 'EMAIL', 'SMS', 'TELEGRAM']

const RECIPIENT_LABEL: Record<Channel, string> = {
  FILE: 'Получатель не требуется',
  EMAIL: 'Email получателя',
  SMS: 'Телефон получателя',
  TELEGRAM: 'chat_id получателя',
}

// Where the user should look for the delivered code, per channel.
const WHERE_TO_FIND: Record<Channel, string> = {
  FILE: 'Код записан в файл otp-codes.txt в корне проекта.',
  EMAIL: 'Код отправлен на почту (эмулятор GreenMail: http://localhost:8081).',
  SMS: 'Код отправлен по SMS (консоль SMPPSim: http://localhost:8088).',
  TELEGRAM: 'Код отправлен в Telegram указанному chat_id.',
}

export function OtpGenerate() {
  const [operationId, setOperationId] = useState('')
  const [channel, setChannel] = useState<Channel>('FILE')
  const [recipient, setRecipient] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [result, setResult] = useState<GenerateResult | null>(null)

  const needsRecipient = channel !== 'FILE'

  async function onSubmit(e: React.FormEvent) {
    e.preventDefault()
    setError(null)
    setResult(null)
    setBusy(true)
    try {
      setResult(await api.generateOtp(operationId, channel, recipient))
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Не удалось сгенерировать код')
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="card">
      <h2>Генерация кода</h2>
      <p className="muted">Код привязывается к операции и рассылается по выбранному каналу.</p>

      <form className="config-form" onSubmit={onSubmit}>
        <label>
          Идентификатор операции
          <input
            value={operationId}
            onChange={(e) => setOperationId(e.target.value)}
            placeholder="например, payment-42"
          />
          <small className="muted">необязательно</small>
        </label>

        <label>
          Канал доставки
          <select value={channel} onChange={(e) => setChannel(e.target.value as Channel)}>
            {CHANNELS.map((c) => (
              <option key={c} value={c}>
                {c}
              </option>
            ))}
          </select>
          <small className="muted">&nbsp;</small>
        </label>

        <label style={{ gridColumn: '1 / -1' }}>
          {RECIPIENT_LABEL[channel]}
          <input
            value={recipient}
            onChange={(e) => setRecipient(e.target.value)}
            disabled={!needsRecipient}
            placeholder={needsRecipient ? '' : '— для канала FILE не нужен'}
          />
        </label>

        <div className="form-actions">
          <button type="submit" disabled={busy || (needsRecipient && !recipient)}>
            {busy ? 'Генерация…' : 'Сгенерировать'}
          </button>
        </div>
      </form>

      {error && <div className="alert error">{error}</div>}

      {result && (
        <div className={`alert ${result.fellBackToFile ? 'warn' : 'success'} result-box`}>
          <div>
            Код <b>#{result.codeId}</b> создан
            {result.operationId ? (
              <>
                {' '}
                для операции <b>{result.operationId}</b>
              </>
            ) : null}
            .
          </div>
          <div>
            Канал: запрошен <b>{result.requestedChannel}</b>, доставлен через{' '}
            <b>{result.deliveredVia}</b>.
          </div>
          {result.fellBackToFile && (
            <div>
              ⚠️ Основной канал недоступен{result.deliveryError ? `: ${result.deliveryError}` : ''} —
              код записан в файл.
            </div>
          )}
          <div className="muted">{WHERE_TO_FIND[result.deliveredVia]}</div>
          <div className="muted">Действует до: {new Date(result.expiresAt).toLocaleString()}</div>
        </div>
      )}
    </section>
  )
}
