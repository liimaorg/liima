import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { ResourceFunctionEditComponent } from './resource-function-edit.component';
import { NgbActiveModal } from '@ng-bootstrap/ng-bootstrap';
import { provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { ResourceFunctionsService } from '../../../services/resource-functions.service';
import { CodeEditorComponent } from 'src/app/shared/codemirror/code-editor.component';
import { DiffEditorComponent } from 'src/app/shared/codemirror/diff-editor.component';

describe('FunctionEditComponent', () => {
  let component: ResourceFunctionEditComponent;
  let fixture: ComponentFixture<ResourceFunctionEditComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ResourceFunctionEditComponent],
      providers: [NgbActiveModal, ResourceFunctionsService, provideHttpClient(withInterceptorsFromDi())],
    }).compileComponents();

    fixture = TestBed.createComponent(ResourceFunctionEditComponent);
    component = fixture.componentInstance;

    component.function = {
      definedOnResource: false,
      definedOnResourceType: false,
      isOverwritingFunction: false,
      id: null,
      name: '',
      miks: new Set<string>(),
      content: '',
    };

    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('should allow typing in function fields only with edit permission', async () => {
    fixture.componentRef.setInput('canEdit', false);
    fixture.detectChanges();
    await fixture.whenStable();

    const editor = fixture.debugElement.query(By.directive(CodeEditorComponent)).injector.get(CodeEditorComponent);
    const name: HTMLInputElement = fixture.nativeElement.querySelector('#name');
    const miks: HTMLInputElement = fixture.nativeElement.querySelector('#miks');
    expect(editor.view?.contentDOM.getAttribute('contenteditable')).toBe('false');
    expect(name.disabled).toBe(true);
    expect(miks.disabled).toBe(true);

    fixture.componentRef.setInput('canEdit', true);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(editor.view?.contentDOM.getAttribute('contenteditable')).toBe('true');
    expect(name.disabled).toBe(false);
    expect(miks.disabled).toBe(false);

    component.function.id = 1;
    fixture.detectChanges();
    await fixture.whenStable();

    expect(editor.view?.contentDOM.getAttribute('contenteditable')).toBe('true');
    expect(name.disabled).toBe(true);
    expect(miks.disabled).toBe(true);
  });

  it('should keep revision comparison read-only without edit permission', async () => {
    component.revision.set({ ...component.function, content: 'previous content' });
    component.diffValue = { original: 'current content', modified: 'previous content' };
    fixture.componentRef.setInput('canEdit', false);
    fixture.detectChanges();
    await fixture.whenStable();

    const editor = fixture.debugElement.query(By.directive(DiffEditorComponent)).injector.get(DiffEditorComponent);
    expect(editor.mergeView?.a.contentDOM.getAttribute('contenteditable')).toBe('false');
    expect(editor.mergeView?.b.contentDOM.getAttribute('contenteditable')).toBe('false');
    expect(editor.revertControls).toBeUndefined();

    fixture.componentRef.setInput('canEdit', true);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(editor.mergeView?.a.contentDOM.getAttribute('contenteditable')).toBe('true');
    expect(editor.mergeView?.b.contentDOM.getAttribute('contenteditable')).toBe('false');
    expect(editor.revertControls).toBe('b-to-a');

    fixture.componentRef.setInput('canEdit', false);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(editor.mergeView?.a.contentDOM.getAttribute('contenteditable')).toBe('false');
    expect(editor.revertControls).toBeUndefined();
  });
});
