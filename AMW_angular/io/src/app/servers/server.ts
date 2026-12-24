export type Server = {
  host: string;
  appServer: string;
  appServerId: number;
  appServerResourceGroupId: number | null;
  appServerRelease: string;
  runtime: string;
  node: string;
  nodeId: number;
  nodeRelationId: number | null;
  nodeRelease: string;
  environment: string;
  environmentId: number;
  domain: string;
  domainId: string;
  definedOnNode: boolean;
};
