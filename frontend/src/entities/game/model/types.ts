import type { User } from '@entities/user/model/types'

export type Color = 'BLACK' | 'RED'
export type GameMode = 'LOCAL' | 'ONLINE' | 'BOT' | 'DEMO'
export type BotDifficulty = 'EASY' | 'MEDIUM' | 'MAX'
export type DemoPosition = 'capture' | 'block'
export type GameStatus = 'WAITING' | 'IN_PROGRESS' | 'FINISHED'
export type TurnTime = 'UNLIMITED' | 'FAST' | 'STANDARD' | 'LONG'
export type FirstPlayer = 'RANDOM' | Color

export const gameStatusLabels: Record<GameStatus, string> = {
    WAITING: 'Ожидание',
    IN_PROGRESS: 'В процессе',
    FINISHED: 'Завершена',
}

export const gameModeLabels: Record<GameMode, string> = {
    LOCAL: 'Локально',
    ONLINE: 'Онлайн',
    BOT: 'Против компьютера',
    DEMO: 'Бот против бота',
}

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
    blackBotDifficulty: BotDifficulty | null
    version: number
    finishOfferedBy: Color | null
    turnTime: TurnTime
    turnDeadline: string | null
    serverTime: string | null
    leftBy: Color | null
    replayEnabled: boolean
    turnNumber: number
    treasures: Point[]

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
    blackBotDifficulty?: BotDifficulty
    turnTime?: TurnTime
    bonusPointsCount?: number
    firstPlayer?: FirstPlayer
}

export type GameHistoryEntry = Pick<Game,
    'id' | 'size' | 'mode' | 'status' | 'winner' | 'leftBy' | 'blackPlayerId' | 'redPlayerId' |
    'blackPlayerEmail' | 'redPlayerEmail' | 'createdAt'> & { ratingDelta: number | null }

export interface GameHistoryPage {
    games: GameHistoryEntry[]
    hasNext: boolean
    rating: number
}

export interface ReplayFrame {
    number: number
    actor: Color
    nextTurn: Color
    wallArea: number | null
    blackScore: number
    redScore: number
    board: Pick<Game, 'points' | 'walls'>
}

export interface GameReplayPage {
    totalTurns: number
    frames: ReplayFrame[]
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
    if (game.mode === 'DEMO') return null
    if (game.mode === 'LOCAL') return game.blackPlayerId === Number(user.id) ? game.currentTurn : null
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
