import { API } from '@shared/api'
import { authenticatedQuery } from '@shared/api/authenticatedQuery'
import type { RatedMatch, Rating } from '../model/types'

const ratingApi = API.enhanceEndpoints({ addTagTypes: ['Rating'] }).injectEndpoints({
    endpoints: (build) => ({
        getRating: build.query<Rating, void>({
            queryFn: async (_, api, extra) => {
                const result = await authenticatedQuery('/api/profile/rating', api, extra)
                return result.error ? { error: result.error } : { data: result.data as Rating }
            },
            providesTags: ['Rating'],
        }),
        getRatedHistory: build.query<RatedMatch[], number>({
            queryFn: async (page, api, extra) => {
                const result = await authenticatedQuery(`/api/profile/rating/history?page=${page}`, api, extra)
                return result.error ? { error: result.error } : { data: result.data as RatedMatch[] }
            },
            providesTags: ['Rating'],
        }),
    }),
})

export const { useGetRatingQuery, useGetRatedHistoryQuery } = ratingApi
