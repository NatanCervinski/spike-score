import { useState } from 'react'
import type { CreatedMatch } from '../types'
import { createMatch } from '../api'

function CopyButton({ value }: { value: string }) {
  const [copied, setCopied] = useState(false)

  async function copy() {
    try {
      await navigator.clipboard.writeText(value)
    } catch {
      // clipboard indisponível (http não-localhost): ignora silenciosamente
    }
    setCopied(true)
    setTimeout(() => setCopied(false), 1500)
  }

  return (
    <button type="button" className="copy-btn" onClick={copy}>
      {copied ? 'Copiado!' : 'Copiar'}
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
    } catch (e) {
      setError(
        e instanceof Error && e.message
          ? 'Não foi possível criar a partida. Verifique os dados e tente de novo.'
          : 'Não foi possível criar a partida.',
      )
    } finally {
      setLoading(false)
    }
  }

  if (created) {
    return (
      <section className="card" aria-live="polite">
        <p className="create-success">Partida criada!</p>
        <p style={{ textAlign: 'center', color: 'var(--text-dim)' }}>
          Compartilhe o código com quem vai assistir e guarde o PIN para
          controlar a partida.
        </p>

        <div className="credentials">
          <div className="credential">
            <div>
              <span className="credential-label">Código do espectador</span>
              <span className="credential-value">{created.spectatorCode}</span>
            </div>
            <CopyButton value={created.spectatorCode} />
          </div>
          <div className="credential pin">
            <div>
              <span className="credential-label">PIN de administrador</span>
              <span className="credential-value">{created.adminPin}</span>
            </div>
            <CopyButton value={created.adminPin} />
          </div>
        </div>

        <button className="btn-ghost" onClick={() => setCreated(null)}>
          Criar outra partida
        </button>
      </section>
    )
  }

  return (
    <form className="card" onSubmit={handleSubmit}>
      <h2>Nova partida</h2>

      <div className="teams-grid">
        <label className="field">
          <span>Time A</span>
          <input
            value={teamAName}
            onChange={(e) => setTeamAName(e.target.value)}
            placeholder="Ex.: Rexona Ades"
            required
            maxLength={100}
          />
        </label>
        <label className="field">
          <span>Time B</span>
          <input
            value={teamBName}
            onChange={(e) => setTeamBName(e.target.value)}
            placeholder="Ex.: Sesc Flamengo"
            required
            maxLength={100}
          />
        </label>
      </div>

      <div className="field">
        <span>Formato</span>
        <div className="format-pills" role="group" aria-label="Formato da partida">
          <button
            type="button"
            className={matchFormat === 3 ? 'active' : ''}
            onClick={() => setMatchFormat(3)}
          >
            Melhor de 3
          </button>
          <button
            type="button"
            className={matchFormat === 5 ? 'active' : ''}
            onClick={() => setMatchFormat(5)}
          >
            Melhor de 5
          </button>
        </div>
      </div>

      {error && <p className="error-note">{error}</p>}

      <button type="submit" className="btn-primary" disabled={loading}>
        {loading ? 'Criando…' : 'Criar partida'}
      </button>
    </form>
  )
}
