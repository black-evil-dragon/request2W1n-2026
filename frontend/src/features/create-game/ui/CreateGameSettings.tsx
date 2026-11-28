import { useState } from "react";
import { toast } from "sonner";

import { BotDifficultySelect, useCreateGameMutation, type BotDifficulty, type GameMode } from "@entities/game";
import type { ID } from "@shared/api";

interface CreateGameSettingsProps {
    onSuccess?: (id: ID) => void
}

export const CreateGameSettings = ({ onSuccess }: CreateGameSettingsProps) => {
    const [createGame, { isLoading: creating }] = useCreateGameMutation()

    const [size, setSize] = useState(10)
    const [mode, setMode] = useState<GameMode>('LOCAL')
    const [difficulty, setDifficulty] = useState<BotDifficulty>('MEDIUM')


    const handleCreate = async () => {
        if (size < 4 || size > 20) {
            toast.error('Размер поля от 4 до 20')
            return
        }
        try {
            const created = await createGame({ size, mode, botDifficulty: mode === 'BOT' ? difficulty : undefined }).unwrap()

            onSuccess?.(created.id)
        } catch {
            toast.error('Не удалось создать игру')
        }
    }


    return (<>
        <div className="bg-white border border-slate-200 rounded-xl p-4 flex flex-wrap items-end gap-3 shadow-sm">
            <label className="flex flex-col gap-1 text-sm">
                <span className="text-slate-500">Размер поля</span>
                <input
                    type="number"
                    min={4}
                    max={20}
                    value={size}
                    onChange={(e) => setSize(Number(e.target.value))}
                    className="w-24 px-3 py-2 border rounded-md focus:outline-none focus:ring-2 focus:ring-slate-900/20"
                />
            </label>

            <label className="flex flex-col gap-1 text-sm">
                <span className="text-slate-500">Режим</span>
                <select
                    value={mode}
                    onChange={(e) => setMode(e.target.value as GameMode)}
                    className="px-3 py-2 border rounded-md bg-white focus:outline-none focus:ring-2 focus:ring-slate-900/20"
                >
                    <option value="ONLINE">Онлайн</option>
                    <option value="LOCAL">Локально (за одним ПК)</option>
                    <option value="BOT">Против компьютера</option>
                </select>
            </label>

            {mode === 'BOT' && (
                <BotDifficultySelect value={difficulty} onChange={setDifficulty} disabled={creating} />
            )}

            <button
                onClick={handleCreate}
                disabled={creating}
                className="px-4 py-2 text-sm bg-slate-900 text-white rounded-md hover:bg-slate-800 disabled:opacity-50 transition"
            >
                {creating ? 'Создание...' : 'Создать игру'}
            </button>
        </div>
    </>);
};