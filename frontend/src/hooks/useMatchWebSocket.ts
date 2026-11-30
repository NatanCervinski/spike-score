import { useEffect, useRef, useState } from 'react'
import type { MatchState } from '../types'

const WS_URL: string = import.meta.env.VITE_WS_URL ?? ''

const RECONNECT_BASE_MS = 1000
const RECONNECT_CAP_MS = 30000

/**
 * Mantém um WebSocket com o canal da partida: entrega cada mensagem (estado
 * completo) em `onState` e expõe o estado do canal. Reconecta sozinho com
 * backoff exponencial + jitter; sem VITE_WS_URL fica desligado (a tela cai
 * no polling REST).
 */
export function useMatchWebSocket(
  spectatorCode: string | null,
  onState: (state: MatchState) => void,
): { connected: boolean; enabled: boolean } {
  const [connected, setConnected] = useState(false)
  const onStateRef = useRef(onState)

  useEffect(() => {
    onStateRef.current = onState
  }, [onState])

  useEffect(() => {
    if (!WS_URL || !spectatorCode) return

    let ws: WebSocket | null = null
    let reconnectTimeout: ReturnType<typeof setTimeout>
    let attempts = 0
    let closed = false

    function connect() {
      if (closed) return

      ws = new WebSocket(`${WS_URL}?spectatorCode=${spectatorCode}`)

      ws.onopen = () => {
        attempts = 0
        setConnected(true)
      }

      ws.onmessage = (event) => {
        try {
          onStateRef.current(JSON.parse(event.data) as MatchState)
        } catch {
          // mensagem malformada: ignora — a próxima traz o estado completo
        }
      }

      ws.onclose = () => {
        setConnected(false)
        if (!closed) {
          const base = Math.min(RECONNECT_BASE_MS * 2 ** attempts, RECONNECT_CAP_MS)
          const delay = base / 2 + Math.random() * (base / 2)
          attempts++
          reconnectTimeout = setTimeout(connect, delay)
        }
      }

      ws.onerror = () => {
        ws?.close()
      }
    }

    connect()

    return () => {
      closed = true
      clearTimeout(reconnectTimeout)
      ws?.close()
    }
  }, [spectatorCode])

  // derivado: sem canal ativo o estado interno não interessa; o onclose do
  // socket (cleanup incluso) é quem zera `connected` de fato
  const active = WS_URL !== '' && spectatorCode !== null
  return { connected: active && connected, enabled: WS_URL !== '' }
}
