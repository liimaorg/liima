import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ComponentRef } from '@angular/core';
import { vi } from 'vitest';
import { PropertyFieldComponent } from './property-field.component';
import { Property } from '../models/property';

describe('PropertyFieldComponent', () => {
  let fixture: ComponentFixture<PropertyFieldComponent>;
  let component: PropertyFieldComponent;
  let componentRef: ComponentRef<PropertyFieldComponent>;

  const baseProperty = (overrides: Partial<Property> = {}): Property =>
    ({
      name: 'prop',
      value: '',
      replacedValue: '',
      generalComment: '',
      valueComment: '',
      context: 'Global',
      definedInContext: false,
      nullable: true,
      optional: true,
      encrypted: false,
      validationRegex: '.*',
      defaultValue: '',
      exampleValue: '',
      mik: '',
      ...overrides,
    }) as Property;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PropertyFieldComponent],
    }).compileComponents();

    fixture = TestBed.createComponent(PropertyFieldComponent);
    component = fixture.componentInstance;
    componentRef = fixture.componentRef;

    componentRef.setInput('mode', 'resource');
  });

  it('should create', () => {
    componentRef.setInput('property', baseProperty());
    fixture.detectChanges();
    expect(component).toBeTruthy();
  });

  it.each([
    { label: 'text input', value: 'original', encrypted: false, selector: 'input.property-input' },
    { label: 'textarea', value: 'a'.repeat(71), encrypted: false, selector: 'textarea.property-input' },
    { label: 'encrypted input', value: 'secret', encrypted: true, selector: 'input.property-input' },
  ])('should emit edits from a $label before blur', async ({ value, encrypted, selector }) => {
    componentRef.setInput('property', baseProperty({ value, encrypted }));
    componentRef.setInput('canEdit', true);
    componentRef.setInput('canDecrypt', true);
    fixture.detectChanges();
    await fixture.whenStable();
    const valueSpy = vi.fn();
    component.valueChange.subscribe(valueSpy);
    const field: HTMLInputElement | HTMLTextAreaElement = fixture.nativeElement.querySelector(selector);
    field.focus();
    field.value = 'updated';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(document.activeElement).toBe(field);
    expect(component.localValue).toBe('updated');
    expect(valueSpy).toHaveBeenCalledExactlyOnceWith('updated');
    expect(component.touched()).toBe(false);
    if (encrypted) {
      expect(component.showDecrypted()).toBe(true);
    }

    field.blur();
    fixture.detectChanges();

    expect(valueSpy).toHaveBeenCalledTimes(1);
    expect(component.touched()).toBe(true);
    expect(component.showDecrypted()).toBe(false);
  });

  it('should not emit value changes when resetting or blurring a reset field', () => {
    componentRef.setInput(
      'property',
      baseProperty({ value: 'CURRENT', replacedValue: 'PARENT', definedInContext: true }),
    );
    fixture.detectChanges();
    const valueSpy = vi.fn();
    component.valueChange.subscribe(valueSpy);

    component.toggleReset();
    component.onBlur();

    expect(component.localValue).toBe('PARENT');
    expect(component.resetChecked()).toBe(true);
    expect(valueSpy).not.toHaveBeenCalled();
  });

  it('should generate unique field and reset ids for properties with the same name', () => {
    const property = baseProperty({ name: 'namespace', definedInContext: true });
    componentRef.setInput('property', property);
    fixture.detectChanges();

    const secondFixture = TestBed.createComponent(PropertyFieldComponent);
    secondFixture.componentRef.setInput('property', property);
    secondFixture.detectChanges();

    expect(component.fieldId()).not.toBe(secondFixture.componentInstance.fieldId());
    expect(component.resetId()).not.toBe(secondFixture.componentInstance.resetId());
    expect(fixture.nativeElement.querySelector('label').getAttribute('for')).toBe(component.fieldId());
    expect(secondFixture.nativeElement.querySelector('label').getAttribute('for')).toBe(
      secondFixture.componentInstance.fieldId(),
    );

    secondFixture.destroy();
  });

  it('should show required error when required and value+default+mik are empty', () => {
    componentRef.setInput(
      'property',
      baseProperty({ nullable: false, optional: false, defaultValue: '', mik: '', validationRegex: '.*' }),
    );
    fixture.detectChanges();

    component.localValue = '';
    component.onBlur();

    expect(component.validationError()).toBe('This field is required');
  });

  it('should show an initial required error without reporting a touched validation error', () => {
    componentRef.setInput(
      'property',
      baseProperty({ nullable: false, optional: false, defaultValue: '', mik: '', validationRegex: '.*' }),
    );
    const validationSpy = vi.fn();
    component.validationChange.subscribe(validationSpy);
    fixture.detectChanges();

    expect(component.validationError()).toBe('This field is required');
    expect(validationSpy).toHaveBeenLastCalledWith(false);
  });

  it('should not show required error when required but mik is present (no explicit value/default)', () => {
    componentRef.setInput(
      'property',
      baseProperty({ nullable: false, optional: false, defaultValue: '', mik: 'SOME_MIK', validationRegex: '.*' }),
    );
    fixture.detectChanges();

    component.localValue = '';
    component.onBlur();

    expect(component.validationError()).toBeNull();
  });

  it('should skip regex validation when optional/nullable and mik is present while value+default are empty', () => {
    componentRef.setInput(
      'property',
      baseProperty({ nullable: true, optional: true, defaultValue: '', mik: 'SOME_MIK', validationRegex: '[0-9]+' }),
    );
    fixture.detectChanges();

    component.localValue = '';
    component.onBlur();

    expect(component.validationError()).toBeNull();
  });

  it('should validate regex against defaultValue when value is empty', () => {
    componentRef.setInput(
      'property',
      baseProperty({ nullable: true, optional: true, defaultValue: 'abc', mik: '', validationRegex: '[a-z]+' }),
    );
    fixture.detectChanges();

    component.localValue = '';
    component.onBlur();

    expect(component.validationError()).toBeNull();
  });

  it('should enforce full match semantics for regex', () => {
    componentRef.setInput(
      'property',
      baseProperty({ nullable: true, optional: true, defaultValue: '', mik: '', validationRegex: '[a-z]+' }),
    );
    fixture.detectChanges();

    component.localValue = 'abc123';
    component.onBlur();

    expect(component.validationError()).toBe('Value does not match the required pattern');
  });

  it('should treat invalid regex as an error', () => {
    componentRef.setInput(
      'property',
      baseProperty({ nullable: true, optional: true, defaultValue: '', mik: '', validationRegex: '(' }),
    );
    fixture.detectChanges();

    component.localValue = 'anything';
    component.onBlur();

    expect(component.validationError()).toBe('Value does not match the required pattern');
  });

  it('should prefer defaultValue over exampleValue for placeholder', () => {
    componentRef.setInput(
      'property',
      baseProperty({ defaultValue: 'DEFAULT', exampleValue: 'EXAMPLE', nullable: true, optional: true }),
    );
    fixture.detectChanges();

    const input: HTMLInputElement | null = fixture.nativeElement.querySelector('input');
    expect(input).not.toBeNull();
    expect(input?.getAttribute('placeholder')).toBe('DEFAULT');
  });

  it('should disable property inputs and hide reset controls without edit permission', async () => {
    componentRef.setInput(
      'property',
      baseProperty({ definedInContext: true, value: 'CURRENT', replacedValue: 'PARENT' }),
    );
    fixture.detectChanges();
    await fixture.whenStable();

    expect(component.canEdit()).toBe(false);
    expect(component.isDisabled()).toBe(true);
    const input: HTMLInputElement | null = fixture.nativeElement.querySelector('input.property-input');
    expect(input?.disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('.reset-btn')).toBeNull();
  });

  it('should disable property textareas without edit permission', async () => {
    componentRef.setInput('property', baseProperty({ value: 'a'.repeat(71) }));
    fixture.detectChanges();
    await fixture.whenStable();

    const textarea: HTMLTextAreaElement | null = fixture.nativeElement.querySelector('textarea.property-input');
    expect(textarea?.disabled).toBe(true);
  });

  it('should not render reset button when property is not defined in current context', () => {
    componentRef.setInput('property', baseProperty({ definedInContext: false, value: 'X', replacedValue: '' }));
    fixture.detectChanges();

    const reset = fixture.nativeElement.querySelector('.reset-btn');
    expect(reset).toBeNull();
  });

  it('should render reset button when property is defined in current context even if value is null', () => {
    componentRef.setInput(
      'property',
      baseProperty({ name: 'pNull', definedInContext: true, value: null, replacedValue: '' }),
    );
    componentRef.setInput('canEdit', true);
    fixture.detectChanges();

    const reset: HTMLButtonElement | null = fixture.nativeElement.querySelector(`#${component.resetId()}`);
    expect(reset).not.toBeNull();
  });

  it('should render reset button when replacedValue exists and toggle value + emit resetChange', () => {
    componentRef.setInput(
      'property',
      baseProperty({
        name: 'p1',
        value: 'CURRENT',
        replacedValue: 'PARENT',
        definedInContext: true,
        nullable: true,
        optional: true,
      }),
    );
    componentRef.setInput('canEdit', true);
    fixture.detectChanges();

    const input: HTMLInputElement | null = fixture.nativeElement.querySelector('input.property-input');
    expect(input?.disabled).toBe(false);

    const resetSpy = vi.fn();
    component.resetChange.subscribe(resetSpy);

    const reset: HTMLButtonElement | null = fixture.nativeElement.querySelector(`#${component.resetId()}`);
    expect(reset).not.toBeNull();

    // check reset => value becomes replacedValue and input is disabled
    reset!.click();
    fixture.detectChanges();

    expect(component.localValue).toBe('PARENT');
    expect(component.resetChecked()).toBe(true);
    expect(reset!.getAttribute('aria-pressed')).toBe('true');
    expect(reset!.classList.contains('active')).toBe(true);
    expect(resetSpy).toHaveBeenCalledWith(true);

    // uncheck reset => value becomes original and input enabled again (if not otherwise disabled)
    reset!.click();
    fixture.detectChanges();

    expect(component.localValue).toBe('CURRENT');
    expect(component.resetChecked()).toBe(false);
    expect(reset!.getAttribute('aria-pressed')).toBe('false');
    expect(reset!.classList.contains('active')).toBe(false);
    expect(resetSpy).toHaveBeenCalledWith(false);
  });
});
