package ch.mobi.itc.mobiliar.rest.resources;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;


import javax.ws.rs.core.Response;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import ch.mobi.itc.mobiliar.rest.dtos.TemplateDTO;
import ch.mobi.itc.mobiliar.rest.dtos.TemplateMapper;
import ch.puzzle.itc.mobiliar.business.environment.entity.AbstractContext;
import ch.puzzle.itc.mobiliar.business.resourcegroup.boundary.ResourceLocator;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceContextEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceTypeContextEntity;
import ch.puzzle.itc.mobiliar.business.resourcegroup.entity.ResourceTypeEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ConsumedResourceRelationEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ResourceRelationContextEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ResourceRelationTypeContextEntity;
import ch.puzzle.itc.mobiliar.business.resourcerelation.entity.ResourceRelationTypeEntity;
import ch.puzzle.itc.mobiliar.business.security.boundary.PermissionBoundary;
import ch.puzzle.itc.mobiliar.business.security.entity.Action;
import ch.puzzle.itc.mobiliar.business.security.entity.Permission;
import ch.puzzle.itc.mobiliar.business.template.boundary.TemplateEditor;
import ch.puzzle.itc.mobiliar.business.template.control.TemplatesScreenDomainService;
import ch.puzzle.itc.mobiliar.business.template.entity.RevisionInformation;
import ch.puzzle.itc.mobiliar.business.template.entity.TemplateDescriptorEntity;
import ch.puzzle.itc.mobiliar.common.exception.AMWException;
import ch.puzzle.itc.mobiliar.common.exception.NotAuthorizedException;
import ch.puzzle.itc.mobiliar.common.exception.NotFoundException;
import ch.puzzle.itc.mobiliar.common.exception.ValidationException;

@ExtendWith(MockitoExtension.class)
public class ResourceTemplatesRestTest {

    @InjectMocks
    private ResourceTemplatesRest resourceTemplatesRest;
    
    @Mock
    private ResourceLocator resourceLocator;

    @Mock
    private TemplateMapper templateMapper;

    @Mock
    private TemplateEditor templateEditor;

    @Mock
    private TemplatesScreenDomainService templateService;

    @Mock
    private PermissionBoundary permissionBoundary;

    @Mock
    private javax.persistence.EntityManager entityManager;

    @Test
    public void idShouldBeResetOnCreateResourceTemplates() throws AMWException {
        TemplateDTO templateDTO = new TemplateDTO();
        templateDTO.setId(123);
        templateDTO.setName("test");

        TemplateDescriptorEntity templateEntity = new TemplateDescriptorEntity();
        templateEntity.setName("test");
        when(templateMapper.toTemplateDescriptorEntity(templateDTO, null)).thenReturn(templateEntity);

        Response response = resourceTemplatesRest.createResourceTemplates("resourceGroupName", "releaseName", templateDTO);

        TemplateDTO result = (TemplateDTO) response.getEntity();
        assertNull(result.getId());
        assertEquals("test", result.getName());
    }

    @Test
    public void shouldRaisNotFoundExceptionOnGetResourceTemplate() throws ValidationException {
        assertThrows(NotFoundException.class, () -> {
            resourceTemplatesRest.getResourceTemplate("resourceGroupName", "releaseName", "templateName");
        });
    }

    @Test
    public void shouldReturnCorrectTemplateOnOnGetResourceTemplate() throws ValidationException, NotFoundException {
        ArrayList<TemplateDescriptorEntity> templates = new ArrayList<>();
        TemplateDescriptorEntity template = new TemplateDescriptorEntity();
        template.setName("template1");
        templates.add(template);
        template = new TemplateDescriptorEntity();
        template.setName("template2");
        templates.add(template);

        when(templateService.getGlobalTemplateDescriptorsForResource(eq("resourceGroupName"), eq("releaseName"))).thenReturn(templates);

        TemplateDTO templateDTO = resourceTemplatesRest.getResourceTemplate("resourceGroupName", "releaseName", "template2");
    
        assertEquals("template2", templateDTO.getName());
    }

    @Test
    public void shouldRejectReadingResourceTemplatesByNameWithoutReadPermission() throws ValidationException {
        ResourceEntity resource = new ResourceEntity();
        when(resourceLocator.getResourceByGroupNameAndRelease("group", "release")).thenReturn(resource);
        when(permissionBoundary.hasPermission(Permission.RESOURCE_TEMPLATE, null, Action.READ, resource, null)).thenReturn(false);

        assertThrows(NotAuthorizedException.class, () -> resourceTemplatesRest.getResourceTemplates("group", "release"));
        verify(templateService, never()).getGlobalTemplateDescriptorsForResource(any(String.class), any(String.class));
    }

    @Test
    public void shouldOnlyReturnPermittedTemplatesById() throws Exception {
        ResourceEntity resource = org.mockito.Mockito.mock(ResourceEntity.class);
        ResourceTypeEntity type = new ResourceTypeEntity();
        when(resource.getResourceType()).thenReturn(type);
        when(entityManager.find(ResourceEntity.class, 1)).thenReturn(resource);
        when(permissionBoundary.hasPermission(Permission.RESOURCE_TEMPLATE, null, Action.READ, resource, null)).thenReturn(false);
        when(permissionBoundary.hasPermission(Permission.RESOURCETYPE_TEMPLATE, null, Action.READ, null, type)).thenReturn(false);

        List<TemplateDTO> result = resourceTemplatesRest.getResourceTemplatesById(1);

        assertEquals(0, result.size());
        verify(templateService, never()).getGlobalTemplateDescriptorsForResource(any(ResourceEntity.class));
        verify(templateService, never()).getGlobalTemplateDescriptorsForResourceType(any(ResourceTypeEntity.class));
    }

    @Test
    public void shouldRejectReadingResourceTypeTemplatesWithoutReadPermission() {
        ResourceTypeEntity type = new ResourceTypeEntity();
        when(entityManager.find(ResourceTypeEntity.class, 5)).thenReturn(type);
        when(permissionBoundary.hasPermission(Permission.RESOURCETYPE_TEMPLATE, null, Action.READ, null, type)).thenReturn(false);

        assertThrows(NotAuthorizedException.class, () -> resourceTemplatesRest.getResourceTypeTemplatesById(5));
    }

    @Test
    public void shouldCheckResourceScopeForTemplateRevisions() throws NotFoundException {
        ResourceEntity resource = new ResourceEntity();
        ResourceContextEntity owner = new ResourceContextEntity();
        owner.setContextualizedObject(resource);

        assertRevisionReadPermission(owner, Permission.RESOURCE_TEMPLATE, resource, null);
    }

    @Test
    public void shouldCheckMasterResourceScopeForRelationTemplateRevisions() throws NotFoundException {
        ResourceEntity resource = new ResourceEntity();
        ConsumedResourceRelationEntity relation = new ConsumedResourceRelationEntity();
        relation.setMasterResource(resource);
        ResourceRelationContextEntity owner = new ResourceRelationContextEntity();
        owner.setContextualizedObject(relation);

        assertRevisionReadPermission(owner, Permission.RESOURCE_TEMPLATE, resource, null);
    }

    @Test
    public void shouldCheckResourceTypeScopeForTemplateRevisions() throws NotFoundException {
        ResourceTypeEntity type = new ResourceTypeEntity();
        ResourceTypeContextEntity owner = new ResourceTypeContextEntity();
        owner.setContextualizedObject(type);

        assertRevisionReadPermission(owner, Permission.RESOURCETYPE_TEMPLATE, null, type);
    }

    @Test
    public void shouldCheckMasterTypeScopeForRelationTemplateRevisions() throws NotFoundException {
        ResourceTypeEntity type = new ResourceTypeEntity();
        ResourceRelationTypeEntity relation = new ResourceRelationTypeEntity();
        relation.setResourceTypes(type, null);
        ResourceRelationTypeContextEntity owner = new ResourceRelationTypeContextEntity();
        owner.setContextualizedObject(relation);

        assertRevisionReadPermission(owner, Permission.RESOURCETYPE_TEMPLATE, null, type);
    }

    private void assertRevisionReadPermission(AbstractContext owner, Permission permission,
                                               ResourceEntity resource, ResourceTypeEntity type) throws NotFoundException {
        TemplateDescriptorEntity current = new TemplateDescriptorEntity();
        when(templateEditor.getTemplateById(7)).thenReturn(current);
        when(templateService.getOwnerOfTemplate(current)).thenReturn(owner);

        assertThrows(NotAuthorizedException.class, () -> resourceTemplatesRest.getTemplateRevisions(7));
        assertThrows(NotAuthorizedException.class, () -> resourceTemplatesRest.getTemplateByIdAndRevision(7, 12));
        verify(templateEditor, never()).getTemplateRevisions(any());
        verify(templateEditor, never()).getTemplateByIdAndRevision(any(), any());

        when(permissionBoundary.hasPermission(permission, null, Action.READ, resource, type)).thenReturn(true);
        List<RevisionInformation> revisions = List.of(new RevisionInformation(12, new Date(), "viewer"));
        TemplateDescriptorEntity historical = new TemplateDescriptorEntity();
        historical.setFileContent("historical template");
        when(templateEditor.getTemplateRevisions(7)).thenReturn(revisions);
        when(templateEditor.getTemplateByIdAndRevision(7, 12)).thenReturn(historical);

        assertSame(revisions, resourceTemplatesRest.getTemplateRevisions(7).getEntity());
        TemplateDTO result = (TemplateDTO) resourceTemplatesRest.getTemplateByIdAndRevision(7, 12).getEntity();
        assertEquals("historical template", result.getFileContent());
    }

    @Test
    public void shouldNotReadHistoryOfMissingTemplate() {
        assertThrows(NotFoundException.class, () -> resourceTemplatesRest.getTemplateRevisions(7));
        assertThrows(NotFoundException.class, () -> resourceTemplatesRest.getTemplateByIdAndRevision(7, 12));
        verify(templateEditor, never()).getTemplateRevisions(any());
        verify(templateEditor, never()).getTemplateByIdAndRevision(any(), any());
        verifyNoInteractions(permissionBoundary);
    }

    @Test
    public void shouldDenyHistoryWithoutKnownOwner() {
        TemplateDescriptorEntity template = new TemplateDescriptorEntity();
        when(templateEditor.getTemplateById(7)).thenReturn(template);

        assertThrows(NotAuthorizedException.class, () -> resourceTemplatesRest.getTemplateRevisions(7));
        assertThrows(NotAuthorizedException.class, () -> resourceTemplatesRest.getTemplateByIdAndRevision(7, 12));
        verify(templateEditor, never()).getTemplateRevisions(any());
        verify(templateEditor, never()).getTemplateByIdAndRevision(any(), any());
        verifyNoInteractions(permissionBoundary);
    }
}
