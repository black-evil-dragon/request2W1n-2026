import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";

import { AppLayout } from "@widgets/app-layout";

import { ForbiddenPage } from "@pages/forbidden";
import { GamePage } from "@pages/game";
import { LeaderboardPage } from "@pages/leaderboard";
import { LobbyPage } from "@pages/lobby";
import { LoginPage } from "@pages/login";
import { ProfilePage } from "@pages/profile";

import { ROUTES } from "@shared/config";



export function Router() {
    return (
        <BrowserRouter>
            <Routes>
                <Route path={ROUTES.LOGIN} element={<LoginPage />} />

                <Route element={<AppLayout />}>
                    <Route index element={<Navigate to={ROUTES.PROFILE} replace />} />
                    <Route path={ROUTES.PROFILE} element={<ProfilePage />} />

                    <Route path={ROUTES.GAME} element={<GamePage />} />
                    <Route path={ROUTES.LOBBY} element={<LobbyPage />} />
                    <Route path={ROUTES.LEADERBOARD} element={<LeaderboardPage />} />

                    <Route path={ROUTES.FORBIDDEN} element={<ForbiddenPage />} />


                </Route>

                <Route path="*" element={<Navigate to={ROUTES.PROFILE} replace />} />
            </Routes>
        </BrowserRouter>
    )
};