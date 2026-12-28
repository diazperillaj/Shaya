import type { ReactNode } from 'react'

export interface RecordField {
  label: ReactNode
  value: ReactNode
  /** Ocupa todo el ancho de la card (correos, direcciones, observaciones…) */
  wide?: boolean
}

interface RecordCardProps {
  title: ReactNode
  /** Texto antes del título, cuando este solo no se entiende («Factura 123») */
  titlePrefix?: string
  /** Identificador corto, sobre el título */
  eyebrow?: ReactNode
  subtitle?: ReactNode
  /** Estado o categoría, en la esquina */
  badge?: ReactNode
  fields?: RecordField[]
  /** La cifra que más importa del registro, al pie */
  highlight?: { label: ReactNode; value: ReactNode }
  actions?: ReactNode
}

const isEmpty = (value: ReactNode) => value === null || value === undefined || value === false || value === ''

/**
 * Un registro como card: lo mismo que muestra una fila de tabla, con sus
 * datos etiquetados. Se usa dentro de `CollectionView`; `DataTable` la arma
 * sola a partir de sus columnas.
 *
 * La cabecera es verde: un enlace en `title` debe aclararse al pasar el cursor.
 */
export default function RecordCard({ title, titlePrefix, eyebrow, subtitle, badge, fields = [], highlight, actions }: RecordCardProps) {
  return (
    <article className="flex h-full flex-col rounded-2xl border border-gray-200/70 bg-white text-left text-sm text-gray-700 shadow-sm transition-[border-color,box-shadow] duration-150 ease-out hover:border-emerald-200 hover:shadow-md">
      {/* Mismo verde del menú lateral. Su radio descuenta el borde de la card */}
      <header className="flex items-center justify-between gap-3 rounded-t-[15px] bg-emerald-900 px-4 py-3 text-white dark:bg-[#0c2a21]">
        <div className="min-w-0">
          {!isEmpty(eyebrow) && <p className="text-xs tabular-nums text-emerald-200/80">{eyebrow}</p>}
          <h3 className="break-words text-base font-semibold">{titlePrefix}{isEmpty(title) ? '—' : title}</h3>
          {!isEmpty(subtitle) && <div className="text-xs text-emerald-200/80">{subtitle}</div>}
        </div>
        {!isEmpty(badge) && <div className="flex-shrink-0">{badge}</div>}
      </header>

      <div className="flex flex-1 flex-col gap-3 p-4">
        {fields.length > 0 && (
          <dl className="grid grid-cols-2 gap-x-4 gap-y-2.5">
            {fields.map(({ label, value, wide }, index) => (
              <div key={index} className={`min-w-0 ${wide ? 'col-span-2' : ''}`}>
                <dt className="text-xs text-gray-500">{label}</dt>
                <dd className="break-words tabular-nums text-gray-900">{isEmpty(value) ? '—' : value}</dd>
              </div>
            ))}
          </dl>
        )}

        {(highlight || actions) && (
          <footer className="mt-auto flex flex-col gap-3 border-t border-gray-100 pt-3">
            {highlight && (
              <div className="flex items-baseline justify-between gap-3">
                <span className="text-xs text-gray-500">{highlight.label}</span>
                <span className="text-base font-semibold tabular-nums text-gray-900">
                  {isEmpty(highlight.value) ? '—' : highlight.value}
                </span>
              </div>
            )}
            {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
          </footer>
        )}
      </div>
    </article>
  )
}
