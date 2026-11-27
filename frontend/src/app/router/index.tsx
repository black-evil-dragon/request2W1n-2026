import { RankedPage } from '@pages/ranked';
import { RankedSearchProvider } from '@features/ranked-search';
import { ROLES } from "@entities/user/model/types";
import { ProtectedRoute } from "@features/auth-guard/ui/ProtectedRoute";
import { ForbiddenPage } from "@pages/forbidden/ui/ForbiddenPage";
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

                <Route element={<ProtectedRoute />}>
                    <Route element={<RankedSearchProvider><AppLayout /></RankedSearchProvider>}>
                        <Route index element={<Navigate to={ROUTES.PROFILE} replace />} />
                        <Route path={ROUTES.PROFILE} element={<ProfilePage />} />
                        <Route path={ROUTES.RANKED} element={<RankedPage />} />
                        <Route path={ROUTES.FORBIDDEN} element={<ForbiddenPage />} />

                        <Route element={<ProtectedRoute roles={[ROLES.ADMIN, ROLES.MANAGER]} />}>
                            <Route path={ROUTES.MANAGER} element={<ManagerPage />} />
                        </Route>
                    </Route>
                </Route>

                <Route path="*" element={<Navigate to={ROUTES.PROFILE} replace />} />
            </Routes>
        </BrowserRouter>
    )
};
