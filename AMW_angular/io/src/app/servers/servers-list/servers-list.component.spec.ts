import { ServersListComponent } from './servers-list.component';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ComponentRef } from '@angular/core';
import { Server } from '../server';

describe(ServersListComponent.name, () => {
  let component: ServersListComponent;
  let componentRef: ComponentRef<ServersListComponent>;
  let fixture: ComponentFixture<ServersListComponent>;

  const servers: Server[] = [
    {
      host: 'host1',
      appServer: 'Application Server 1',
      appServerRelease: 'multiple',
      runtime: 'multiple runtimes',
      node: 'node1',
      nodeRelease: '1.1',
      environment: 'A',
      appServerId: 1,
      appServerResourceGroupId: 11,
      nodeId: 2,
      nodeRelationId: 12,
      environmentId: 3,
      domain: 'domain 1',
      domainId: '1',
      definedOnNode: true,
    },
    {
      host: 'host2',
      appServer: 'Application Server 2',
      appServerRelease: 'multiple',
      runtime: 'multiple runtimes',
      node: 'node2',
      nodeRelease: '1.2',
      environment: 'B',
      appServerId: 2,
      appServerResourceGroupId: 12,
      nodeId: 3,
      nodeRelationId: 23,
      environmentId: 4,
      domain: 'domain 2',
      domainId: '2',
      definedOnNode: false,
    },
  ];

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ServersListComponent],
      providers: [],
    }).compileComponents();

    fixture = TestBed.createComponent(ServersListComponent);

    component = fixture.componentInstance;
    componentRef = fixture.componentRef;
    componentRef.setInput('servers', servers);
    componentRef.setInput('canReadAppServer', () => true);
    componentRef.setInput('canReadResources', false);
    componentRef.setInput('linkToHostUrl', '/link/to/host');
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeDefined();
    expect(component.servers().length).toBe(2);
    expect(component.canReadResources()).toBe(false);
    expect(component.canReadAppServer()(servers[0])).toBe(true);
    expect(component.linkToHostUrl()).toEqual('/link/to/host');
  });

  it('should link to Angular editors in the server environment and retain permission checks', () => {
    expect(component.serversTableData()[0].appServerLinkUrl).toBe('#/resource/edit?ctx=3&id=1&rel=12');
    expect(component.serversTableData()[1].appServerLinkUrl).toBe('#/resource/edit?ctx=4&id=2&rel=23');
    expect(component.serversTableData()[0].nodeLinkUrl).toBeNull();

    componentRef.setInput('canReadResources', true);
    componentRef.setInput('canReadAppServer', () => false);

    expect(component.serversTableData()[0].nodeLinkUrl).toBe('#/resource/edit?ctx=3&id=2');
    expect(component.serversTableData()[0].appServerLinkUrl).toBeNull();

    componentRef.setInput('canReadAppServer', (server: Server) => server.appServerResourceGroupId === 11);
    expect(component.serversTableData()[0].appServerLinkUrl).toBe('#/resource/edit?ctx=3&id=1&rel=12');
    expect(component.serversTableData()[1].appServerLinkUrl).toBeNull();
  });

  it('should omit relation selection when no node relation is available', () => {
    componentRef.setInput('servers', [{ ...servers[0], nodeRelationId: null }]);

    expect(component.serversTableData()[0].appServerLinkUrl).toBe('#/resource/edit?ctx=3&id=1');
  });
});
