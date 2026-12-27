import { ChevronLeft, ChevronRight } from 'lucide-react'
import type { PaginationState } from '../../hooks/usePagination'

const PAGE_BUTTON =
  'flex h-8 w-9 items-center justify-center rounded-lg bg-emerald-900 text-white shadow-sm transition-[transform,background-color,opacity] duration-150 ease-out hover:bg-emerald-800 active:scale-[0.96] disabled:cursor-not-allowed disabled:opacity-40 disabled:hover:bg-emerald-900 disabled:active:scale-100'

/**
 * Paginación de una tabla o lista (`usePagination`): «11–20 de 81 · Página 2
 * de 9» y las flechas, como en las tablas del resto de la app. No aparece si
 * todo cabe en una página.
 */
export default function Pager<T>({ state }: { state: PaginationState<T> }) {
  if (state.pages <= 1) return null
  return (
    <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-gray-100 pt-3">
      <p className="text-xs text-gray-500 tabular-nums">
        {state.from}–{state.to} de {state.total} · Página{' '}
        <span className="font-semibold text-emerald-900">{state.page}</span> de{' '}
        <span className="font-semibold text-emerald-900">{state.pages}</span>
      </p>
      <div className="flex gap-2">
        <button type="button" onClick={state.prev} disabled={!state.canPrev} aria-label="Página anterior" className={PAGE_BUTTON}>
          <ChevronLeft className="h-4 w-4" />
        </button>
        <button type="button" onClick={state.next} disabled={!state.canNext} aria-label="Página siguiente" className={PAGE_BUTTON}>
          <ChevronRight className="h-4 w-4" />
        </button>
      </div>
    </div>
  )
}
