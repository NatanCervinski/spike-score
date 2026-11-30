import type { CreatedMatch, MatchState } from './types'

async function request<T>(
  url: string,
  init?: RequestInit,
  headers?: Record<string, string>,
): Promise<T> {
  const response = await fetch(url, {
    ...init,
    headers: {
      'Content-Type': 'application/json',
      ...(init?.headers as Record<string, string> | undefined),
      ...headers,
    },
  })
  if (!response.ok) {
    const detail = await response.text()
    throw new Error(detail || `Erro ${response.status}`)
  }
  return response.json() as Promise<T>
}

function auth(pin: string): Record<string, string> {
  return { 'X-Match-Pin': pin }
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

export function getMatchById(id: number, pin: string): Promise<MatchState> {
  return request<MatchState>(`/api/matches/${id}`, undefined, auth(pin))
}

export function openControlSession(
  spectatorCode: string,
  adminPin: string,
): Promise<MatchState> {
  return request<MatchState>('/api/matches/control-session', {
    method: 'POST',
    body: JSON.stringify({ spectatorCode, adminPin }),
  })
}

export function scorePoint(
  id: number,
  pin: string,
  team: 'A' | 'B',
): Promise<MatchState> {
  return request<MatchState>(
    `/api/matches/${id}/score`,
    { method: 'POST', body: JSON.stringify({ team }) },
    auth(pin),
  )
}

export function callTimeout(
  id: number,
  pin: string,
  team: 'A' | 'B',
): Promise<MatchState> {
  return request<MatchState>(
    `/api/matches/${id}/timeout`,
    { method: 'POST', body: JSON.stringify({ team }) },
    auth(pin),
  )
}

export function undoLast(id: number, pin: string): Promise<MatchState> {
  return request<MatchState>(
    `/api/matches/${id}/undo`,
    { method: 'POST' },
    auth(pin),
  )
}

export function startMatch(id: number, pin: string): Promise<MatchState> {
  return request<MatchState>(
    `/api/matches/${id}/start`,
    { method: 'POST' },
    auth(pin),
  )
}
