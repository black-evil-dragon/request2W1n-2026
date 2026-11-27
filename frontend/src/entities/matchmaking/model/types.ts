export interface RankedState {
    status: 'IDLE' | 'SEARCHING' | 'FOUND' | 'ACTIVE' | 'COOLDOWN'
    available: boolean
    revision: number
    serverNow: string
    notice: string | null
    queuedAt: string | null
    position: number | null
    matchId: string | null
    opponentId: number | null
    accepted: boolean
    opponentAccepted: boolean
    deadline: string | null
    blockedUntil: string | null
    roomId: string | null
}
