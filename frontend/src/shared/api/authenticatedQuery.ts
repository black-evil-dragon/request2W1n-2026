import { fetchBaseQuery, type BaseQueryFn, type FetchArgs, type FetchBaseQueryError } from '@reduxjs/toolkit/query/react'

const request = fetchBaseQuery({ baseUrl: '/', credentials: 'include' })
type Query = BaseQueryFn<string | FetchArgs, unknown, FetchBaseQueryError>
let accessToken: string | null = null
let pendingSession: Promise<string | null> | null = null
let generation = 0

// Существующий refresh-cookie остаётся HttpOnly. Access-токен хранится только в памяти.
export function clearCompetitiveSession() {
    generation += 1
    accessToken = null
    pendingSession = null
}

export const authenticatedQuery: Query = async (args, api, extraOptions) => {
    const execute = (token: string | null) => {
        const input = typeof args === 'string' ? { url: args } : args
        const headers = new Headers()
        if (input.headers instanceof Headers) input.headers.forEach((value, key) => headers.set(key, value))
        else if (Array.isArray(input.headers)) input.headers.forEach(([key, value]) => headers.set(key, value))
        else Object.entries(input.headers ?? {}).forEach(([key, value]) => {
            if (value !== undefined) headers.set(key, String(value))
        })
        if (token) headers.set('Authorization', `Bearer ${token}`)
        return request({ ...input, headers }, api, extraOptions)
    }
    const result = await execute(accessToken)
    if (result.error?.status !== 401) return result
    if (!pendingSession) {
        const current = generation
        pendingSession = Promise.resolve(request({ url: '/api/auth/session', method: 'POST' }, api, extraOptions))
            .then((session) => {
                const data = session.data as { token?: unknown } | undefined
                const token = typeof data?.token === 'string' ? data.token : null
                if (current === generation) accessToken = token
                return current === generation ? token : null
            })
            .finally(() => { if (current === generation) pendingSession = null })
    }
    const token = await pendingSession
    return token ? execute(token) : result
}
