import '@tanstack/react-table'
import type { RowData } from '@tanstack/react-table'

/** Lugar de una columna en la card; sin indicarlo, es un dato más */
export type CardSlot =
  /** Título (por defecto, la primera columna que no es el ID) */
  | 'title'
  /** Estado o categoría, en la esquina */
  | 'badge'
  /** La cifra que más importa, al pie */
  | 'highlight'
  /** Dato a todo el ancho (correos, direcciones, observaciones…) */
  | 'wide'

declare module '@tanstack/react-table' {
  // Los parámetros deben llamarse igual que en la librería
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  interface ColumnMeta<TData extends RowData, TValue> {
    /** Columna angosta: se encoge al contenido */
    narrow?: boolean
    /** Alineación; si no se indica, se deduce de los valores */
    align?: 'left' | 'right' | 'center'
    /** Lugar que ocupa en la vista de cards */
    card?: CardSlot
    /** Texto antes del título de la card, cuando el valor solo no se entiende («Factura 123») */
    cardPrefix?: string
  }
}
