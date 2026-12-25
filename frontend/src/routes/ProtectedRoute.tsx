import type { PropsWithChildren, ReactElement } from "react";
import { Navigate, useLocation } from "react-router-dom";
import { useAuth } from "../context/auth-context";
import { buildLoginRedirectPath } from "../utils/authUtils";

export default function ProtectedRoute({ children }: PropsWithChildren): ReactElement {
    const { isAuthenticated } = useAuth();
    const location = useLocation();

    if (!isAuthenticated) {
        const redirectTarget = `${location.pathname}${location.search}`;
        return <Navigate to={buildLoginRedirectPath(redirectTarget)} replace />;
    }

    return <>{children}</>;
}
