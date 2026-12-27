import type { ColumnDef } from '@tanstack/react-table'
import type { GeneralExpense } from './types'

const fmtCOP = (n: number | null | undefined): string => {
  if (typeof n !== 'number' || Number.isNaN(n)) return '$ 0'
  return n.toLocaleString('es-CO', {
    style: 'currency',
    currency: 'COP',
    maximumFractionDigits: 0,
  })
}

export const ExpenseColumns: ColumnDef<GeneralExpense>[] = [
  {
    accessorKey: 'id',
    header: 'ID',
  },

  {
    accessorKey: 'expense_date',
    header: 'Fecha',
  },

  {
    accessorKey: 'category_name',
    header: 'Categoría',
    meta: { card: 'badge' },
    cell: ({ getValue }) => (
      <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium border bg-emerald-100 text-emerald-800 border-emerald-200">
        {getValue() as string}
      </span>
    ),
  },

  {
    accessorKey: 'description',
    header: 'Motivo',
    meta: { card: 'title' },
  },

  {
    accessorKey: 'payment_method_name',
    header: 'Pagado con',
  },

  {
    id: 'origin',
    header: 'Origen',
    // De dónde viene el gasto: el detalle de un proceso, el cierre de una
    // feria, o directamente de esta pestaña.
    cell: ({ row }) => {
      const { process_invoice, fair_name } = row.original
      if (fair_name) {
        return (
          <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium border bg-amber-100 text-amber-800 border-amber-200">
            Feria {fair_name}
          </span>
        )
      }
      if (process_invoice) {
        return (
          <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-medium border bg-gray-100 text-gray-700 border-gray-200">
            Factura {process_invoice}
          </span>
        )
      }
      return <span className="text-gray-400">—</span>
    },
  },

  {
    accessorKey: 'amount',
    header: 'Valor',
    meta: { card: 'highlight' },
    cell: ({ getValue }) => (
      <span className="font-semibold text-red-700">{fmtCOP(getValue() as number)}</span>
    ),
  },

  {
    accessorKey: 'edit',
    header: 'Acciones',
    cell: () => null,
  },
]
