import type { User } from '@entities/user/model/types'

export type Color = 'BLACK' | 'RED'
export type GameMode = 'LOCAL' | 'ONLINE'
export type GameStatus = 'WAITING' | 'IN_PROGRESS' | 'FINISHED'

export interface Point {
    x: number
    y: number
}

export interface PlacedPoint extends Point {
    color: Color
}

export interface Wall {
    id?: number
    owner: Color
    boundary: Point[]
}

export interface Game {
    id: number
    size: number
    mode: GameMode
    status: GameStatus
    currentTurn: Color

    blackPlayerId: number | null
    blackPlayerEmail: string | null
    redPlayerId: number | null
    redPlayerEmail: string | null

    blackScore: number
    redScore: number
    winner: Color | null
    finishOfferedBy: Color | null

    points: PlacedPoint[]
    walls: Wall[]

    createdAt: string
}

export interface MoveRequest {
    x: number
    y: number
    boundary?: Point[]
}

export interface CreateGameRequest {
    size: number
    mode: GameMode
}

export interface ListGamesParams {
    status?: 'WAITING' | 'IN_PROGRESS' | 'FINISHED'
    mode?: 'LOCAL' | 'ONLINE'
    size?: number
    playerId?: number
    mine?: boolean
    page?: number
    limit?: number
}

export function getMyColor(game: Game, user: User | null): Color | null {
    if (!user) return null
    if (game.mode === 'LOCAL') return game.currentTurn
    if (game.blackPlayerId === Number(user.id)) return 'BLACK'
    if (game.redPlayerId === Number(user.id)) return 'RED'
    return null
}