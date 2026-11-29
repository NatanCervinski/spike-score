import { useState } from 'react'
import type { MatchState } from '../types'
import { getMatchByCode } from '../api'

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
      setError('Partida não encontrada para esse código.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="card">
      <form onSubmit={handleSubmit}>
        <h2>Acompanhar partida</h2>
        <label>
          Código de espectador
          <input
            value={code}
            onChange={(e) => setCode(e.target.value)}
            required
            maxLength={8}
            placeholder="Ex.: X7K2P9M3"
          />
        </label>
        <button type="submit" disabled={loading}>
          {loading ? 'Buscando…' : 'Ver placar'}
        </button>
      </form>

      {error && <p className="error">{error}</p>}

      {match && (
        <div className="scoreboard">
          <h3>
            {match.teamAName} × {match.teamBName}
          </h3>
          <p>Status: {match.status}</p>
          <p>
            Set {match.currentSet} — {match.scoreA} × {match.scoreB}
          </p>
          <p>
            Sets: {match.setsWonA} × {match.setsWonB} (melhor de{' '}
            {match.matchFormat})
          </p>
          {match.servingTeam && <p>Saque: time {match.servingTeam}</p>}
        </div>
      )}
    </div>
  )
}
