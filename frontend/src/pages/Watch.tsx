import { useState } from 'react'
import type { MatchState } from '../types'
import { getMatchByCode } from '../api'
import { VolleyballIcon } from '../components/VolleyballIcon'

const STATUS_LABEL: Record<MatchState['status'], string> = {
  CREATED: 'Agendada',
  LIVE: 'Ao vivo',
  FINISHED: 'Encerrada',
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
      setError('Código não encontrado. Confira os 8 caracteres e tente de novo.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="card">
      <form className="watch-form" onSubmit={handleSubmit}>
        <label className="field">
          <span>Código da partida</span>
          <input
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
        <div className="field">
          <span aria-hidden="true">&nbsp;</span>
          <button type="submit" className="btn-primary" disabled={loading}>
            {loading ? '…' : 'Ver placar'}
          </button>
        </div>
      </form>

      {error && <p className="error-note">{error}</p>}

      {match && (
        <section className="scoreboard" aria-live="polite">
          <div className="scoreboard-meta">
            <span className={`status-pill ${match.status.toLowerCase()}`}>
              {STATUS_LABEL[match.status]}
            </span>
            <span className="set-info">
              Set atual: {match.currentSet} · melhor de {match.matchFormat}
            </span>
          </div>

          <div className="team-row">
            <span className="team-name">
              {match.servingTeam === 'A' && (
                <span className="serve-dot" title="Saque do time A">
                  <VolleyballIcon size={16} />
                </span>
              )}
              {match.teamAName}
            </span>
            <span className="team-score">{match.scoreA}</span>
          </div>

          <div className="team-row">
            <span className="team-name">
              {match.servingTeam === 'B' && (
                <span className="serve-dot" title="Saque do time B">
                  <VolleyballIcon size={16} />
                </span>
              )}
              {match.teamBName}
            </span>
            <span className="team-score">{match.scoreB}</span>
          </div>

          <p className="sets-line">
            Sets: {match.setsWonA} × {match.setsWonB}
          </p>
        </section>
      )}
    </div>
  )
}
