import { ComponentFixture, TestBed } from '@angular/core/testing';
import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap';
import { provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';

import { signal } from '@angular/core';
import { PropertyDescriptorService } from '../services/property-descriptor.service';
import { PropertyDescriptor } from '../models/property-descriptor';
import { PropertyEditComponent } from './property-edit.component';

describe('PropertyEditComponent', () => {
  let component: PropertyEditComponent;
  let fixture: ComponentFixture<PropertyEditComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PropertyEditComponent],
      providers: [NgbActiveModal, provideHttpClient(withInterceptorsFromDi()), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(PropertyEditComponent);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('saves a descriptor without a property type as Custom', async () => {
    const descriptor = signal<PropertyDescriptor | null>(null);
    TestBed.resetTestingModule();
    await TestBed.configureTestingModule({
      imports: [PropertyEditComponent],
      providers: [
        NgbActiveModal,
        provideHttpClient(withInterceptorsFromDi()),
        provideHttpClientTesting(),
        {
          provide: PropertyDescriptorService,
          useValue: {
            propertyDescriptor: descriptor,
            isLoadingDescriptor: signal(false),
            loadPropertyDescriptor: () => {},
          },
        },
      ],
    }).compileComponents();
    const edit = TestBed.createComponent(PropertyEditComponent).componentInstance;
    const emitted: PropertyDescriptor[] = [];
    edit.saveDescriptor.subscribe((d) => emitted.push(d));

    edit.configure({ descriptorId: 5, canEdit: true, canDecrypt: true });
    descriptor.set({
      id: 5,
      name: 'key',
      validationRegex: '[0-9]+',
      encrypted: false,
      comment: '',
      propertyTags: [],
    } as unknown as PropertyDescriptor);
    TestBed.tick();
    edit.save();

    expect(emitted.length).toBe(1);
    expect(emitted[0].propertyTypeId).toBeNull();
  });

  it('keeps a custom validation when Custom is selected', () => {
    component.form.controls.validationRegex.setValue('[a-z]+');

    component.onPropertyTypeChange(0);

    expect(component.form.controls.validationRegex.value).toBe('[a-z]+');
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
