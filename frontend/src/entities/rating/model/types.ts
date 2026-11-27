export interface Rating {
    calibrating: boolean
    played: number
    required: number
    rating: number | null
}

export interface RatedMatch {
    matchId: string
    roomId: string
    result: 'WIN' | 'LOSS' | 'ABANDONED' | 'DRAW'
    area: number
    ratingDelta: number | null
    finishedAt: string
}
