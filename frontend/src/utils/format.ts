const currencyFormatter = new Intl.NumberFormat(undefined, {
    style: "currency",
    currency: "USD",
    maximumFractionDigits: 2,
});

export function formatCurrency(amount: number): string {
    return currencyFormatter.format(amount);
}
