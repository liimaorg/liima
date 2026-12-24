import { Component, computed, effect, inject, input, OnDestroy } from '@angular/core';
import { NgbModal, NgbModalRef } from '@ng-bootstrap/ng-bootstrap';
import { Subject, takeUntil } from 'rxjs';
import { AuthService } from 'src/app/auth/auth.service';
import { LoadingIndicatorComponent } from 'src/app/shared/elements/loading-indicator.component';
import { ToastService } from 'src/app/shared/elements/toast/toast.service';
import { TileListComponent, TileListEntryOutput } from 'src/app/shared/tile/tile-list/tile-list.component';
import { TileComponent } from 'src/app/shared/tile/tile.component';
import { EntryAction } from 'src/app/shared/tile/tile-list/tile-list.component';
import { ResourceTemplate } from '../../models/resource-template';
import { ResourceType } from '../../models/resource-type';
import { ResourceTemplateDeleteComponent } from '../../resource-edit/resource-templates/resource-template-delete/resource-template-delete.component';
import { ResourceTemplateEditComponent } from '../../resource-edit/resource-templates/resource-template-edit/resource-template-edit.component';
import { ResourceTemplatesService } from '../../services/resource-templates.service';

const RESOURCETYPE_PERM = 'RESOURCETYPE_TEMPLATE';

@Component({
  selector: 'app-resource-type-templates-list',
  standalone: true,
  imports: [LoadingIndicatorComponent, TileComponent, TileListComponent],
  templateUrl: './resource-type-templates-list.component.html',
})
export class ResourceTypeTemplatesListComponent implements OnDestroy {
  private authService = inject(AuthService);
  private modalService = inject(NgbModal);
  private templatesService = inject(ResourceTemplatesService);
  private toastService = inject(ToastService);
  private destroy$ = new Subject<void>();

  resourceType = input.required<ResourceType>();
  contextId = input.required<number>();
  templates = this.templatesService.resourceTypeTemplates;

  private loadEffect = effect(() => {
    const rt = this.resourceType();
    if (rt != null && rt.id != null) {
      this.templatesService.setIdForResourceTypeTemplateList(rt.id);
    }
  });

  isLoading = computed(() => this.resourceType() == null);

  permissions = computed(() => {
    if (this.authService.restrictions().length > 0 && this.resourceType()) {
      const canShowTypeTemplates = this.authService.hasPermission(RESOURCETYPE_PERM, 'READ', this.resourceType().name);
      return {
        canShowTypeTemplates,
        canOpenTypeTemplates: this.contextId() === 1 && canShowTypeTemplates,
        canAdd:
          (this.contextId() === 1 || this.contextId() === null) &&
          this.authService.hasPermission(RESOURCETYPE_PERM, 'CREATE', this.resourceType().name),
        canEdit:
          (this.contextId() === 1 || this.contextId() === null) &&
          this.authService.hasPermission(RESOURCETYPE_PERM, 'UPDATE', this.resourceType().name),
        canDelete:
          (this.contextId() === 1 || this.contextId() === null) &&
          this.authService.hasPermission(RESOURCETYPE_PERM, 'DELETE', this.resourceType().name),
      };
    } else {
      return {
        canShowTypeTemplates: false,
        canOpenTypeTemplates: false,
        canAdd: false,
        canEdit: false,
        canDelete: false,
      };
    }
  });

  templatesData = computed(() => {
    if (this.templates()?.length > 0) {
      const typeTemplates = this.mapListEntries(this.templates());
      return [
        {
          title: 'Resource Type Templates',
          entries: typeTemplates,
          canEdit: this.permissions().canOpenTypeTemplates,
          canDelete: this.permissions().canDelete,
        },
      ];
    } else {
      return null;
    }
  });

  ngOnDestroy(): void {
    this.destroy$.next(undefined);
  }

  doListAction($event: TileListEntryOutput) {
    switch ($event.action) {
      case EntryAction.edit:
        this.editTemplate($event.id);
        return;
      case EntryAction.delete:
        this.deleteTemplate($event.id);
        return;
    }
  }

  mapListEntries(templates: ResourceTemplate[]) {
    return templates
      .filter((template): template is ResourceTemplate & { id: number } => template.id != null)
      .sort((a, b) => a.name.localeCompare(b.name))
      .map((template) => ({
        name: template.name,
        description: template.targetPath ?? '',
        id: template.id,
      }));
  }

  addTemplate() {
    const modalRef = this.modalService.open(ResourceTemplateEditComponent, {
      size: 'xl',
    });
    modalRef.componentInstance.template = {
      id: null,
      relatedResourceIdentifier: '',
      name: '',
      targetPath: '',
      targetPlatforms: [],
      fileContent: '',
      sourceType: 'RESOURCE_TYPE',
    };
    modalRef.componentInstance.canAddOrEdit = this.permissions().canAdd;
    modalRef.componentInstance.saveTemplate
      .pipe(takeUntil(this.destroy$))
      .subscribe((templateData: ResourceTemplate) => this.createTemplate(templateData));
  }

  private createTemplate(templateData: ResourceTemplate) {
    this.templatesService
      .addResourceTypeTemplate(templateData, this.resourceType().id!)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: () => this.toastService.success('Template saved successfully.'),
        error: (e) => this.toastService.error(e),
        complete: () => {
          this.templatesService.setIdForResourceTypeTemplateList(this.resourceType().id!);
        },
      });
  }

  private editTemplate(id: number) {
    const modalRef = this.modalService.open(ResourceTemplateEditComponent, {
      size: 'xl',
    });
    const template = this.templates()?.find((item) => item.id === id);
    if (!template) {
      return;
    }
    modalRef.componentInstance.template = template;
    modalRef.componentInstance.canAddOrEdit = this.permissions().canEdit;
    modalRef.componentInstance.saveTemplate
      .pipe(takeUntil(this.destroy$))
      .subscribe((templateData: ResourceTemplate) => {
        templateData.sourceType = 'RESOURCE_TYPE';
        this.updateTemplate(templateData);
      });
  }

  private updateTemplate(templateData: ResourceTemplate) {
    this.templatesService
      .updateResourceTypeTemplate(templateData, this.resourceType().id!)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: () => this.toastService.success('Template saved successfully.'),
        error: (e) => this.toastService.error(e),
        complete: () => {
          this.templatesService.setIdForResourceTypeTemplateList(this.resourceType().id!);
        },
      });
  }

  private deleteTemplate(id: number) {
    const modalRef: NgbModalRef = this.modalService.open(ResourceTemplateDeleteComponent);
    modalRef.componentInstance.templateId = id;
    modalRef.componentInstance.deleteTemplateId
      .pipe(takeUntil(this.destroy$))
      .subscribe((id: number) => this.removeTemplate(id));
  }

  private removeTemplate(id: number) {
    this.templatesService
      .deleteTemplate(id)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: () => this.toastService.success('Template deleted successfully.'),
        error: (e) => this.toastService.error(e),
        complete: () => {
          this.templatesService.setIdForResourceTypeTemplateList(this.resourceType().id!);
        },
      });
  }
}
