import type { ID } from "./types";


export const HEALTH_API = {
    CHECK: "/health",
} as const;


export const USER_API = {
    GET_ME: "/api/me",

    LOGIN: "/api/auth/signin",
    REGISTER: "/api/auth/signup",

    SESSION: "/api/auth/session",
    REFRESH_SESSION: "/api/auth/refresh",

    LOGOUT: "/api/auth/signout",
    HEARTBEAT: "/api/players/heartbeat",
} as const;

export const GAME_API = {
    LIST: '/api/games',
    CREATE: '/api/games',
    GET_BY_ID: (id: ID) => `/api/games/${id}`,
    STREAM: (id: ID) => `/api/games/${id}/stream`,
    JOIN: (id: ID) => `/api/games/${id}/join`,
    MOVE: (id: ID) => `/api/games/${id}/move`,
    FINISH: (id: ID) => `/api/games/${id}/finish`,
    LEAVE: (id: ID) => `/api/games/${id}/leave`,
    REPLAY: (id: ID) => `/api/games/${id}/replay`,
    HISTORY: '/api/games/history',
    BOT_DIFFICULTY: (id: ID) => `/api/games/${id}/bot/difficulty`,
    BOT_TURN: (id: ID) => `/api/games/${id}/bot/turn`,
    BOT_DEMO: (position: string) => `/api/games/bot/demo/${position}`,
} as const

export const LEADERBOARD_API = {
    GET: '/api/leaderboard',
} as const
