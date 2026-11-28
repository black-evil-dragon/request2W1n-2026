import { COLOR_HEX } from "@shared/config";
import type { Game } from "../model/types";

export const GameStatisticsCard = ({ game }: { game: Game }) => {
    return (<>
        <div className="bg-white border border-slate-200 rounded-xl p-4 flex flex-col gap-2">
            <span className="text-sm text-slate-500">Счёт</span>
            <div className="flex justify-between text-sm">
                <span className="flex items-center gap-1.5">
                    <span className="w-2.5 h-2.5 rounded-full" style={{ background: COLOR_HEX.BLACK }} />
                    Чёрные
                </span>
                <span className="font-medium">{game.blackScore.toFixed(1)}</span>
            </div>
            <div className="flex justify-between text-sm">
                <span className="flex items-center gap-1.5">
                    <span className="w-2.5 h-2.5 rounded-full" style={{ background: COLOR_HEX.RED }} />
                    Красные
                </span>
                <span className="font-medium">{game.redScore.toFixed(1)}</span>
            </div>
        </div>
    </>);
};