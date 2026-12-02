import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ResourcesListComponent } from './resources-list.component';
import { ComponentRef } from '@angular/core';
import { Resource } from '../models/resource';
import { ResourceType } from '../models/resource-type';
import { provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter, Router } from '@angular/router';
import { AuthService } from '../../auth/auth.service';

describe('ResourcesListComponent', () => {
  let component: ResourcesListComponent;
  let componentRef: ComponentRef<ResourcesListComponent>;
  let fixture: ComponentFixture<ResourcesListComponent>;
  const resourceType: ResourceType = {
    id: 1,
    name: 'type',
    hasChildren: false,
    hasParent: false,
    children: [],
    isApplication: false,
    isDefaultResourceType: false,
  };
  const resourceGroupsOfResourceType: Resource[] = [];

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ResourcesListComponent],
      providers: [
        provideHttpClient(withInterceptorsFromDi()),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            restrictions: () => [{}],
            hasPermission: (permission: string, action: string) => permission === 'RESOURCE' && action === 'READ',
          },
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(ResourcesListComponent);
    component = fixture.componentInstance;
    componentRef = fixture.componentRef;
    componentRef.setInput('resourceType', resourceType);
    componentRef.setInput('resourceGroupList', resourceGroupsOfResourceType);
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should open the Angular editor for the default resource release from the pencil action', () => {
    const resource: Resource = {
      id: 10,
      name: 'Orders',
      type: 'type',
      version: '',
      defaultRelease: { id: 42, name: 'v1', release: 'v1', installationInProductionAt: 0 },
      releases: [],
      defaultResourceId: 42,
    };
    componentRef.setInput('resourceGroupList', [resource]);
    fixture.detectChanges();
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    fixture.nativeElement.querySelector('app-table app-button[title="Edit"] button').click();

    expect(navigate).toHaveBeenCalledWith(['/resource/edit'], {
      queryParams: { ctx: 1, id: 42, selectedResourceTypeId: 1 },
    });
    expect(fixture.nativeElement.querySelector('app-icon[icon="rocket-takeoff"]')).toBeNull();
  });

  it('should open the Angular resource-type editor without the former feature permission', () => {
    const link: HTMLAnchorElement = fixture.nativeElement.querySelector('a[aria-label="Edit"]');

    expect(link.getAttribute('href')).toBe('/resourceType/edit?ctx=1&id=1&selectedResourceTypeId=1');
  });
});
