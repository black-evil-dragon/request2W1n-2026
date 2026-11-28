import { gameModeLabels, gameStatusLabels, type GameMode, type GameStatus } from '@entities/game'

interface GameFiltersProps {
    status: GameStatus | ''
    mode: GameMode | ''
    mine: boolean
    onChange: (filters: { status: GameStatus | ''; mode: GameMode | ''; mine: boolean }) => void
}

export function GameFilters({ status, mode, mine, onChange }: GameFiltersProps) {
    return (
        <div className="flex flex-wrap items-center gap-3">
            <select
                aria-label="Фильтр по статусу"
                value={status}
                onChange={(e) => onChange({ status: e.target.value as GameStatus | '', mode, mine })}
                className="px-3 py-1.5 text-sm border rounded-md bg-white focus:outline-none focus:ring-2 focus:ring-slate-900/20"
            >
                <option value="">Любой статус</option>
                {Object.entries(gameStatusLabels).map(([value, label]) =>
                    <option key={value} value={value}>{label}</option>)}
            </select>

            <select
                aria-label="Фильтр по режиму"
                value={mode}
                onChange={(e) => onChange({ status, mode: e.target.value as GameMode | '', mine })}
                className="px-3 py-1.5 text-sm border rounded-md bg-white focus:outline-none focus:ring-2 focus:ring-slate-900/20"
            >
                <option value="">Любой режим</option>
                {Object.entries(gameModeLabels).map(([value, label]) =>
                    <option key={value} value={value}>{label}</option>)}
            </select>

            <label className="flex items-center gap-2 text-sm text-slate-700 cursor-pointer">
                <input
                    type="checkbox"
                    checked={mine}
                    onChange={(e) => onChange({ status, mode, mine: e.target.checked })}
                    className="rounded border-slate-300 text-slate-900 focus:ring-slate-900"
                />
                Только мои игры
            </label>
        </div>
    )
}
