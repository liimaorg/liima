import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ResourceEditComponent } from './resource-edit.component';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { signal } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { ResourceService } from '../services/resource.service';
import { ResourceEditorState } from '../services/resource-editor-state.service';
import { Resource } from '../models/resource';
import { AuthService } from '../../auth/auth.service';
import { Action, Restriction } from '../../auth/restriction';
import { EnvironmentService } from '../../deployment/environment.service';

describe('ResourceEditComponent', () => {
  let component: ResourceEditComponent;
  let fixture: ComponentFixture<ResourceEditComponent>;
  let resourceSignal: ReturnType<typeof signal<Resource | null>>;
  let restrictions: ReturnType<typeof signal<Restriction[]>>;
  const queryParamMap = new BehaviorSubject(convertToParamMap({ id: '42', ctx: '1' }));
  const server: Resource = {
    id: 43,
    name: 'liima-app-server',
    type: 'APPLICATIONSERVER',
    resourceGroupId: 250910,
    version: '1',
    defaultRelease: { id: 1, installationInProductionAt: 0 },
    releases: [],
  };
  const application: Resource = {
    ...server,
    id: 42,
    name: 'liima',
    type: 'APPLICATION',
    resourceGroupId: 250911,
    hasApplicationServer: true,
    applicationServerId: server.id,
    applicationServerResourceGroupId: server.resourceGroupId,
  };
  const grant = (overrides: Partial<Restriction> = {}): Restriction => ({
    id: 1,
    roleName: '',
    userName: 'viewer',
    permission: { name: 'RESOURCE_TEST_GENERATION', old: false, longName: 'Test generation' },
    action: 'ALL',
    resourceTypePermission: 'ANY',
    resourceTypeName: null,
    resourceGroupId: null,
    contextName: null,
    ...overrides,
  });
  const testGenerationLink = () => fixture.nativeElement.querySelector('a[href^="/resource/test-generation"]');

  beforeEach(async () => {
    resourceSignal = signal<Resource | null>(null);
    await TestBed.configureTestingModule({
      imports: [ResourceEditComponent],
      providers: [
        provideHttpClient(withInterceptorsFromDi()),
        provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { queryParamMap, snapshot: { queryParamMap: queryParamMap.value } } },
        {
          provide: ResourceEditorState,
          useValue: {
            resource: resourceSignal,
            releases: signal([]),
            isLoading: signal(false),
            notFound: signal(false),
            load: vi.fn(),
          },
        },
        { provide: ResourceService, useValue: { getResource: vi.fn() } },
      ],
    });
    TestBed.overrideComponent(ResourceEditComponent, { set: { providers: [] } });
    await TestBed.compileComponents();

    restrictions = signal<Restriction[]>([]);
    TestBed.inject(AuthService).restrictions = restrictions;
    TestBed.inject(EnvironmentService).contexts = signal(
      [
        { id: 1, name: 'GLOBAL', parentName: '' },
        { id: 2, name: 'DEV', parentName: 'GLOBAL' },
        { id: 3, name: 'D', parentName: 'DEV' },
        { id: 4, name: 'PROD', parentName: 'GLOBAL' },
        { id: 5, name: 'P', parentName: 'PROD' },
      ].map((context) => ({ ...context, nameAlias: '', parentId: 0, selected: false, disabled: false })),
    );
    fixture = TestBed.createComponent(ResourceEditComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => {
    queryParamMap.next(convertToParamMap({ id: '42', ctx: '1' }));
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it.each<{ action: Action | null; visible: boolean }>([
    { action: null, visible: false },
    { action: 'UPDATE', visible: false },
    { action: 'READ', visible: true },
    { action: 'ALL', visible: true },
  ])('should show Test Generation only with READ or ALL permission ($action)', ({ action, visible }) => {
    resourceSignal.set({
      id: 42,
      name: 'Orders',
      type: 'APPLICATIONSERVER',
      version: '1',
      defaultRelease: { id: 1, installationInProductionAt: 0 },
      releases: [],
    });
    if (action) {
      restrictions.set([grant({ action })]);
    }
    fixture.detectChanges();

    expect(!!testGenerationLink()).toBe(visible);
    expect(fixture.nativeElement.querySelector('a[href^="/resource/dependencies"]')).not.toBeNull();

    resourceSignal.update((resource) => (resource ? { ...resource, type: 'APPLICATION' } : resource));
    fixture.detectChanges();
    expect(testGenerationLink()).toBeNull();
  });

  it.each([
    { resourceGroupId: 250910, resourceTypeName: null, visible: true },
    { resourceGroupId: 250910, resourceTypeName: 'APPLICATIONSERVER', visible: true },
    { resourceGroupId: 250911, resourceTypeName: null, visible: false },
    { resourceGroupId: 99, resourceTypeName: null, visible: false },
    { resourceGroupId: 250910, resourceTypeName: 'APPLICATION', visible: false },
  ])(
    'should check an application against its server scope ($resourceGroupId, $resourceTypeName)',
    ({ resourceGroupId, resourceTypeName, visible }) => {
      restrictions.set([grant({ resourceGroupId, resourceTypeName })]);
      resourceSignal.set(application);
      fixture.detectChanges();

      expect(!!testGenerationLink()).toBe(visible);
      expect(TestBed.inject(ResourceService).getResource).not.toHaveBeenCalled();
      expect(resourceSignal()).toEqual(application);
    },
  );

  it.each([
    { action: 'READ' as const, visible: true },
    { action: 'ALL' as const, visible: true },
    { action: 'UPDATE' as const, visible: false },
  ])('should check a server-scoped $action grant on the server itself', ({ action, visible }) => {
    restrictions.set([grant({ action, resourceGroupId: server.resourceGroupId })]);
    resourceSignal.set(server);
    fixture.detectChanges();

    expect(!!testGenerationLink()).toBe(visible);
    expect(TestBed.inject(ResourceService).getResource).not.toHaveBeenCalled();
  });

  it.each([
    { contextName: null, contextId: '5', visible: true },
    { contextName: 'GLOBAL', contextId: '5', visible: true },
    { contextName: 'D', contextId: '3', visible: true },
    { contextName: 'DEV', contextId: '3', visible: true },
    { contextName: 'DEV', contextId: '5', visible: false },
    { contextName: 'DEV', contextId: '1', visible: false },
  ])('should respect context $contextName on context $contextId', ({ contextName, contextId, visible }) => {
    restrictions.set([grant({ resourceGroupId: server.resourceGroupId, contextName })]);
    resourceSignal.set(application);
    fixture.detectChanges();
    queryParamMap.next(convertToParamMap({ id: '42', ctx: contextId }));
    fixture.detectChanges();

    expect(!!testGenerationLink()).toBe(visible);
  });

  it('should update Test Generation permission when navigating to an application on another server', () => {
    restrictions.set([grant({ resourceGroupId: server.resourceGroupId })]);
    resourceSignal.set(application);
    fixture.detectChanges();
    expect(testGenerationLink()).not.toBeNull();

    resourceSignal.set({
      ...application,
      id: 44,
      applicationServerId: 45,
      applicationServerResourceGroupId: 99,
    });
    fixture.detectChanges();
    expect(testGenerationLink()).toBeNull();
    expect(TestBed.inject(ResourceService).getResource).not.toHaveBeenCalled();
  });

  it('should hide Test Generation when the server resource group is missing', () => {
    restrictions.set([grant()]);
    resourceSignal.set({ ...application, applicationServerResourceGroupId: undefined });
    fixture.detectChanges();

    expect(testGenerationLink()).toBeNull();
    expect(TestBed.inject(ResourceService).getResource).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('a[href^="/resource/dependencies"]')).not.toBeNull();
  });

  it('should keep the JSF fallback linked to the selected resource and context', () => {
    const fallbackLink = () =>
      fixture.nativeElement.querySelector('a[href*="editResourceView.xhtml"]') as HTMLAnchorElement;
    expect(fallbackLink().getAttribute('href')).toBe('/AMW_web/pages/editResourceView.xhtml?ctx=1&id=42');

    queryParamMap.next(convertToParamMap({ id: '43', ctx: '2' }));
    fixture.detectChanges();

    expect(fallbackLink().textContent).toContain('Open JSF editor');
    expect(fallbackLink().getAttribute('href')).toBe('/AMW_web/pages/editResourceView.xhtml?ctx=2&id=43');
  });

  it('should include the resource name in the page title', () => {
    expect(TestBed.inject(Title).getTitle()).toBe('Edit Resource - Liima');

    resourceSignal.set({ id: 42, name: 'Orders' } as Resource);
    fixture.detectChanges();
    expect(TestBed.inject(Title).getTitle()).toBe('Edit Orders - Liima');

    queryParamMap.next(convertToParamMap({ id: '43', ctx: '1' }));
    fixture.detectChanges();
    expect(TestBed.inject(Title).getTitle()).toBe('Edit Orders - Liima');

    resourceSignal.set({ id: 43, name: 'Invoices' } as Resource);
    fixture.detectChanges();

    expect(TestBed.inject(Title).getTitle()).toBe('Edit Invoices - Liima');

    queryParamMap.next(convertToParamMap({ id: '43', ctx: '2', rel: '7' }));
    fixture.detectChanges();

    expect(TestBed.inject(Title).getTitle()).toBe('Edit Invoices - Liima');
  });
});
