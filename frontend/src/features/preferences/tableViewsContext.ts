import { createContext, useContext } from 'react'
import type { TableView, TableViews } from './models/types'

interface TableViewsContextType {
  /** Vistas elegidas por el usuario; una tabla sin elección no aparece */
  views: TableViews
  /** Aún no llegan las vistas guardadas */
  loading: boolean
  /** Cambia la vista de una tabla y la recuerda en la base de datos */
  setView: (tableKey: string, view: TableView) => void
}

/** Lo llena `TableViewsProvider` */
export const TableViewsContext = createContext<TableViewsContextType | null>(null)

export function useTableViews(): TableViewsContextType {
  const ctx = useContext(TableViewsContext)
  if (!ctx) throw new Error('useTableViews must be used inside TableViewsProvider')
  return ctx
}
