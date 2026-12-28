# Frontend Page Flow

## Global Navigation

- `Header` renders the hamburger menu toggle, brand link, `System / Light / Dark` theme toggle, cart badge, and Login/Logout button.
- `Sidebar` is accessible across all routes:
  - Always shows the Storefront link and role-based links (**Admin** links for `ROLE_ADMIN`, **Manager** links for `ROLE_MANAGER`).
  - On `/`, also shows the **Categories** filter list.

## Catalog Flow

- `HomePage` (`frontend/src/pages/HomePage.tsx`) loads categories and product pages through `ApiService`.
- Category filtering is sent through the product list query string.
- `ProductCard` uses MUI `CardActionArea` + `CardMedia` (`loading="lazy"`) to link into `/product/:id`.

## Product Detail Flow

- `ProductDetails` loads one product and its reviews.
- Auto-selects the best active product discount on load, and reflects both product and active user discounts in the displayed price.
- Unauthenticated **Add to Cart** and **Buy Now** clicks redirect to `/login` with a return target.
- Authenticated add-to-cart and buy-now flows go through `CartContext` (`discountId: 0` when the user explicitly selects "No Discount") and show `Snackbar` feedback.

## Checkout Flow

- `Checkout` (`frontend/src/pages/Checkout.tsx`) reads cart state from `CartContext`.
- Unauthenticated users are redirected to login with a return target (`ProtectedRoute`).
- Starting checkout calls `POST /api/v1/checkout` and redirects the browser to `checkoutUrl`.
- `/checkout/success` (`CheckoutSuccess`) polls `GET /api/v1/checkout/{orderId}` until payment settles, reloads the cart, and navigates back to `/`.

## Admin and Manager Product Flow

- `AddProduct` is shared by `/admin/add-product` and `/manager/add-product` with image upload via `/api/v1/images/upload` (returns relative `/images/...` URLs).
- `AdminDashboard` and `ManagerDashboard` share `DashboardLayout`; `AdminDashboard` also lists products with MUI `ConfirmDialog` deletion.
- `AddManager` is admin-only with client-side and backend validation (`username`, `email`, `password` 8–72 chars).

## User Management Flow

- `ManageUsers` lists users and performs role-based mutations (flag/unflag, delete via `ConfirmDialog`, user discount percentage/dates, employee role toggle).
- Saving a user discount preserves any untouched existing fields and validates `0–100%`, required start date for `> 0%`, and `endDate >= startDate`.
