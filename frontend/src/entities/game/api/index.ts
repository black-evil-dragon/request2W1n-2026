import { API, GAME_API } from '@shared/api'
import type { BotDemo, BotDifficulty, BotTurn, CreateGameRequest, DemoPosition, Game, GameHistoryPage, GameReplayPage, ListGamesParams, MoveRequest } from '../model/types'

export const gameApi = API.injectEndpoints({
    endpoints: (build) => ({
        listGames: build.query<Game[], ListGamesParams | void>({
            query: (params) => ({
                url: GAME_API.LIST,
                params: params || undefined,
            }),
            providesTags: ['GameList'],
        }),

        getGame: build.query<Game, number>({
            query: (id) => GAME_API.GET_BY_ID(id),
            providesTags: (_r, _e, id) => [{ type: 'Game', id }],
        }),

        gameHistory: build.query<GameHistoryPage, number>({
            query: (page) => ({ url: GAME_API.HISTORY, params: { page } }),
            providesTags: ['GameList'],
        }),

        gameReplay: build.query<GameReplayPage, { id: number; after: number }>({
            query: ({ id, after }) => ({ url: GAME_API.REPLAY(id), params: { after } }),
        }),

        createGame: build.mutation<Game, CreateGameRequest>({
            query: (body) => ({ url: GAME_API.CREATE, method: 'POST', body }),
            invalidatesTags: ['GameList'],
        }),

        joinGame: build.mutation<Game, number>({
            query: (id) => ({ url: GAME_API.JOIN(id), method: 'POST' }),
            invalidatesTags: (_r, _e, id) => ['GameList', { type: 'Game', id }],
        }),

        makeMove: build.mutation<Game, { id: number; move: MoveRequest }>({
            query: ({ id, move }) => ({ url: GAME_API.MOVE(id), method: 'POST', body: move }),
            invalidatesTags: (_r, _e, { id }) => ['GameList', 'Leaderboard', { type: 'Game', id }],
        }),

        setBotDifficulty: build.mutation<Game, { id: number; difficulty: BotDifficulty }>({
            query: ({ id, difficulty }) => ({ url: GAME_API.BOT_DIFFICULTY(id), method: 'PATCH', body: { difficulty } }),
            invalidatesTags: (_r, _e, { id }) => [{ type: 'Game', id }],
        }),

        playBotTurn: build.mutation<BotTurn, { id: number; version: number }>({
            query: ({ id, version }) => ({ url: GAME_API.BOT_TURN(id), method: 'POST', body: { version } }),
            invalidatesTags: (_r, _e, { id }) => [{ type: 'Game', id }],
        }),

        playBotDemo: build.mutation<BotDemo, DemoPosition>({
            query: (position) => ({ url: GAME_API.BOT_DEMO(position), method: 'POST' }),
        }),

        finishGame: build.mutation<Game, number>({
            query: (id) => ({ url: GAME_API.FINISH(id), method: 'POST' }),
            invalidatesTags: (_r, _e, id) => ['GameList', 'Leaderboard', { type: 'Game', id }],
        }),

        leaveGame: build.mutation<Game, number>({
            query: (id) => ({ url: GAME_API.LEAVE(id), method: 'POST' }),
            invalidatesTags: (_r, _e, id) => ['GameList', 'Leaderboard', { type: 'Game', id }],
        }),
    }),
    overrideExisting: false,
})

export const {
    useListGamesQuery,
    useGetGameQuery,
    useCreateGameMutation,
    useJoinGameMutation,
    useMakeMoveMutation,
    useFinishGameMutation,
    useSetBotDifficultyMutation,
    usePlayBotTurnMutation,
    usePlayBotDemoMutation,
    useGameHistoryQuery,
    useGameReplayQuery,
    useLeaveGameMutation,
} = gameApi
