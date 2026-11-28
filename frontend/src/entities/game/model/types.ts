import type { User } from '@entities/user/model/types'

export type Color = 'BLACK' | 'RED'
export type GameMode = 'LOCAL' | 'ONLINE' | 'BOT'
export type BotDifficulty = 'EASY' | 'MEDIUM' | 'MAX'
export type DemoPosition = 'capture' | 'block'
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
    winner: Color | 'DRAW' | null
    botDifficulty: BotDifficulty | null
    version: number
    finishOfferedBy: Color | null

    points: PlacedPoint[]
    walls: Wall[]

    createdAt: string
}

export interface MoveRequest {
    x?: number | null
    y?: number | null
    boundary?: Point[]
    version?: number
}

export interface CreateGameRequest {
    size: number
    mode: GameMode
    botDifficulty?: BotDifficulty
}

export interface ListGamesParams {
    status?: GameStatus
    mode?: GameMode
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
export interface BotTurn {
    game: Game
    move: MoveRequest
    features: {
        gain: number
        removed: number
        threat: number
        friendly: number
        future: number
    }
}

export interface BotDemo {
    before: Game
    turn: BotTurn
}
