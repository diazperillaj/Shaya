import { useCallback, useMemo, useState } from 'react'
import { BarChart3, ChevronDown, LayoutDashboard, RefreshCw } from 'lucide-react'
import GlobalChartDefs from '../../../components/charts/GlobalChartDefs'
import { CardSkeleton, ChartSkeleton } from '../../../components/ui/Busy'
import { BusyScope } from '../../../components/ui/busyContext'
import { useAuth } from '../../auth/AuthContext'
import { Button, ErrorMessage, PageHeader } from '../components/ui'
import { useLoader } from '../components/useLoader'
import { todayIso } from '../format'
import ProjectionsTable from '../projection/ProjectionsTable'
import {
  fetchCycleStates,
  fetchDashboardAlerts,
  fetchDashboardSummary,
  fetchFarmRanking,
  fetchProductionCharts,
  fetchQualityCharts,
  fetchQualityProjections,
  fetchSeasons,
} from '../services/dashboard.api'
import { fetchFarms } from '../services/farms.api'
import { AlertsPanel, RemindersCard } from './AlertsPanel'
import { ProductionSection, QualitySection } from './ChartSections'
import PeriodPicker from './PeriodPicker'
import { loadChoice, resolvePreset, saveChoice, type PeriodChoice } from './period'
import { CyclesTable, FarmRankingTable, StoredCoffee } from './RoleTables'
import SummaryCards, { SummaryCardsSkeleton } from './SummaryCards'
import { PickerField } from '../../../components/ui/PickerModal'

const wideScreen = () => typeof window !== 'undefined' && window.matchMedia('(min-width: 1024px)').matches

function initialChoice(today: string): PeriodChoice {
  const saved = loadChoice()
  if (saved?.preset === 'custom') return saved
  const preset = saved?.preset ?? 'year'
  // Los de cosecha se resuelven al llegar las temporadas; mientras, el último año
  return { preset, ...(resolvePreset(preset, [], today) ?? resolvePreset('year', [], today)!) }
}

/**
 * Dashboard del cultivo (dashboards-alertas): la pantalla de inicio del
 * caficultor y la entrada del administrador al módulo. Mismo dashboard para
 * ambos; cambia el alcance (el administrador elige una finca o todas).
 */
export default function FarmDashboardPage() {
  const { user } = useAuth()
  const isAdmin = user?.role === 'admin'
  const today = todayIso()
  const [farmId, setFarmId] = useState<number | null>(null)
  const [choice, setChoice] = useState<PeriodChoice>(() => initialChoice(today))
  const [chartsOpen, setChartsOpen] = useState(wideScreen)

  const { data: farms } = useLoader(useCallback(() => fetchFarms(), []))
  const { data: seasons } = useLoader(useCallback(() => fetchSeasons(farmId), [farmId]))

  // Los botones de cosecha dependen de las temporadas del alcance elegido: se resuelven al vuelo
  const period = useMemo<PeriodChoice>(() => {
    if (choice.preset === 'custom') return choice
    return { preset: choice.preset, ...(resolvePreset(choice.preset, seasons ?? [], today) ?? choice) }
  }, [choice, seasons, today])

  const changePeriod = (next: PeriodChoice) => {
    setChoice(next)
    saveChoice(next)
  }

  const scope = useMemo(() => ({ farmId, from: period.from, to: period.to }), [farmId, period.from, period.to])
  const state = useLoader(
    useCallback(() => Promise.all([fetchDashboardSummary(scope), fetchDashboardAlerts(scope.farmId)]), [scope]),
  )
  const charts = useLoader(
    useCallback(() => Promise.all([fetchProductionCharts(scope), fetchQualityCharts(scope)]), [scope]),
  )
  const showCycles = !isAdmin || farmId !== null
  const cycles = useLoader(useCallback(() => (showCycles ? fetchCycleStates(farmId) : Promise.resolve([])), [showCycles, farmId]))
  // Por separado: si el modelo no está disponible, el resto del dashboard sigue
  const projections = useLoader(
    useCallback(() => (showCycles ? fetchQualityProjections(farmId) : Promise.resolve([])), [showCycles, farmId]),
  )
  const showRanking = isAdmin && farmId === null
  const ranking = useLoader(
    useCallback(() => (showRanking ? fetchFarmRanking(scope.from, scope.to) : Promise.resolve([])), [showRanking, scope]),
  )

  const multiFarm = (farms?.length ?? 0) > 1
  const showFarm = multiFarm && farmId === null
  const [summary, alerts] = state.data ?? [null, []]
  const loaders = [state, charts, cycles, projections, ranking]
  const refresh = () => loaders.forEach((loader) => loader.reload())
  const loading = loaders.some((loader) => loader.loading)

  return (
    <div className="flex flex-col gap-6">
      <GlobalChartDefs />
      <PageHeader
        icon={LayoutDashboard}
        title="Resumen del cultivo"
        subtitle={
          farmId !== null
            ? farms?.find((farm) => farm.id === farmId)?.name
            : isAdmin ? 'Todas las fincas' : multiFarm ? 'Tus fincas' : farms?.[0]?.name
        }
        actions={
          <>
            {multiFarm && (
              <PickerField<string>
                value={farmId === null ? '' : String(farmId)}
                options={[
                  { value: '', label: 'Todas las fincas' },
                  ...(farms ?? []).map((farm) => ({
                    value: String(farm.id),
                    label: farm.name,
                  })),
                ]}
                onChange={(value) => setFarmId(value ? Number(value) : null)}
                title="Finca"
                placeholder="Todas las fincas"
                searchPlaceholder="Buscar finca…"
                itemsLabel="fincas"
                compact
                className="min-w-[180px]"
              />
            )}
            <Button icon={RefreshCw} onClick={refresh} loading={loading}>Actualizar</Button>
          </>
        }
      />

      <PeriodPicker value={period} seasons={seasons ?? []} today={today} onChange={changePeriod} />

      {state.error && <ErrorMessage message={state.error} />}
      {/* Primero las cifras, luego lo que pide atención (alertas y recordatorios), todo a lo ancho.
          Mientras llega la primera carga, esqueletos; al actualizar, cada tarjeta muestra que carga. */}
      <BusyScope busy={state.refreshing}>
        {summary ? (
          <>
            <SummaryCards summary={summary} alerts={alerts} />
            <AlertsPanel alerts={alerts} showFarm={showFarm} />
            <RemindersCard alerts={alerts} showFarm={showFarm} />
          </>
        ) : (
          !state.error && (
            <>
              <SummaryCardsSkeleton />
              <CardSkeleton rows={3} label="Cargando alertas…" />
              <CardSkeleton rows={3} label="Cargando recordatorios…" />
            </>
          )
        )}
      </BusyScope>

      {showCycles && (
        <BusyScope busy={cycles.refreshing}>
          {cycles.data ? (
            <CyclesTable cycles={cycles.data} showFarm={showFarm} />
          ) : (
            !cycles.error && <CardSkeleton label="Cargando ciclos…" />
          )}
        </BusyScope>
      )}
      {showCycles && projections.error && <ErrorMessage message={projections.error} />}
      {showCycles && (
        <BusyScope busy={projections.refreshing}>
          {projections.data ? (
            <ProjectionsTable projections={projections.data} showFarm={showFarm} />
          ) : (
            !projections.error && <CardSkeleton label="Calculando la proyección de calidad…" />
          )}
        </BusyScope>
      )}
      {showRanking && (
        <BusyScope busy={ranking.refreshing}>
          {ranking.data ? (
            <FarmRankingTable rows={ranking.data} onSelect={setFarmId} />
          ) : (
            !ranking.error && <CardSkeleton rows={5} label="Cargando fincas…" />
          )}
        </BusyScope>
      )}
      {isAdmin && summary && (
        <BusyScope busy={state.refreshing}>
          <StoredCoffee summary={summary} />
        </BusyScope>
      )}

      <section className="flex flex-col gap-4">
        <button
          type="button"
          onClick={() => setChartsOpen(!chartsOpen)}
          className="flex w-fit items-center gap-2 text-sm font-semibold text-gray-800"
          aria-expanded={chartsOpen}
        >
          <BarChart3 className="h-4 w-4 text-emerald-800" />
          Gráficas del periodo
          <ChevronDown className={`h-4 w-4 transition ${chartsOpen ? 'rotate-180' : ''}`} />
        </button>
        {chartsOpen && (
          <>
            {charts.error && <ErrorMessage message={charts.error} />}
            {charts.data ? (
              <BusyScope busy={charts.refreshing}>
                <h2 className="text-xs font-semibold uppercase tracking-wide text-gray-400">Producción</h2>
                <ProductionSection charts={charts.data[0]} />
                <h2 className="text-xs font-semibold uppercase tracking-wide text-gray-400">Calidad y sanidad</h2>
                <QualitySection charts={charts.data[1]} />
              </BusyScope>
            ) : (
              !charts.error && (
                <div className="grid grid-cols-1 gap-4 xl:grid-cols-2">
                  <div className="xl:col-span-2">
                    <ChartSkeleton />
                  </div>
                  <ChartSkeleton />
                  <ChartSkeleton />
                </div>
              )
            )}
          </>
        )}
      </section>
    </div>
  )
}
