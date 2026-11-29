export interface CreatedMatch {
  id: number
  spectatorCode: string
  adminPin: string
}

export interface SetScore {
  set: number
  scoreA: number
  scoreB: number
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
  sets: SetScore[]
}
