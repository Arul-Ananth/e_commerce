# Frontend State and Auth

## AuthContext

Source: `frontend/src/context/AuthContext.tsx` (hook in `frontend/src/context/auth-context.ts`, helpers in `frontend/src/utils/authUtils.ts`)

Responsibilities:

- restores token and stored user from `localStorage`
- keeps `isAuthenticated` and `user` in memory
- exposes `login()` and `logout()` helpers
- wires `ApiService.setUnauthorizedHandler()` to force logout on backend `401` responses

Stored keys:

- `token`
- `user`

Behavior notes:

- invalid or corrupted stored auth data is cleared automatically
- `ApiService.setAuthToken()` keeps Axios auth headers aligned with the stored JWT

## CartContext

Source: `frontend/src/context/CartContext.tsx` (hook in `frontend/src/context/cart-context.ts`)

Responsibilities:

- loads the authenticated user's cart from the backend
- exposes `addToCart`, `updateQuantity`, `removeFromCart`, `clear`, and `reload`
- performs optimistic updates before syncing with backend responses
- logs the user out when cart requests return `401` or `403`

## Theme & Color Scheme

Source: `frontend/src/theme/theme.ts` and `frontend/src/theme/AppThemeProvider.tsx`

- Uses MUI v7 `cssVariables: { colorSchemeSelector: "data" }` with `colorSchemes: { light: true, dark: true }`.
- Defaults to `defaultMode="system"` with `<CssBaseline enableColorScheme />` so the app follows OS light/dark mode automatically.
- `Header` includes a `System → Light → Dark` toggle powered by `useColorScheme()`.
- Configures global React Router `LinkBehavior` (`frontend/src/components/LinkBehavior.tsx`) on `MuiLink` and `MuiButtonBase`.

## Role-Based Access

Route guards live under `frontend/src/routes/`:

- `ProtectedRoute` (any authenticated user)
- `RoleRoute` (shared role checker)
- `AdminRoute` (`ROLE_ADMIN`)
- `ManagerRoute` (`ROLE_ADMIN`, `ROLE_MANAGER`)

The effective roles are taken from the authenticated user stored in `AuthContext`.
