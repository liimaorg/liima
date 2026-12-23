import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ComponentRef } from '@angular/core';

import { PropertiesListComponent } from './properties-list.component';

describe('PropertiesListComponent', () => {
  let component: PropertiesListComponent;
  let fixture: ComponentFixture<PropertiesListComponent>;
  let componentRef: ComponentRef<PropertiesListComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PropertiesListComponent],
    }).compileComponents();

    fixture = TestBed.createComponent(PropertiesListComponent);
    component = fixture.componentInstance;
    componentRef = fixture.componentRef;

    componentRef.setInput('properties', []);
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should allow editing relation values without descriptor actions', async () => {
    componentRef.setInput('properties', [
      {
        name: 'relation-value',
        value: 'original',
        propertyDescriptorOrigin: 'INSTANCE',
        definedInContext: true,
        nullable: true,
      },
    ]);
    componentRef.setInput('canEdit', true);
    componentRef.setInput('canEditDescriptor', false);
    fixture.detectChanges();
    await fixture.whenStable();

    const input: HTMLInputElement = fixture.nativeElement.querySelector('.property-input');
    expect(input.disabled).toBe(false);
    expect(fixture.nativeElement.querySelector('[data-testid="button-edit"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="button-delete"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('.reset-btn')).not.toBeNull();

    componentRef.setInput('canEdit', false);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(input.disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('.reset-btn')).toBeNull();
  });
});
