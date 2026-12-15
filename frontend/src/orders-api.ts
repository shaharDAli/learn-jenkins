import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';

export type OrderStatus = 'PENDING' | 'PROCESSING' | 'SHIPPED' | 'CANCELLED';
export const orderStatuses: OrderStatus[] = ['PENDING', 'PROCESSING', 'SHIPPED', 'CANCELLED'];
export const nextStatuses: Record<OrderStatus, readonly OrderStatus[]> = {
  PENDING: ['PROCESSING', 'CANCELLED'],
  PROCESSING: ['SHIPPED', 'CANCELLED'],
  SHIPPED: [],
  CANCELLED: [],
};

export interface NewOrder {
  customer: string;
  item: string;
  total: number;
}

export interface Order extends NewOrder {
  id: number;
  status: OrderStatus;
}

@Injectable({ providedIn: 'root' })
export class OrdersApi {
  private readonly http = inject(HttpClient);

  list() {
    return this.http.get<Order[]>('/api/orders');
  }

  create(order: NewOrder) {
    return this.http.post<Order>('/api/orders', order);
  }

  update(id: number, status: OrderStatus) {
    return this.http.patch<Order>(`/api/orders/${id}/status`, { status });
  }

  health() {
    return this.http.get<{ status: string }>('/actuator/health');
  }
}
