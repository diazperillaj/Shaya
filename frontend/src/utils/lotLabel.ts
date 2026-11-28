/**
 * Cómo se nombra el café en toda la aplicación.
 *
 * El problema que resuelve: dos bolsas de la misma presentación que vienen
 * de lotes distintos son el mismo "Bolsa 250g" en pantalla, y quien vende no
 * tiene cómo distinguirlas. La etiqueta identifica el **lote**, no solo la
 * presentación, y se arma siempre igual —aquí— en vez de en cada formulario.
 *
 * El formato de los lotes tostados es el mismo que devuelve el backend en
 * `DetailRoastedCoffee.lot_label`, para que el reporte de la feria y los
 * formularios digan exactamente lo mismo.
 */

/** Lote de café tostado: "7 - Caturra | Bolsa 250g" */
export function lotLabel(
  lotId: number,
  variety: string | null | undefined,
  presentation: string,
): string {
  const lot = variety ? `${lotId} - ${variety}` : `${lotId}`
  return `${lot} | ${presentation}`
}

/** Lote de pergamino: "Lote 12 - Caturra" */
export function parchmentLabel(id: number, variety?: string | null): string {
  return variety ? `Lote ${id} - ${variety}` : `Lote ${id}`
}

/** Maquilado (el lote completo, antes de separarlo por presentación) */
export function maquiladoLabel(id: number, variety?: string | null): string {
  return variety ? `Maquilado ${id} - ${variety}` : `Maquilado ${id}`
}

/** Gramos por bolsa de una presentación: "250 g por bolsa" */
export function presentationDetail(gramsPerBag?: number | null): string | undefined {
  return gramsPerBag ? `${gramsPerBag} g por bolsa` : undefined
}

/** Disponibilidad, con la misma redacción en todas las pantallas */
export function availability(amount: number, unit: 'bolsas' | 'kg' = 'bolsas'): string {
  if (unit === 'kg') return `${amount} Kg disp.`
  return `${amount} disp.`
}

/** Grupo al que pertenece una opción según su disponibilidad */
export function stockGroup(amount: number): 'Disponibles' | 'Agotados' {
  return amount > 0 ? 'Disponibles' : 'Agotados'
}

/**
 * Deja las opciones con stock antes de las agotadas, conservando el orden
 * dentro de cada grupo: el selector muestra los grupos en el orden en que
 * aparecen, y lo primero que se busca es lo que sí se puede elegir.
 */
export function stockFirst<T extends { group?: string }>(options: T[]): T[] {
  return [...options].sort(
    (a, b) => Number(a.group === 'Agotados') - Number(b.group === 'Agotados'),
  )
}
