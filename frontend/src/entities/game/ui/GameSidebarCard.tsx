import { gameModeLabels, type Game } from "../model/types";

export const GameSidebarCard = ({ game }: { game: Game }) => {
    return (<>
        <div className="bg-white border border-slate-200 rounded-xl p-4 flex flex-col gap-3">
            <h2 className="font-semibold">Партия #{game.id}</h2>
            <div className="text-sm flex flex-col gap-1">
                <div className="flex justify-between">
                    <span className="text-slate-500">Режим</span>
                    <span className="font-medium">{gameModeLabels[game.mode]}</span>
                </div>
                <div className="flex justify-between">
                    <span className="text-slate-500">Поле</span>
                    <span className="font-medium">{game.size}×{game.size}</span>
                </div>
                <div className="flex justify-between items-center">
                    <span className="text-slate-500">Чёрные</span>
                    <span className="font-medium truncate max-w-[140px]">
                        {game.mode === 'DEMO' ? 'Компьютер' : game.blackPlayerEmail ?? '—'}
                    </span>
                </div>
                <div className="flex justify-between items-center">
                    <span className="text-slate-500">Красные</span>
                    <span className="font-medium truncate max-w-[140px]">
                        {game.mode === 'BOT' || game.mode === 'DEMO' ? 'Компьютер' : game.redPlayerEmail ?? '—'}
                    </span>
                </div>
            </div>
        </div>
    </>);
};
