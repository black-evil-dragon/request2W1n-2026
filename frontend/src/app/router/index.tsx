import { ROLES } from "@entities/user/model/types";
import { ProtectedRoute } from "@features/auth-guard/ui/ProtectedRoute";
import { ForbiddenPage } from "@pages/forbidden/ui/ForbiddenPage";
import { GamePage } from "@pages/game/ui/GamePage";
import { LeaderboardPage } from "@pages/leaderboard/ui/LeaderboardPage";
import { LobbyPage } from "@pages/lobby/ui/LobbyPage";
import { LoginPage } from "@pages/login/ui/LoginPage";
import { ManagerPage } from "@pages/manager/ui/ManagerPage";
import { ProfilePage } from "@pages/profile/ui/ProfilePage";
import { ROUTES } from "@shared/config";
import { AppLayout } from "@widgets/app-layout/ui/AppLayout";
import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";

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