import { useMemo, useState } from 'react'
import { requestJson } from '../adminApi'
import { ENDPOINTS } from '../../../api/endpoints'
import type { Slot, Area } from './types'

export interface SlotSelection {
  selectedSlotIds: Set<number>
  selectedZoneFilter: number | 'ALL'
  bulkModalOpen: boolean
  bulkActionType: 'reassign-area' | 'change-type' | null
  bulkTargetValue: string
  codeRenumberMode: 'target' | 'keep' | 'custom'
  customRenumberPrefix: string

  toggleSlotSelection: (slotId: number) => void
  toggleSelectAllInZone: (zoneSlots: Slot[]) => void
  setSelectedZoneFilter: (filter: number | 'ALL') => void
  setBulkModalOpen: (open: boolean) => void
  setBulkActionType: (type: 'reassign-area' | 'change-type' | null) => void
  setBulkTargetValue: (value: string) => void
  setCodeRenumberMode: (mode: 'target' | 'keep' | 'custom') => void
  setCustomRenumberPrefix: (prefix: string) => void
  clearSelection: () => void
  executeBatchAction: (
    action: 'disable' | 'enable' | 'maintenance' | 'available' | 'delete' | 'reassign-area' | 'change-type',
    targetValue?: string,
  ) => Promise<{ updatedCount: number; skippedCount: number }>

  /** Slots grouped by area, used by both the selection logic and the display. */
  slotsByArea: { area: Area | null; slots: Slot[] }[]
}

/**
 * Hook encapsulating all multi-slot selection state and batch operations.
 */
export function useSlotSelection(
  areas: Area[],
  slots: Slot[],
  onRefresh: () => Promise<void>,
  showAlert: (msg: string, type?: 'danger' | 'success') => void,
): SlotSelection {
  const [selectedSlotIds, setSelectedSlotIds] = useState<Set<number>>(new Set())
  const [selectedZoneFilter, setSelectedZoneFilter] = useState<number | 'ALL'>('ALL')
  const [bulkModalOpen, setBulkModalOpen] = useState(false)
  const [bulkActionType, setBulkActionType] = useState<'reassign-area' | 'change-type' | null>(null)
  const [bulkTargetValue, setBulkTargetValue] = useState<string>('')

  const toggleSlotSelection = (slotId: number) => {
    setSelectedSlotIds(prev => {
      const next = new Set(prev)
      if (next.has(slotId)) next.delete(slotId)
      else next.add(slotId)
      return next
    })
  }

  const toggleSelectAllInZone = (zoneSlots: Slot[]) => {
    const idsInZone = zoneSlots.map(s => s.slotId).filter((id): id is number => id != null)
    const allSelected = idsInZone.every(id => selectedSlotIds.has(id))

    setSelectedSlotIds(prev => {
      const next = new Set(prev)
      if (allSelected) {
        idsInZone.forEach(id => next.delete(id))
      } else {
        idsInZone.forEach(id => next.add(id))
      }
      return next
    })
  }

  const clearSelection = () => setSelectedSlotIds(new Set())

  async function executeBatchAction(
    action: 'disable' | 'enable' | 'maintenance' | 'available' | 'delete' | 'reassign-area' | 'change-type',
    targetValue?: string,
  ) {
    if (selectedSlotIds.size === 0) return { updatedCount: 0, skippedCount: 0 }
    if (
      action === 'delete' &&
      !confirm(`Are you sure you want to permanently delete ${selectedSlotIds.size} selected deactivated slot(s)?`)
    ) {
      return { updatedCount: 0, skippedCount: 0 }
    }

    try {
      const params = new URLSearchParams()
      params.append('action', action)
      params.append('slotIds', Array.from(selectedSlotIds).join(','))
      if (targetValue) params.append('targetValue', targetValue)
      if (action === 'reassign-area') {
        params.append('codeRenumberMode', codeRenumberMode)
        if (customRenumberPrefix) params.append('customPrefix', customRenumberPrefix)
      }

      const res = await requestJson<{ success: boolean; updatedCount: number; skippedCount: number; message?: string }>(
        ENDPOINTS.facility.slotsBatch,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
          body: params,
        },
      )
      const skipNote = res.skippedCount > 0 && res.message ? ` (${res.message})` : ''
      showAlert(
        `Batch operation finished: ${res.updatedCount} slots updated, ${res.skippedCount} skipped.${skipNote}`,
        res.skippedCount > 0 && res.updatedCount === 0 ? 'danger' : 'success',
      )
      setSelectedSlotIds(new Set())
      setBulkModalOpen(false)
      void onRefresh()
      return { updatedCount: res.updatedCount, skippedCount: res.skippedCount }
    } catch (err) {
      showAlert(err instanceof Error ? err.message : 'Batch operation failed', 'danger')
      return { updatedCount: 0, skippedCount: 0 }
    }
  }

  const [codeRenumberMode, setCodeRenumberMode] = useState<'target' | 'keep' | 'custom'>('target')
  const [customRenumberPrefix, setCustomRenumberPrefix] = useState('')

  const slotsByArea = useMemo(() => {
    const map = new Map<string, { area: Area | null; slots: Slot[] }>()

    areas.forEach(a => {
      map.set(String(a.areaId), { area: a, slots: [] })
    })
    map.set('unassigned', { area: null, slots: [] })

    slots.forEach(s => {
      const key = s.areaId ? String(s.areaId) : 'unassigned'
      if (!map.has(key)) map.set(key, { area: null, slots: [] })
      map.get(key)!.slots.push(s)
    })

    return Array.from(map.values()).filter(g => g.slots.length > 0 || g.area != null)
  }, [areas, slots])

  return {
    selectedSlotIds,
    selectedZoneFilter,
    bulkModalOpen,
    bulkActionType,
    bulkTargetValue,
    codeRenumberMode,
    customRenumberPrefix,
    toggleSlotSelection,
    toggleSelectAllInZone,
    setSelectedZoneFilter,
    setBulkModalOpen,
    setBulkActionType,
    setBulkTargetValue,
    setCodeRenumberMode,
    setCustomRenumberPrefix,
    clearSelection,
    executeBatchAction,
    slotsByArea,
  }
}
