import { AuthService } from '../../auth/auth.service';
import { Resource } from '../models/resource';

export function getResourcePropertyPermissions(
  authService: AuthService,
  resource: Resource | null | undefined,
  contextName?: string,
): { canUpdateProperty: boolean; canDecryptProperties: boolean } {
  if (authService.restrictions().length === 0) {
    return { canUpdateProperty: false, canDecryptProperties: false };
  }
  return {
    canUpdateProperty: authService.hasPermission(
      'RESOURCE',
      'UPDATE',
      resource?.type,
      resource?.resourceGroupId,
      contextName,
    ),
    canDecryptProperties: authService.hasPermission(
      'RESOURCE_PROPERTY_DECRYPT',
      'ALL',
      resource?.type,
      resource?.resourceGroupId,
      contextName,
    ),
  };
}
