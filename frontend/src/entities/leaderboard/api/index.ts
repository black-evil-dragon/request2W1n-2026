import { API } from '@shared/api'
import type { LeaderboardEntry } from '../model/types'

export const leaderboardApi = API.injectEndpoints({
    endpoints: (build) => ({
        getLeaderboard: build.query<LeaderboardEntry[], void>({
            queryFn: () => ({
                data: [
                    { playerId: '1', name: 'Alice', wins: 12, losses: 3, rating: 1540, territoryAvg: 42.3 },
                    { playerId: '2', name: 'Bob', wins: 9, losses: 5, rating: 1420, territoryAvg: 36.1 },
                    { playerId: '3', name: 'Charlie', wins: 7, losses: 6, rating: 1310, territoryAvg: 31.8 },
                    { playerId: '4', name: 'Dave', wins: 4, losses: 8, rating: 1180, territoryAvg: 24.5 },
                ],
            }),
            providesTags: ['Leaderboard'],
        }),
    }),
    overrideExisting: false,
})

export const { useGetLeaderboardQuery } = leaderboardApi