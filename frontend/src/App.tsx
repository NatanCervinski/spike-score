import { useState } from 'react'
import { CreateMatch } from './pages/CreateMatch'
import { ControlPanel } from './pages/ControlPanel'
import { Watch } from './pages/Watch'
import './App.css'

type View = 'create' | 'control' | 'watch'

function App() {
  const [view, setView] = useState<View>('create')

  return (
    <div className="app">
      <header className="topbar">
        <div className="topbar-brand">
          Spike<em>·</em>Score
        </div>
        <div className="topbar-tag">Placar de vôlei ao vivo</div>
      </header>

      <nav className="channel-nav" aria-label="Navegação principal">
        <button
          className={view === 'create' ? 'active' : ''}
          onClick={() => setView('create')}
        >
          Criar
        </button>
        <button
          className={view === 'control' ? 'active' : ''}
          onClick={() => setView('control')}
        >
          Painel
        </button>
        <button
          className={view === 'watch' ? 'active' : ''}
          onClick={() => setView('watch')}
        >
          Arquibancada
        </button>
      </nav>

      <main>
        {view === 'create' ? (
          <CreateMatch />
        ) : view === 'control' ? (
          <ControlPanel />
        ) : (
          <Watch />
        )}
      </main>

      <footer className="app-footer">
        Java 25 · Spring Boot 4 · React 19 — feito com spec-driven dev
      </footer>
    </div>
  )
}

export default App
