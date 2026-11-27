import { API } from '@shared/api'
import { authenticatedQuery } from '@shared/api/authenticatedQuery'
import type { RankedState } from '../model/types'

const matchmakingApi = API.enhanceEndpoints({ addTagTypes: ['Ranked'] }).injectEndpoints({
    endpoints: (build) => ({
        getRankedState: build.query<RankedState, void>({
            queryFn: async (_, api, extra) => {
                const result = await authenticatedQuery('/api/ranked', api, extra)
                return result.error ? { error: result.error } : { data: result.data as RankedState }
            },
            providesTags: ['Ranked'],
        }),
        rankedCommand: build.mutation<RankedState, { action: 'search' | 'cancel' } | { action: 'respond'; matchId: string; accept: boolean }>({
            queryFn: async (command, api, extra) => {
                const result = await authenticatedQuery({
                    url: `/api/ranked/${command.action}`,
                    method: 'POST',
                    ...('matchId' in command ? { body: { matchId: command.matchId, accept: command.accept } } : {}),
                }, api, extra)
                return result.error ? { error: result.error } : { data: result.data as RankedState }
            },
            invalidatesTags: ['Ranked'],
        }),
    }),
})

export const { useGetRankedStateQuery, useRankedCommandMutation } = matchmakingApi
export const useRankedStateCache = matchmakingApi.endpoints.getRankedState.useQueryState
