import { RankedSearch } from '@features/ranked-search'

export function RankedPage() {
    return (
        <div className="max-w-xl flex flex-col gap-4">
            <h1 className="text-2xl font-semibold">Играть рейтинг</h1>
            <RankedSearch />
        </div>
    )
}
