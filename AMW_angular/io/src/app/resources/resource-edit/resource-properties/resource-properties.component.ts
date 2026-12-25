import { Component, computed, inject, Signal } from '@angular/core';
import { Resource } from '../../models/resource';
import { Property } from '../../models/property';
import { ResourceEditorState } from '../../services/resource-editor-state.service';
import { LoadingIndicatorComponent } from '../../../shared/elements/loading-indicator.component';
import { PropertyUpdate, ResourcePropertiesService } from '../../services/resource-properties.service';
import { TileComponent } from '../../../shared/tile/tile.component';
import { PropertiesPanelComponent } from '../../properties-panel/properties-panel.component';
import { PropertiesListComponent } from '../../properties-list/properties-list.component';
import { PropertyDeleteModalService } from '../../services/property-delete-modal.service';
import { PropertyDeleteModalComponent } from '../../property-delete-modal/property-delete-modal.component';
import { BasePropertiesDirective } from '../../base-properties/base-properties.directive';
import { getResourcePropertyPermissions } from '../resource-property-permissions';
import { ButtonComponent } from '../../../shared/button/button.component';

@Component({
  selector: 'app-resource-properties',
  standalone: true,
  imports: [
    LoadingIndicatorComponent,
    TileComponent,
    PropertiesPanelComponent,
    PropertiesListComponent,
    PropertyDeleteModalComponent,
    ButtonComponent,
  ],
  providers: [PropertyDeleteModalService, ResourcePropertiesService],
  templateUrl: './resource-properties.component.html',
  styleUrl: './resource-properties.component.scss',
})
export class ResourcePropertiesComponent extends BasePropertiesDirective {
  private editorState = inject(ResourceEditorState);
  resource: Signal<Resource | null> = this.editorState.resource;

  properties = computed<Property[]>(() => {
    const props = this.propertiesService.properties;
    const result: Property[] = [];
    if (this.showAppNameProperty()) {
      result.push(this.appNameProperty());
    }
    result.push(...props());
    return result;
  });

  isLoading = this.propertiesService.isLoadingResourceProperties;

  permissions = computed(() => getResourcePropertyPermissions(this.authService, this.resource(), this.context()?.name));

  protected getEntityId(): number {
    const id = this.resource()?.id;
    if (id == null) throw new Error('Resource ID not available');
    return id;
  }

  protected getUnsavedChangesKey(): string {
    return 'resource-properties';
  }

  protected getEditorOptions() {
    return {
      includeResetsInHasChanges: true,
      unmarkResetOnChange: true,
    };
  }

  protected bulkUpdateProperties(
    entityId: number,
    updatedProperties: PropertyUpdate[],
    resetProperties: PropertyUpdate[],
    contextId: number,
  ) {
    return this.propertiesService.bulkUpdateResourcePropertiesValues(
      entityId,
      updatedProperties,
      resetProperties,
      contextId,
    );
  }

  afterPropertiesSaved(): void {
    const changes = this.editor.changedProperties();
    if (changes.has('resourceName')) {
      this.editorState.load(this.getEntityId());
    }
  }

  protected reloadProperties(entityId: number, contextId: number): void {
    this.propertiesService.setIdsForResourceProperties(entityId, contextId);
  }

  protected getDeleteParams(): [number | undefined, number | undefined] {
    return [this.resource()?.id ?? undefined, undefined];
  }

  protected getSaveDescriptorParams(): [number | undefined, number | undefined] {
    return [this.resource()?.id ?? undefined, undefined];
  }

  private appNameProperty = computed<Property>(() => ({
    name: 'resourceName',
    displayName: `Resource name`,
    value: this.resource()?.name || '',
    replacedValue: '',
    generalComment: '',
    valueComment: 'specialProperty',
    descriptorId: -1,
    context: 'Global',
    nullable: false,
    optional: false,
  }));

  private showAppNameProperty = computed(() => {
    return this.contextId() === 1;
  });
}
