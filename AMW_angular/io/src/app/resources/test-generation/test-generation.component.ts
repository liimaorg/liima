import { Component, computed, effect, inject, linkedSignal, signal, Signal } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { catchError, concatMap, distinctUntilChanged, finalize, map, startWith, switchMap } from 'rxjs/operators';
import { HttpContext, HttpErrorResponse } from '@angular/common/http';
import { of } from 'rxjs';
import { LoadingIndicatorComponent } from '../../shared/elements/loading-indicator.component';
import { PageComponent } from '../../layout/page/page.component';
import { ButtonComponent } from '../../shared/button/button.component';
import { IconComponent } from '../../shared/icon/icon.component';
import { CodeEditorComponent } from '../../shared/codemirror/code-editor.component';
import { DiffEditorComponent } from '../../shared/codemirror/diff-editor.component';
import { TestGenerationService } from '../services/test-generation.service';
import { ResourceService } from '../services/resource.service';
import { EnvironmentService } from '../../deployment/environment.service';
import { ReleasesService } from '../../settings/releases/releases.service';
import { Release } from '../../settings/releases/release';
import { Resource } from '../models/resource';
import {
  ComparedApplication,
  ComparedGenerationResult,
  ComparedNode,
  ComparedTemplate,
  EnvironmentGenerationResult,
  GeneratedTemplate,
  NodeGenerationResult,
} from '../models/test-generation-result';
import { NgClass, NgTemplateOutlet } from '@angular/common';
import { ContextsListComponent } from '../contexts-list/contexts-list.component';
import { FormsModule } from '@angular/forms';
import { ToastService } from '../../shared/elements/toast/toast.service';
import { HANDLE_HTTP_ERRORS_LOCALLY } from '../../shared/interceptors/http-toast.interceptor';

@Component({
  selector: 'app-test-generation',
  standalone: true,
  imports: [
    LoadingIndicatorComponent,
    PageComponent,
    ButtonComponent,
    IconComponent,
    RouterLink,
    NgClass,
    FormsModule,
    CodeEditorComponent,
    DiffEditorComponent,
    NgTemplateOutlet,
    ContextsListComponent,
  ],
  templateUrl: './test-generation.component.html',
  styleUrl: './test-generation.component.scss',
})
export class TestGenerationComponent {
  private testGenerationService = inject(TestGenerationService);
  private resourceService = inject(ResourceService);
  private environmentService = inject(EnvironmentService);
  private releasesService = inject(ReleasesService);
  private title = inject(Title);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private toastService = inject(ToastService);

  resourceId = toSignal(this.route.queryParamMap.pipe(map((params) => Number(params.get('id')))), { initialValue: 0 });
  contextId = toSignal(this.route.queryParamMap.pipe(map((params) => Number(params.get('ctx')))), { initialValue: 1 });

  resource: Signal<Resource | null> = toSignal(
    this.route.queryParamMap.pipe(
      map((params) => Number(params.get('id'))),
      distinctUntilChanged(),
      switchMap((id) =>
        id
          ? this.resourceService.getResource(id, new HttpContext().set(HANDLE_HTTP_ERRORS_LOCALLY, true)).pipe(
              startWith(null),
              catchError((error: unknown) => {
                if (error instanceof HttpErrorResponse && error.status === 404) {
                  this.toastService.error('This resource no longer exists.');
                  void this.router.navigate(['/resources']);
                } else {
                  this.toastService.error('Failed to load resource.');
                }
                return of(null);
              }),
            )
          : of(null),
      ),
    ),
    { initialValue: null },
  );
  releaseErrorMessage = signal<string | null>(null);
  private appServerId = computed(() => this.resource()?.applicationServerId ?? this.resource()?.id);
  private appServerReleases = toSignal(
    toObservable(this.appServerId).pipe(
      switchMap((id) => {
        this.releaseErrorMessage.set(null);
        return id
          ? this.resourceService.getReleasesForResource(id).pipe(
              startWith([]),
              catchError(() => {
                this.releaseErrorMessage.set('Failed to load application server releases.');
                return of([]);
              }),
            )
          : of([]);
      }),
    ),
    { initialValue: [] },
  );
  releases: Signal<Release[]> = computed(() => {
    const appServerReleases = this.appServerReleases();
    if (appServerReleases.length === 0) return [];
    const oldestReleaseDate = Math.min(...appServerReleases.map((release) => release.installationInProductionAt));
    return this.releasesService
      .allReleases()
      .filter(
        (release) =>
          release.installationInProductionAt !== null && release.installationInProductionAt >= oldestReleaseDate,
      );
  });
  selectedReleaseName = linkedSignal(() => this.resource()?.release ?? null);
  generating = signal(false);
  result = signal<EnvironmentGenerationResult | null>(null);
  compareResult = signal<ComparedGenerationResult | null>(null);
  selectedCompareReleaseName = signal<string | null>(null);
  errorMessage = signal<string | null>(null);
  expandedTemplates = signal<Set<string>>(new Set());

  isCompareMode = computed(() => this.compareReleaseName() !== '');

  compareReleaseName = computed(() => this.selectedCompareReleaseName() ?? '');

  isLoading = this.generating.asReadonly();

  resourceName = computed(() => this.resource()?.name ?? '');

  contextName = computed(() => {
    const tree = this.environmentService.environmentTree();
    const env = this.environmentService.findEnvironmentById(tree, this.contextId());
    return env?.name ?? '';
  });

  releaseName = computed(() => {
    return this.selectedReleaseName() ?? '';
  });

  backQueryParams = computed(() => ({
    id: this.resourceId(),
    ctx: this.contextId(),
  }));

  constructor() {
    effect(() => {
      const resource = this.resource();
      this.title.setTitle(resource?.name ? `Test Generation for ${resource.name} - Liima` : 'Test Generation - Liima');
    });

    // Auto-generate when context, resource, or compare release changes
    effect(() => {
      const contextId = this.contextId();
      const resourceId = this.resourceId();

      // Trigger generation when any of these change
      if (contextId && resourceId) {
        this.generate();
      }
    });
  }

  generate() {
    const name = this.resourceName();
    const release = this.releaseName();
    const env = this.contextName();

    if (!name || !release || !env) {
      this.errorMessage.set('Missing resource name, release, or environment information.');
      return;
    }

    this.generating.set(true);
    this.errorMessage.set(null);
    this.result.set(null);
    this.compareResult.set(null);

    const compareRelease = this.compareReleaseName();

    if (compareRelease) {
      this.testGenerationService
        .generateTest(name, release, env)
        .pipe(
          concatMap((original) =>
            this.testGenerationService
              .generateTest(name, compareRelease, env)
              .pipe(map((compared) => ({ original, compared }))),
          ),
          finalize(() => this.generating.set(false)),
        )
        .subscribe({
          next: ({ original, compared }) => {
            this.result.set(original);
            this.compareResult.set(this.mergeResults(original, compared));
          },
          error: (err) => {
            this.errorMessage.set(typeof err === 'string' ? err : 'Test generation failed.');
          },
        });
    } else {
      this.testGenerationService
        .generateTest(name, release, env)
        .pipe(finalize(() => this.generating.set(false))) // always remove the spinner...
        .subscribe({
          next: (res) => {
            this.result.set(res);
          },
          error: (err) => {
            this.errorMessage.set(typeof err === 'string' ? err : 'Test generation failed.');
          },
        });
    }
  }

  setRelease(releaseName: string) {
    this.selectedReleaseName.set(releaseName);
    if (this.selectedCompareReleaseName() === releaseName) {
      this.selectedCompareReleaseName.set(null);
    }
    this.result.set(null);
    this.compareResult.set(null);
  }

  setCompareRelease(releaseName: string | null) {
    this.selectedCompareReleaseName.set(releaseName);
    this.result.set(null);
    this.compareResult.set(null);
  }

  private mergeResults(
    original: EnvironmentGenerationResult,
    compared: EnvironmentGenerationResult,
  ): ComparedGenerationResult {
    const nodeNames = new Set<string>();
    original.nodeGenerationResults?.forEach((n) => nodeNames.add(n.nodeName));
    compared.nodeGenerationResults?.forEach((n) => nodeNames.add(n.nodeName));

    const nodes: ComparedNode[] = [...nodeNames].sort().map((nodeName) => {
      const origNode = original.nodeGenerationResults?.find((n) => n.nodeName === nodeName);
      const compNode = compared.nodeGenerationResults?.find((n) => n.nodeName === nodeName);

      const asTemplates = this.mergeTemplates(origNode?.asTemplates ?? [], compNode?.asTemplates ?? []);

      const appNames = new Set<string>();
      origNode?.appResults?.forEach((a) => appNames.add(a.applicationName));
      compNode?.appResults?.forEach((a) => appNames.add(a.applicationName));

      const applications: ComparedApplication[] = [...appNames].sort().map((appName) => {
        const origApp = origNode?.appResults?.find((a) => a.applicationName === appName);
        const compApp = compNode?.appResults?.find((a) => a.applicationName === appName);
        return {
          applicationName: appName,
          templates: this.mergeTemplates(origApp?.templates ?? [], compApp?.templates ?? []),
          originalErrors: origApp?.errors ?? [],
          comparedErrors: compApp?.errors ?? [],
        };
      });

      return {
        nodeName,
        asTemplates,
        applications,
        originalErrors: origNode?.errors ?? [],
        comparedErrors: compNode?.errors ?? [],
      };
    });

    return {
      applicationServerName: original.applicationServerName,
      originalReleaseName: original.releaseName,
      comparedReleaseName: compared.releaseName,
      nodes,
      originalError: original.error,
      comparedError: compared.error,
    };
  }

  private mergeTemplates(original: GeneratedTemplate[], compared: GeneratedTemplate[]): ComparedTemplate[] {
    const lookup = new Map<string, ComparedTemplate>();
    const results: ComparedTemplate[] = [];

    for (const tmpl of original) {
      const ct: ComparedTemplate = { path: tmpl.path, original: tmpl, sameContent: false };
      lookup.set(tmpl.path, ct);
      results.push(ct);
    }
    for (const tmpl of compared) {
      const existing = lookup.get(tmpl.path);
      if (existing) {
        existing.compared = tmpl;
        existing.sameContent = (existing.original?.content ?? '') === (tmpl.content ?? '');
      } else {
        results.push({ path: tmpl.path, compared: tmpl, sameContent: false });
      }
    }
    return results.sort((a, b) => a.path.localeCompare(b.path));
  }

  comparedTemplateStatus(ct: ComparedTemplate): 'same' | 'diff' | 'added' | 'removed' {
    if (!ct.original) return 'added';
    if (!ct.compared) return 'removed';
    return ct.sameContent ? 'same' : 'diff';
  }

  toggleTemplate(templateId: string) {
    const current = new Set(this.expandedTemplates());
    if (current.has(templateId)) {
      current.delete(templateId);
    } else {
      current.add(templateId);
    }
    this.expandedTemplates.set(current);
  }

  isExpanded(templateId: string): boolean {
    return this.expandedTemplates().has(templateId);
  }

  hasErrors(node: NodeGenerationResult): boolean {
    return node.errors && node.errors.length > 0;
  }

  templateHasErrors(template: GeneratedTemplate): boolean {
    return template.errors && template.errors.length > 0;
  }

  templateId(nodeIndex: number, prefix: string, templateIndex: number): string {
    return `${nodeIndex}-${prefix}-${templateIndex}`;
  }
}
