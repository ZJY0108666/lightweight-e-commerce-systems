import http from './http'
import type {
  ApiEnvelope,
  MerchantPickup,
  MerchantPickupList,
  Pickup,
  PickupSlotInfo,
} from '../types'

export async function fetchShopPickupSlots(
  shopId: number | string,
  date?: string,
): Promise<PickupSlotInfo[]> {
  const response = await http.get<ApiEnvelope<PickupSlotInfo[]>>(
    `/shops/${shopId}/pickup-slots`,
    { params: date ? { date } : undefined },
  )
  return response.data.data
}

export async function fetchMyPickups(date?: string): Promise<Pickup[]> {
  const response = await http.get<ApiEnvelope<Pickup[]>>('/pickups/mine', {
    params: date ? { date } : undefined,
  })
  return response.data.data
}

export async function fetchMerchantPickups(date?: string): Promise<MerchantPickupList> {
  const response = await http.get<ApiEnvelope<MerchantPickupList>>('/merchant/pickups', {
    params: date ? { date } : undefined,
  })
  return response.data.data
}

export async function checkInPickup(id: number): Promise<MerchantPickup> {
  const response = await http.post<ApiEnvelope<MerchantPickup>>(
    `/merchant/pickups/${id}/check-in`,
    {},
  )
  return response.data.data
}

export async function checkInPickupByCode(code: string, date?: string): Promise<MerchantPickup> {
  const response = await http.post<ApiEnvelope<MerchantPickup>>(
    '/merchant/pickups/check-in',
    { code, date },
  )
  return response.data.data
}

export async function updatePickupSlots(
  slots: PickupSlotInfo[],
  date?: string,
): Promise<MerchantPickupList> {
  const response = await http.put<ApiEnvelope<MerchantPickupList>>(
    '/merchant/pickups/slots',
    { slots: slots.map((slot) => ({ slot: slot.slot, capacity: slot.capacity })) },
    { params: date ? { date } : undefined },
  )
  return response.data.data
}
