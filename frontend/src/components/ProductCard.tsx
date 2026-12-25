import { Card, CardActionArea, CardContent, Typography } from "@mui/material";
import { LazyLoadImage } from "react-lazy-load-image-component";
import { Link as RouterLink } from "react-router-dom";
import type { Product } from "../types/models";

interface ProductCardProps {
    product: Product;
}

function ProductCard({ product }: ProductCardProps) {
    const primaryImage = product.images?.[0] || "";

    return (
        <Card sx={{ height: "100%", display: "flex", flexDirection: "column" }}>
            <CardActionArea
                component={RouterLink}
                to={`/product/${product.id}`}
                sx={{ height: "100%", display: "flex", flexDirection: "column", alignItems: "stretch" }}
            >
                <LazyLoadImage
                    alt={product.name}
                    src={primaryImage}
                    effect="blur"
                    width="100%"
                    height="180px"
                    style={{ objectFit: "cover", display: "block" }}
                />
                <CardContent sx={{ flexGrow: 1 }}>
                    <Typography variant="h6" gutterBottom>
                        {product.name}
                    </Typography>
                    <Typography variant="body2" color="text.secondary" sx={{ minHeight: 40, mb: 1 }}>
                        {product.description}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                        Category: {product.category}
                    </Typography>
                </CardContent>
            </CardActionArea>
        </Card>
    );
}

export default ProductCard;
