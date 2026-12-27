import { useEffect, useMemo, useState } from "react";
import type { ChangeEvent } from "react";
import { useParams, useNavigate } from "react-router-dom";
import {
    Alert,
    Box,
    Typography,
    Button,
    Grid,
    Card,
    CardMedia,
    Rating,
    Snackbar,
    Stack,
    Radio,
    RadioGroup,
    FormControlLabel,
    FormControl,
    FormLabel,
} from "@mui/material";
import { alpha } from "@mui/material/styles";
import AddShoppingCartIcon from "@mui/icons-material/AddShoppingCart";
import FlashOnIcon from "@mui/icons-material/FlashOn";

import { fetchProduct, fetchReviews, extractApiErrorMessage } from "../api/ApiService";
import { useCart } from "../context/cart-context";
import { useAuth } from "../context/auth-context";
import { redirectToLogin } from "../utils/authUtils";
import { LoadingState, StatusMessage } from "../components/PageState";
import { DiscountChip, PriceDisplay } from "../components/PriceDisplay";
import type { Discount, Product, Review } from "../types/models";

function isDiscountActive(discount: Discount): boolean {
    const today = new Date();
    const start = discount.startDate ? new Date(`${discount.startDate}T00:00:00`) : null;
    const end = discount.endDate ? new Date(`${discount.endDate}T23:59:59`) : null;
    if (start && start > today) {
        return false;
    }
    return !end || end >= today;
}

function getBestDiscount(discounts: Discount[]): Discount | null {
    const activeDiscounts = discounts.filter(isDiscountActive);
    if (!activeDiscounts.length) {
        return null;
    }
    return activeDiscounts.reduce((best, current) => (current.percentage > best.percentage ? current : best));
}

function ProductDetails() {
    const { id } = useParams<{ id: string }>();
    const navigate = useNavigate();

    const [product, setProduct] = useState<Product | null>(null);
    const [reviews, setReviews] = useState<Review[]>([]);
    const [selectedDiscount, setSelectedDiscount] = useState<Discount | null>(null);
    const [hasUserSelectedDiscount, setHasUserSelectedDiscount] = useState(false);
    const [isLoading, setIsLoading] = useState(true);
    const [loadError, setLoadError] = useState("");
    const [cartFeedback, setCartFeedback] = useState<{ severity: "success" | "error"; message: string } | null>(null);

    const { addToCart } = useCart();
    const { isAuthenticated, user } = useAuth();

    useEffect(() => {
        const load = async () => {
            setIsLoading(true);
            setLoadError("");
            try {
                const [productData, reviewData] = await Promise.all([fetchProduct(id), fetchReviews(id)]);
                if (!productData) {
                    setProduct(null);
                    setReviews([]);
                    setLoadError("Product could not be loaded.");
                    return;
                }

                setProduct(productData);
                setReviews(reviewData);
                setSelectedDiscount(null);
                setHasUserSelectedDiscount(false);
            } catch (error) {
                console.error("Failed to load product details", error);
                setProduct(null);
                setReviews([]);
                setLoadError("Product could not be loaded.");
            } finally {
                setIsLoading(false);
            }
        };

        load().catch((error: unknown) => console.error("Failed to load product details", error));
    }, [id]);

    useEffect(() => {
        if (!product?.discounts?.length || selectedDiscount || hasUserSelectedDiscount) {
            return;
        }

        const bestDiscount = getBestDiscount(product.discounts);
        if (bestDiscount) {
            setSelectedDiscount(bestDiscount);
        }
    }, [product, selectedDiscount, hasUserSelectedDiscount]);

    const activeDiscounts = useMemo(() => (product?.discounts ? product.discounts.filter(isDiscountActive) : []), [product]);

    const isUserDiscountActive = (): boolean => {
        const percentage = user?.userDiscountPercentage || 0;
        if (percentage <= 0 || !user?.userDiscountStartDate) {
            return false;
        }

        const today = new Date();
        const start = new Date(`${user.userDiscountStartDate}T00:00:00`);
        const end = user.userDiscountEndDate ? new Date(`${user.userDiscountEndDate}T23:59:59`) : null;
        if (start > today) {
            return false;
        }
        return !end || end >= today;
    };

    const activeUserDiscountPercentage = isUserDiscountActive() ? Number(user?.userDiscountPercentage || 0) : 0;
    const totalDiscountPercentage = Math.min(100, (selectedDiscount?.percentage || 0) + activeUserDiscountPercentage);

    const calculatePrice = (): number => {
        if (!product) {
            return 0;
        }
        if (totalDiscountPercentage <= 0) {
            return Number(product.price);
        }

        const discountAmount = (Number(product.price) * totalDiscountPercentage) / 100;
        return Number((Number(product.price) - discountAmount).toFixed(2));
    };

    const handleAddToCart = async (redirectTarget?: string): Promise<boolean> => {
        if (!product) {
            return false;
        }
        if (!isAuthenticated) {
            redirectToLogin(navigate, redirectTarget ?? `/product/${product.id}`);
            return false;
        }

        try {
            const discountId = selectedDiscount?.id ?? (hasUserSelectedDiscount ? 0 : null);
            await addToCart(product, 1, discountId);
            setCartFeedback({ severity: "success", message: "Added to cart." });
            return true;
        } catch (error) {
            console.error("Error adding to cart:", error);
            setCartFeedback({ severity: "error", message: extractApiErrorMessage(error, "Failed to add item to cart.") });
            return false;
        }
    };

    const handleBuyNow = async () => {
        const added = await handleAddToCart("/checkout");
        if (added) {
            navigate("/checkout");
        }
    };

    const handleDiscountChange = (event: ChangeEvent<HTMLInputElement>) => {
        if (!product) {
            return;
        }

        const selectedValue = event.target.value;
        setHasUserSelectedDiscount(true);
        if (selectedValue === "none") {
            setSelectedDiscount(null);
            return;
        }

        const discountId = Number(selectedValue);
        if (!Number.isFinite(discountId)) {
            setSelectedDiscount(null);
            return;
        }

        const discount = product.discounts?.find((d) => d.id === discountId) ?? null;
        setSelectedDiscount(discount);
    };

    if (isLoading) {
        return <LoadingState label="Loading product..." fullHeight />;
    }

    if (loadError) {
        return <StatusMessage severity="error" message={loadError} />;
    }

    if (!product) {
        return <StatusMessage severity="info" message="Product not found." />;
    }

    return (
        <Box sx={{ p: { xs: 2, sm: 4 } }}>
            <Typography component="h1" variant="h4" gutterBottom>
                {product.name}
            </Typography>

            {activeDiscounts.length > 0 && (
                <Box sx={{ mt: 2 }}>
                    <FormControl component="fieldset" fullWidth>
                        <FormLabel component="legend" sx={{ mb: 1, color: "text.secondary" }}>
                            Select an Offer:
                        </FormLabel>
                        <RadioGroup
                            name="discount-group"
                            value={selectedDiscount?.id !== undefined ? String(selectedDiscount.id) : "none"}
                            onChange={handleDiscountChange}
                        >
                            <FormControlLabel
                                value="none"
                                control={<Radio color="primary" />}
                                label="Original Price (No Discount)"
                                sx={{ mb: 1 }}
                            />

                            {activeDiscounts.map((discount) => (
                                <FormControlLabel
                                    key={discount.id ?? `${discount.description}-${discount.percentage}`}
                                    value={String(discount.id)}
                                    sx={{ width: "100%", ml: 0, mb: 1, alignItems: "flex-start" }}
                                    control={<Radio color="success" sx={{ mt: 1 }} />}
                                    label={
                                        <Box
                                            sx={(theme) => ({
                                                p: 1.5,
                                                width: "100%",
                                                border: `1px dashed ${theme.palette.success.main}`,
                                                borderRadius: 1,
                                                bgcolor: alpha(theme.palette.success.main, 0.08),
                                                display: "flex",
                                                justifyContent: "space-between",
                                                alignItems: "center",
                                                ml: 1,
                                            })}
                                        >
                                            <Box>
                                                <Typography variant="body2" fontWeight="bold" color="success.main">
                                                    {discount.description || "Special Discount"}: {discount.percentage}% Off
                                                </Typography>
                                                <Typography variant="caption" color="text.secondary">
                                                    Valid from {discount.startDate} {discount.endDate ? `to ${discount.endDate}` : ""}
                                                </Typography>
                                            </Box>
                                        </Box>
                                    }
                                />
                            ))}
                        </RadioGroup>
                    </FormControl>
                </Box>
            )}

            <Grid container spacing={2} sx={{ mt: 2 }}>
                <Grid size={{ xs: 12, md: 6 }}>
                    <Grid container spacing={1}>
                        {product.images?.map((img, index) => (
                            <Grid key={`${img}-${index}`} size={{ xs: 6 }}>
                                <Card sx={{ height: "100%" }}>
                                    <CardMedia component="img" image={img} alt={`Product image ${index + 1}`} sx={{ height: 200, objectFit: "cover" }} />
                                </Card>
                            </Grid>
                        ))}
                    </Grid>
                </Grid>

                <Grid size={{ xs: 12, md: 6 }}>
                    <Typography variant="body1" sx={{ mb: 2 }}>
                        {product.description}
                    </Typography>
                    <Typography variant="subtitle1" color="text.secondary">
                        Category: {product.category}
                    </Typography>

                    <Box sx={{ mt: 1, mb: 2 }}>
                        <PriceDisplay
                            originalPrice={Number(product.price)}
                            finalPrice={calculatePrice()}
                            hasDiscount={totalDiscountPercentage > 0}
                            size="large"
                        />
                        {activeUserDiscountPercentage > 0 && (
                            <Box sx={{ mt: 1 }}>
                                <DiscountChip label={`User discount (-${activeUserDiscountPercentage}%)`} showIcon />
                            </Box>
                        )}
                    </Box>

                    <Stack spacing={2} sx={{ mt: 2, maxWidth: 400 }}>
                        <Stack direction="row" spacing={2}>
                            <Button variant="contained" color="primary" startIcon={<AddShoppingCartIcon />} onClick={() => void handleAddToCart()} sx={{ flexGrow: 1 }}>
                                Add to Cart
                            </Button>
                            <Button variant="contained" color="warning" startIcon={<FlashOnIcon />} onClick={() => void handleBuyNow()} sx={{ flexGrow: 1 }}>
                                Buy Now
                            </Button>
                        </Stack>
                    </Stack>
                </Grid>
            </Grid>

            <Box sx={{ mt: 5 }}>
                <Typography variant="h5" gutterBottom>
                    Customer Reviews
                </Typography>
                {reviews.length === 0 ? (
                    <Typography color="text.secondary">No reviews yet.</Typography>
                ) : (
                    reviews.map((review) => (
                        <Card key={review.id ?? `${review.user}-${review.comment}`} sx={{ mt: 2, p: 2 }}>
                            <Stack direction="row" spacing={1} alignItems="center" mb={1}>
                                <Typography variant="subtitle2" fontWeight="bold">
                                    {review.user}
                                </Typography>
                                <Rating value={review.rating} readOnly size="small" />
                            </Stack>
                            <Typography variant="body2">{review.comment}</Typography>
                        </Card>
                    ))
                )}
            </Box>
            <Snackbar open={Boolean(cartFeedback)} autoHideDuration={4000} onClose={() => setCartFeedback(null)}>
                {cartFeedback ? (
                    <Alert severity={cartFeedback.severity} onClose={() => setCartFeedback(null)}>
                        {cartFeedback.message}
                    </Alert>
                ) : undefined}
            </Snackbar>
        </Box>
    );
}

export default ProductDetails;
