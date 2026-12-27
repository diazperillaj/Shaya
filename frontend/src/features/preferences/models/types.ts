/** Cómo se muestra una tabla: en filas o en cards */
export type TableView = 'table' | 'cards'

/** Vista elegida por el usuario en cada tabla, por la clave de la tabla */
export type TableViews = Partial<Record<string, TableView>>

export interface TableViewApi {
  table_key: string
  view: TableView
}
