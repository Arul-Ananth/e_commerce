import { useEffect, useMemo, useState } from "react";
import {
    Alert,
    Button,
    Paper,
    Snackbar,
    Table,
    TableBody,
    TableCell,
    TableContainer,
    TableHead,
    TableRow,
    Typography,
} from "@mui/material";
import { useNavigate } from "react-router-dom";
import { fetchProducts, deleteProduct, extractApiErrorMessage } from "../../api/ApiService";
import ConfirmDialog from "../../components/ConfirmDialog";
import DashboardLayout from "../../components/DashboardLayout";
import { LoadingState } from "../../components/PageState";
import { formatCurrency } from "../../utils/format";
import type { Product } from "../../types/models";

interface ProductRow {
    id: number;
    name: string;
    price: number;
    shortDescription: string;
}

export default function AdminDashboard() {
    const navigate = useNavigate();
    const [products, setProducts] = useState<Product[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [pendingDeleteId, setPendingDeleteId] = useState<number | null>(null);
    const [deleting, setDeleting] = useState(false);
    const [actionError, setActionError] = useState<string | null>(null);

    useEffect(() => {
        const load = async () => {
            setLoading(true);
            setError("");
            try {
                const data = await fetchProducts("All");
                setProducts(Array.isArray(data) ? data : []);
            } catch (err) {
                console.error("Failed to load products", err);
                setError(extractApiErrorMessage(err, "Failed to load products."));
            } finally {
                setLoading(false);
            }
        };

        load().catch((e: unknown) => console.error("Product load error", e));
    }, []);

    const handleConfirmRemove = async () => {
        if (pendingDeleteId === null) {
            return;
        }

        setDeleting(true);
        try {
            await deleteProduct(pendingDeleteId);
            setProducts((prev) => prev.filter((p) => p.id !== pendingDeleteId));
            setPendingDeleteId(null);
        } catch (err) {
            console.error("Failed to delete product", err);
            setActionError(extractApiErrorMessage(err, "Failed to remove product."));
        } finally {
            setDeleting(false);
        }
    };

    const rows = useMemo<ProductRow[]>(() => {
        return products.map((p) => {
            const raw = p.description || "";
            const shortDescription = raw.length > 140 ? `${raw.slice(0, 140)}...` : raw;
            return {
                id: p.id,
                name: p.name || "Untitled",
                price: Number(p.price) || 0,
                shortDescription,
            };
        });
    }, [products]);

    const actions = [
        { label: "Add Product", onClick: () => navigate("/admin/add-product") },
        { label: "Add Manager", onClick: () => navigate("/admin/add-manager") },
        { label: "Manage Users", onClick: () => navigate("/admin/users") },
    ];

    return (
        <>
            <DashboardLayout
                title="Admin Dashboard"
                subtitle="Manage products, users, and staff access."
                actions={actions}
            >
                <Typography variant="h5" gutterBottom>
                    Product List
                </Typography>

                {loading && <LoadingState label="Loading products..." />}
                {error && (
                    <Alert severity="error" sx={{ mb: 2 }}>
                        {error}
                    </Alert>
                )}
                {!loading && !error && rows.length === 0 && <Alert severity="info">No products found.</Alert>}

                {!loading && !error && rows.length > 0 && (
                    <TableContainer component={Paper} variant="outlined">
                        <Table>
                            <TableHead>
                                <TableRow>
                                    <TableCell>Name</TableCell>
                                    <TableCell>Price</TableCell>
                                    <TableCell>Short Description</TableCell>
                                    <TableCell align="right">Actions</TableCell>
                                </TableRow>
                            </TableHead>
                            <TableBody>
                                {rows.map((row) => (
                                    <TableRow key={row.id}>
                                        <TableCell>{row.name}</TableCell>
                                        <TableCell>{formatCurrency(row.price)}</TableCell>
                                        <TableCell>{row.shortDescription}</TableCell>
                                        <TableCell align="right">
                                            <Button color="error" variant="outlined" onClick={() => setPendingDeleteId(row.id)}>
                                                Remove
                                            </Button>
                                        </TableCell>
                                    </TableRow>
                                ))}
                            </TableBody>
                        </Table>
                    </TableContainer>
                )}
            </DashboardLayout>

            <ConfirmDialog
                open={pendingDeleteId !== null}
                title="Remove product?"
                message="Remove this product? This cannot be undone."
                confirmLabel="Remove"
                loading={deleting}
                onConfirm={handleConfirmRemove}
                onClose={() => setPendingDeleteId(null)}
            />

            <Snackbar open={Boolean(actionError)} autoHideDuration={5000} onClose={() => setActionError(null)}>
                <Alert severity="error" onClose={() => setActionError(null)}>
                    {actionError}
                </Alert>
            </Snackbar>
        </>
    );
}
