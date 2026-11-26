import { createApi, fetchBaseQuery } from "@reduxjs/toolkit/query/react";


export const API = createApi({
    reducerPath: "api",
    baseQuery: fetchBaseQuery({ baseUrl: "/" }),

    tagTypes: [
        'User'
    ],

    endpoints: (_builder) => ({})

})


export * from './types'
export * from './endpoints'