import { COLOR_HEX } from "@shared/config";
import type { Game } from "../model/types";

export const GameStatisticsCard = ({ game }: { game: Game }) => {
    return (
        <section aria-label="Счёт" className="flex w-full max-w-[min(80vh,640px)] flex-wrap items-center justify-between gap-x-6 gap-y-2 rounded-xl border border-slate-200 bg-white px-4 py-3 text-sm">
            <span className="text-slate-500">Счёт</span>
            <div className="flex items-center gap-2">
                <span className="flex items-center gap-1.5">
                    <span className="w-2.5 h-2.5 rounded-full" style={{ background: COLOR_HEX.BLACK }} />
                    Чёрные
                </span>
                <span className="font-medium tabular-nums">{game.blackScore.toLocaleString('ru-RU')}</span>
            </div>
            <div className="flex items-center gap-2">
                <span className="flex items-center gap-1.5">
                    <span className="w-2.5 h-2.5 rounded-full" style={{ background: COLOR_HEX.RED }} />
                    Красные
                </span>
                <span className="font-medium tabular-nums">{game.redScore.toLocaleString('ru-RU')}</span>
            </div>
        </section>
    );
};
