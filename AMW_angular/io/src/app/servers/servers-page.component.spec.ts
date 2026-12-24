import { provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { RouterModule } from '@angular/router';
import { ENVIRONMENT } from '../core/amw-constants';
import { ServersPageComponent } from './servers-page.component';
import { ConfigurationService } from '../shared/service/configuration.service';
import { AuthService } from '../auth/auth.service';
import { Restriction } from '../auth/restriction';
import { EnvironmentService } from '../deployment/environment.service';

describe(ServersPageComponent.name, () => {
  let component: ServersPageComponent;
  let fixture: ComponentFixture<ServersPageComponent>;
  let mockConfigurationSignal: ReturnType<typeof signal>;

  beforeEach(async () => {
    mockConfigurationSignal = signal([]);

    await TestBed.configureTestingModule({
      imports: [ServersPageComponent, RouterModule.forRoot([], { useHash: true })],
      providers: [
        provideHttpClient(withInterceptorsFromDi()),
        provideHttpClientTesting(),
        { provide: ConfigurationService, useValue: { configuration: mockConfigurationSignal } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ServersPageComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
    expect(component.isLoading).toBe(false);
  });

  it('should show AppServer links for READ granted on the AppServer group and row context', () => {
    const restrictions = signal<Restriction[]>([
      {
        id: 1,
        roleName: 'viewer',
        userName: '',
        permission: { name: 'RESOURCE', old: false, longName: 'Resource' },
        action: 'READ',
        resourceTypePermission: 'ANY',
        resourceTypeName: 'APPLICATIONSERVER',
        resourceGroupId: 250910,
        contextName: 'DEV',
      },
    ]);
    TestBed.inject(AuthService).restrictions = restrictions;
    TestBed.inject(EnvironmentService).contexts = signal([
      { id: 3, name: 'DEV', nameAlias: 'DEV', parentName: 'GLOBAL', parentId: 1, selected: false, disabled: false },
      {
        id: 4,
        name: 'PROD',
        nameAlias: 'PROD',
        parentName: 'GLOBAL',
        parentId: 1,
        selected: false,
        disabled: false,
      },
    ]);
    const server = {
      host: 'host',
      appServer: 'liima-app-server',
      appServerId: 251810,
      appServerResourceGroupId: 250910,
      appServerRelease: 'RL-25.10',
      runtime: '',
      node: '',
      nodeId: 1,
      nodeRelationId: null,
      nodeRelease: '',
      environment: 'DEV',
      environmentId: 3,
      domain: '',
      domainId: '1',
      definedOnNode: true,
    };

    expect(component.canReadAppServer(server)).toBe(true);
    expect(component.canReadAppServer({ ...server, appServerResourceGroupId: 250911 })).toBe(false);
    expect(component.canReadAppServer({ ...server, environment: 'PROD' })).toBe(false);
  });

  describe('linkToHostUrl', () => {
    it('should return URL with query param if both AMW_VM_DETAILS_URL and AMW_VM_URL_PARAM are present', () => {
      mockConfigurationSignal.set([
        { key: { value: ENVIRONMENT.AMW_VM_DETAILS_URL }, value: 'http://details.url/vm' },
        { key: { value: ENVIRONMENT.AMW_VM_URL_PARAM }, value: 'host' },
      ]);
      fixture.detectChanges();
      expect(component.linkToHostUrl()).toBe('http://details.url/vm?host={hostName}');
    });

    it('should return URL without query param if only AMW_VM_DETAILS_URL is present', () => {
      mockConfigurationSignal.set([
        { key: { value: ENVIRONMENT.AMW_VM_DETAILS_URL }, value: 'http://details.url/vm?server={hostName}' },
      ]);
      fixture.detectChanges();
      expect(component.linkToHostUrl()).toBe('http://details.url/vm?server={hostName}');
    });

    it('should return undefined if configuration is empty', () => {
      mockConfigurationSignal.set([]);
      fixture.detectChanges();
      expect(component.linkToHostUrl()).toBeUndefined();
    });

    it('should return undefined if configuration is undefined', () => {
      mockConfigurationSignal.set(undefined);
      fixture.detectChanges();
      expect(component.linkToHostUrl()).toBeUndefined();
    });
  });
});
