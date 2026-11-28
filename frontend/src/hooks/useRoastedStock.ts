import { useCallback, useEffect, useState } from 'react'
import { fetchRoastedCoffeeInventory } from '../features/sales/services/sales.api'
import type { RoastedCoffeeProduct } from '../features/sales/models/types'

/**
 * Lotes de café tostado con su stock: la fuente única para los formularios
 * que lo mueven (ventas, movimientos, ferias).
 *
 * Hay que llamar a `refresh()` después de cada operación que descuente o
 * devuelva unidades. Sin eso, el select sigue mostrando el stock de cuando
 * se abrió la pantalla: se asignan dos bolsas a una feria y el selector
 * sigue ofreciendo las tres de antes.
 */
export function useRoastedStock(): {
  products: RoastedCoffeeProduct[]
  refresh: () => void
} {
  const [products, setProducts] = useState<RoastedCoffeeProduct[]>([])
  const [tick, setTick] = useState(0)

  useEffect(() => {
    let cancelled = false
    fetchRoastedCoffeeInventory()
      .then((rows) => {
        if (!cancelled) setProducts(rows)
      })
      .catch(() => {
        if (!cancelled) setProducts([])
      })
    return () => {
      cancelled = true
    }
  }, [tick])

  const refresh = useCallback(() => setTick((previous) => previous + 1), [])

  return { products, refresh }
}
