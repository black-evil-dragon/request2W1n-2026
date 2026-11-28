import { createApi, fetchBaseQuery } from "@reduxjs/toolkit/query/react";
import { apiBaseQuery } from "./query";


export const API = createApi({
    reducerPath: "api",
    baseQuery: apiBaseQuery,

    tagTypes: [
        'User',
        'Game',
        'GameList',
        'Leaderboard'
    ],

    endpoints: (_builder) => ({})

})


export * from './types'
export * from './endpoints'