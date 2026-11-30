import { useState } from 'react'
import type { MatchState } from '../types'
import { callTimeout, openControlSession, scorePoint, startMatch, undoLast } from '../api'


export function ControlPanel() {
  const [code, setCode] = useState('')
  const [pin, setPin] = useState('')
  const [session, setSession] = useState<{ id: number; pin: string } | null>(null)
  const [match, setMatch] = useState<MatchState | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  async function open(event: React.FormEvent) {
    event.preventDefault()
    setError(null)
    setBusy(true)
    try {
      const state = await openControlSession(code.trim().toUpperCase(), pin)
      setSession({ id: state.id, pin })
      setMatch(state)
    } catch {
      setError('Não abriu o painel. Confere o código da partida e o PIN.')
    } finally {
      setBusy(false)
    }
  }

  async function act(action: () => Promise<MatchState>) {
    if (!session) return
    setError(null)
    setBusy(true)
    try {
      setMatch(await action())
    } catch (e) {
      setError(
        e instanceof Error && e.message.includes('409')
          ? 'A operação não vale agora (partida fora do ar, cota esgotada ou nada a desfazer).'
          : 'Deu ruim na operação. Tenta de novo.',
      )
    } finally {
      setBusy(false)
    }
  }

  if (!session) {
    return (
      <section className="page">
        <div className="page-head">
          <h2 className="page-title">Painel do árbitro</h2>
          <p className="page-sub">
            Entra com o código da partida e o seu PIN para pontuar, pedir tempo
            e desfazer o último lance.
          </p>
        </div>

        <form className="form-grid" onSubmit={open}>
          <div className="teams-grid">
            <label>
              <span className="field-label">Código da partida</span>
              <input
                className="field-input"
                value={code}
                onChange={(e) => setCode(e.target.value.toUpperCase())}
                required
                maxLength={8}
                placeholder="X7K2P9M3"
                autoComplete="off"
                spellCheck={false}
              />
            </label>
            <label>
              <span className="field-label">Seu PIN</span>
              <input
                className="field-input"
                value={pin}
                onChange={(e) => setPin(e.target.value)}
                required
                maxLength={6}
                inputMode="numeric"
                placeholder="123456"
              />
            </label>
          </div>
          {error && <p className="error-note">{error}</p>}
          <button type="submit" className="btn-solid" disabled={busy}>
            {busy ? 'Abrindo…' : 'Abrir painel'}
          </button>
        </form>
      </section>
    )
  }

  const timeoutsLeft = (used: number) => Math.max(0, 2 - used)

  return (
    <section className="page">
      <div className="page-head">
        <h2 className="page-title">{match?.teamAName ?? 'Painel'}</h2>
        {match && (
          <p className="page-sub">
            vs {match.teamBName} · set {match.currentSet} · melhor de{' '}
            {match.matchFormat}
          </p>
        )}
      </div>

      {match && (
        <div className="scoreband" style={{ marginBottom: '1.25rem' }}>
          <div className="scoreband-head">
            <span className={`lamp ${match.status === 'LIVE' ? 'on' : ''}`}>
              {match.status === 'LIVE'
                ? 'Ao vivo'
                : match.status === 'FINISHED'
                  ? 'Encerrada'
                  : 'Aguardando início'}
            </span>
            <span>
              Sets {match.setsWonA} × {match.setsWonB}
            </span>
          </div>
          <div className="scoreband-teams">
            <div className="team-row a-side">
              <div className="team-cell">
                <span className="team-name">{match.teamAName}</span>
                {match.servingTeam === 'A' && (
                  <span className="serve-mark">Saque</span>
                )}
              </div>
              <div className="score-cell">{match.scoreA}</div>
            </div>
            <div className="team-row b-side">
              <div className="team-cell">
                <span className="team-name">{match.teamBName}</span>
                {match.servingTeam === 'B' && (
                  <span className="serve-mark">Saque</span>
                )}
              </div>
              <div className="score-cell">{match.scoreB}</div>
            </div>
          </div>
        </div>
      )}

      {match?.status === 'CREATED' ? (
        <div className="control-grid">
          <button
            className="btn-solid"
            style={{ gridColumn: '1 / -1' }}
            disabled={busy}
            onClick={() => act(() => startMatch(session.id, session.pin))}
          >
            Iniciar partida
          </button>
        </div>
      ) : (
        <div className="control-grid">
          <button
            className="btn-point"
            disabled={busy || match?.status !== 'LIVE'}
            onClick={() => act(() => scorePoint(session.id, session.pin, 'A'))}
          >
            Ponto · {match?.teamAName ?? 'A'}
          </button>
          <button
            className="btn-point"
            disabled={busy || match?.status !== 'LIVE'}
            onClick={() => act(() => scorePoint(session.id, session.pin, 'B'))}
          >
            Ponto · {match?.teamBName ?? 'B'}
          </button>
          <button
            className="btn-line"
            disabled={busy || match?.status !== 'LIVE'}
            onClick={() => act(() => callTimeout(session.id, session.pin, 'A'))}
          >
            Timeout A ({timeoutsLeft(match?.timeoutsA ?? 0)} restantes)
          </button>
          <button
            className="btn-line"
            disabled={busy || match?.status !== 'LIVE'}
            onClick={() => act(() => callTimeout(session.id, session.pin, 'B'))}
          >
            Timeout B ({timeoutsLeft(match?.timeoutsB ?? 0)} restantes)
          </button>
          <button
            className="btn-line"
            disabled={busy}
            onClick={() => act(() => undoLast(session.id, session.pin))}
          >
            Desfazer último lance
          </button>
        </div>
      )}

      {error && <p className="error-note">{error}</p>}

      <p style={{ marginTop: '1.25rem' }}>
        <button className="btn-line" onClick={() => setSession(null)}>
          Sair do painel
        </button>
      </p>
    </section>
  )
}
