import { Card, CardActionArea, CardContent, CardMedia, Typography } from "@mui/material";
import type { Product } from "../types/models";

interface ProductCardProps {
    product: Product;
}

function ProductCard({ product }: ProductCardProps) {
    const primaryImage = product.images?.[0] || "";

    return (
        <Card sx={{ height: "100%", display: "flex", flexDirection: "column" }}>
            <CardActionArea
                href={`/product/${product.id}`}
                sx={{ height: "100%", display: "flex", flexDirection: "column", alignItems: "stretch" }}
            >
                <CardMedia
                    component="img"
                    height="180"
                    image={primaryImage}
                    alt={product.name}
                    loading="lazy"
                    sx={{ objectFit: "cover" }}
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
