export function canAddProductToCart(product: { available: boolean }): boolean {
  return product.available;
}
