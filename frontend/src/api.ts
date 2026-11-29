import type { CreatedMatch, MatchState } from './types'

async function request<T>(url: string, init?: RequestInit): Promise<T> {
  const response = await fetch(url, {
    headers: { 'Content-Type': 'application/json' },
    ...init,
  })
  if (!response.ok) {
    const detail = await response.text()
    throw new Error(detail || `Erro ${response.status}`)
  }
  return response.json() as Promise<T>
}

export function createMatch(input: {
  teamAName: string
  teamBName: string
  matchFormat: number
}): Promise<CreatedMatch> {
  return request<CreatedMatch>('/api/matches', {
    method: 'POST',
    body: JSON.stringify(input),
  })
}

export function getMatchByCode(code: string): Promise<MatchState> {
  return request<MatchState>(`/api/matches/watch/${code}`)
}
