import { useState } from 'react'
import type { CreatedMatch } from '../types'
import { createMatch } from '../api'

function CopyButton({ value }: { value: string }) {
  const [copied, setCopied] = useState(false)

  async function copy() {
    try {
      await navigator.clipboard.writeText(value)
    } catch {
      // clipboard indisponível: o usuário seleciona manualmente
    }
    setCopied(true)
    setTimeout(() => setCopied(false), 1500)
  }

  return (
    <button type="button" className="btn-line" onClick={copy}>
      {copied ? 'Copiado' : 'Copiar'}
    </button>
  )
}

export function CreateMatch() {
  const [teamAName, setTeamAName] = useState('')
  const [teamBName, setTeamBName] = useState('')
  const [matchFormat, setMatchFormat] = useState<3 | 5>(3)
  const [created, setCreated] = useState<CreatedMatch | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    setError(null)
    setLoading(true)
    try {
      setCreated(await createMatch({ teamAName, teamBName, matchFormat }))
    } catch {
      setError('Não abriu a partida. Confere os nomes dos times e tenta de novo.')
    } finally {
      setLoading(false)
    }
  }

  if (created) {
    return (
      <section className="page" aria-live="polite">
        <div className="page-head">
          <p className="success-line">Partida no ar</p>
          <p className="page-sub">
            O código é pra quem vai assistir. O PIN é só seu — anota antes de
            sair daqui.
          </p>
        </div>

        <div className="ticket">
          <div className="ticket-row">
            <div>
              <span className="ticket-label">Código da galera</span>
              <span className="ticket-value">{created.spectatorCode}</span>
            </div>
            <CopyButton value={created.spectatorCode} />
          </div>
          <div className="ticket-row pin">
            <div>
              <span className="ticket-label">Seu PIN</span>
              <span className="ticket-value">{created.adminPin}</span>
            </div>
            <CopyButton value={created.adminPin} />
          </div>
        </div>

        <p style={{ marginTop: '1.25rem' }}>
          <button className="btn-line" onClick={() => setCreated(null)}>
            Abrir outra partida
          </button>
        </p>
      </section>
    )
  }

  return (
    <section className="page">
      <div className="page-head">
        <h2 className="page-title">Abrir partida</h2>
        <p className="page-sub">
          Leva dez segundos. Você pontua com o PIN; a galera acompanha pelo
          código.
        </p>
      </div>

      <form className="form-grid" onSubmit={handleSubmit}>
        <div className="teams-grid">
          <label>
            <span className="field-label">Time da casa</span>
            <input
              className="field-input"
              value={teamAName}
              onChange={(e) => setTeamAName(e.target.value)}
              placeholder="Rexona Ades"
              required
              maxLength={100}
            />
          </label>
          <label>
            <span className="field-label">Time visitante</span>
            <input
              className="field-input"
              value={teamBName}
              onChange={(e) => setTeamBName(e.target.value)}
              placeholder="Sesc Flamengo"
              required
              maxLength={100}
            />
          </label>
        </div>

        <div>
          <span className="field-label" id="format-label">
            Melhor de quantos?
          </span>
          <div
            className="format-blocks"
            role="group"
            aria-labelledby="format-label"
          >
            <button
              type="button"
              className={matchFormat === 3 ? 'active' : ''}
              onClick={() => setMatchFormat(3)}
            >
              3 sets
            </button>
            <button
              type="button"
              className={matchFormat === 5 ? 'active' : ''}
              onClick={() => setMatchFormat(5)}
            >
              5 sets
            </button>
          </div>
        </div>

        {error && <p className="error-note">{error}</p>}

        <button type="submit" className="btn-solid" disabled={loading}>
          {loading ? 'Abrindo…' : 'Abrir partida'}
        </button>
      </form>
    </section>
  )
}
