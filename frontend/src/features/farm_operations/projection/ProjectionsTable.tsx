import { Link } from 'react-router-dom'
import CollectionView from '../../../components/ui/CollectionView'
import Pager from '../../../components/ui/Pager'
import RecordCard from '../../../components/ui/RecordCard'
import ViewToggle from '../../../components/ui/ViewToggle'
import { useCollectionView } from '../../../components/ui/useCollectionView'
import { Card } from '../components/ui'
import { usePagination } from '../../../hooks/usePagination'
import type { QualityProjection } from '../models/types'
import {
  YIELD_FACTOR_HINT,
  fmtCompleteness,
  fmtDefects,
  fmtScore,
  fmtYieldFactor,
} from './projectionInfo'

/** Proyección de calidad de cada ciclo activo, en el dashboard (dashboards-alertas §3.4) */
export default function ProjectionsTable({
  projections,
  showFarm,
}: {
  projections: QualityProjection[]
  showFarm: boolean
}) {
  const shown = usePagination(projections)
  const describeCycle = (p: QualityProjection) =>
    showFarm ? `${p.farm_name} · ciclo ${p.cycle_number}` : `Ciclo ${p.cycle_number}`
  const view = useCollectionView('farm_projections')
  return (
    <Card title="Proyección de calidad" actions={projections.length > 0 && <ViewToggle state={view} />}>
      {projections.length === 0 ? (
        <p className="text-sm text-gray-500">No hay ciclos activos para proyectar.</p>
      ) : (
        <>
          <CollectionView
            state={view}
            renderTable={() => (
              <div className="-mx-5 overflow-x-auto px-5">
                <table className="w-full min-w-[640px] text-sm">
                  <thead>
                    <tr className="border-b border-gray-100 text-left text-xs uppercase tracking-wide text-gray-400">
                      <th className="py-2 pr-3 font-medium">Lote</th>
                      <th className="py-2 pr-3 font-medium text-right">Puntaje</th>
                      <th className="py-2 pr-3 font-medium text-right">Defectos</th>
                      <th className="py-2 pr-3 font-medium text-right" title={YIELD_FACTOR_HINT}>Factor</th>
                      <th className="py-2 font-medium text-right">Datos</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-gray-50">
                    {shown.visible.map((p) => (
                      <tr key={p.crop_cycle_id}>
                        <td className="py-2 pr-3">
                          <Link to={`/cultivo/lotes/${p.plot_id}`} className="font-medium text-gray-900 hover:text-emerald-800">
                            {p.plot_name}
                          </Link>
                          <span className="block text-xs text-gray-400">
                            {describeCycle(p)}
                          </span>
                        </td>
                        <td className="py-2 pr-3 text-right font-medium text-gray-900">{fmtScore(p)}</td>
                        <td className="py-2 pr-3 text-right text-gray-600">{fmtDefects(p)}</td>
                        <td className="py-2 pr-3 text-right text-gray-600">{fmtYieldFactor(p)}</td>
                        <td className="py-2 text-right text-gray-600">{fmtCompleteness(p)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            renderCards={() =>
              shown.visible.map((p) => (
                <RecordCard
                  key={p.crop_cycle_id}
                  title={<Link to={`/cultivo/lotes/${p.plot_id}`} className="rounded hover:text-emerald-200 focus-visible:outline-white/70">{p.plot_name}</Link>}
                  subtitle={describeCycle(p)}
                  fields={[
                    { label: 'Defectos', value: fmtDefects(p) },
                    { label: <span title={YIELD_FACTOR_HINT}>Factor</span>, value: fmtYieldFactor(p) },
                    { label: 'Datos', value: fmtCompleteness(p) },
                  ]}
                  highlight={{ label: 'Puntaje', value: fmtScore(p) }}
                />
              ))
            }
          />
          <Pager state={shown} />
          <p className="mt-3 text-xs text-gray-400">
            {projections[0].disclaimer} Los datos que aún no existen (cosecha, beneficio, secado) se proyectan con los
            valores típicos de cada finca.
          </p>
        </>
      )}
    </Card>
  )
}
