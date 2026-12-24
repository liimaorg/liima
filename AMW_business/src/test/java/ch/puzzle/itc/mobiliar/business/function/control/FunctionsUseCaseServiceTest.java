package ch.puzzle.itc.mobiliar.business.function.control;

import ch.puzzle.itc.mobiliar.business.function.boundary.UpdateFunctionCommand;
import ch.puzzle.itc.mobiliar.business.function.entity.AmwFunctionEntity;
import ch.puzzle.itc.mobiliar.business.function.entity.AmwFunctionEntityBuilder;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceGroupEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceTypeEntity;
import ch.puzzle.itc.mobiliar.business.security.boundary.PermissionBoundary;
import ch.puzzle.itc.mobiliar.business.security.entity.Permission;
import ch.puzzle.itc.mobiliar.business.template.control.FreemarkerSyntaxValidator;
import ch.puzzle.itc.mobiliar.common.exception.NotAuthorizedException;
import ch.puzzle.itc.mobiliar.common.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static ch.puzzle.itc.mobiliar.business.security.entity.Action.UPDATE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FunctionsUseCaseServiceTest {

    @Mock
    FunctionRepository functionRepository;

    @Mock
    PermissionBoundary permissionBoundary;

    @Mock
    FreemarkerSyntaxValidator freemarkerValidator;

    @InjectMocks
    FunctionsUseCaseService service;

    @Test
    void shouldUpdateResourceFunctionWithScopedPermission() throws Exception {
        ResourceEntity resource = resource();
        AmwFunctionEntity function = new AmwFunctionEntityBuilder("example", 1).forResource(resource).build();
        when(functionRepository.getFunctionByIdWithMiksAndParentChildFunctions(1)).thenReturn(function);

        assertEquals(1, service.update(new UpdateFunctionCommand(1, "new content")));

        verify(permissionBoundary).checkPermissionAndFireException(Permission.RESOURCE_AMWFUNCTION, null, UPDATE,
                resource.getResourceGroup(), resource.getResourceType(), "missing Permission to save Resource functions");
        assertEquals("new content", function.getImplementation());
        verify(freemarkerValidator).validateFreemarkerSyntax("new content");
        verify(functionRepository).persistOrMergeFunction(function);
        verifyNoMoreInteractions(permissionBoundary);
    }

    @Test
    void shouldUpdateResourceTypeFunctionWithScopedPermission() throws Exception {
        ResourceTypeEntity resourceType = new ResourceTypeEntity();
        AmwFunctionEntity function = new AmwFunctionEntityBuilder("example", 1).forResourceType(resourceType).build();
        when(functionRepository.getFunctionByIdWithMiksAndParentChildFunctions(1)).thenReturn(function);

        assertEquals(1, service.update(new UpdateFunctionCommand(1, "new content")));

        verify(permissionBoundary).checkPermissionAndFireException(Permission.RESOURCETYPE_AMWFUNCTION, null, UPDATE,
                null, resourceType, "missing Permission to save ResourceType functions");
        assertEquals("new content", function.getImplementation());
        verify(functionRepository).persistOrMergeFunction(function);
        verifyNoMoreInteractions(permissionBoundary);
    }

    @Test
    void shouldNotModifyResourceFunctionWithoutScopedPermission() {
        ResourceEntity resource = resource();
        AmwFunctionEntity function = new AmwFunctionEntityBuilder("example", 1)
                .forResource(resource).withImplementation("old content").build();
        when(functionRepository.getFunctionByIdWithMiksAndParentChildFunctions(1)).thenReturn(function);
        doThrow(new NotAuthorizedException()).when(permissionBoundary).checkPermissionAndFireException(
                Permission.RESOURCE_AMWFUNCTION, null, UPDATE, resource.getResourceGroup(), resource.getResourceType(),
                "missing Permission to save Resource functions");

        assertThrows(NotAuthorizedException.class, () -> service.update(new UpdateFunctionCommand(1, "new content")));

        assertEquals("old content", function.getImplementation());
        verify(functionRepository, never()).persistOrMergeFunction(function);
        verifyNoInteractions(freemarkerValidator);
    }

    @Test
    void shouldNotModifyResourceTypeFunctionWithoutScopedPermission() {
        ResourceTypeEntity resourceType = new ResourceTypeEntity();
        AmwFunctionEntity function = new AmwFunctionEntityBuilder("example", 1)
                .forResourceType(resourceType).withImplementation("old content").build();
        when(functionRepository.getFunctionByIdWithMiksAndParentChildFunctions(1)).thenReturn(function);
        doThrow(new NotAuthorizedException()).when(permissionBoundary).checkPermissionAndFireException(
                Permission.RESOURCETYPE_AMWFUNCTION, null, UPDATE, null, resourceType,
                "missing Permission to save ResourceType functions");

        assertThrows(NotAuthorizedException.class, () -> service.update(new UpdateFunctionCommand(1, "new content")));

        assertEquals("old content", function.getImplementation());
        verify(functionRepository, never()).persistOrMergeFunction(function);
        verifyNoInteractions(freemarkerValidator);
    }

    @Test
    void shouldRejectMissingFunction() {
        assertThrows(NotFoundException.class, () -> service.update(new UpdateFunctionCommand(1, "new content")));

        verifyNoInteractions(permissionBoundary, freemarkerValidator);
        verify(functionRepository, never()).persistOrMergeFunction(any());
    }

    private ResourceEntity resource() {
        ResourceEntity resource = new ResourceEntity();
        ResourceTypeEntity resourceType = new ResourceTypeEntity();
        ResourceGroupEntity resourceGroup = new ResourceGroupEntity();
        resourceGroup.setResourceType(resourceType);
        resource.setResourceGroup(resourceGroup);
        resource.setResourceType(resourceType);
        return resource;
    }
}
