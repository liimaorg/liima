import { computed, inject, Injectable, Signal, untracked } from '@angular/core';
import { HttpContext, HttpErrorResponse } from '@angular/common/http';
import { toSignal } from '@angular/core/rxjs-interop';
import { catchError, map, startWith, switchMap } from 'rxjs/operators';
import { of, Subject } from 'rxjs';
import { ResourceService } from './resource.service';
import { Resource } from '../models/resource';
import { Release } from '../models/release';
import { HANDLE_HTTP_ERRORS_LOCALLY } from '../../shared/interceptors/http-toast.interceptor';
import { ToastService } from '../../shared/elements/toast/toast.service';

interface EditorState {
  resource: Resource | null;
  releases: Release[];
  status: 'idle' | 'loading' | 'ready' | 'not-found' | 'error';
}

const EMPTY_STATE: EditorState = { resource: null, releases: [], status: 'idle' };

@Injectable()
export class ResourceEditorState {
  private api = inject(ResourceService);
  private toastService = inject(ToastService);
  private resourceId$ = new Subject<number>();
  private state: Signal<EditorState> = toSignal(
    this.resourceId$.pipe(
      switchMap((id) => {
        if (!id) return of(EMPTY_STATE);
        const previous = untracked(this.state);
        const context = new HttpContext().set(HANDLE_HTTP_ERRORS_LOCALLY, true);
        return this.api.getResource(id, context).pipe(
          switchMap((resource) =>
            this.api
              .getReleasesForResource(id, context)
              .pipe(map((releases): EditorState => ({ resource, releases, status: 'ready' }))),
          ),
          catchError((error: unknown) => {
            const missing = error instanceof HttpErrorResponse && error.status === 404;
            this.toastService.error(missing ? 'This resource no longer exists.' : 'Failed to load resource.');
            return of<EditorState>({ ...EMPTY_STATE, status: missing ? 'not-found' : 'error' });
          }),
          startWith<EditorState>({
            ...EMPTY_STATE,
            ...(previous.resource?.id === id ? previous : {}),
            status: 'loading',
          }),
        );
      }),
    ),
    { initialValue: EMPTY_STATE },
  );

  resource = computed(() => this.state().resource);
  releases = computed(() => this.state().releases);
  isLoading = computed(() => this.state().status === 'loading');
  notFound = computed(() => this.state().status === 'not-found');

  load(id: number) {
    untracked(() => this.resourceId$.next(id));
  }
}
