import { Children, type ReactNode } from 'react'
import { RowsSkeleton } from './Busy'
import type { CollectionViewState } from './useCollectionView'

/** Las primeras cards entran una tras otra; las demás, junto con la última */
const STAGGER_MS = 30
const STAGGERED = 8

interface CollectionViewProps {
  state: CollectionViewState
  renderTable: () => ReactNode
  /** Una `RecordCard` por registro */
  renderCards: () => ReactNode
  /** Sin registros: lo que se lee en la vista de cards (la tabla pone su propio aviso) */
  emptyMessage?: string
}

/**
 * Los mismos registros como tabla o como cards, según `useCollectionView`.
 * Al cambiar, la vista anterior se desvanece y la nueva entra en su lugar.
 *
 * Las cards se acomodan al ancho disponible (página, tarjeta o diálogo).
 */
export default function CollectionView({ state, renderTable, renderCards, emptyMessage }: CollectionViewProps) {
  if (state.loading) return <RowsSkeleton />
  return (
    <div
      className={`transition-[opacity,transform] ease-out ${
        state.leaving ? 'pointer-events-none scale-[0.985] opacity-0 duration-[120ms]' : 'duration-200'
      }`}
    >
      {state.shown === 'table' ? (
        renderTable()
      ) : emptyMessage ? (
        <p className="rounded-2xl border border-gray-200/70 bg-white px-6 py-12 text-center text-sm text-gray-500 shadow-sm">
          {emptyMessage}
        </p>
      ) : (
        <ul className="grid grid-cols-[repeat(auto-fill,minmax(min(100%,17rem),1fr))] gap-4">
          {Children.map(renderCards(), (card, index) => (
            <li
              className={`min-w-0 ${state.entering ? 'animate-cardIn motion-reduce:animate-none' : ''}`}
              style={state.entering ? { animationDelay: `${Math.min(index, STAGGERED) * STAGGER_MS}ms` } : undefined}
            >
              {card}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
