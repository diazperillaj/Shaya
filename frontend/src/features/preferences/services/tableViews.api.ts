import type { TableView, TableViewApi, TableViews } from '../models/types'
import { apiErrorMessage } from '../../../utils/apiError'

const TABLE_VIEWS_URL = '/api/v1/preferences/table-views'

/** Vistas que eligió el usuario de la sesión */
export const fetchTableViews = async (): Promise<TableViews> => {
  const res = await fetch(TABLE_VIEWS_URL, { credentials: 'include' })
  if (!res.ok) throw new Error('Error obteniendo las vistas de las tablas')

  const data: TableViewApi[] = await res.json()
  return Object.fromEntries(data.map(({ table_key, view }) => [table_key, view]))
}

export const saveTableView = async (tableKey: string, view: TableView): Promise<void> => {
  const res = await fetch(`${TABLE_VIEWS_URL}/${tableKey}`, {
    method: 'PUT',
    credentials: 'include',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ view }),
  })
  if (!res.ok) {
    const data = await res.json().catch(() => ({}))
    throw new Error(apiErrorMessage(data, 'Error guardando la vista de la tabla'))
  }
}
