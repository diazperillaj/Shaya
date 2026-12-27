// features/inventoryProcessed/models/columns.ts

import type { ColumnDef } from '@tanstack/react-table'
import type { Process, ProcessCostProduct } from './types'
import type { GeneralExpense } from '../../expenses/models/types'

const fmtCOP = (n: number | null | undefined): string => {
  if (typeof n !== 'number' || Number.isNaN(n)) return '$ 0'
  return n.toLocaleString('es-CO', {
    style: 'currency',
    currency: 'COP',
    maximumFractionDigits: 0,
  })
}

const fmtNumber = (n: number | null | undefined, suffix = ''): string => {
  if (typeof n !== 'number' || Number.isNaN(n)) return `0${suffix}`
  return `${n}${suffix}`
}

export const ProcessColumns: ColumnDef<Process>[] = [
  {
    accessorKey: 'id',
    header: 'ID',
  },

  {
    accessorKey: 'invoice_number',
    header: 'No. Factura',
    meta: { card: 'title', cardPrefix: 'Factura ' },
  },

  {
    accessorKey: 'process_date',
    header: 'Fecha',
  },

  {
    accessorKey: 'parchment_kg',
    header: 'Pergamino (Kg)',
    cell: ({ getValue }) => fmtNumber(getValue() as number | undefined, ' Kg'),
  },

  {
    accessorKey: 'resultant_kg',
    header: 'Resultante (Kg)',
    cell: ({ getValue }) => fmtNumber(getValue() as number | undefined, ' Kg'),
  },

  {
    accessorKey: 'yield_percentage',
    header: 'Rendimiento (%)',
    cell: ({ getValue }) => fmtNumber(getValue() as number | undefined, ' %'),
  },

  {
    accessorKey: 'subtotal',
    header: 'Subtotal',
    cell: ({ getValue }) => fmtCOP(getValue() as number),
  },

  {
    accessorKey: 'iva',
    header: 'IVA',
    cell: ({ getValue }) => fmtCOP(getValue() as number),
  },

  {
    accessorKey: 'total',
    header: 'Total',
    meta: { card: 'highlight' },
    cell: ({ getValue }) => fmtCOP(getValue() as number),
  },

  {
    accessorKey: 'observations',
    header: 'Observaciones',
    meta: { card: 'wide' },
    cell: ({ getValue }) => {
      const value = (getValue() as string | undefined)?.trim()
      return value ? value : 'Sin observacion'
    },
  },

  {
    // This column is handled by DataTable to render Edit + View buttons.
    // The cell renderer is overridden in InventoryProcessedPage via the
    // DataTable `extraActions` prop (or however your DataTable exposes it).
    accessorKey: 'edit',
    header: 'Acciones',
    cell: () => null,
  },
]

// ─── Costos por producto (solo lectura, dentro del modal de detalle) ─────────

export const ProcessCostProductColumns: ColumnDef<ProcessCostProduct>[] = [
  {
    accessorKey: 'product_name',
    header: 'Producto',
    cell: ({ row }) =>
      row.original.product_name ?? `Producto #${row.original.product_id}`,
  },
  {
    accessorKey: 'bag_quantity',
    header: 'Bolsas',
    meta: { narrow: true },
  },
  {
    accessorKey: 'product_expenses_per_bag',
    header: 'Gastos prod. / bolsa',
    cell: ({ getValue }) => fmtCOP(getValue() as number),
  },
  {
    accessorKey: 'unit_cost',
    header: 'Costo unitario',
    cell: ({ getValue }) => {
      const v = getValue() as number | null
      return v == null ? '—' : fmtCOP(v)
    },
  },
  {
    accessorKey: 'total_cost',
    header: 'Costo del lote',
    meta: { card: 'highlight' },
    cell: ({ getValue }) => {
      const v = getValue() as number | null
      return v == null ? '—' : fmtCOP(v)
    },
  },
]

// ─── Gastos del proceso (con acciones, dentro del modal de detalle) ──────────

export const ProcessExpenseColumns: ColumnDef<GeneralExpense>[] = [
  {
    accessorKey: 'expense_date',
    header: 'Fecha',
  },
  {
    accessorKey: 'category_name',
    header: 'Categoría',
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
    accessorKey: 'amount',
    header: 'Valor',
    meta: { card: 'highlight' },
    cell: ({ getValue }) => fmtCOP(getValue() as number),
  },
  {
    accessorKey: 'edit',
    header: 'Acciones',
    cell: () => null,
  },
]