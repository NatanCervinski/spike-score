import { useState } from 'react'
import type { MatchState } from '../types'
import { getMatchByCode } from '../api'

const STATUS_LABEL: Record<MatchState['status'], string> = {
  CREATED: 'Bola em jogo em breve',
  LIVE: 'Ao vivo',
  FINISHED: 'Encerrada',
}

function teamCode(name: string): string {
  return name.trim().slice(0, 3).toUpperCase() || '---'
}

export function Watch() {
  const [code, setCode] = useState('')
  const [match, setMatch] = useState<MatchState | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    setError(null)
    setLoading(true)
    try {
      setMatch(await getMatchByCode(code.trim().toUpperCase()))
    } catch {
      setMatch(null)
      setError('Esse código não bateu. São 8 caracteres — confere aí e tenta de novo.')
    } finally {
      setLoading(false)
    }
  }

  const pips = Array.from(
    { length: Math.max(1, match?.matchFormat ?? 1) },
    (_, i) => i,
  )

  return (
    <section className="page">
      <div className="page-head">
        <h2 className="page-title">Arquibancada</h2>
        <p className="page-sub">Cola o código que o organizador mandou.</p>
      </div>

      <form className="watch-form" onSubmit={handleSubmit}>
        <label className="field">
          <span className="field-label">Código da partida</span>
          <input
            className="field-input"
            value={code}
            onChange={(e) => setCode(e.target.value.toUpperCase())}
            required
            minLength={8}
            maxLength={8}
            placeholder="X7K2P9M3"
            autoComplete="off"
            spellCheck={false}
          />
        </label>
        <button type="submit" className="btn-solid" disabled={loading}>
          {loading ? '…' : 'Ver'}
        </button>
      </form>

      {error && <p className="error-note">{error}</p>}

      {match && (
        <div className="scoreband" aria-live="polite">
          <div className="scoreband-head">
            <span className={`lamp ${match.status === 'LIVE' ? 'on' : ''}`}>
              {STATUS_LABEL[match.status]}
            </span>
            <span>
              Set {match.currentSet} · melhor de {match.matchFormat}
            </span>
          </div>

          <div className="scoreband-teams">
            <div className="team-row a-side">
              <div
                className={`team-cell ${
                  match.scoreA > match.scoreB ? 'lead' : ''
                }`}
              >
                <span className="team-code">{teamCode(match.teamAName)}</span>
                <span className="team-name">{match.teamAName}</span>
                {match.servingTeam === 'A' && (
                  <span className="serve-mark">Saque</span>
                )}
              </div>
              <div className="score-cell">{match.scoreA}</div>
            </div>

            <div className="team-row b-side">
              <div
                className={`team-cell ${
                  match.scoreB > match.scoreA ? 'lead' : ''
                }`}
              >
                <span className="team-code">{teamCode(match.teamBName)}</span>
                <span className="team-name">{match.teamBName}</span>
                {match.servingTeam === 'B' && (
                  <span className="serve-mark">Saque</span>
                )}
              </div>
              <div className="score-cell">{match.scoreB}</div>
            </div>
          </div>

          <div className="scoreband-foot">
            <span>
              Sets {match.setsWonA} × {match.setsWonB}
            </span>
            <span className="set-pips" aria-hidden="true">
              {pips.map((i) => (
                <span
                  key={i}
                  className={`set-pip ${
                    i < match.setsWonA
                      ? 'won-a'
                      : i < match.setsWonA + match.setsWonB
                        ? 'won-b'
                        : ''
                  }`}
                />
              ))}
            </span>
          </div>
        </div>
      )}
    </section>
  )
}
