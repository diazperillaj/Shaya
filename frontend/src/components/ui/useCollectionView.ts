import { useEffect, useState } from 'react'
import type { TableView } from '../../features/preferences/models/types'
import { useTableViews } from '../../features/preferences/tableViewsContext'

/** Lo que tarda en irse la vista anterior y en terminar de entrar la nueva */
const LEAVE_MS = 120
const ENTER_MS = 500

type Motion = { phase: 'leaving'; from: TableView } | { phase: 'entering' } | null

export interface CollectionViewState {
  /** La vista elegida (la que marca el selector) */
  selected: TableView
  /** La vista que está en pantalla: durante la salida, todavía la anterior */
  shown: TableView
  leaving: boolean
  entering: boolean
  /** Aún no se sabe qué vista eligió el usuario */
  loading: boolean
  select: (view: TableView) => void
}

/**
 * Vista de una tabla (filas o cards), recordada con la clave `viewKey`.
 *
 * La usan `ViewToggle` (el selector) y `CollectionView` (el contenido). Solo
 * se anima cuando el usuario cambia de vista, no al abrir la pantalla ni al
 * pasar de página.
 */
export function useCollectionView(viewKey: string): CollectionViewState {
  const { views, loading, setView } = useTableViews()
  const [motion, setMotion] = useState<Motion>(null)
  const selected = views[viewKey] ?? 'table'
  const shown = motion?.phase === 'leaving' ? motion.from : selected

  useEffect(() => {
    if (!motion) return
    const leaving = motion.phase === 'leaving'
    const timer = setTimeout(() => setMotion(leaving ? { phase: 'entering' } : null), leaving ? LEAVE_MS : ENTER_MS)
    return () => clearTimeout(timer)
  }, [motion])

  return {
    selected,
    shown,
    leaving: motion?.phase === 'leaving',
    entering: motion?.phase === 'entering',
    loading,
    select: (view) => {
      if (view === selected) return
      // Arrepentirse a mitad de la salida devuelve la vista que aún se ve
      setMotion(view === shown ? null : { phase: 'leaving', from: shown })
      setView(viewKey, view)
    },
  }
}
