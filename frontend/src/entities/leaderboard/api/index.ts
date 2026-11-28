import { API, LEADERBOARD_API } from '@shared/api'
import type { LeaderboardEntry } from '../model/types'

export const leaderboardApi = API.injectEndpoints({
    endpoints: (build) => ({
        getLeaderboard: build.query<LeaderboardEntry[], void>({
            query: () => LEADERBOARD_API.GET,
            providesTags: ['Leaderboard'],
        }),
    }),
    overrideExisting: false,
})

export const { useGetLeaderboardQuery } = leaderboardApi
