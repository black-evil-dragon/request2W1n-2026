import { createContext, useContext } from 'react'
import type { useRankedSearch } from './useRankedSearch'

export const RankedSearchContext = createContext<ReturnType<typeof useRankedSearch> | null>(null)

export function useRankedSearchContext() {
    const context = useContext(RankedSearchContext)
    if (!context) throw new Error('RankedSearchProvider is required')
    return context
}
