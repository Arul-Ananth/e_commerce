# Frontend Route Map

Source of truth: `frontend/src/App.tsx` (route guards under `frontend/src/routes/`)

## Public Routes

- `/`: storefront catalog (`HomePage`) with sidebar, product grid, and category filtering
- `/product/:id`: product detail page (`ProductDetails`) with discounts, reviews, add-to-cart, and buy-now flow
- `/login`: login page (`Login`) with safe internal `?redirect=` support
- `/signup`: account creation page (`SignUp`)
- `/checkout/loadtest`: local load-test checkout page (`LoadTestCheckout`)
- `/checkout/success`: post-payment status polling and cart refresh (`CheckoutSuccess`)
- `/checkout/cancel`: redirects to `/checkout`

## Authenticated Route

- `/checkout`: protected by `ProtectedRoute` (`Checkout`)
  - unauthenticated users are redirected to `/login?redirect=...`
  - authenticated users can review cart contents, adjust quantities, and start checkout

## Admin-Only Routes

Protected by `AdminRoute`:

- `/admin/dashboard` (`AdminDashboard`)
- `/admin/add-product` (`AddProduct`)
- `/admin/add-manager` (`AddManager`)
- `/admin/users` (`ManageUsers`)

## Manager/Admin Routes

Protected by `ManagerRoute`:

- `/manager/dashboard` (`ManagerDashboard`)
- `/manager/add-product` (`AddProduct`)
- `/manager/users` (`ManageUsers`)

## Fallback Route

- `*` redirects to `/`

## Guard Behavior

- `ProtectedRoute` checks `isAuthenticated` from `AuthContext`
- `AdminRoute` allows `ROLE_ADMIN`
- `ManagerRoute` allows `ROLE_ADMIN` and `ROLE_MANAGER`
- Login redirect targets are built through `buildLoginRedirectPath()` in `frontend/src/utils/authUtils.ts`
