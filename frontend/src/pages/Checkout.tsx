import { Fragment, useMemo, useState } from "react";
import {
    Box,
    Button,
    Card,
    CardContent,
    Divider,
    IconButton,
    List,
    ListItem,
    ListItemAvatar,
    Avatar,
    ListItemText,
    Stack,
    Typography,
    Alert,
    CircularProgress,
    Container,
} from "@mui/material";
import AddIcon from "@mui/icons-material/Add";
import RemoveIcon from "@mui/icons-material/Remove";
import DeleteOutlineIcon from "@mui/icons-material/DeleteOutline";
import { useNavigate } from "react-router-dom";
import { useCart } from "../context/cart-context";
import { useAuth } from "../context/auth-context";
import ApiService, { extractApiErrorMessage } from "../api/ApiService";
import { redirectToLogin } from "../utils/authUtils";
import { KeyValueRow, LoadingState } from "../components/PageState";
import { DiscountChip, PriceDisplay } from "../components/PriceDisplay";
import { formatCurrency } from "../utils/format";
import type { CartItem } from "../types/models";

const PENDING_CHECKOUT_ORDER_KEY = "pendingCheckoutOrderId";

export default function Checkout() {
    const navigate = useNavigate();
    const { cartItems, updateQuantity, removeFromCart, loading } = useCart();
    const { isAuthenticated } = useAuth();

    const [placing, setPlacing] = useState(false);
    const [error, setError] = useState("");

    const getItemPrice = (item: CartItem) => Number(item.finalPrice ?? item.price ?? 0);

    const subtotal = useMemo(
        () => cartItems.reduce((sum, item) => sum + getItemPrice(item) * (Number(item.quantity) || 0), 0),
        [cartItems],
    );

    const totalSavings = useMemo(
        () =>
            cartItems.reduce((sum, item) => {
                const originalPrice = Number(item.price) || 0;
                const finalPrice = getItemPrice(item);
                const qty = Number(item.quantity) || 0;
                return sum + (originalPrice - finalPrice) * qty;
            }, 0),
        [cartItems],
    );

    const handlePlaceOrder = async () => {
        setError("");

        if (!isAuthenticated) {
            redirectToLogin(navigate, "/checkout");
            return;
        }

        if (!cartItems.length) {
            setError("Your cart is empty.");
            return;
        }

        setPlacing(true);
        try {
            const res = await ApiService.startCheckout();
            if (res?.checkoutUrl) {
                if (res.orderId) {
                    sessionStorage.setItem(PENDING_CHECKOUT_ORDER_KEY, String(res.orderId));
                }
                window.location.href = res.checkoutUrl;
                return;
            }
            setError("Checkout session URL was not returned by server.");
        } catch (e) {
            setError(extractApiErrorMessage(e, "Failed to start checkout. Please try again."));
        } finally {
            setPlacing(false);
        }
    };

    const handleQtyDecrease = (id: number, qty: number) => {
        setError("");
        const next = Math.max(1, (qty || 1) - 1);
        updateQuantity(id, next).catch((e: unknown) => {
            console.error("Failed to decrease quantity", e);
            setError(extractApiErrorMessage(e, "Failed to update item quantity."));
        });
    };

    const handleQtyIncrease = (id: number, qty: number) => {
        setError("");
        const next = (qty || 0) + 1;
        updateQuantity(id, next).catch((e: unknown) => {
            console.error("Failed to increase quantity", e);
            setError(extractApiErrorMessage(e, "Failed to update item quantity."));
        });
    };

    const handleRemoveItem = (id: number) => {
        setError("");
        removeFromCart(id).catch((e: unknown) => {
            console.error("Failed to remove item", e);
            setError(extractApiErrorMessage(e, "Failed to remove item from cart."));
        });
    };

    if (loading) {
        return <LoadingState label="Loading cart..." fullHeight />;
    }

    if (!cartItems.length) {
        return (
            <Container maxWidth="md" sx={{ py: 4 }}>
                <Typography variant="h5" sx={{ mb: 1 }}>
                    Your cart is empty
                </Typography>
                <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
                    Add items to your cart and proceed to checkout.
                </Typography>
                <Button variant="contained" onClick={() => navigate("/")}>
                    Continue Shopping
                </Button>
            </Container>
        );
    }

    return (
        <Box sx={{ bgcolor: "background.default", py: 3 }}>
            <Container maxWidth="xl">
                <Typography component="h1" variant="h5" sx={{ mb: 2 }}>
                    Checkout
                </Typography>

                {error && (
                    <Alert severity="error" sx={{ mb: 2 }}>
                        {error}
                    </Alert>
                )}

                <Stack direction={{ xs: "column", md: "row" }} spacing={2}>
                    <Card sx={{ flex: 2, minWidth: 0 }}>
                        <CardContent>
                            <Typography variant="h6" sx={{ mb: 1.5 }}>
                                Items ({cartItems.length})
                            </Typography>
                            <Divider sx={{ mb: 1.5 }} />

                            <List disablePadding>
                                {cartItems.map((item) => {
                                    const productDiscount = item.productDiscount;
                                    const finalPrice = getItemPrice(item);
                                    const hasDiscount = Number(item.totalDiscountPercentage || 0) > 0;

                                    return (
                                        <Fragment key={item.id}>
                                            <ListItem
                                                component="li"
                                                secondaryAction={
                                                    <Stack direction="row" alignItems="center" spacing={0.5}>
                                                        <IconButton
                                                            size="small"
                                                            aria-label={`Decrease quantity for ${item.title}`}
                                                            onClick={() => handleQtyDecrease(item.id, item.quantity)}
                                                        >
                                                            <RemoveIcon fontSize="small" />
                                                        </IconButton>
                                                        <Typography variant="body2" sx={{ width: 28, textAlign: "center" }}>
                                                            {item.quantity}
                                                        </Typography>
                                                        <IconButton
                                                            size="small"
                                                            aria-label={`Increase quantity for ${item.title}`}
                                                            onClick={() => handleQtyIncrease(item.id, item.quantity)}
                                                        >
                                                            <AddIcon fontSize="small" />
                                                        </IconButton>
                                                        <IconButton
                                                            color="error"
                                                            size="small"
                                                            aria-label={`Remove ${item.title} from cart`}
                                                            onClick={() => handleRemoveItem(item.id)}
                                                        >
                                                            <DeleteOutlineIcon fontSize="small" />
                                                        </IconButton>
                                                    </Stack>
                                                }
                                            >
                                                <ListItemAvatar sx={{ mr: 2 }}>
                                                    <Avatar variant="rounded" src={item.imageUrl} alt={item.title} sx={{ width: 56, height: 56 }} />
                                                </ListItemAvatar>
                                                <ListItemText
                                                    primary={
                                                        <Typography variant="subtitle1" noWrap title={item.title}>
                                                            {item.title}
                                                        </Typography>
                                                    }
                                                    slotProps={{ secondary: { component: "div" } }}
                                                    secondary={
                                                        <Box sx={{ mt: 0.5 }}>
                                                            <PriceDisplay
                                                                originalPrice={Number(item.price)}
                                                                finalPrice={finalPrice}
                                                                hasDiscount={hasDiscount}
                                                                quantity={item.quantity}
                                                            />

                                                            {hasDiscount && (
                                                                <Stack direction="row" spacing={0.5} sx={{ mt: 0.5, flexWrap: "wrap", rowGap: 0.5 }}>
                                                                    {productDiscount && (
                                                                        <DiscountChip
                                                                            label={`${productDiscount.description || "Deal"} (-${productDiscount.percentage}%)`}
                                                                            showIcon
                                                                            compact
                                                                        />
                                                                    )}
                                                                    {Number(item.userDiscountPercentage || 0) > 0 && (
                                                                        <DiscountChip label={`User (-${item.userDiscountPercentage}%)`} compact />
                                                                    )}
                                                                    {Number(item.employeeDiscountPercentage || 0) > 0 && (
                                                                        <DiscountChip label={`Employee (-${item.employeeDiscountPercentage}%)`} compact />
                                                                    )}
                                                                </Stack>
                                                            )}
                                                        </Box>
                                                    }
                                                />
                                            </ListItem>
                                            <Divider component="li" role="presentation" />
                                        </Fragment>
                                    );
                                })}
                            </List>
                        </CardContent>
                    </Card>

                    <Card sx={{ flex: 1, minWidth: 280, height: "fit-content" }}>
                        <CardContent>
                            <Typography variant="h6" sx={{ mb: 1 }}>
                                Order Summary
                            </Typography>
                            <Divider sx={{ mb: 2 }} />

                            <Stack spacing={1.2}>
                                <KeyValueRow label="Subtotal" value={formatCurrency(subtotal)} />
                                {totalSavings > 0 && (
                                    <KeyValueRow
                                        label={
                                            <Typography color="success.main" variant="body2">
                                                Total Savings
                                            </Typography>
                                        }
                                        value={
                                            <Typography color="success.main" variant="body2">
                                                -{formatCurrency(totalSavings)}
                                            </Typography>
                                        }
                                    />
                                )}
                                <KeyValueRow label="Shipping" value="Free" />
                                <Divider />
                                <KeyValueRow
                                    label={<Typography variant="subtitle1">Total</Typography>}
                                    value={
                                        <Typography variant="subtitle1" color="primary">
                                            {formatCurrency(subtotal)}
                                        </Typography>
                                    }
                                />
                            </Stack>

                            <Button
                                variant="contained"
                                color="primary"
                                fullWidth
                                sx={{ mt: 2 }}
                                onClick={handlePlaceOrder}
                                disabled={placing || !cartItems.length}
                                startIcon={placing ? <CircularProgress size={18} color="inherit" /> : null}
                            >
                                {placing ? "Processing..." : "Place Order"}
                            </Button>

                            <Button variant="text" fullWidth sx={{ mt: 1 }} onClick={() => navigate("/")}>
                                Continue Shopping
                            </Button>
                        </CardContent>
                    </Card>
                </Stack>
            </Container>
        </Box>
    );
}
