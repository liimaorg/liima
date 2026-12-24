import { Component, input, output, signal, computed, effect, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Property } from '../models/property';
import { ButtonComponent } from '../../shared/button/button.component';
import { IconComponent } from '../../shared/icon/icon.component';
import { NgbTooltip } from '@ng-bootstrap/ng-bootstrap';
import { PropertyFieldTooltipComponent } from './property-field-info/property-field-tooltip.component';

@Component({
  selector: 'app-property-field',
  standalone: true,
  imports: [FormsModule, ButtonComponent, IconComponent, NgbTooltip, PropertyFieldTooltipComponent],
  templateUrl: './property-field.component.html',
  styleUrl: './property-field.component.scss',
  host: {
    '[style.display]': 'showProperty() ? "block" : "none"',
  },
})
export class PropertyFieldComponent {
  private static nextInstanceId = 0;
  private readonly instanceId = PropertyFieldComponent.nextInstanceId++;

  property = input.required<Property>();
  mode = input<'resource' | 'resourceType'>('resource');
  resetToken = input<number>(0);
  canEdit = input<boolean>(false);
  canEditDescriptor = input<boolean>(true);
  canDecrypt = input<boolean>(false);
  canDelete = input<boolean>(false);
  isLoading = input<boolean>(false);
  hideTooltip = input<boolean>(false);
  valueChange = output<string>();
  validationChange = output<boolean>();
  resetChange = output<boolean>();
  editClicked = output<number>();
  deleteClicked = output<number>();

  private internalValue = signal<string | null>(null);
  validationError = signal<string | null>(null);
  touched = signal(false);
  resetChecked = signal(false);
  showDecrypted = signal(false);

  fieldId = computed(() => `property-${this.property().name}-${this.instanceId}`);
  resetId = computed(() => `reset-${this.property().name}-${this.instanceId}`);
  displayLabel = computed(() => this.property().displayName || this.property().name);
  hasError = computed(() => this.touched() && !!this.validationError());
  canReset = computed(() => !!this.property().definedInContext);
  isDisabled = computed(() => this.property().disabled || this.isLoading() || !this.canEdit());
  isEncrypted = computed(() => !!this.property().encrypted);

  showProperty = computed(() => {
    return this.property().cardinality === null || this.property().cardinality != -1;
  });

  isEditable = computed(() => {
    const prop = this.property();
    const isResourceContext = this.mode() === 'resource';
    const origin = prop.propertyDescriptorOrigin;

    if (!origin) {
      return false;
    }

    // Editable when:
    // - Resource context + descriptor origin is INSTANCE
    // - ResourceType context + descriptor origin is TYPE
    return isResourceContext ? origin === 'INSTANCE' : origin === 'TYPE';
  });

  // black color if reset or defined in upper context
  toggleInputColor = computed(() => {
    return this.resetChecked() || (this.localValue === this.property().value && !this.property().definedInContext);
  });

  // mark input with orange border if mik is present
  toggleMikInput = computed(() => {
    const value = this.property().mik;
    return value != null && value !== '';
  });

  renderTextArea = computed(() => {
    const p = this.property();

    // Never use textarea for encrypted properties
    if (p.encrypted) {
      return false;
    }

    const check = (val: unknown) => typeof val === 'string' && val.length > 70;
    return check(p.value) || check(p.defaultValue);
  });

  constructor() {
    effect(() => {
      this.resetToken();
      this.property();
      this.internalValue.set(null);
      this.resetChecked.set(false);
      this.showDecrypted.set(false);
      this.touched.set(false);
      this.validationError.set(null);
      untracked(() => this.validate());
    });
  }

  get localValue(): string {
    const current = this.internalValue();
    if (current !== null) return current;
    return this.property().value ?? '';
  }

  set localValue(value: string) {
    this.internalValue.set(value);
  }

  onFocus() {
    // Show decrypted value when user has permission and focuses the field
    if (this.isEncrypted() && this.canDecrypt()) {
      this.showDecrypted.set(true);
    }
  }

  onBlur() {
    this.touched.set(true);
    // Hide decrypted value when leaving the field
    if (this.isEncrypted()) {
      this.showDecrypted.set(false);
    }
    this.validate();
    this.valueChange.emit(this.localValue);
  }

  toggleReset(tooltip?: NgbTooltip) {
    tooltip?.close();
    const checked = !this.resetChecked();
    this.resetChecked.set(checked);

    if (checked) {
      // Reset means: value is taken from parent context (replacedValue)
      this.internalValue.set(this.property().replacedValue || '');
    } else {
      // Back to the value defined in the current context
      this.internalValue.set(this.property().value || '');
    }

    this.touched.set(true);
    this.validate();
    this.resetChange.emit(checked);
  }

  /*
     Validation behavior:
     - "No value" is an error only if `required` AND `value+default+mik` are all empty.
     - Regex matching uses `defaultValue` if `value` is empty.
     - If (`nullable` OR `optional`) AND `value+default` are empty AND `mik` is present => skip regex validation.
     -> mik (machineInterpretationKey) -> liima might produce a value later 🤯
   */
  private validate() {
    const prop = this.property();

    const isNullable = !!prop.nullable;
    const isOptional = !!prop.optional;
    const defaultValue = prop.defaultValue ?? '';
    const mik = prop.mik ?? '';
    const regexString = prop.validationRegex ?? '.*';

    const noValueSet = this.localValue === '' && defaultValue === '';

    // Skip required validation when reset is checked
    if (!this.resetChecked() && !isNullable && !isOptional && noValueSet && mik === '') {
      this.validationError.set('This field is required');
      this.validationChange.emit(this.touched());
      return;
    }

    if ((isNullable || isOptional) && noValueSet && mik !== '') {
      this.validationError.set(null);
      this.validationChange.emit(false);
      return;
    }

    const regexMatchValue = this.localValue === '' ? defaultValue : this.localValue;

    if (regexString && regexMatchValue !== '') {
      try {
        // enforce "full match".
        const fullMatchRegex = new RegExp(`^(?:${regexString})$`);
        if (!fullMatchRegex.test(regexMatchValue)) {
          this.validationError.set('Value does not match the required pattern');
          this.validationChange.emit(this.touched());
          return;
        }
      } catch (e) {
        console.error('Invalid regex pattern:', regexString, e);
        this.validationError.set('Value does not match the required pattern');
        this.validationChange.emit(this.touched());
        return;
      }
    }

    this.validationError.set(null);
    this.validationChange.emit(false);
  }

  protected propertyEdit(descriptorId: number | undefined) {
    if (descriptorId != null) this.editClicked.emit(descriptorId);
  }

  protected propertyDelete(descriptorId: number | undefined) {
    if (descriptorId != null) this.deleteClicked.emit(descriptorId);
  }

  protected readonly HTMLInputElement = HTMLInputElement;
}
