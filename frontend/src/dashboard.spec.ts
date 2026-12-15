import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Dashboard } from './dashboard';
import { Order } from './orders-api';

const pending: Order = { id: 1, customer: 'Sam Lee', item: 'Notebook', total: 18.5, status: 'PENDING' };
const shipped: Order = { id: 2, customer: 'Jo Rivera', item: 'Desk lamp', total: 20, status: 'SHIPPED' };

describe('Order dashboard', () => {
  let fixture: ComponentFixture<Dashboard>;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [Dashboard],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Dashboard);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  function loadOrders() {
    http.expectOne({ method: 'GET', url: '/api/orders' }).flush([pending, shipped]);
    http.expectOne({ method: 'GET', url: '/actuator/health' }).flush({ status: 'UP' });
    fixture.detectChanges();
  }

  it('renders order rows, totals and API health', () => {
    loadOrders();
    const page: HTMLElement = fixture.nativeElement;
    expect(page.querySelectorAll('tbody tr')).toHaveLength(2);
    expect(page.querySelector('.summary')?.textContent).toContain('$38.50');
    expect(page.querySelector('.health')?.textContent).toContain('API Online');
  });

  it('filters visible rows by status', () => {
    loadOrders();
    const page: HTMLElement = fixture.nativeElement;
    const filter = page.querySelector<HTMLSelectElement>('select[aria-label="Filter by status"]')!;
    filter.value = 'SHIPPED';
    filter.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(page.querySelector('tbody')?.textContent).toContain('Jo Rivera');
    expect(page.querySelector('tbody')?.textContent).not.toContain('Sam Lee');
  });

  it('updates an order through the dashboard', () => {
    loadOrders();
    const page: HTMLElement = fixture.nativeElement;
    const action = page.querySelector<HTMLSelectElement>('select[aria-label="Update order 1"]')!;
    action.value = 'PROCESSING';
    action.dispatchEvent(new Event('change'));
    const request = http.expectOne({ method: 'PATCH', url: '/api/orders/1/status' });
    expect(request.request.body).toEqual({ status: 'PROCESSING' });
    request.flush({ ...pending, status: 'PROCESSING' });
    fixture.detectChanges();
    expect(page.querySelector('[data-status="PROCESSING"]')?.textContent).toContain('Processing');
  });

  it('creates an order from the form and adds it to the list', async () => {
    loadOrders();
    const page: HTMLElement = fixture.nativeElement;
    page.querySelector<HTMLButtonElement>('.page-heading button')!.click();
    fixture.detectChanges();
    await fixture.whenStable();

    for (const [name, value] of Object.entries({ customer: 'Alex Morgan', item: 'Pen', total: '12.5' })) {
      const input = page.querySelector<HTMLInputElement>(`input[name="${name}"]`)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    }
    fixture.detectChanges();
    page.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    const request = http.expectOne({ method: 'POST', url: '/api/orders' });
    expect(request.request.body).toEqual({ customer: 'Alex Morgan', item: 'Pen', total: 12.5 });
    request.flush({ id: 3, customer: 'Alex Morgan', item: 'Pen', total: 12.5, status: 'PENDING' });
    fixture.detectChanges();
    expect(page.querySelector('tbody')?.textContent).toContain('Alex Morgan');
    expect(page.querySelector('form')).toBeNull();
  });

  it('shows a load error and unavailable health when the backend fails', () => {
    http.expectOne('/api/orders').flush(null, { status: 503, statusText: 'Unavailable' });
    http.expectOne('/actuator/health').flush(null, { status: 503, statusText: 'Unavailable' });
    fixture.detectChanges();
    const page: HTMLElement = fixture.nativeElement;
    expect(page.querySelector('[role="alert"]')?.textContent).toContain('Could not load orders');
    expect(page.querySelector('.health')?.textContent).toContain('API Unavailable');
  });
});
