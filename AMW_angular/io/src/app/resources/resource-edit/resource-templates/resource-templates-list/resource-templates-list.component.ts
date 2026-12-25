import { Component, computed, effect, inject, input, OnDestroy } from '@angular/core';
import { NgbModal, NgbModalRef } from '@ng-bootstrap/ng-bootstrap';
import { Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';

import { AuthService } from 'src/app/auth/auth.service';
import { Resource } from 'src/app/resources/models/resource';
import { ResourceTemplate } from 'src/app/resources/models/resource-template';
import { ResourceTemplatesService } from 'src/app/resources/services/resource-templates.service';
import { LoadingIndicatorComponent } from 'src/app/shared/elements/loading-indicator.component';
import { ToastService } from 'src/app/shared/elements/toast/toast.service';
import { EntryAction, TileListComponent, TileListEntryOutput } from 'src/app/shared/tile/tile-list/tile-list.component';
import { TileComponent } from 'src/app/shared/tile/tile.component';
import { ResourceTemplateEditComponent } from '../resource-template-edit/resource-template-edit.component';
import { ResourceTemplateDeleteComponent } from '../resource-template-delete/resource-template-delete.component';

const RESOURCE_PERM = 'RESOURCE_TEMPLATE';
const RESOURCETYPE_PERM = 'RESOURCETYPE_TEMPLATE';

@Component({
  selector: 'app-resource-templates-list',
  providers: [ResourceTemplatesService],
  standalone: true,
  imports: [LoadingIndicatorComponent, TileComponent, TileListComponent],
  templateUrl: './resource-templates-list.component.html',
})
export class ResourceTemplatesListComponent implements OnDestroy {
  private authService = inject(AuthService);
  private modalService = inject(NgbModal);
  private templatesService = inject(ResourceTemplatesService);
  private toastService = inject(ToastService);
  private destroy$ = new Subject<void>();

  resource = input.required<Resource>();
  contextId = input.required<number>();
  templates = this.templatesService.resourceTemplates;

  private loadEffect = effect(() => {
    const res = this.resource();
    if (res != null) {
      this.templatesService.setIdForResourceTemplateList(res.id);
    }
  });

  isLoading = computed(() => this.resource() == null);

  permissions = computed(() => {
    if (this.authService.restrictions().length > 0 && this.resource()) {
      const canShowInstanceTemplates = this.authService.hasPermission(
        RESOURCE_PERM,
        'READ',
        this.resource().type,
        this.resource().resourceGroupId,
      );
      return {
        canShowInstanceTemplates,
        canOpenInstanceTemplates: this.contextId() === 1 && canShowInstanceTemplates,
        canShowTypeTemplates: this.authService.hasPermission(RESOURCETYPE_PERM, 'READ', this.resource().type),
        canAdd:
          (this.contextId() === 1 || this.contextId() === null) &&
          this.authService.hasPermission(
            RESOURCE_PERM,
            'CREATE',
            this.resource().type,
            this.resource().resourceGroupId,
          ),
        canEdit:
          (this.contextId() === 1 || this.contextId() === null) &&
          this.authService.hasPermission(
            RESOURCE_PERM,
            'UPDATE',
            this.resource().type,
            this.resource().resourceGroupId,
          ),
        canDelete:
          (this.contextId() === 1 || this.contextId() === null) &&
          this.authService.hasPermission(
            RESOURCE_PERM,
            'DELETE',
            this.resource().type,
            this.resource().resourceGroupId,
          ),
      };
    } else {
      return {
        canShowInstanceTemplates: false,
        canOpenInstanceTemplates: false,
        canShowTypeTemplates: false,
        canAdd: false,
        canEdit: false,
        canDelete: false,
      };
    }
  });

  templatesData = computed(() => {
    if (this.templates()?.length > 0) {
      const instanceTemplates = this.mapListEntries(
        this.templates().filter((template) => template.sourceType === 'RESOURCE'),
      );
      const typeTemplates = this.mapListEntries(
        this.templates().filter((template) => template.sourceType === 'RESOURCE_TYPE'),
      );

      const result = [];
      if (this.permissions().canShowInstanceTemplates) {
        result.push({
          title: 'Resource Instance Templates',
          entries: instanceTemplates,
          canEdit: this.permissions().canOpenInstanceTemplates,
          canDelete: this.permissions().canDelete,
        });
      }
      if (this.permissions().canShowTypeTemplates) {
        result.push({
          title: 'Resource Type Templates',
          entries: typeTemplates,
          canEdit: false,
          canDelete: false,
        });
      }
      return result;
    } else return null;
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
      sourceType: 'RESOURCE',
    };
    modalRef.componentInstance.canAddOrEdit = this.permissions().canAdd;
    modalRef.componentInstance.saveTemplate
      .pipe(takeUntil(this.destroy$))
      .subscribe((templateData: ResourceTemplate) => this.createTemplate(templateData));
  }

  private createTemplate(templateData: ResourceTemplate) {
    this.templatesService
      .addResourceTemplate(templateData, this.resource().id)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: () => this.toastService.success('Template saved successfully.'),
        error: (e) => this.toastService.error(e),
        complete: () => {
          this.templatesService.setIdForResourceTemplateList(this.resource().id);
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
        templateData.sourceType = 'RESOURCE';
        this.updateTemplate(templateData);
      });
  }

  private updateTemplate(templateData: ResourceTemplate) {
    this.templatesService
      .updateResourceTemplate(templateData, this.resource().id)
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: () => this.toastService.success('Template saved successfully.'),
        error: (e) => this.toastService.error(e),
        complete: () => {
          this.templatesService.setIdForResourceTemplateList(this.resource().id);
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
          this.templatesService.setIdForResourceTemplateList(this.resource().id);
        },
      });
  }
}
