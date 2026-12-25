import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { signal, Type } from '@angular/core';
import { provideRouter } from '@angular/router';
import { AuthService } from '../auth/auth.service';
import { Action, Restriction, ResourceTypeCategory } from '../auth/restriction';
import { ResourceTemplatesListComponent } from './resource-edit/resource-templates/resource-templates-list/resource-templates-list.component';
import { ResourceFunctionsListComponent } from './resource-edit/resource-functions/resource-functions-list/resource-functions-list.component';
import { ResourceReleasesComponent } from './resource-edit/resource-releases/resource-releases.component';
import { ResourceTagsComponent } from './resource-edit/resource-tags/resource-tags.component';
import { ResourceTypeTemplatesListComponent } from './resource-type-edit/resource-type-templates/resource-type-templates-list.component';
import { ResourceTypeFunctionsListComponent } from './resource-type-edit/resource-type-functions/resource-type-functions-list.component';
import { getResourcePropertyPermissions } from './resource-edit/resource-property-permissions';
import { ResourceEditorState } from './services/resource-editor-state.service';

// Restrictions mirror the roles of the Liima container (see liquibase base data / permission merge changesets).
function restriction(
  permission: string,
  action: Action,
  scope: { type?: string; category?: ResourceTypeCategory } = {},
): Restriction {
  return {
    id: 0,
    roleName: 'role',
    userName: '',
    permission: { name: permission } as Restriction['permission'],
    resourceGroupId: null,
    resourceTypeName: scope.type ?? null,
    resourceTypePermission: scope.category ?? 'ANY',
    contextName: null,
    action,
  };
}

const crud = (permission: string): Restriction[] =>
  (['CREATE', 'UPDATE', 'DELETE'] as Action[]).map((action) => restriction(permission, action));

const VIEWER: Restriction[] = [
  'RESOURCE',
  'RESOURCETYPE',
  'RESOURCE_TEMPLATE',
  'RESOURCETYPE_TEMPLATE',
  'RESOURCE_AMWFUNCTION',
  'RELEASE',
].map((permission) => restriction(permission, 'READ'));

const CONFIG_ADMIN: Restriction[] = [
  ...crud('RESOURCE'),
  ...crud('RESOURCETYPE'),
  ...crud('RESOURCETYPE_TEMPLATE'),
  ...crud('RELEASE'),
  restriction('RESOURCE_TEMPLATE', 'ALL'),
  restriction('RESOURCE_AMWFUNCTION', 'ALL'),
  restriction('RESOURCETYPE_AMWFUNCTION', 'ALL'),
  restriction('RESOURCE_PROPERTY_DECRYPT', 'ALL'),
  restriction('RESOURCETYPE_PROPERTY_DECRYPT', 'ALL'),
  restriction('RESOURCE_RELEASE_COPY_FROM_RESOURCE', 'ALL'),
];

const APP_DEVELOPER: Restriction[] = [
  restriction('RESOURCE', 'UPDATE', { type: 'APPLICATION' }),
  restriction('RESOURCE_TEMPLATE', 'ALL', { type: 'APPLICATION' }),
  restriction('RESOURCE_AMWFUNCTION', 'ALL', { type: 'APPLICATION' }),
];

const SERVER_ADMIN: Restriction[] = [
  restriction('RESOURCE', 'CREATE', { category: 'DEFAULT_ONLY' }),
  restriction('RESOURCE', 'DELETE', { category: 'DEFAULT_ONLY' }),
];

const roles: Record<string, Restriction[]> = {
  viewer: VIEWER,
  config_admin: [...VIEWER, ...CONFIG_ADMIN],
  app_developer: [...VIEWER, ...APP_DEVELOPER],
  server_admin: [...VIEWER, ...SERVER_ADMIN],
};

const application = { id: 1, name: 'app', type: 'APPLICATION', resourceGroupId: 10 } as never;
const appServer = { id: 2, name: 'as', type: 'APPLICATIONSERVER', resourceGroupId: 11 } as never;

describe('Edit resource / resource type permissions per Liima role', () => {
  let auth: AuthService;

  function setRole(role: string) {
    auth.restrictions = signal(roles[role]) as unknown as AuthService['restrictions'];
  }

  function create<T>(component: Type<T>, inputs: Record<string, unknown>): T {
    const fixture = TestBed.createComponent(component);
    Object.entries(inputs).forEach(([key, value]) => fixture.componentRef.setInput(key, value));
    return fixture.componentInstance;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        ResourceEditorState,
        provideHttpClient(withInterceptorsFromDi()),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    auth = TestBed.inject(AuthService);
  });

  describe('resource templates (JSF editTemplate.xhtml / EditTemplateView)', () => {
    it.each([
      [
        'viewer',
        1,
        {
          canShowInstanceTemplates: true,
          canOpenInstanceTemplates: true,
          canAdd: false,
          canEdit: false,
          canDelete: false,
        },
      ],
      [
        'viewer',
        2,
        {
          canShowInstanceTemplates: true,
          canOpenInstanceTemplates: false,
          canAdd: false,
          canEdit: false,
          canDelete: false,
        },
      ],
      ['config_admin', 1, { canAdd: true, canEdit: true, canDelete: true, canOpenInstanceTemplates: true }],
      ['config_admin', 2, { canAdd: false, canEdit: false, canDelete: false, canOpenInstanceTemplates: false }],
    ])('%s in context %i', (role, contextId, expected) => {
      setRole(role);
      const component = create(ResourceTemplatesListComponent, { resource: application, contextId });
      expect(component.permissions()).toMatchObject(expected);
    });

    it('app_developer may modify templates of applications but not of application servers', () => {
      setRole('app_developer');
      const forApp = create(ResourceTemplatesListComponent, { resource: application, contextId: 1 }).permissions();
      const forServer = create(ResourceTemplatesListComponent, { resource: appServer, contextId: 1 }).permissions();
      expect(forApp).toMatchObject({ canAdd: true, canEdit: true, canDelete: true });
      expect(forServer).toMatchObject({
        canAdd: false,
        canEdit: false,
        canDelete: false,
        canShowInstanceTemplates: true,
      });
    });

    it('server_admin cannot modify templates', () => {
      setRole('server_admin');
      const permissions = create(ResourceTemplatesListComponent, { resource: appServer, contextId: 1 }).permissions();
      expect(permissions).toMatchObject({ canAdd: false, canEdit: false, canDelete: false });
    });

    it('never allows editing or deleting resource type templates from the resource screen', () => {
      setRole('config_admin');
      const component = create(ResourceTemplatesListComponent, { resource: application, contextId: 1 });
      const typeList = component.templatesData()?.find((list) => list.title === 'Resource Type Templates');
      expect(typeList === undefined || (!typeList.canEdit && !typeList.canDelete)).toBe(true);
    });
  });

  describe('resource type templates', () => {
    const resourceType = { id: 5, name: 'APPLICATION', hasParent: false } as never;

    it('viewer may open but not change type templates', () => {
      setRole('viewer');
      const permissions = create(ResourceTypeTemplatesListComponent, { resourceType, contextId: 1 }).permissions();
      expect(permissions).toMatchObject({
        canOpenTypeTemplates: true,
        canAdd: false,
        canEdit: false,
        canDelete: false,
      });
    });

    it('config_admin may change type templates only in the global context', () => {
      setRole('config_admin');
      expect(create(ResourceTypeTemplatesListComponent, { resourceType, contextId: 1 }).permissions()).toMatchObject({
        canAdd: true,
        canEdit: true,
        canDelete: true,
        canOpenTypeTemplates: true,
      });
      expect(create(ResourceTypeTemplatesListComponent, { resourceType, contextId: 2 }).permissions()).toMatchObject({
        canAdd: false,
        canEdit: false,
        canDelete: false,
        canOpenTypeTemplates: false,
      });
    });

    it('app_developer has no access to type templates', () => {
      setRole('app_developer');
      const permissions = create(ResourceTypeTemplatesListComponent, { resourceType, contextId: 1 }).permissions();
      expect(permissions).toMatchObject({ canAdd: false, canEdit: false, canDelete: false });
    });
  });

  describe('resource functions (JSF editFunction.xhtml)', () => {
    it('viewer can list instance functions but not supertype functions and cannot modify', () => {
      setRole('viewer');
      const permissions = create(ResourceFunctionsListComponent, { resource: application, contextId: 1 }).permissions();
      expect(permissions).toMatchObject({
        canShowInstanceFunctions: true,
        canShowSuperTypeFunctions: false,
        canAdd: false,
        canEdit: false,
        canDelete: false,
      });
    });

    it('only allows modifying functions in the global context', () => {
      setRole('config_admin');
      expect(
        create(ResourceFunctionsListComponent, { resource: application, contextId: 1 }).permissions(),
      ).toMatchObject({
        canAdd: true,
        canEdit: true,
        canDelete: true,
      });
      expect(
        create(ResourceFunctionsListComponent, { resource: application, contextId: 2 }).permissions(),
      ).toMatchObject({
        canAdd: false,
        canEdit: false,
        canDelete: false,
      });
    });

    it('app_developer may modify functions of applications only', () => {
      setRole('app_developer');
      expect(
        create(ResourceFunctionsListComponent, { resource: application, contextId: 1 }).permissions().canEdit,
      ).toBe(true);
      expect(create(ResourceFunctionsListComponent, { resource: appServer, contextId: 1 }).permissions().canEdit).toBe(
        false,
      );
    });
  });

  describe('resource type functions', () => {
    const resourceType = { id: 5, name: 'APPLICATION', hasParent: true } as never;

    it('viewer has no access to type functions (viewer lacks RESOURCETYPE_AMWFUNCTION)', () => {
      setRole('viewer');
      const permissions = create(ResourceTypeFunctionsListComponent, { resourceType, contextId: 1 }).permissions();
      expect(permissions).toMatchObject({ canShowInstanceFunctions: false, canAdd: false, canEdit: false });
    });

    it('config_admin may modify type functions only in the global context', () => {
      setRole('config_admin');
      expect(create(ResourceTypeFunctionsListComponent, { resourceType, contextId: 1 }).permissions()).toMatchObject({
        canAdd: true,
        canEdit: true,
        canDelete: true,
      });
      expect(create(ResourceTypeFunctionsListComponent, { resourceType, contextId: 2 }).permissions()).toMatchObject({
        canAdd: false,
        canEdit: false,
        canDelete: false,
      });
    });
  });

  describe('releases and tags', () => {
    const releaseInputs = (resource: unknown) => ({ id: 1, releases: [], contextId: 1, resource });

    it('config_admin can create, change and delete releases', () => {
      setRole('config_admin');
      expect(create(ResourceReleasesComponent, releaseInputs(application)).permissions()).toEqual({
        canAddRelease: true,
        canChangeRelease: true,
        canDeleteRelease: true,
      });
    });

    it('viewer cannot create, change or delete releases', () => {
      setRole('viewer');
      expect(create(ResourceReleasesComponent, releaseInputs(application)).permissions()).toEqual({
        canAddRelease: false,
        canChangeRelease: false,
        canDeleteRelease: false,
      });
    });

    it('requires the copy-from permissions to create a release like the JSF page and the backend', () => {
      auth.restrictions = signal([
        ...VIEWER,
        restriction('RESOURCE', 'CREATE'),
      ]) as unknown as AuthService['restrictions'];
      expect(create(ResourceReleasesComponent, releaseInputs(application)).permissions().canAddRelease).toBe(false);
    });

    it('allows tagging only with resource update permission', () => {
      setRole('viewer');
      expect(create(ResourceTagsComponent, { resource: appServer })['permissions']().canTagCurrentState).toBe(false);
      setRole('config_admin');
      expect(create(ResourceTagsComponent, { resource: appServer })['permissions']().canTagCurrentState).toBe(true);
    });
  });

  describe('property permissions', () => {
    it.each([
      ['viewer', application, false, false],
      ['config_admin', application, true, true],
      ['app_developer', application, true, false],
      ['app_developer', appServer, false, false],
    ])('%s on %o', (role, resource, canUpdate, canDecrypt) => {
      setRole(role);
      expect(getResourcePropertyPermissions(auth, resource)).toEqual({
        canUpdateProperty: canUpdate,
        canDecryptProperties: canDecrypt,
      });
    });
  });
});
