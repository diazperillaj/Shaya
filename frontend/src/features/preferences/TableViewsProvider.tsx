import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { useAuth } from '../auth/AuthContext'
import { fetchTableViews, saveTableView } from './services/tableViews.api'
import type { TableView, TableViews } from './models/types'
import { TableViewsContext } from './tableViewsContext'

/**
 * Vista (tabla o cards) que el usuario eligió en cada tabla.
 *
 * Se guarda en la base de datos, así que lo acompaña en cualquier equipo. Si
 * no se pueden leer o guardar, las tablas siguen funcionando: abren como
 * tabla y el cambio dura hasta recargar.
 */
export function TableViewsProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth()
  const userId = user?.id ?? null
  const [loaded, setLoaded] = useState<{ userId: number; views: TableViews } | null>(null)
  // Los guardados van uno tras otro: con clics seguidos, en la base queda el último
  const saving = useRef<Promise<void>>(Promise.resolve())

  useEffect(() => {
    if (userId === null) return
    let current = true
    fetchTableViews()
      .catch((error): TableViews => {
        console.error(error)
        return {}
      })
      .then((views) => {
        if (current) setLoaded({ userId, views })
      })
    return () => {
      current = false
    }
  }, [userId])

  const setView = useCallback((tableKey: string, view: TableView) => {
    setLoaded((prev) => prev && { ...prev, views: { ...prev.views, [tableKey]: view } })
    saving.current = saving.current.then(() => saveTableView(tableKey, view)).catch(console.error)
  }, [])

  const value = useMemo(() => {
    const ready = loaded !== null && loaded.userId === userId
    return { views: ready ? loaded.views : {}, loading: !ready, setView }
  }, [loaded, userId, setView])

  return <TableViewsContext.Provider value={value}>{children}</TableViewsContext.Provider>
}
