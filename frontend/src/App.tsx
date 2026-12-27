import { lazy, Suspense, useState } from "react";
import { BrowserRouter as Router, Navigate, Route, Routes, useLocation } from "react-router-dom";
import Header from "./components/Header";
import Sidebar from "./components/Sidebar";
import { LoadingState } from "./components/PageState";
import { AuthProvider } from "./context/AuthContext";
import { CartProvider } from "./context/CartContext";
import AdminRoute from "./routes/AdminRoute";
import ManagerRoute from "./routes/ManagerRoute";
import ProtectedRoute from "./routes/ProtectedRoute";

const HomePage = lazy(() => import("./pages/HomePage"));
const SignUp = lazy(() => import("./pages/SignUp"));
const ProductDetails = lazy(() => import("./pages/ProductDetails"));
const Checkout = lazy(() => import("./pages/Checkout"));
const CheckoutSuccess = lazy(() => import("./pages/CheckoutSuccess"));
const LoadTestCheckout = lazy(() => import("./pages/LoadTestCheckout"));
const Login = lazy(() => import("./pages/Login"));
const AddProduct = lazy(() => import("./pages/admin/AddProduct"));
const AddManager = lazy(() => import("./pages/admin/AddManager"));
const ManageUsers = lazy(() => import("./pages/admin/ManageUsers"));
const AdminDashboard = lazy(() => import("./pages/admin/AdminDashboard"));
const ManagerDashboard = lazy(() => import("./pages/admin/ManagerDashboard"));

function AppShell() {
    const [drawerOpen, setDrawerOpen] = useState(false);
    const location = useLocation();

    const toggleDrawer = (nextState?: boolean) => {
        setDrawerOpen((prev) => (typeof nextState === "boolean" ? nextState : !prev));
    };

    const isHomePage = location.pathname === "/";

    return (
        <>
            <Header onMenuClick={toggleDrawer} />
            {!isHomePage && <Sidebar drawerOpen={drawerOpen} toggleDrawer={toggleDrawer} temporaryOnly />}
            <Suspense fallback={<LoadingState label="Loading page..." fullHeight />}>
                <Routes>
                    <Route path="/" element={<HomePage drawerOpen={drawerOpen} toggleDrawer={toggleDrawer} />} />
                    <Route path="/product/:id" element={<ProductDetails />} />
                    <Route path="/login" element={<Login />} />
                    <Route path="/signup" element={<SignUp />} />

                    <Route element={<AdminRoute />}>
                        <Route path="/admin/dashboard" element={<AdminDashboard />} />
                        <Route path="/admin/add-product" element={<AddProduct />} />
                        <Route path="/admin/add-manager" element={<AddManager />} />
                        <Route path="/admin/users" element={<ManageUsers />} />
                    </Route>

                    <Route element={<ManagerRoute />}>
                        <Route path="/manager/dashboard" element={<ManagerDashboard />} />
                        <Route path="/manager/add-product" element={<AddProduct />} />
                        <Route path="/manager/users" element={<ManageUsers />} />
                    </Route>

                    <Route
                        path="/checkout"
                        element={
                            <ProtectedRoute>
                                <Checkout />
                            </ProtectedRoute>
                        }
                    />
                    <Route path="/checkout/loadtest" element={<LoadTestCheckout />} />
                    <Route path="/checkout/success" element={<CheckoutSuccess />} />
                    <Route path="/checkout/cancel" element={<Navigate to="/checkout" replace />} />
                    <Route path="*" element={<Navigate to="/" replace />} />
                </Routes>
            </Suspense>
        </>
    );
}

export default function App() {
    return (
        <AuthProvider>
            <CartProvider>
                <Router>
                    <AppShell />
                </Router>
            </CartProvider>
        </AuthProvider>
    );
}
