import type { BotDifficulty } from '../model/types'

export const botDifficultyLabels: Record<BotDifficulty, string> = {
    EASY: 'Простой',
    MEDIUM: 'Средний',
    MAX: 'Максимальный',
}

export function BotDifficultySelect({ value, onChange, disabled, label = 'Уровень компьютера' }: {
    value: BotDifficulty
    onChange: (difficulty: BotDifficulty) => void
    disabled?: boolean
    label?: string
}) {
    return (
        <label className="flex flex-col gap-1 text-sm">
            <span className="text-slate-500">{label}</span>
            <select
                value={value}
                onChange={(event) => onChange(event.target.value as BotDifficulty)}
                disabled={disabled}
                className="rounded-md border bg-white px-3 py-2 disabled:opacity-50"
            >
                {Object.entries(botDifficultyLabels).map(([key, text]) =>
                    <option key={key} value={key}>{text}</option>)}
            </select>
        </label>
    )
}
