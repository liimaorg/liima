import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { Server } from '../server';
import { TableComponent, TableColumnType } from '../../shared/table/table.component';

@Component({
  selector: 'app-servers-list',
  imports: [TableComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './servers-list.component.html',
})
export class ServersListComponent {
  servers = input.required<Server[]>();
  canReadAppServer = input.required<(server: Server) => boolean>();
  canReadResources = input.required<boolean>();
  linkToHostUrl = input.required<string | undefined>();

  serversTableData = computed(() =>
    this.servers()?.map((server, index) => {
      const linkToHostUrl = this.linkToHostUrl();
      return {
        id: `${server.appServerId}-${server.nodeId}-${server.environmentId}-${index}`,
        host: server.host,
        hostLinkUrl: linkToHostUrl ? linkToHostUrl.replace('{hostName}', server.host) : undefined,
        environment: server.environment,
        appServer: server.appServer,
        appServerLinkUrl: this.canReadAppServer()(server)
          ? '#/resource/edit?ctx=' +
            server.environmentId +
            '&id=' +
            server.appServerId +
            (server.nodeRelationId != null ? '&rel=' + server.nodeRelationId : '')
          : null,
        appServerRelease: server.appServerRelease,
        runtime: server.runtime,
        node: server.node,
        nodeLinkUrl: this.canReadResources()
          ? '#/resource/edit?ctx=' + server.environmentId + '&id=' + server.nodeId
          : null,
        nodeRelease: server.nodeRelease,
      };
    }),
  );

  serversHeader(): TableColumnType<{
    id: string;
    host: string;
    hostLinkUrl: string;
    appServer: string;
    appServerLinkUrl: string;
    appServerRelease: string;
    runtime: string;
    node: string;
    nodeLinkUrl: string;
    nodeRelease: string;
    environment: string;
  }>[] {
    return [
      {
        key: 'host',
        columnTitle: 'Host',
        cellType: 'link',
        urlKey: 'hostLinkUrl',
      },
      {
        key: 'environment',
        columnTitle: 'Env',
      },
      {
        key: 'appServer',
        columnTitle: 'AppServer',
        cellType: 'link',
        urlKey: 'appServerLinkUrl',
      },
      {
        key: 'appServerRelease',
        columnTitle: 'AppServer Release',
      },
      {
        key: 'runtime',
        columnTitle: 'Runtime',
      },
      {
        key: 'node',
        columnTitle: 'Node',
        cellType: 'link',
        urlKey: 'nodeLinkUrl',
      },
      {
        key: 'nodeRelease',
        columnTitle: 'Node Release',
      },
    ];
  }
}
