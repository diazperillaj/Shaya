import { Link } from 'react-router-dom'
import { Warehouse } from 'lucide-react'
import CollectionView from '../../../components/ui/CollectionView'
import Pager from '../../../components/ui/Pager'
import RecordCard from '../../../components/ui/RecordCard'
import ViewToggle from '../../../components/ui/ViewToggle'
import { useCollectionView } from '../../../components/ui/useCollectionView'
import { Card, EmptyState } from '../components/ui'
import { usePagination } from '../../../hooks/usePagination'
import { fmtDate, fmtNumber, plural } from '../format'
import { LABOR_INFO } from '../labors/laborConfig'
import type { CycleState, DashboardSummary, FarmRanking } from '../models/types'

const HARVEST_STATUS = {
  waiting: 'Antes de la cosecha',
  open: 'En cosecha',
  harvested: 'Cosechado',
}

const harvestEstimate = (cycle: CycleState): string =>
  cycle.estimated_harvest
    ? `Estimada: ${fmtDate(cycle.estimated_harvest)} (±14 días)`
    : 'Registra la floración para estimarla'

/** Estado de los ciclos activos: lo que el caficultor revisa cada día (§3.4) */
export function CyclesTable({ cycles, showFarm }: { cycles: CycleState[]; showFarm: boolean }) {
  const shown = usePagination(cycles)
  const view = useCollectionView('farm_cycles')
  return (
    <Card title="Estado de los ciclos" actions={cycles.length > 0 && <ViewToggle state={view} />}>
      {cycles.length === 0 ? (
        <p className="text-sm text-gray-500">No hay ciclos activos.</p>
      ) : (
        <CollectionView
          state={view}
          renderTable={() => (
            <div className="-mx-5 overflow-x-auto px-5">
              <table className="w-full min-w-[640px] text-sm">
                <thead>
                  <tr className="border-b border-gray-100 text-left text-xs uppercase tracking-wide text-gray-400">
                    <th className="py-2 pr-3 font-medium">Lote</th>
                    <th className="py-2 pr-3 font-medium">Ciclo</th>
                    <th className="py-2 pr-3 font-medium">Última labor</th>
                    <th className="py-2 pr-3 font-medium">Cosecha</th>
                    <th className="py-2 font-medium text-right">Alertas</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-gray-50">
                  {shown.visible.map((cycle) => (
                    <tr key={cycle.crop_cycle_id}>
                      <td className="py-2 pr-3">
                        <Link to={`/cultivo/lotes/${cycle.plot_id}`} className="font-medium text-gray-900 hover:text-emerald-800">
                          {cycle.plot_name}
                        </Link>
                        {showFarm && <span className="block text-xs text-gray-400">{cycle.farm_name}</span>}
                      </td>
                      <td className="py-2 pr-3 text-gray-600">
                        Ciclo {cycle.cycle_number}
                        <span className="block text-xs text-gray-400">{plural(cycle.days, 'día', 'días')}</span>
                      </td>
                      <td className="py-2 pr-3 text-gray-600">
                        {cycle.last_labor ? (
                          <>
                            {LABOR_INFO[cycle.last_labor.kind]?.label ?? cycle.last_labor.kind}
                            <span className="block text-xs text-gray-400">{fmtDate(cycle.last_labor.date)}</span>
                          </>
                        ) : (
                          <span className="text-gray-400">Sin labores</span>
                        )}
                      </td>
                      <td className="py-2 pr-3 text-gray-600">
                        {HARVEST_STATUS[cycle.harvest_status]}
                        {cycle.harvest_status === 'waiting' && (
                          <span className="block text-xs text-gray-400">{harvestEstimate(cycle)}</span>
                        )}
                      </td>
                      <td className="py-2 text-right">
                        {cycle.alerts > 0 ? (
                          <span className="rounded-full bg-amber-50 px-2 py-0.5 text-xs font-medium text-amber-800">{cycle.alerts}</span>
                        ) : (
                          <span className="text-xs text-gray-300">—</span>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          renderCards={() =>
            shown.visible.map((cycle) => (
              <RecordCard
                key={cycle.crop_cycle_id}
                title={
                  <Link to={`/cultivo/lotes/${cycle.plot_id}`} className="rounded hover:text-emerald-200 focus-visible:outline-white/70">{cycle.plot_name}</Link>
                }
                subtitle={showFarm && cycle.farm_name}
                badge={
                  cycle.alerts > 0 && (
                    <span className="rounded-full bg-amber-50 px-2 py-0.5 text-xs font-medium text-amber-800">
                      {plural(cycle.alerts, 'alerta', 'alertas')}
                    </span>
                  )
                }
                fields={[
                  { label: 'Ciclo', value: `${cycle.cycle_number} · ${plural(cycle.days, 'día', 'días')}` },
                  {
                    label: 'Última labor',
                    value: cycle.last_labor
                      ? `${LABOR_INFO[cycle.last_labor.kind]?.label ?? cycle.last_labor.kind} · ${fmtDate(cycle.last_labor.date)}`
                      : 'Sin labores',
                  },
                  {
                    label: 'Cosecha',
                    value: (
                      <>
                        {HARVEST_STATUS[cycle.harvest_status]}
                        {cycle.harvest_status === 'waiting' && (
                          <span className="block text-xs text-gray-500">{harvestEstimate(cycle)}</span>
                        )}
                      </>
                    ),
                    wide: true,
                  },
                ]}
              />
            ))
          }
        />
      )}
      <Pager state={shown} />
    </Card>
  )
}

const healthTone = (value: number | null, threshold: number | null) => {
  if (value === null) return 'text-gray-300'
  if (threshold !== null && value >= threshold) return 'bg-red-50 text-red-700'
  return 'bg-emerald-50 text-emerald-800'
}

const fmtPercentage = (value: number | null): string => (value === null ? '—' : `${fmtNumber(value, 1)} %`)

function BrocaBadge({ row }: { row: FarmRanking }) {
  return (
    <span className={`rounded-full px-2 py-0.5 text-xs font-medium ${healthTone(row.broca_pct, row.broca_threshold)}`}>
      {fmtPercentage(row.broca_pct)}
    </span>
  )
}

/** Riesgos · desvíos · recordatorios */
function AlertCounts({ row }: { row: FarmRanking }) {
  return (
    <>
      <span className="text-red-700">{row.alerts_high}</span>
      <span className="text-gray-300"> · </span>
      <span className="text-amber-700">{row.alerts_medium}</span>
      <span className="text-gray-300"> · </span>
      <span className="text-sky-700">{row.alerts_info}</span>
    </>
  )
}

/** Ranking de fincas y mapa de sanidad (§3.5) */
export function FarmRankingTable({ rows, onSelect }: { rows: FarmRanking[]; onSelect: (farmId: number) => void }) {
  const ranked = [...rows].sort((a, b) => (b.yield_pct ?? -1) - (a.yield_pct ?? -1))
  const shown = usePagination(ranked)
  const view = useCollectionView('farm_ranking')
  return (
    <Card title="Fincas: producción, calidad y sanidad" actions={<ViewToggle state={view} />}>
      <CollectionView
        state={view}
        renderTable={() => (
          <div className="-mx-5 overflow-x-auto px-5">
            <table className="w-full min-w-[760px] text-sm">
              <thead>
                <tr className="border-b border-gray-100 text-left text-xs uppercase tracking-wide text-gray-400">
                  <th className="py-2 pr-3 font-medium">Finca</th>
                  <th className="py-2 pr-3 text-right font-medium">Pergamino</th>
                  <th className="py-2 pr-3 text-right font-medium">Rendimiento</th>
                  <th className="py-2 pr-3 text-right font-medium">Puntaje</th>
                  <th className="py-2 pr-3 text-center font-medium">Broca</th>
                  <th className="py-2 pr-3 text-center font-medium">Roya</th>
                  <th className="py-2 text-right font-medium">Alertas</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-gray-50">
                {shown.visible.map((row) => (
                  <tr key={row.farm_id}>
                    <td className="py-2 pr-3">
                      <button
                        type="button"
                        onClick={() => onSelect(row.farm_id)}
                        className="text-left font-medium text-gray-900 hover:text-emerald-800"
                      >
                        {row.farm_name}
                      </button>
                      <span className="block text-xs text-gray-400">{plural(row.plots_active, 'lote', 'lotes')}</span>
                    </td>
                    <td className="py-2 pr-3 text-right text-gray-600">{fmtNumber(row.parchment_kg, 0, 'kg')}</td>
                    <td className="py-2 pr-3 text-right text-gray-600">
                      {fmtPercentage(row.yield_pct)}
                    </td>
                    <td className="py-2 pr-3 text-right text-gray-600">{row.score_avg === null ? '—' : fmtNumber(row.score_avg, 1)}</td>
                    <td className="py-2 pr-3 text-center">
                      <BrocaBadge row={row} />
                    </td>
                    <td className="py-2 pr-3 text-center text-xs text-gray-600">
                      {fmtPercentage(row.roya_pct)}
                    </td>
                    <td className="py-2 text-right text-xs">
                      <AlertCounts row={row} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        renderCards={() =>
          shown.visible.map((row) => (
            <RecordCard
              key={row.farm_id}
              title={
                <button type="button" onClick={() => onSelect(row.farm_id)} className="rounded text-left hover:text-emerald-200 focus-visible:outline-white/70">
                  {row.farm_name}
                </button>
              }
              subtitle={plural(row.plots_active, 'lote', 'lotes')}
              fields={[
                { label: 'Rendimiento', value: fmtPercentage(row.yield_pct) },
                { label: 'Puntaje', value: row.score_avg === null ? null : fmtNumber(row.score_avg, 1) },
                { label: 'Broca', value: <BrocaBadge row={row} /> },
                { label: 'Roya', value: fmtPercentage(row.roya_pct) },
                { label: 'Alertas', value: <AlertCounts row={row} /> },
              ]}
              highlight={{ label: 'Pergamino', value: fmtNumber(row.parchment_kg, 0, 'kg') }}
            />
          ))
        }
      />
      <Pager state={shown} />
      <p className="mt-3 text-xs text-gray-400">
        Broca y roya: el mayor de los últimos muestreos de sus lotes; en rojo, sobre el umbral de la finca. Alertas: riesgos ·
        desvíos · recordatorios.
      </p>
    </Card>
  )
}

/** Café guardado en finca, por entrar al inventario (§3.5) */
export function StoredCoffee({ summary }: { summary: DashboardSummary }) {
  const shown = usePagination(summary.stored_dryings)
  return (
    <Card title="Café guardado en finca">
      {summary.stored_dryings.length === 0 ? (
        <EmptyState icon={Warehouse} title="No hay pergamino guardado" description="Todo el café cerrado ya salió de las fincas." />
      ) : (
        <ul className="grid grid-cols-1 gap-x-8 text-sm md:grid-cols-2">
          {shown.visible.map((drying) => (
            <li key={drying.drying_id} className="flex items-center justify-between gap-3 border-b border-gray-50 py-2">
              <Link to={`/cultivo/secados/${drying.drying_id}`} className="min-w-0 hover:text-emerald-800">
                <span className="font-medium text-gray-900">Secado {drying.drying_id}</span>
                <span className="block truncate text-xs text-gray-400">
                  {drying.farm_name} · cerrado el {fmtDate(drying.end_date)} · hace {plural(drying.days, 'día', 'días')}
                </span>
              </Link>
              <span className="whitespace-nowrap text-gray-600">{fmtNumber(drying.output_kg, 1, 'kg')}</span>
            </li>
          ))}
        </ul>
      )}
      <Pager state={shown} />
    </Card>
  )
}
