import { useRef, useState } from 'react'
import { useGetRankedStateQuery, useRankedCommandMutation, useRankedStateCache, type RankedState } from '@entities/matchmaking'
import { apiErrorMessage } from '@shared/lib/apiErrorMessage'

export function useRankedSearch() {
    const [response, setResponse] = useState<RankedState | null>(null)
    const { data: cached } = useRankedStateCache()
    const state = !cached || (response && response.revision > cached.revision) ? response : cached
    const locked = useRef(false)
    const [error, setError] = useState<string | null>(null)
    const busy = state?.status === 'SEARCHING' || state?.status === 'FOUND' || state?.status === 'COOLDOWN'
    const query = useGetRankedStateQuery(undefined, { pollingInterval: busy ? 1000 : 4000 })
    const [send, command] = useRankedCommandMutation()

    async function run(input: Parameters<typeof send>[0]) {
        if (locked.current) return
        locked.current = true
        setError(null)
        try { setResponse(await send(input).unwrap()) }
        catch (failure) {
            setError(apiErrorMessage(failure, 'Не удалось обновить поиск. Попробуйте ещё раз.'))
            void query.refetch()
        } finally { locked.current = false }
    }
    return { state, run, pending: command.isLoading, error: error ?? (query.error ? apiErrorMessage(query.error, 'Поиск временно недоступен.') : null) }
}
