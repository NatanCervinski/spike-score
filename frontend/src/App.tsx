import { useState } from 'react'
import { CreateMatch } from './pages/CreateMatch'
import { Watch } from './pages/Watch'
import './App.css'

type View = 'create' | 'watch'

function App() {
  const [view, setView] = useState<View>('create')

  return (
    <main>
      <h1>Spike Score</h1>
      <nav>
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
      {view === 'create' ? <CreateMatch /> : <Watch />}
    </main>
  )
}

export default App
