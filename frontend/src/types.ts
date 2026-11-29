export interface CreatedMatch {
  id: number
  spectatorCode: string
  adminPin: string
}

export interface MatchState {
  id: number
  teamAName: string
  teamBName: string
  matchFormat: number
  status: 'CREATED' | 'LIVE' | 'FINISHED'
  currentSet: number
  scoreA: number
  scoreB: number
  setsWonA: number
  setsWonB: number
  timeoutsA: number
  timeoutsB: number
  servingTeam: string | null
}
