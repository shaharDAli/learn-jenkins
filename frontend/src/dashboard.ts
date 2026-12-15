import { CurrencyPipe, TitleCasePipe } from '@angular/common';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { finalize } from 'rxjs';
import { nextStatuses, Order, OrdersApi, OrderStatus, orderStatuses } from './orders-api';

@Component({
  selector: 'app-root',
  imports: [CurrencyPipe, TitleCasePipe, FormsModule],
  templateUrl: './dashboard.html',
})
export class Dashboard implements OnInit {
  private readonly api = inject(OrdersApi);
  readonly orders = signal<Order[]>([]);
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly editing = signal<number | null>(null);
  readonly health = signal('Checking');
  readonly loadError = signal('');
  readonly actionError = signal('');
  readonly showForm = signal(false);
  readonly filter = signal<OrderStatus | 'ALL'>('ALL');
  readonly statuses = orderStatuses;
  readonly allowed = nextStatuses;

  readonly visibleOrders = computed(() => {
    const filter = this.filter();
    return [...this.orders()].reverse().filter(order => filter === 'ALL' || order.status === filter);
  });
  readonly pending = computed(() => this.orders().filter(order => order.status === 'PENDING').length);
  readonly shipped = computed(() => this.orders().filter(order => order.status === 'SHIPPED').length);
  readonly orderValue = computed(() => this.orders()
    .filter(order => order.status !== 'CANCELLED')
    .reduce((sum, order) => sum + order.total, 0));

  ngOnInit() {
    this.refresh();
  }

  refresh() {
    this.loading.set(true);
    this.loadError.set('');
    this.health.set('Checking');

    this.api.list().pipe(finalize(() => this.loading.set(false))).subscribe({
      next: orders => this.orders.set(orders),
      error: () => this.loadError.set('Could not load orders. Check that the backend is running and refresh.'),
    });
    this.api.health().subscribe({
      next: result => this.health.set(result.status === 'UP' ? 'Online' : 'Unavailable'),
      error: () => this.health.set('Unavailable'),
    });
  }

  create(form: NgForm) {
    const { customer, item, total } = form.value;
    if (form.invalid || !customer?.trim() || !item?.trim() || this.saving()) {
      this.actionError.set('Enter a customer, item and valid order total.');
      return;
    }
    this.actionError.set('');
    this.saving.set(true);
    this.api.create({ customer: customer.trim(), item: item.trim(), total })
      .pipe(finalize(() => this.saving.set(false))).subscribe({
        next: order => {
          this.orders.update(orders => [...orders, order]);
          this.filter.set('ALL');
          this.showForm.set(false);
        },
        error: () => this.actionError.set('Could not create the order. Check the values and try again.'),
      });
  }

  update(order: Order, status: OrderStatus) {
    if (!this.allowed[order.status].includes(status) || this.editing() !== null) return;
    this.actionError.set('');
    this.editing.set(order.id);
    this.api.update(order.id, status).pipe(finalize(() => this.editing.set(null))).subscribe({
      next: updated => this.orders.update(orders => orders.map(value => value.id === updated.id ? updated : value)),
      error: () => this.actionError.set('Could not update the order. Refresh and try again.'),
    });
  }
}
