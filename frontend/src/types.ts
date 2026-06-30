export type Role = 'ADMIN' | 'USER'

export interface OtpConfig {
  codeLength: number
  ttlSeconds: number
}

export interface User {
  id: number
  login: string
  role: Role
  createdAt: string
}

export type Channel = 'SMS' | 'EMAIL' | 'TELEGRAM' | 'FILE'

/** Response of POST /api/otp/generate (the code itself is delivered, not returned). */
export interface GenerateResult {
  codeId: number
  operationId: string | null
  expiresAt: string
  requestedChannel: Channel
  deliveredVia: Channel
  fellBackToFile: boolean
  deliveryError?: string
}

/** Claims we read out of the JWT payload (no signature check client-side). */
export interface Principal {
  userId: number
  login: string
  role: Role
  exp: number
}
