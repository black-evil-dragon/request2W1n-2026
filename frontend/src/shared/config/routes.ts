import type { ID } from "@shared/api"

export const ROUTES = {
    LOGIN: '/login',
    PROFILE: '/me',
    LOBBY: '/lobby',
    GAME: '/game/:gameId',
    LEADERBOARD: '/leaderboard',
    FORBIDDEN: '/forbidden',
} as const

export const buildPath = {
    game: (gameId: ID) => `/game/${gameId}`,
} as const