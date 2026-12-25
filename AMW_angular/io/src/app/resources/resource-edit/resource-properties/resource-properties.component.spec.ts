import { ComponentFixture, TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { Subject } from 'rxjs';
import { ResourcePropertiesComponent } from './resource-properties.component';
import { ResourceEditorState } from '../../services/resource-editor-state.service';
import { ResourcePropertiesService } from '../../services/resource-properties.service';
import { Resource } from '../../models/resource';
import { ToastService } from '../../../shared/elements/toast/toast.service';

describe('ResourcePropertiesComponent', () => {
  let fixture: ComponentFixture<ResourcePropertiesComponent>;
  let component: ResourcePropertiesComponent;
  let saveResult: Subject<void>;
  const resource = signal<Resource | null>(null);
  const reloadResource = vi.fn();
  const reloadProperties = vi.fn();
  const saveProperties = vi.fn();
  const toastService = { success: vi.fn(), error: vi.fn() };

  beforeEach(async () => {
    vi.clearAllMocks();
    resource.set({
      id: 42,
      name: 'Orders',
      type: 'APPLICATION',
      version: '1',
      defaultRelease: { id: 1, installationInProductionAt: 0 },
      releases: [],
    });
    saveResult = new Subject<void>();
    saveProperties.mockReturnValue(saveResult);
    reloadResource.mockImplementation(() => {
      resource.update((current) => (current ? { ...current, name: 'Invoices' } : current));
    });

    await TestBed.configureTestingModule({
      imports: [ResourcePropertiesComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: ResourceEditorState, useValue: { resource, load: reloadResource } },
        {
          provide: ResourcePropertiesService,
          useValue: {
            properties: signal([]),
            isLoadingResourceProperties: signal(false),
            bulkUpdateResourcePropertiesValues: saveProperties,
            setIdsForResourceProperties: reloadProperties,
          },
        },
        { provide: ToastService, useValue: toastService },
      ],
    })
      .overrideComponent(ResourcePropertiesComponent, { remove: { providers: [ResourcePropertiesService] } })
      .compileComponents();

    fixture = TestBed.createComponent(ResourcePropertiesComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('contextId', 1);
    fixture.detectChanges();
    reloadProperties.mockClear();
  });

  it('should refresh the resource and displayed name after saving a rename', async () => {
    component.onPropertyChange('resourceName', 'Invoices');
    component.saveChanges();

    expect(saveProperties).toHaveBeenCalledWith(42, [{ name: 'resourceName', value: 'Invoices' }], [], 1);
    expect(reloadResource).not.toHaveBeenCalled();

    saveResult.next();
    saveResult.complete();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(reloadResource).toHaveBeenCalledExactlyOnceWith(42);
    expect(reloadProperties).toHaveBeenCalledWith(42, 1);
    expect(resource()?.name).toBe('Invoices');
    expect(fixture.nativeElement.querySelector('input').value).toBe('Invoices');
    expect(component.hasChanges()).toBe(false);
  });

  it('should enable Save while typing, disable it when reverted, and save without blur', async () => {
    vi.spyOn(component, 'permissions').mockReturnValue({ ...component.permissions(), canUpdateProperty: true });
    fixture.detectChanges();
    await fixture.whenStable();
    const input: HTMLInputElement = fixture.nativeElement.querySelector('input.property-input');
    const save: HTMLButtonElement = fixture.nativeElement.querySelector('[data-testid="button-save"]');
    expect(save.closest('.tile-header')).not.toBeNull();
    expect(save.disabled).toBe(true);

    input.focus();
    input.value = 'Invoices';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(document.activeElement).toBe(input);
    expect(save.disabled).toBe(false);

    input.value = 'Orders';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(save.disabled).toBe(true);

    input.value = 'Invoices';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    save.click();

    expect(saveProperties).toHaveBeenCalledWith(42, [{ name: 'resourceName', value: 'Invoices' }], [], 1);
  });

  it('should hide header actions when the Properties tile is collapsed', () => {
    vi.spyOn(component, 'permissions').mockReturnValue({ ...component.permissions(), canUpdateProperty: true });
    fixture.detectChanges();

    const header: HTMLDivElement = fixture.nativeElement.querySelector('.tile-header');
    expect(fixture.nativeElement.querySelector('[data-testid="button-cancel"]')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="button-save"]')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('.tile-action-bar app-button')).not.toBeNull();

    header.click();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="button-cancel"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="button-save"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('.tile-action-bar app-button')).toBeNull();
  });

  it('should keep the resource name and pending edits when saving fails', () => {
    component.onPropertyChange('resourceName', 'Invoices');
    component.saveChanges();
    saveResult.error(new Error('Rename failed'));
    fixture.detectChanges();

    expect(reloadResource).not.toHaveBeenCalled();
    expect(reloadProperties).not.toHaveBeenCalled();
    expect(resource()?.name).toBe('Orders');
    expect(component.hasChanges()).toBe(true);
    expect(component.isSaving()).toBe(false);
    expect(toastService.error).toHaveBeenCalledWith('Failed to save properties: Rename failed');
  });
});
