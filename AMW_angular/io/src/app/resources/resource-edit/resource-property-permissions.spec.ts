import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { vi } from 'vitest';
import { AuthService } from '../../auth/auth.service';
import { Restriction } from '../../auth/restriction';
import { Resource } from '../models/resource';
import { getResourcePropertyPermissions } from './resource-property-permissions';

describe('getResourcePropertyPermissions', () => {
  const resource = { id: 1, type: 'Custom', resourceGroupId: 42, resourceTypeId: 7 } as Resource;

  const authWith = (restrictions: unknown[], hasPermission: (...args: any[]) => boolean = vi.fn(() => false)) =>
    ({ restrictions: signal(restrictions), hasPermission }) as unknown as AuthService;

  it('denies everything while no restrictions are loaded', () => {
    const hasPermission = vi.fn(() => true);

    expect(getResourcePropertyPermissions(authWith([], hasPermission), resource)).toEqual({
      canUpdateProperty: false,
      canDecryptProperties: false,
    });
    expect(hasPermission).not.toHaveBeenCalled();
  });

  it('checks permissions against the resource type name and resource group id', () => {
    const hasPermission = vi.fn(
      (name: string, action: string, typeName?: string, groupId?: number) =>
        name === 'RESOURCE' && action === 'UPDATE' && typeName === 'Custom' && groupId === 42,
    );

    const result = getResourcePropertyPermissions(authWith([{}], hasPermission), resource, 'dev');

    expect(result).toEqual({ canUpdateProperty: true, canDecryptProperties: false });
    expect(hasPermission).toHaveBeenCalledWith('RESOURCE', 'UPDATE', 'Custom', 42, 'dev');
    expect(hasPermission).toHaveBeenCalledWith('RESOURCE_PROPERTY_DECRYPT', 'ALL', 'Custom', 42, 'dev');
  });

  it('honors a direct user ALL grant only for its resource group', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const auth = TestBed.inject(AuthService);
    auth.restrictions = signal<Restriction[]>([
      {
        id: 1,
        roleName: '',
        userName: 'viewer',
        permission: { name: 'RESOURCE', old: false, longName: 'Resource' },
        action: 'ALL',
        resourceGroupId: 42,
        resourceTypeName: null,
        resourceTypePermission: 'ANY',
        contextName: null,
      },
    ]);

    expect(getResourcePropertyPermissions(auth, resource).canUpdateProperty).toBe(true);
    expect(getResourcePropertyPermissions(auth, { ...resource, resourceGroupId: 43 }).canUpdateProperty).toBe(false);
    expect(getResourcePropertyPermissions(auth, resource).canDecryptProperties).toBe(false);
  });
});
