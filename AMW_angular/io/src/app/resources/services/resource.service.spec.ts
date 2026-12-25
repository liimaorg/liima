import { TestBed } from '@angular/core/testing';
import { ResourceService } from './resource.service';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { Resource } from '../models/resource';
import { Release } from '../models/release';
import { signal } from '@angular/core';
import { AuthService } from '../../auth/auth.service';
import { EnvironmentService } from '../../deployment/environment.service';

describe('ResourceService', () => {
  let httpTestingController: HttpTestingController;
  let resourceService: ResourceService;
  const resource: Resource = {
    id: 11,
    name: 'new-resource',
    type: 'custom',
    version: '',
    defaultRelease: {
      id: 1,
      release: 'release',
      installationInProductionAt: 0,
      relations: [],
      properties: [],
      resourceTags: [],
    },
    releases: [],
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [],
      providers: [
        ResourceService,
        provideHttpClient(withInterceptorsFromDi()),
        provideHttpClientTesting(),
        { provide: EnvironmentService, useValue: { contexts: signal([]) } },
      ],
    });

    httpTestingController = TestBed.inject(HttpTestingController);
    resourceService = TestBed.inject(ResourceService);
    httpTestingController.expectOne('/AMW_rest/resources/permissions/restrictions/ownRestrictions/').flush([]);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it.each([false, true])('should propagate the result of deleting a resource (fails: %s)', (fails) => {
    const onDeleted = vi.fn();
    const onError = vi.fn();
    resourceService.deleteResourceByResourceId(resource.id).subscribe({ next: onDeleted, error: onError });
    const deletion = httpTestingController.expectOne(`/AMW_rest/resources/resources/${resource.id}`);
    expect(deletion.request.method).toBe('DELETE');
    if (fails) {
      deletion.flush('Forbidden', { status: 403, statusText: 'Forbidden' });
      expect(onError).toHaveBeenCalledWith(expect.objectContaining({ status: 403 }));
      expect(onDeleted).not.toHaveBeenCalled();
    } else {
      deletion.flush(null);
      expect(onDeleted).toHaveBeenCalledOnce();
      expect(onError).not.toHaveBeenCalled();
    }
  });

  it('should load newly assigned permissions after creating a resource', () => {
    const authService = TestBed.inject(AuthService);
    const onCreated = vi.fn();

    resourceService.createResourceForResourceType(resource).subscribe(onCreated);
    httpTestingController.expectNone('/AMW_rest/resources/permissions/restrictions/ownRestrictions/');
    const request = httpTestingController.expectOne('/AMW_rest/resources/resources');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(resource);
    request.flush(resource);

    expect(onCreated).toHaveBeenCalledWith(resource);
    expect(authService.hasPermission('RESOURCE', 'UPDATE', 'custom', 42)).toBe(false);
    httpTestingController.expectOne('/AMW_rest/resources/permissions/restrictions/ownRestrictions/').flush([
      {
        permission: { name: 'RESOURCE' },
        action: 'ALL',
        resourceGroupId: 42,
        resourceTypeName: null,
        resourceTypePermission: 'ANY',
        contextName: null,
      },
    ]);
    expect(authService.hasPermission('RESOURCE', 'UPDATE', 'custom', 42)).toBe(true);
    expect(authService.hasPermission('RESOURCE', 'UPDATE', 'custom', 43)).toBe(false);
  });

  it('should propagate creation errors without refreshing permissions', () => {
    const onError = vi.fn();

    resourceService.createResourceForResourceType(resource).subscribe({ error: onError });
    httpTestingController
      .expectOne('/AMW_rest/resources/resources')
      .flush('Forbidden', { status: 403, statusText: 'Forbidden' });

    expect(onError).toHaveBeenCalledWith(expect.objectContaining({ status: 403 }));
    httpTestingController.expectNone('/AMW_rest/resources/permissions/restrictions/ownRestrictions/');
  });

  it('should have a getAll method', () => {
    expect(resourceService.getAll()).toBeDefined();
  });

  it('should request data from the right endpoint when getAll is called', () => {
    const mockResource: Resource = {
      id: 11,
      name: 'workflow',
      type: 'applicationserver',
      version: '1.0',
      defaultRelease: {
        id: 22,
        release: 'release_2020',
        installationInProductionAt: 1577836800000,
        relations: [],
        properties: [],
        resourceTags: [],
      },
      releases: [],
    };
    resourceService.getAll().subscribe((resourcesRes) => {
      expect(resourcesRes).toEqual([mockResource]);
    });

    const req = httpTestingController.expectOne('/AMW_rest/resources/resources');

    expect(req.request.method).toEqual('GET');

    req.flush([mockResource]);
  });

  it('should request data from the right endpoint when getLatestForRelease is called', () => {
    const mockRelease: Release = {
      id: 55,
      release: 'release2010',
      installationInProductionAt: 1262304000000,
      relations: [
        {
          relatedResourceName: 'relResName',
          relatedResourceRelease: 'relResRelease',
          identifier: 'id',
          type: 'releasetype',
        },
      ],
      properties: [
        {
          name: 'propertyName',
          value: 'propertyValue',
          replacedValue: 'replValue',
          generalComment: 'any comment',
          valueComment: 'comment',
          context: 'context value',
        },
      ],
      resourceTags: [],
    };
    resourceService.getLatestForRelease(1, 2).subscribe((response) => {
      expect(response).toEqual(mockRelease);
    });

    const req = httpTestingController.expectOne('/AMW_rest/resources/resources/resourceGroups/1/releases/2');

    expect(req.request.method).toEqual('GET');

    req.flush(mockRelease);
  });

  it('should request data from the right endpoint when getRuntime is called', () => {
    const mockRelation = {
      relatedResourceName: 'relResourceName',
      relatedResourceRelease: 'relResrourceRelease',
      identifier: 'adam_application_server',
      type: 'applicationserver',
    };
    resourceService.getRuntime('testGroup', 'testRelease').subscribe((response) => {
      expect(response).toEqual([mockRelation]);
    });

    const req = httpTestingController.expectOne(
      '/AMW_rest/resources/resources/testGroup/testRelease/relations?type=RUNTIME',
    );

    expect(req.request.method).toEqual('GET');

    req.flush([mockRelation]);
  });

  it('should request data from the right endpoint when getAppsWithVersions is called', () => {
    const mockAppWithVersions = {
      applicationName: 'adam',
      applicationId: 211558,
      version: '1.9',
    };

    resourceService.getAppsWithVersions(123, 321, [1, 2]).subscribe((response) => {
      expect(response).toEqual([mockAppWithVersions]);
    });

    const req = httpTestingController.expectOne(
      '/AMW_rest/resources/resources/resourceGroups/123/releases/321/appWithVersions/?context=1&context=2',
    );

    expect(req.request.method).toEqual('GET');

    req.flush([mockAppWithVersions]);
  });
});
