import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AuthService } from '../auth/auth.service';
import { EnvironmentService } from '../deployment/environment.service';
import { AppCreate } from './app-create';
import { AppServer } from './app-server';
import { AppsService } from './apps.service';
import { Observable } from 'rxjs';

describe('AppsService creation permissions', () => {
  let service: AppsService;
  let authService: AuthService;
  let http: HttpTestingController;
  const permissionsUrl = '/AMW_rest/resources/permissions/restrictions/ownRestrictions/';
  const app: AppCreate = {
    appName: 'new-app',
    appReleaseId: 1,
    appServerId: null,
    appServerReleaseId: null,
  };
  const appServer: AppServer = {
    id: 0,
    name: 'new-server',
    deletable: false,
    runtimeName: '',
    release: {
      id: 1,
      name: 'release',
      mainRelease: false,
      description: '',
      installationInProductionAt: null,
      v: null,
      default: false,
    },
    apps: [],
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: EnvironmentService, useValue: { contexts: signal([]) } },
      ],
    });
    service = TestBed.inject(AppsService);
    authService = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
    http.expectOne(permissionsUrl).flush([]);
  });

  afterEach(() => http.verify());

  const cases: {
    name: string;
    create: (service: AppsService) => Observable<AppCreate | string>;
    url: string;
    response: AppCreate | string;
  }[] = [
    {
      name: 'an application',
      create: (service: AppsService) => service.createApp(app),
      url: '/AMW_rest/resources/apps?appName=new-app&releaseId=1',
      response: app,
    },
    {
      name: 'an application assigned to a server',
      create: (service: AppsService) => service.createApp({ ...app, appServerId: 10, appServerReleaseId: 1 }),
      url: '/AMW_rest/resources/apps/appWithServer',
      response: app,
    },
    {
      name: 'an application server',
      create: (service: AppsService) => service.createAppServer(appServer),
      url: '/AMW_rest/resources/apps/appServer?appServerName=new-server&releaseId=1',
      response: 'new-server',
    },
  ];

  for (const testCase of cases) {
    it(`should load newly assigned permissions after creating ${testCase.name}`, () => {
      const onCreated = vi.fn();
      testCase.create(service).subscribe(onCreated);
      http.expectNone(permissionsUrl);
      const request = http.expectOne(testCase.url);
      expect(request.request.method).toBe('POST');
      request.flush(testCase.response);

      expect(onCreated).toHaveBeenCalledWith(testCase.response);
      expect(authService.hasPermission('RESOURCE', 'UPDATE', undefined, 42)).toBe(false);
      http.expectOne(permissionsUrl).flush([
        {
          permission: { name: 'RESOURCE' },
          action: 'ALL',
          resourceGroupId: 42,
          resourceTypeName: null,
          resourceTypePermission: 'ANY',
          contextName: null,
        },
      ]);
      expect(authService.hasPermission('RESOURCE', 'UPDATE', undefined, 42)).toBe(true);
      expect(authService.hasPermission('RESOURCE', 'UPDATE', undefined, 43)).toBe(false);
    });

    it(`should propagate errors without refreshing permissions when creating ${testCase.name} fails`, () => {
      const onError = vi.fn();
      testCase.create(service).subscribe({ error: onError });
      http.expectOne(testCase.url).flush('Forbidden', { status: 403, statusText: 'Forbidden' });

      expect(onError).toHaveBeenCalledWith(expect.objectContaining({ status: 403 }));
      http.expectNone(permissionsUrl);
    });
  }
});
