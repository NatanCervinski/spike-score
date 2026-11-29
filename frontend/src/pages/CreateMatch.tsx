import { useState } from 'react'
import type { CreatedMatch } from '../types'
import { createMatch } from '../api'

export function CreateMatch() {
  const [teamAName, setTeamAName] = useState('')
  const [teamBName, setTeamBName] = useState('')
  const [matchFormat, setMatchFormat] = useState(3)
  const [created, setCreated] = useState<CreatedMatch | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    setError(null)
    setLoading(true)
    try {
      setCreated(await createMatch({ teamAName, teamBName, matchFormat }))
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Erro ao criar partida')
    } finally {
      setLoading(false)
    }
  }

  if (created) {
    return (
      <div className="card">
        <h2>Partida criada!</h2>
        <p>
          {teamAName} × {teamBName} (melhor de {matchFormat})
        </p>
        <p>
          Código de espectador: <strong>{created.spectatorCode}</strong>
        </p>
        <p>
          PIN de administrador: <strong>{created.adminPin}</strong>
        </p>
        <button onClick={() => setCreated(null)}>Criar outra partida</button>
      </div>
    )
  }

  return (
    <form className="card" onSubmit={handleSubmit}>
      <h2>Nova partida</h2>
      <label>
        Time A
        <input
          value={teamAName}
          onChange={(e) => setTeamAName(e.target.value)}
          required
          maxLength={100}
        />
      </label>
      <label>
        Time B
        <input
          value={teamBName}
          onChange={(e) => setTeamBName(e.target.value)}
          required
          maxLength={100}
        />
      </label>
      <label>
        Formato
        <select
          value={matchFormat}
          onChange={(e) => setMatchFormat(Number(e.target.value))}
        >
          <option value={3}>Melhor de 3 sets</option>
          <option value={5}>Melhor de 5 sets</option>
        </select>
      </label>
      {error && <p className="error">{error}</p>}
      <button type="submit" disabled={loading}>
        {loading ? 'Criando…' : 'Criar partida'}
      </button>
    </form>
  )
}
