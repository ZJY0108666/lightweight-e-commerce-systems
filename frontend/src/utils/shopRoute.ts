export function shopPath(shopId: number | string, path = ''): string {
  const base = `/shops/${shopId}`
  if (!path) return base
  return `${base}${path.startsWith('/') ? path : `/${path}`}`
}

export function shopProductPath(shopId: number | string, productId: number | string): string {
  return shopPath(shopId, `/products/${productId}`)
}

export function shopMenuPath(shopId: number | string): string {
  return shopPath(shopId, '/menu')
}

export function shopProductsPath(shopId: number | string): string {
  return shopPath(shopId, '/products')
}

export function shopPlanPath(shopId: number | string): string {
  return shopPath(shopId, '/plan')
}
