import { useState } from 'react'
import { CreateMatch } from './pages/CreateMatch'
import { Watch } from './pages/Watch'
import { VolleyballIcon } from './components/VolleyballIcon'
import './App.css'

type View = 'create' | 'watch'

function App() {
  const [view, setView] = useState<View>('create')

  return (
    <div className="app">
      <header className="app-header">
        <div className="brand">
          <span className="brand-mark">
            <VolleyballIcon size={26} />
          </span>
          <div className="brand-text">
            <h1>Spike Score</h1>
            <p>Placar de vôlei ao vivo</p>
          </div>
        </div>
        <nav className="seg-nav" aria-label="Navegação principal">
          <button
            className={view === 'create' ? 'active' : ''}
            onClick={() => setView('create')}
          >
            Criar partida
          </button>
          <button
            className={view === 'watch' ? 'active' : ''}
            onClick={() => setView('watch')}
          >
            Acompanhar
          </button>
        </nav>
      </header>

      <main className="app-main">{view === 'create' ? <CreateMatch /> : <Watch />}</main>

      <footer className="app-footer">
        Java 25 · Spring Boot 4 · React 19
      </footer>
    </div>
  )
}

export default App
