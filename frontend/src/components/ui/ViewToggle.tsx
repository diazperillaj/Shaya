import { LayoutGrid, Table2 } from 'lucide-react'
import type { CollectionViewState } from './useCollectionView'

const OPTIONS = [
  { view: 'table', label: 'Ver como tabla', icon: Table2 },
  { view: 'cards', label: 'Ver como cards', icon: LayoutGrid },
] as const

/** Selector tabla / cards; el fondo verde se desliza hasta la vista elegida */
export default function ViewToggle({ state }: { state: CollectionViewState }) {
  return (
    <div
      role="group"
      aria-label="Vista"
      className="relative flex w-fit rounded-lg border border-gray-200 bg-white p-0.5 shadow-sm"
    >
      <span
        aria-hidden
        className={`absolute inset-y-0.5 left-0.5 w-9 rounded-md bg-emerald-900 transition-[transform,opacity] duration-200 ease-out ${
          state.selected === 'cards' ? 'translate-x-full' : ''
        } ${state.loading ? 'opacity-0' : ''}`}
      />
      {OPTIONS.map(({ view, label, icon: Icon }) => {
        const active = !state.loading && state.selected === view
        return (
          <button
            key={view}
            type="button"
            onClick={() => state.select(view)}
            disabled={state.loading}
            aria-label={label}
            aria-pressed={active}
            title={label}
            className={`relative flex h-8 w-9 items-center justify-center rounded-md transition-colors duration-150 ${
              active ? 'text-white' : 'text-gray-500 hover:text-emerald-800'
            }`}
          >
            <Icon className="h-4 w-4" />
          </button>
        )
      })}
    </div>
  )
}
