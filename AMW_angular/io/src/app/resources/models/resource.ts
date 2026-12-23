import { Release } from './release';

export interface Resource {
  id: number;
  name: string;
  type: string;
  version: string;
  release?: string;
  defaultRelease: Release;
  releases: Release[];
  defaultResourceId?: number;
  resourceGroupId?: number;
  resourceTypeId?: number;
  outOfServiceReleaseName?: string;
  hasApplicationServer?: boolean;
  applicationServerId?: number;
  applicationServerName?: string;
  applicationServerResourceGroupId?: number;
}
