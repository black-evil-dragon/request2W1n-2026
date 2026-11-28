import type { BotDifficulty } from '../model/types'

export function BotDifficultySelect({ value, onChange, disabled }: {
    value: BotDifficulty
    onChange: (difficulty: BotDifficulty) => void
    disabled?: boolean
}) {
    return (
        <label className="flex flex-col gap-1 text-sm">
            <span className="text-slate-500">Уровень компьютера</span>
            <select
                value={value}
                onChange={(event) => onChange(event.target.value as BotDifficulty)}
                disabled={disabled}
                className="rounded-md border bg-white px-3 py-2 disabled:opacity-50"
            >
                <option value="EASY">Простой</option>
                <option value="MEDIUM">Средний</option>
                <option value="MAX">Максимальный</option>
            </select>
        </label>
    )
}
