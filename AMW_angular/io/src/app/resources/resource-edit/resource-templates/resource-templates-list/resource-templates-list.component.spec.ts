import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { AuthService } from 'src/app/auth/auth.service';
import { ResourceTemplate } from 'src/app/resources/models/resource-template';
import { ResourceTemplatesService } from 'src/app/resources/services/resource-templates.service';
import { ResourceTemplatesListComponent } from './resource-templates-list.component';

describe('ResourceTemplatesComponent', () => {
  let component: ResourceTemplatesListComponent;
  let fixture: ComponentFixture<ResourceTemplatesListComponent>;
  const templates = signal<ResourceTemplate[]>([]);
  const hasPermission = vi.fn(
    (permission: string, action: string, resourceType?: string, resourceGroupId?: number) =>
      action === 'READ' &&
      ((permission === 'RESOURCE_TEMPLATE' && resourceType === 'Custom' && resourceGroupId === 42) ||
        (permission === 'RESOURCETYPE_TEMPLATE' && resourceType === 'Custom' && resourceGroupId === undefined)),
  );

  beforeEach(async () => {
    templates.set([]);
    await TestBed.configureTestingModule({
      imports: [ResourceTemplatesListComponent],
      providers: [
        provideHttpClient(withInterceptorsFromDi()),
        provideHttpClientTesting(),
        {
          provide: ResourceTemplatesService,
          useValue: { resourceTemplates: templates, setIdForResourceTemplateList: vi.fn() },
        },
        {
          provide: AuthService,
          useValue: { restrictions: signal([{}]), hasPermission },
        },
      ],
    })
      .overrideComponent(ResourceTemplatesListComponent, { set: { providers: [] } })
      .compileComponents();

    fixture = TestBed.createComponent(ResourceTemplatesListComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('resource', null);
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should check template read permissions against the resource scope', () => {
    fixture.componentRef.setInput('contextId', 1);
    fixture.componentRef.setInput('resource', {
      id: 1,
      name: 'Resource',
      type: 'Custom',
      resourceGroupId: 42,
    });
    fixture.detectChanges();

    expect(component.permissions()).toMatchObject({
      canShowInstanceTemplates: true,
      canShowTypeTemplates: true,
    });
    expect(hasPermission).toHaveBeenCalledWith('RESOURCE_TEMPLATE', 'READ', 'Custom', 42);
    expect(hasPermission).toHaveBeenCalledWith('RESOURCETYPE_TEMPLATE', 'READ', 'Custom');
  });

  it('should show the template edit link with read permission while keeping editing restricted', () => {
    templates.set([
      {
        id: 1,
        relatedResourceIdentifier: '',
        name: 'example',
        targetPath: 'example',
        targetPlatforms: [],
        fileContent: '',
        sourceType: 'RESOURCE',
        version: 1,
      },
    ]);
    fixture.componentRef.setInput('contextId', 1);
    fixture.componentRef.setInput('resource', {
      id: 1,
      name: 'Resource',
      type: 'Custom',
      resourceGroupId: 42,
    });
    fixture.detectChanges();
    fixture.nativeElement.querySelector('.tile-header').click();
    fixture.detectChanges();

    expect(component.permissions().canEdit).toBe(false);
    expect(component.templatesData()?.[0].canEdit).toBe(true);
    expect(fixture.nativeElement.textContent).toContain('Edit');
  });

  it('should hide the template edit link outside the global context', () => {
    templates.set([
      {
        id: 1,
        relatedResourceIdentifier: '',
        name: 'example',
        targetPath: 'example',
        targetPlatforms: [],
        fileContent: '',
        sourceType: 'RESOURCE',
        version: 1,
      },
    ]);
    fixture.componentRef.setInput('contextId', 2);
    fixture.componentRef.setInput('resource', {
      id: 1,
      name: 'Resource',
      type: 'Custom',
      resourceGroupId: 42,
    });
    fixture.detectChanges();
    fixture.nativeElement.querySelector('.tile-header').click();
    fixture.detectChanges();

    expect(component.permissions().canShowInstanceTemplates).toBe(true);
    expect(component.permissions().canOpenInstanceTemplates).toBe(false);
    expect(component.templatesData()?.[0].canEdit).toBe(false);
    expect(fixture.nativeElement.textContent).not.toContain('Edit');
  });
});
