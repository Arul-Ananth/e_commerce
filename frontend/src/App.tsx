import { lazy, Suspense, useState } from "react";
import { BrowserRouter as Router, Navigate, Route, Routes } from "react-router-dom";
import Header from "./components/Header";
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

export default function App() {
    const [drawerOpen, setDrawerOpen] = useState(false);

    const toggleDrawer = (nextState?: boolean) => {
        setDrawerOpen((prev) => (typeof nextState === "boolean" ? nextState : !prev));
    };

    return (
        <AuthProvider>
            <CartProvider>
                <Router>
                    <Header onMenuClick={toggleDrawer} />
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
                </Router>
            </CartProvider>
        </AuthProvider>
    );
}
