import { useEffect, useId, useMemo, useRef, useState } from 'react'
import { Check, ChevronDown, Lock, Search, X } from 'lucide-react'

/**
 * Selector con búsqueda: un modal para elegir una opción de una lista larga,
 * en vez de recorrer un `<select>` nativo.
 *
 * No sabe de dominio: sirve igual para lotes de café, caficultores o
 * clientes. Cada opción puede traer una línea secundaria (`description`), un
 * dato a la derecha (`meta`), un grupo, y palabras clave extra para que la
 * búsqueda encuentre por variedad, caficultor o ID sin ensuciar la etiqueta.
 *
 * Se usa en dos piezas: `PickerField` es el campo que reemplaza al select en
 * el formulario, y abre el `PickerModal`.
 */

export interface PickerOption<V extends string | number = number> {
  value: V
  /** Línea principal: "7 · Caturra | Bolsa 250g" */
  label: string
  /** Línea secundaria: "Proceso 12 · Juan Pérez" */
  description?: string
  /** Dato a la derecha: "40 disp." */
  meta?: string
  /** Encabezado del grupo: "Disponibles" / "Agotados" */
  group?: string
  disabled?: boolean
  /** Por qué no se puede elegir: "sin unidades libres en esta venta" */
  disabledReason?: string
  /** Términos extra por los que también se puede buscar */
  keywords?: string[]
}

// ─── Búsqueda ────────────────────────────────────────────────────────────────

/**
 * Pasa un texto a minúsculas y sin acentos, guardando a qué posición del
 * texto original corresponde cada carácter: así se puede resaltar lo que
 * coincidió aunque "Caturra" se haya buscado como "caturra" o "Antioquía"
 * como "antioquia".
 */
function fold(text: string): { folded: string; map: number[] } {
  let folded = ''
  const map: number[] = []
  for (let i = 0; i < text.length; i++) {
    const normalized = text[i]
      .normalize('NFD')
      .replace(/[̀-ͯ]/g, '')
      .toLowerCase()
    for (const char of normalized) {
      folded += char
      map.push(i)
    }
  }
  return { folded, map }
}

const plain = (text: string): string => fold(text).folded

const terms = (query: string): string[] =>
  plain(query).split(/\s+/).filter(Boolean)

function matches<V extends string | number>(
  option: PickerOption<V>,
  searchTerms: string[],
): boolean {
  if (searchTerms.length === 0) return true
  const haystack = plain(
    [option.label, option.description ?? '', String(option.value), ...(option.keywords ?? [])]
      .join(' '),
  )
  return searchTerms.every((term) => haystack.includes(term))
}

type Range = [number, number]

/** Tramos del texto que coinciden con la búsqueda, ya unidos y ordenados */
function highlightRanges(text: string, searchTerms: string[]): Range[] {
  const { folded, map } = fold(text)
  const found: Range[] = []
  for (const term of searchTerms) {
    const at = folded.indexOf(term)
    if (at === -1) continue
    found.push([map[at], map[at + term.length - 1] + 1])
  }
  found.sort((a, b) => a[0] - b[0])

  const merged: Range[] = []
  for (const [start, end] of found) {
    const last = merged[merged.length - 1]
    if (last && start <= last[1]) last[1] = Math.max(last[1], end)
    else merged.push([start, end])
  }
  return merged
}

function Highlighted({ text, searchTerms }: { text: string; searchTerms: string[] }) {
  const ranges = highlightRanges(text, searchTerms)
  if (ranges.length === 0) return <>{text}</>

  const pieces: React.ReactNode[] = []
  let cursor = 0
  ranges.forEach(([start, end], index) => {
    if (start > cursor) pieces.push(text.slice(cursor, start))
    pieces.push(
      <mark key={index} className="bg-amber-200 text-amber-900 rounded px-0.5">
        {text.slice(start, end)}
      </mark>,
    )
    cursor = end
  })
  if (cursor < text.length) pieces.push(text.slice(cursor))
  return <>{pieces}</>
}

// ─── Modal ───────────────────────────────────────────────────────────────────

interface PickerModalProps<V extends string | number> {
  title: string
  options: PickerOption<V>[]
  value?: V | null
  onSelect: (value: V) => void
  onClose: () => void
  searchPlaceholder?: string
  emptyLabel?: string
  /** Nombre de lo que se lista, para el contador: "lotes", "clientes" */
  itemsLabel?: string
}

export function PickerModal<V extends string | number>({
  title,
  options,
  value,
  onSelect,
  onClose,
  searchPlaceholder = 'Buscar…',
  emptyLabel = 'Sin opciones disponibles',
  itemsLabel = 'opciones',
}: PickerModalProps<V>) {
  const baseId = useId()
  const [query, setQuery] = useState('')
  const [active, setActive] = useState(0)
  const listRef = useRef<HTMLDivElement>(null)
  const itemRefs = useRef<Record<number, HTMLButtonElement | null>>({})

  const searchTerms = useMemo(() => terms(query), [query])
  const visible = useMemo(
    () => options.filter((option) => matches(option, searchTerms)),
    [options, searchTerms],
  )

  /** Grupos en el orden en que aparecen; las opciones sin grupo van primero */
  const groups = useMemo(() => {
    const byName = new Map<string, PickerOption<V>[]>()
    for (const option of visible) {
      const name = option.group ?? ''
      if (!byName.has(name)) byName.set(name, [])
      byName.get(name)!.push(option)
    }
    return Array.from(byName.entries())
  }, [visible])

  /** Posición de cada opción en la lista plana, para moverse con el teclado */
  const flat = useMemo(() => groups.flatMap(([, items]) => items), [groups])
  const indexOf = (option: PickerOption<V>) => flat.indexOf(option)

  // Al abrir, la opción elegida es la activa; al buscar, la primera elegible
  useEffect(() => {
    const selected = flat.findIndex((option) => option.value === value)
    const first = flat.findIndex((option) => !option.disabled)
    setActive(selected >= 0 ? selected : first >= 0 ? first : 0)
    // Solo al cambiar la búsqueda: mientras no se busque, la selección manda
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [query, options])

  useEffect(() => {
    itemRefs.current[active]?.scrollIntoView({ block: 'nearest' })
  }, [active])

  /**
   * Escape cierra solo este modal. Se escucha en captura y se detiene ahí
   * mismo porque `useEscapeKey` escucha en `window` sin pila de diálogos: sin
   * esto, un Escape cerraría también el formulario que abrió el selector.
   */
  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (event.key !== 'Escape') return
      event.stopImmediatePropagation()
      event.preventDefault()
      onClose()
    }
    window.addEventListener('keydown', onKey, true)
    return () => window.removeEventListener('keydown', onKey, true)
  }, [onClose])

  const move = (step: number) => {
    if (flat.length === 0) return
    let next = active
    for (let i = 0; i < flat.length; i++) {
      next = (next + step + flat.length) % flat.length
      if (!flat[next].disabled) break
    }
    setActive(next)
  }

  const handleKeyDown = (event: React.KeyboardEvent) => {
    if (event.key === 'ArrowDown') {
      event.preventDefault()
      move(1)
    } else if (event.key === 'ArrowUp') {
      event.preventDefault()
      move(-1)
    } else if (event.key === 'Enter') {
      event.preventDefault()
      const option = flat[active]
      if (option && !option.disabled) onSelect(option.value)
    }
  }

  const optionId = (index: number) => `${baseId}-option-${index}`

  return (
    <div
      className="fixed inset-0 flex items-center justify-center bg-black/60 backdrop-blur-sm z-[60] p-4 animate-fadeIn"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose()
      }}
    >
      <div
        role="dialog"
        aria-modal="true"
        aria-label={title}
        onKeyDown={handleKeyDown}
        className="bg-white rounded-2xl shadow-2xl w-full max-w-lg max-h-[85vh] flex flex-col text-left animate-slideUp dark:ring-1 dark:ring-white/10"
      >
        {/* Encabezado */}
        <div className="bg-emerald-900 dark:bg-emerald-950 rounded-t-2xl px-5 py-4 flex items-center justify-between flex-shrink-0">
          <h2 className="text-base font-semibold text-white">{title}</h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Cerrar"
            className="text-white/80 hover:text-white hover:bg-white/10 rounded-lg p-2 transition duration-150 ease-out"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        {/* Buscador */}
        <div className="px-5 pt-4 pb-3 flex-shrink-0">
          <div className="relative">
            <Search className="absolute left-3 top-1/2 -translate-y-1/2 w-4 h-4 text-gray-400" />
            <input
              // El teclado entra directo a buscar: es el único propósito del modal
              autoFocus
              value={query}
              onChange={(event) => setQuery(event.target.value)}
              placeholder={searchPlaceholder}
              role="combobox"
              aria-expanded
              aria-controls={`${baseId}-list`}
              aria-activedescendant={flat.length > 0 ? optionId(active) : undefined}
              className="w-full pl-10 pr-4 py-2.5 text-sm border border-gray-200 rounded-xl focus:outline-none focus:border-emerald-600 focus:ring-2 focus:ring-emerald-600/25"
            />
          </div>
          <p className="text-xs text-gray-400 mt-2 ps-1">
            {query
              ? `${visible.length} de ${options.length} ${itemsLabel}`
              : `${options.length} ${itemsLabel}`}
          </p>
        </div>

        {/* Lista */}
        <div
          ref={listRef}
          id={`${baseId}-list`}
          role="listbox"
          aria-label={title}
          className="px-3 pb-3 overflow-y-auto flex-1 scrollbar-thin"
        >
          {flat.length === 0 && (
            <p className="px-4 py-10 text-center text-sm text-gray-400">
              {query ? 'Nada coincide con la búsqueda' : emptyLabel}
            </p>
          )}

          {groups.map(([name, items]) => (
            <div key={name || 'sin-grupo'}>
              {name && (
                <p className="sticky top-0 bg-white px-3 py-1.5 text-xs font-semibold uppercase tracking-wider text-gray-400">
                  {name}
                </p>
              )}
              {items.map((option) => {
                const index = indexOf(option)
                const isActive = index === active
                const isSelected = option.value === value
                return (
                  <button
                    key={String(option.value)}
                    type="button"
                    id={optionId(index)}
                    ref={(element) => {
                      itemRefs.current[index] = element
                    }}
                    role="option"
                    tabIndex={-1}
                    aria-selected={isSelected}
                    aria-disabled={option.disabled}
                    disabled={option.disabled}
                    onMouseEnter={() => !option.disabled && setActive(index)}
                    onClick={() => onSelect(option.value)}
                    className={`w-full flex items-start gap-3 text-left px-3 py-2.5 rounded-xl transition-colors duration-150 ${
                      option.disabled
                        ? 'opacity-55 cursor-not-allowed'
                        : isActive
                          ? 'bg-emerald-50'
                          : 'hover:bg-gray-50'
                    }`}
                  >
                    <span className="flex-1 min-w-0">
                      <span className="flex items-center gap-2">
                        <span
                          className={`text-sm truncate ${
                            isSelected ? 'font-semibold text-emerald-900' : 'text-gray-800'
                          }`}
                        >
                          <Highlighted text={option.label} searchTerms={searchTerms} />
                        </span>
                        {isSelected && (
                          <Check className="w-4 h-4 text-emerald-700 flex-shrink-0" />
                        )}
                      </span>
                      {option.description && (
                        <span className="block text-xs text-gray-500 truncate">
                          <Highlighted text={option.description} searchTerms={searchTerms} />
                        </span>
                      )}
                      {option.disabled && option.disabledReason && (
                        <span className="flex items-center gap-1 text-xs text-amber-700 mt-0.5">
                          <Lock className="w-3 h-3 flex-shrink-0" /> {option.disabledReason}
                        </span>
                      )}
                    </span>
                    {option.meta && (
                      <span className="text-xs text-gray-500 whitespace-nowrap pt-0.5">
                        {option.meta}
                      </span>
                    )}
                  </button>
                )
              })}
            </div>
          ))}
        </div>
      </div>
    </div>
  )
}

// ─── Campo ───────────────────────────────────────────────────────────────────

interface PickerFieldProps<V extends string | number> {
  options: PickerOption<V>[]
  value?: V | null
  onChange: (value: V) => void
  /** Etiqueta del campo; se omite si el formulario ya pone la suya */
  label?: string
  required?: boolean
  /** Texto cuando no hay nada elegido */
  placeholder?: string
  /** Título del modal; por defecto, la etiqueta */
  title?: string
  searchPlaceholder?: string
  emptyLabel?: string
  itemsLabel?: string
  /** Para barras de filtros: más angosto y sin ocupar todo el ancho */
  compact?: boolean
  disabled?: boolean
  className?: string
}

export function PickerField<V extends string | number>({
  options,
  value,
  onChange,
  label,
  required = false,
  placeholder = 'Seleccionar…',
  title,
  searchPlaceholder,
  emptyLabel,
  itemsLabel,
  compact = false,
  disabled = false,
  className = '',
}: PickerFieldProps<V>) {
  const [open, setOpen] = useState(false)
  const selected = options.find((option) => option.value === value)

  return (
    <div className={`flex flex-col gap-1.5 ${className}`}>
      {label && (
        <label className="text-sm font-semibold text-gray-700">
          {label} {required && '*'}
        </label>
      )}

      <button
        type="button"
        onClick={() => setOpen(true)}
        disabled={disabled}
        aria-haspopup="dialog"
        aria-expanded={open}
        className={`w-full flex items-center gap-3 text-left text-sm border border-gray-200 rounded-xl bg-white ${
          compact ? 'px-3 py-2' : 'px-4 py-2.5'
        } hover:border-emerald-600/60 focus:outline-none focus-visible:border-emerald-600 focus-visible:ring-2 focus-visible:ring-emerald-600/25 disabled:bg-gray-50 disabled:text-gray-500 disabled:cursor-not-allowed transition-colors duration-150`}
      >
        <span className="flex-1 min-w-0">
          {selected ? (
            <>
              <span className="block truncate text-gray-800">{selected.label}</span>
              {selected.description && (
                <span className="block text-xs text-gray-500 truncate">
                  {selected.description}
                </span>
              )}
            </>
          ) : (
            <span className="text-gray-400">{placeholder}</span>
          )}
        </span>
        {selected?.meta && (
          <span className="text-xs text-gray-500 whitespace-nowrap">{selected.meta}</span>
        )}
        <ChevronDown className="w-4 h-4 text-gray-400 flex-shrink-0" />
      </button>

      {open && (
        <PickerModal
          title={title ?? label ?? 'Seleccionar'}
          options={options}
          value={value}
          onSelect={(next) => {
            onChange(next)
            setOpen(false)
          }}
          onClose={() => setOpen(false)}
          searchPlaceholder={searchPlaceholder}
          emptyLabel={emptyLabel}
          itemsLabel={itemsLabel}
        />
      )}
    </div>
  )
}
