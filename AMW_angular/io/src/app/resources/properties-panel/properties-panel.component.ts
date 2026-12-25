import { Component, input } from '@angular/core';

@Component({
  selector: 'app-properties-panel',
  standalone: true,
  templateUrl: './properties-panel.component.html',
  styleUrl: './properties-panel.component.scss',
})
export class PropertiesPanelComponent {
  errorMessage = input<string | null>(null);
  successMessage = input<string | null>(null);
}
