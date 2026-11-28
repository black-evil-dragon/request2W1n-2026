import { COLOR_HEX } from "@shared/config";
import type { Color, Game } from "../model/types";


interface GameStepProps {
    game: Game
    isMyTurn: boolean
    myColor: Color | null
}

export const GameStep = ({ game, isMyTurn, myColor }: GameStepProps) => {
    return (<>
        <div className="bg-white border border-slate-200 rounded-xl p-4 flex flex-col gap-2">
            <span className="text-sm text-slate-500">Ход</span>
            <div className="flex items-center gap-2">
                <span
                    className="inline-block w-3 h-3 rounded-full"
                    style={{ background: COLOR_HEX[game.currentTurn] }}
                />
                <span className="font-medium">
                    {game.status === 'FINISHED'
                        ? !game.winner
                            ? 'Комната закрыта'
                            : game.winner === 'DRAW'
                                ? 'Ничья'
                                : `Победили ${game.winner === 'BLACK' ? 'чёрные' : 'красные'}`
                        : game.mode === 'DEMO'
                            ? (game.currentTurn === 'BLACK' ? 'Ход чёрного бота' : 'Ход красного бота')
                            : isMyTurn
                            ? 'Твой ход'
                            : 'Ход соперника'}
                </span>
            </div>
            {myColor && (
                <span className="text-xs text-slate-400">
                    Ты: {myColor === 'BLACK' ? 'чёрные' : 'красные'}
                </span>
            )}
            {game.mode === 'LOCAL' && (
                <span className="text-xs text-slate-400">Локальный режим</span>
            )}
        </div>
    </>);
};
