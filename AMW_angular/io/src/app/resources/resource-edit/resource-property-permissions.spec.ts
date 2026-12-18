import { signal } from '@angular/core';
import { vi } from 'vitest';
import { AuthService } from '../../auth/auth.service';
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
});
