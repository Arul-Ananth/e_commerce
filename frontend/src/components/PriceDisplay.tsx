import { Chip, Stack, Typography } from "@mui/material";
import LocalOfferIcon from "@mui/icons-material/LocalOffer";
import { formatCurrency } from "../utils/format";

interface DiscountChipProps {
    label: string;
    showIcon?: boolean;
    compact?: boolean;
}

export function DiscountChip({ label, showIcon = false, compact = false }: DiscountChipProps) {
    return (
        <Chip
            icon={showIcon ? <LocalOfferIcon fontSize="small" /> : undefined}
            label={label}
            size="small"
            color="success"
            variant="outlined"
            sx={compact ? { height: 22, "& .MuiChip-label": { px: 0.75, fontSize: "0.75rem" } } : undefined}
        />
    );
}

interface PriceDisplayProps {
    originalPrice: number;
    finalPrice?: number;
    hasDiscount?: boolean;
    quantity?: number;
    size?: "small" | "large";
}

export function PriceDisplay({
    originalPrice,
    finalPrice,
    hasDiscount = false,
    quantity,
    size = "small",
}: PriceDisplayProps) {
    const effectivePrice = finalPrice ?? originalPrice;
    const suffix = quantity !== undefined ? ` x ${quantity}` : "";

    if (size === "large") {
        if (hasDiscount) {
            return (
                <Stack spacing={0.25}>
                    <Typography variant="h6" color="text.secondary" sx={{ textDecoration: "line-through" }}>
                        {formatCurrency(originalPrice)}
                    </Typography>
                    <Typography variant="h4" color="success.main" fontWeight="bold">
                        {formatCurrency(effectivePrice)}
                    </Typography>
                </Stack>
            );
        }

        return <Typography variant="h5">Price: {formatCurrency(originalPrice)}</Typography>;
    }

    return (
        <Stack direction="row" alignItems="center" spacing={1}>
            {hasDiscount && (
                <Typography variant="caption" color="text.secondary" sx={{ textDecoration: "line-through" }}>
                    {formatCurrency(originalPrice)}
                </Typography>
            )}
            <Typography
                variant="body2"
                fontWeight={hasDiscount ? "bold" : "normal"}
                color={hasDiscount ? "success.main" : "text.primary"}
            >
                {formatCurrency(effectivePrice)}
                {suffix}
            </Typography>
        </Stack>
    );
}
