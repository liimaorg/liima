import { Component, inject, signal } from '@angular/core';
import { By } from '@angular/platform-browser';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ResourceEditorState } from './resource-editor-state.service';
import { Resource } from '../models/resource';
import { AuthService } from '../../auth/auth.service';
import { ToastService } from '../../shared/elements/toast/toast.service';
import { provideHttpToastInterceptor } from '../../shared/interceptors/http-toast.interceptor';
import { ResourcePropertiesComponent } from '../resource-edit/resource-properties/resource-properties.component';
import { ResourcePropertiesService } from './resource-properties.service';
import { EnvironmentService } from '../../deployment/environment.service';

@Component({
  imports: [ResourcePropertiesComponent],
  template: '@if (state.resource()) { <app-resource-properties [contextId]="1" /> }',
  providers: [ResourceEditorState],
})
class EditorHost {
  state = inject(ResourceEditorState);
}

describe('ResourceEditorState', () => {
  let http: HttpTestingController;
  const toast = { error: vi.fn() };
  const resource: Resource = {
    id: 11,
    name: 'Orders',
    type: 'APPLICATION',
    version: '',
    defaultRelease: { id: 1, installationInProductionAt: 0 },
    releases: [],
  };
  const resourceUrl = (id: number) => `/AMW_rest/resources/resources/${id}`;
  const releasesUrl = (id: number) => `/AMW_rest/resources/resources/resourceGroups/releases/${id}`;
  const finishLoading = (state: ResourceEditorState, id = resource.id) => {
    state.load(id);
    http.expectOne(resourceUrl(id)).flush({ ...resource, id });
    http.expectOne(releasesUrl(id)).flush([{ id, name: 'RL-26' }]);
  };

  beforeEach(() => {
    toast.error.mockClear();
    TestBed.configureTestingModule({
      imports: [EditorHost],
      providers: [
        ResourceEditorState,
        provideHttpClient(withInterceptorsFromDi()),
        provideHttpClientTesting(),
        provideHttpToastInterceptor(),
        {
          provide: AuthService,
          useValue: { refreshData: vi.fn(), restrictions: signal([]), hasPermission: () => false },
        },
        { provide: EnvironmentService, useValue: { environmentTree: signal([]), findEnvironmentById: vi.fn() } },
        { provide: ToastService, useValue: toast },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('clears the previous selection immediately and cancels superseded resource and release loads', () => {
    const state = TestBed.inject(ResourceEditorState);
    finishLoading(state);
    expect(state.resource()?.id).toBe(11);
    expect(state.releases()).toEqual([{ id: 11, name: 'RL-26', release: 'RL-26' }]);

    state.load(12);
    expect(state.resource()).toBeNull();
    expect(state.releases()).toEqual([]);
    expect(state.isLoading()).toBe(true);
    const obsoleteResource = http.expectOne(resourceUrl(12));
    state.load(13);
    expect(obsoleteResource.cancelled).toBe(true);
    http.expectOne(resourceUrl(13)).flush({ ...resource, id: 13 });
    const obsoleteReleases = http.expectOne(releasesUrl(13));
    state.load(14);
    expect(obsoleteReleases.cancelled).toBe(true);
    http.expectOne(resourceUrl(14)).flush({ ...resource, id: 14 });
    http.expectOne(releasesUrl(14)).flush([]);
    expect(state.resource()?.id).toBe(14);
    expect(state.isLoading()).toBe(false);
  });

  it('preserves the current panels during a same-resource refresh, including renames', () => {
    const state = TestBed.inject(ResourceEditorState);
    finishLoading(state);
    state.load(11);
    expect(state.resource()?.name).toBe('Orders');
    expect(state.isLoading()).toBe(true);
    http.expectOne(resourceUrl(11)).flush({ ...resource, name: 'Invoices' });
    http.expectOne(releasesUrl(11)).flush([]);
    expect(state.resource()?.name).toBe('Invoices');
    expect(state.isLoading()).toBe(false);
  });

  it.each(['resource', 'releases'])(
    'handles deletion by another user during the %s request and can recover',
    (stage) => {
      const state = TestBed.inject(ResourceEditorState);
      finishLoading(state);
      state.load(11);
      if (stage === 'releases') {
        http.expectOne(resourceUrl(11)).flush(resource);
      }
      http
        .expectOne(stage === 'resource' ? resourceUrl(11) : releasesUrl(11))
        .flush({ message: 'Resource not found' }, { status: 404, statusText: 'Not Found' });
      expect(state.resource()).toBeNull();
      expect(state.releases()).toEqual([]);
      expect(state.notFound()).toBe(true);
      expect(state.isLoading()).toBe(false);
      expect(toast.error).toHaveBeenCalledExactlyOnceWith('This resource no longer exists.');
      finishLoading(state, 12);
      expect(state.resource()?.id).toBe(12);
      expect(state.notFound()).toBe(false);
    },
  );

  it.each([403, 500])('does not classify HTTP %i as deletion or terminate future loads', (status) => {
    const state = TestBed.inject(ResourceEditorState);
    state.load(11);
    http.expectOne(resourceUrl(11)).flush({ message: 'Request failed' }, { status, statusText: 'Error' });
    expect(state.notFound()).toBe(false);
    expect(state.resource()).toBeNull();
    expect(state.isLoading()).toBe(false);
    expect(toast.error).toHaveBeenCalledExactlyOnceWith('Failed to load resource.');
    finishLoading(state);
    expect(state.resource()?.id).toBe(11);
  });

  it('destroys page state and pending requests when leaving, and starts the next visit empty', () => {
    const firstVisit = TestBed.createComponent(EditorHost);
    const firstState = firstVisit.componentInstance.state;
    finishLoading(firstState);
    firstState.load(12);
    const pending = http.expectOne(resourceUrl(12));
    firstVisit.destroy();
    expect(pending.cancelled).toBe(true);

    const secondVisit = TestBed.createComponent(EditorHost);
    const secondState = secondVisit.componentInstance.state;
    expect(secondState).not.toBe(firstState);
    expect(secondState.resource()).toBeNull();
    expect(secondState.releases()).toEqual([]);
    finishLoading(secondState, 13);
    expect(secondState.resource()?.id).toBe(13);
    secondVisit.destroy();
  });

  it('clears the editor when navigation removes the resource id', () => {
    const state = TestBed.inject(ResourceEditorState);
    finishLoading(state);
    state.load(0);
    expect(state.resource()).toBeNull();
    expect(state.releases()).toEqual([]);
    http.expectNone(resourceUrl(0));
  });

  it('destroys panel state and cancels panel requests before loading a different resource', () => {
    const visit = TestBed.createComponent(EditorHost);
    const state = visit.componentInstance.state;
    finishLoading(state);
    visit.detectChanges();
    const oldPanel = visit.debugElement.query(By.directive(ResourcePropertiesComponent));
    const oldProperties = oldPanel.injector.get(ResourcePropertiesService);
    const oldRequest = http.expectOne(`${resourceUrl(11)}/properties?contextId=1`);

    state.load(12);
    visit.detectChanges();
    expect(oldRequest.cancelled).toBe(true);
    expect(visit.debugElement.query(By.directive(ResourcePropertiesComponent))).toBeNull();
    http.expectOne(resourceUrl(12)).flush({ ...resource, id: 12 });
    http.expectOne(releasesUrl(12)).flush([]);
    visit.detectChanges();
    const newPanel = visit.debugElement.query(By.directive(ResourcePropertiesComponent));
    expect(newPanel.injector.get(ResourcePropertiesService)).not.toBe(oldProperties);
    http.expectOne(`${resourceUrl(12)}/properties?contextId=1`).flush([]);
    visit.destroy();
  });
});
