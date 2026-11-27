import type { ReactNode } from 'react'
import { RankedSearchContext } from '../model/RankedSearchContext'
import { useRankedSearch } from '../model/useRankedSearch'
import { RankedMatchDialog } from './RankedMatchDialog'

// Провайдер остаётся в layout, поэтому смена страницы не скрывает найденный матч.
export function RankedSearchProvider({ children }: { children: ReactNode }) {
    const search = useRankedSearch()
    return <RankedSearchContext value={search}>{children}<RankedMatchDialog /></RankedSearchContext>
}
